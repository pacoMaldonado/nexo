package com.maldolabs.nexo.covers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.allient.folio.NoteAttachment
import com.allient.folio.Notebook
import com.allient.folio.R
import com.allient.folio.UserInputException
import com.maldolabs.nexo.home.NotebookCovers
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A notebook's own cover photo. It is kept as one of the notebook's attachments (named [NAME]), so exports, backups,
 * copies and imports carry it the way they carry recordings, with no change to the notebook format; the notebook's
 * cover is then [NotebookCovers.PHOTO].
 */
internal object CoverPhotos {
    const val NAME = "nexo-cover.jpg"
    private const val MIME = "image/jpeg"
    /** Longer side of the saved photo: sharp at the largest size a cover is shown (the picker's preview). */
    private const val LONG_SIDE = 960
    private const val QUALITY = 85

    fun isCover(attachment: NoteAttachment) = attachment.name == NAME && attachment.mimeType == MIME

    /** The photo a notebook shows, or null when it shows a drawn cover. */
    fun of(note: Notebook): NoteAttachment? =
        if (note.cover == NotebookCovers.PHOTO) note.attachments.lastOrNull(::isCover)?.takeIf { File(it.path).isFile } else null

    /** [note] showing [photo] as its cover; an earlier cover photo is dropped from its attachments. */
    fun withPhoto(note: Notebook, photo: NoteAttachment): Notebook =
        note.copy(cover = NotebookCovers.PHOTO, attachments = note.attachments.filterNot(::isCover) + photo)

    /**
     * Reads the picture at [uri] (untrusted: anything the picker or camera returned), turns it upright, crops its middle
     * to a notebook's 3:4 (a canvas's 5:4 when [canvas]) and saves it as a JPEG in the media folder. Blocking: call on IO.
     */
    fun save(context: Context, uri: Uri, canvas: Boolean): NoteAttachment {
        val resolver = context.contentResolver
        fun unreadable(): Nothing = throw UserInputException(R.string.error_import_file, "The cover picture could not be read.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // Decoding only the bounds returns null by design, so the stream itself is what must exist.
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds); Unit } ?: unreadable()
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) unreadable()
        // Decode no larger than needed: a 50 MP photo would not fit in memory at full size.
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LONG_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: unreadable()
        val turn = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)
        val upright = if (turn == 0) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(turn.toFloat()) }, true)
        if (upright !== decoded) decoded.recycle()
        try {
            val shape = if (canvas) 1.25f else .75f // width / height
            val (cropWidth, cropHeight) = if (upright.width.toFloat() / upright.height > shape)
                (upright.height * shape).roundToInt() to upright.height else upright.width to (upright.width / shape).roundToInt()
            val scale = minOf(1f, LONG_SIDE.toFloat() / max(cropWidth, cropHeight))
            val cover = Bitmap.createBitmap(upright, (upright.width - cropWidth) / 2, (upright.height - cropHeight) / 2, cropWidth, cropHeight,
                Matrix().apply { setScale(scale, scale) }, true)
            try {
                val folder = File(context.filesDir, "media/covers").apply { mkdirs() }
                val file = File(folder, "${UUID.randomUUID()}.jpg")
                val partial = File(folder, "${file.name}.partial")
                try {
                    partial.outputStream().use { check(cover.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)) { "Could not encode the cover" } }
                    check(partial.renameTo(file)) { "Could not save the cover" }
                } finally { partial.delete() }
                return NoteAttachment(name = NAME, path = file.path, mimeType = MIME)
            } finally { if (cover !== upright) cover.recycle() }
        } finally { upright.recycle() }
    }
}
