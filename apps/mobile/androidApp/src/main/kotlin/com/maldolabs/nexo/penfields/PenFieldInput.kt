package com.maldolabs.nexo.penfields

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.PopupWindow
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.core.content.edit
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.hypot

/**
 * Writing with the pen in any text field ("Scribble"). HarmonyOS's own pen writing (HiWrite) finds text fields through
 * the accessibility tree of classic Android views and gives up on Compose ones, so a pen tap on a field opened an empty
 * writing keyboard. Here a pen tap on a text field opens a writing pad instead of the keyboard; what is written there is
 * read on the device (the handwriting engine chosen in Convert to text) and typed into the field at the cursor.
 * A finger tap keeps the ordinary keyboard.
 *
 * Every window's touches already pass through the app's pen filter (activities and Compose dialogs), which reports them
 * here with that window's root view; nothing else in the app needs to know about the pad.
 */
internal object PenFieldInput {
    private const val PREFS = "nexo-pen-fields"
    private const val ENABLED = "enabled"
    private const val TAP_MS = 450L
    /** Compose focuses the field and asks for the keyboard on the tap's release; look a moment later. */
    private const val SETTLE_MS = 90L

    private var downAt = 0L
    private var downX = 0f
    private var downY = 0f
    private var downStylus = false
    private var session: PadSession? = null

