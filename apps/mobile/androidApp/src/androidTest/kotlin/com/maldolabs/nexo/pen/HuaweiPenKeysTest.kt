package com.maldolabs.nexo.pen

import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.allient.folio.PenAwayAction
import com.allient.folio.PenButtonSettings
import com.allient.folio.PenClickAction
import com.allient.folio.PenKey
import com.allient.folio.handlePenAwayKey
import com.allient.folio.penKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HuaweiPenKeysTest {
    private fun key(action: Int, time: Long, source: Int = InputDevice.SOURCE_STYLUS) =
        KeyEvent(time, time, action, HuaweiPenKeys.DOUBLE_TAP, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, source)

    @Test fun doubleTapFromAPenIsADoubleTapAndFromAKeyboardNothing() {
        assertEquals(PenKey.DoubleTap, penKey(key(KeyEvent.ACTION_UP, 0)))
        assertNull(penKey(key(KeyEvent.ACTION_UP, 0, InputDevice.SOURCE_KEYBOARD)))
    }

    @Test fun doubleTapRunsThePrimaryButtonsClickActionNotThePageKeyOne() {
        assertEquals(PenAwayAction.SwitchEraser, PenButtonSettings().awayAction(PenKey.DoubleTap))
        assertEquals(PenAwayAction.Lasso, PenButtonSettings(primaryClick = PenClickAction.Lasso).awayAction(PenKey.DoubleTap))
        assertEquals(PenAwayAction.None, PenButtonSettings(primaryClick = PenClickAction.None).awayAction(PenKey.DoubleTap))
    }

    @Test fun theSecondPairHarmonyOsSendsForOneDoubleTapDoesNotActAgain() {
        val fired = mutableListOf<PenKey>()
        fun send(event: KeyEvent) = handlePenAwayKey(event) { fired += it; true }
        val start = 1_000_000L
        // One double tap: two press/release pairs 5 ms apart. It acts once, on release.
        send(key(KeyEvent.ACTION_DOWN, start)); send(key(KeyEvent.ACTION_UP, start + 1))
        send(key(KeyEvent.ACTION_DOWN, start + 5)); send(key(KeyEvent.ACTION_UP, start + 6))
        assertEquals(listOf(PenKey.DoubleTap), fired)
        // The next double tap, a second later, acts again.
        send(key(KeyEvent.ACTION_DOWN, start + 1000)); send(key(KeyEvent.ACTION_UP, start + 1001))
        assertEquals(listOf(PenKey.DoubleTap, PenKey.DoubleTap), fired)
    }
}
