package com.maldolabs.nexo.covers

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.allient.folio.CameraCapture
import com.allient.folio.NoteAttachment
import com.allient.folio.R
import com.allient.folio.ThumbnailCache
import com.allient.folio.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A cover photo, decoded small and cached like book covers so it shows at once when its tile scrolls back. */
@Composable
internal fun CoverPhotoImage(path: String, modifier: Modifier) {
    val photo by produceState(ThumbnailCache.cover(path), path) {
        if (value == null) value = withContext(Dispatchers.IO) { runCatching { ThumbnailCache.decodeCover(path, path, 480) }.getOrNull() }
    }
    photo?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop) }
}

/**
 * Opens the gallery ("gallery") or the camera (anything else) for a notebook's cover photo, saves the picture and hands
 * it to [onSaved] with the notebook's id. Returns the function that starts it: (notebook id, is a canvas, source).
 */
@Composable
internal fun rememberCoverPhotoPicker(onSaved: (String, NoteAttachment) -> Unit, onError: (String) -> Unit): (String, Boolean, String) -> Unit {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    // Kept across the trip to the picker, which may recreate the activity.
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var canvas by rememberSaveable { mutableStateOf(false) }
    fun save(uri: android.net.Uri, fromCamera: Boolean) {
        val id = target ?: return
        scope.launch {
            try { onSaved(id, withContext(Dispatchers.IO) { CoverPhotos.save(context, uri, canvas) }) }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { android.util.Log.w("NexoCovers", "Cover photo failed", error); onError(error.userMessage(resources, R.string.error_import_file)) }
            catch (_: OutOfMemoryError) { onError(resources.getString(R.string.error_import_file)) }
            finally { if (fromCamera) withContext(NonCancellable) { CameraCapture.discard(context, uri) } }
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) save(uri, fromCamera = false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) scope.launch {
            val photo = withContext(Dispatchers.IO) { CameraCapture.compressed(context) }
            if (photo != null) save(photo, fromCamera = true) else onError(resources.getString(R.string.editor_error_camera))
        }
    }
    return { id, isCanvas, source ->
        target = id; canvas = isCanvas
        if (source == "gallery") gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        else try { camera.launch(CameraCapture.target(context)) }
            catch (_: android.content.ActivityNotFoundException) { onError(resources.getString(R.string.editor_error_camera)) }
            catch (_: SecurityException) { onError(resources.getString(R.string.editor_error_camera)) }
    }
}
