package com.maldolabs.nexo.handwriting

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.allient.folio.R
import com.allient.folio.SelectorRow

/** The Engine row of Convert to text: Google (reads the strokes) or Huawei (reads a picture of them). */
@Composable
internal fun EngineSelectorRow(engine: HandwritingEngine, onChoose: (HandwritingEngine) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        SelectorRow(stringResource(R.string.nexo_hw_engine), stringResource(engine.label), "hw-engine") { open = true }
        DropdownMenu(open, { open = false }) {
            HandwritingEngine.entries.forEach { choice ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(stringResource(choice.label))
                            Text(stringResource(choice.detail), fontSize = 12.sp)
                        }
                    },
                    onClick = { open = false; if (choice != engine) onChoose(choice) },
                    modifier = Modifier.testTag("hw-engine-${choice.name.lowercase()}"),
                )
            }
        }
    }
}

private val HandwritingEngine.label: Int get() = when (this) {
    HandwritingEngine.Google -> R.string.nexo_hw_engine_google
    HandwritingEngine.Huawei -> R.string.nexo_hw_engine_huawei
}

private val HandwritingEngine.detail: Int get() = when (this) {
    HandwritingEngine.Google -> R.string.nexo_hw_engine_google_detail
    HandwritingEngine.Huawei -> R.string.nexo_hw_engine_huawei_detail
}