    fun enabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(ENABLED, on) }
        if (!on) close()
    }

    /** Sees every touch of a window (before the app handles it) and opens or closes the pad after a tap. */
    fun onTouch(event: MotionEvent, root: View?) {
        if (root == null || event.pointerCount != 1) return
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downAt = event.eventTime; downX = event.rawX; downY = event.rawY
                downStylus = event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
            }
            MotionEvent.ACTION_UP -> {
                // Only a tap: a stroke on a notebook page while a text box is being edited must not open the pad.
                val slop = 16 * root.resources.displayMetrics.density
                if (event.eventTime - downAt > TAP_MS || hypot(event.rawX - downX, event.rawY - downY) > slop) return
                val stylus = downStylus
                root.postDelayed({ afterTap(root, stylus) }, SETTLE_MS)
            }
        }
    }

    private fun afterTap(root: View, stylus: Boolean) {
        if (!root.isAttachedToWindow) return
        val field = root.findFocus()?.takeIf { it.onCheckIsTextEditor() }
        val open = session
        when {
            stylus && field != null && enabled(root.context) -> {
                if (open != null && open.field === field) open.hideKeyboard() else { close(); session = PadSession(root, field).also { it.show() } }
            }
            // A finger on a field means the keyboard: the pad gives way.
            !stylus && open != null && field != null -> { close(); keyboard(field) }
        }
    }

    fun close() { session?.dismiss(); session = null }

    /** Where the user moved the open pad to; every new pad starts again at the bottom of the screen. */
    private val place = Place()

    internal class Place {
        private val moved = mutableMapOf<Int, Pair<Int, Int>>()
        fun offset(key: Int, bottom: Int): Pair<Int, Int> = moved[key] ?: (0 to bottom)
        fun remember(key: Int, x: Int, y: Int) { moved[key] = x to y }
        fun forget(key: Int) { moved.remove(key) }
        fun reset() = moved.clear()
    }

    internal fun keyboard(field: View) {
        field.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(field, 0)
    }

    /** One opened pad: the field it types into, its window and the popup it lives in. */
    internal class PadSession(private val root: View, val field: View) {
        private val context = root.context
        private val imm = context.getSystemService(InputMethodManager::class.java)
        private var popup: PopupWindow? = null
        private val watch = object : Runnable {
            override fun run() {
                // Gone when the field loses focus (another control, Done, the dialog closed) or its window goes.
                if (!root.isAttachedToWindow || root.findFocus()?.takeIf { it.onCheckIsTextEditor() } !== field) { if (session === this@PadSession) close(); return }
                root.postDelayed(this, 250)
            }
        }
        private val detach = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) { if (session === this@PadSession) close() }
        }

        fun show() {
            hideKeyboard()
            place.reset()
            val activity = context.findActivity()
            val lifecycle = root.findViewTreeLifecycleOwner() ?: field.findViewTreeLifecycleOwner() ?: activity
            val saved = root.findViewTreeSavedStateRegistryOwner() ?: field.findViewTreeSavedStateRegistryOwner() ?: activity
            val view = ComposeView(context).apply {
                setViewTreeLifecycleOwner(lifecycle)
                setViewTreeSavedStateRegistryOwner(saved)
                field.findViewTreeCompositionContext()?.let(::setParentCompositionContext)
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent { HandwritingPad(this@PadSession) }
            }
            val metrics = context.resources.displayMetrics
            val width = minOf(metrics.widthPixels - (16 * metrics.density).toInt(), (720 * metrics.density).toInt())
            popup = PopupWindow(view, width, ViewGroup.LayoutParams.WRAP_CONTENT, false).apply {
                isTouchable = true
                isOutsideTouchable = false
                isClippingEnabled = true
                elevation = 16 * metrics.density
                setBackgroundDrawable(null)
                // Placed on the screen, not in the field's window: in a dialog, the window's own bottom would put the pad
                // over the very field being written in.
                if (android.os.Build.VERSION.SDK_INT >= 29) setIsLaidOutInScreen(true)
                val (x, y) = place.offset(screenKey(), bottomGap())
                showAtLocation(root, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, x, y)
            }
            // A popup's window has no lifecycle of its own; Compose looks for one at the window's root before the first frame.
            view.rootView.setViewTreeLifecycleOwner(lifecycle)
            view.rootView.setViewTreeSavedStateRegistryOwner(saved)
            root.addOnAttachStateChangeListener(detach)
            root.postDelayed(watch, 250)
            // The system may raise its writing keyboard a little after the tap; keep it down.
            root.postDelayed({ hideKeyboard() }, 200)
            root.postDelayed({ hideKeyboard() }, 500)
        }

        fun hideKeyboard() { if (session === this || session == null) imm?.hideSoftInputFromWindow(field.windowToken, 0) }

        private fun bottomGap() = (12 * context.resources.displayMetrics.density).toInt() + bottomInset(root)
        private fun screenKey() = context.resources.configuration.orientation

        /** Moves the pad by a drag of its handle, kept on screen. */
        fun moveBy(dx: Int, dy: Int) {
            val window = popup ?: return
            val metrics = context.resources.displayMetrics
            val content = window.contentView
            val spareX = ((metrics.widthPixels - content.width) / 2).coerceAtLeast(0)
            val top = androidx.core.view.ViewCompat.getRootWindowInsets(root)?.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())?.top ?: 0
            val (x, y) = place.offset(screenKey(), bottomGap())
            val nx = (x + dx).coerceIn(-spareX, spareX)
            // Offsets from the bottom of the screen: dragging down lowers the pad.
            val ny = (y - dy).coerceIn(bottomGap(), (metrics.heightPixels - content.height - top).coerceAtLeast(bottomGap()))
            place.remember(screenKey(), nx, ny)
            window.update(nx, ny, -1, -1)
        }

        /** Back to the bottom of the screen (a double tap on the handle). */
        fun toBottom() {
            place.forget(screenKey())
            val (x, y) = place.offset(screenKey(), bottomGap())
            popup?.update(x, y, -1, -1)
        }

        fun dismiss() {
            root.removeCallbacks(watch)
            root.removeOnAttachStateChangeListener(detach)
            runCatching { popup?.dismiss() }
            popup = null
        }

        /** A fresh connection to the focused field: one per edit, so a field the focus moved to is never written by mistake. */
        private fun connection(): Pair<InputConnection, EditorInfo>? {
            if (!field.isAttachedToWindow || !field.hasFocus() && root.findFocus() !== field) return null
            val info = EditorInfo()
            return field.onCreateInputConnection(info)?.let { it to info }
        }

        /** Types [text] at the cursor with a space before it when it starts a new word; returns what was typed. */
        fun type(text: String): String {
            val (ic, _) = connection() ?: return ""
            val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            val glue = if (before.isNotEmpty() && !before.last().isWhitespace() && text.firstOrNull()?.isLetterOrDigit() == true) " " else ""
            ic.beginBatchEdit(); ic.commitText(glue + text, 1); ic.endBatchEdit()
            return glue + text
        }

        /** Replaces [typed], just typed before the cursor, with [text]. */
        fun replace(typed: String, text: String): String {
            val (ic, _) = connection() ?: return typed
            val glue = typed.takeWhile { it == ' ' }
            ic.beginBatchEdit(); ic.deleteSurroundingText(typed.length, 0); ic.commitText(glue + text, 1); ic.endBatchEdit()
            return glue + text
        }

        fun space() { connection()?.first?.commitText(" ", 1) }

        fun backspace() {
            val (ic, _) = connection() ?: return
            if (!ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingText(1, 0)
        }

        /** The field's own action (Done, Search, Next…) when it has one, else a new line. */
        fun enter() {
            val (ic, info) = connection() ?: return
            val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
            if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) ic.performEditorAction(action)
            else ic.commitText("\n", 1)
        }

        fun toKeyboard() { close(); keyboard(field) }

    }
}

private fun bottomInset(view: View): Int =
    androidx.core.view.ViewCompat.getRootWindowInsets(view)?.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0

private fun Context.findActivity(): ComponentActivity? {
    var context: Context? = this
    while (context is android.content.ContextWrapper) { if (context is ComponentActivity) return context; context = context.baseContext }
    return null
}
