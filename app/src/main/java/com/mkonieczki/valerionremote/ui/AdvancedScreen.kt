package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.LASER_LUMINANCE_MAX
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.steppedLuminance
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.LevelStepper
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey
import kotlinx.coroutines.delay

private val AdvancedQueries = listOf(
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
    AwolCommands.MOTION_ENHANCEMENT_QUERY,
    AwolCommands.GAMMA_QUERY,
    AwolCommands.DYNAMIC_TONE_MAPPING_QUERY,
    AwolCommands.COLOR_TEMPERATURE_QUERY,
)

@Composable
fun AdvancedScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, AdvancedQueries)
    val readings by viewModel.statusValues.collectAsState()

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) 46.dp else 34.dp
        val setting: @Composable (String, List<AwolCommand>, Int) -> Unit = { title, options, columns ->
            SettingPanel(viewModel, title, options, columns, readings, keyHeight)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Folded, there are six stacked panels to spread across tall screens like the
                // Fold's cover screen (still scrolls normally when taller than that); unfolded,
                // the two-column block stays top-aligned instead of floating in the middle of
                // the inner screen.
                .then(if (wide) Modifier else Modifier.heightIn(min = maxHeight))
                .padding(if (wide) 20.dp else 16.dp),
            verticalArrangement = if (wide) Arrangement.spacedBy(14.dp) else Arrangement.SpaceEvenly,
        ) {
            LuminancePanel(viewModel, readings["LASL"])
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, 2)
                        setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, 2)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        setting("Gamma", AwolCommands.GAMMA_OPTIONS, 2)
                        setting("Dynamic tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, 3)
                        setting("Color temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, 2)
                    }
                }
            } else {
                setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, 4)
                setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, 3)
                setting("Gamma", AwolCommands.GAMMA_OPTIONS, 4)
                setting("Dynamic tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, 3)
                setting("Color temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, 4)
            }
        }
    }
}

// How long a sent luminance level is stepped from before falling back to the reading.
private const val PENDING_LEVEL_MS = 2_000L

// −/+ send one step from the projector's own reading (or from the level just sent, until that is
// read back), so the level can't drift from a guess.
// Until a reading arrives both keys are disabled (the old slider started at a made-up 5).
@Composable
private fun LuminancePanel(viewModel: ConnectionViewModel, reading: String?) {
    // The level last sent and not yet read back: two quick presses before the re-query lands
    // step twice from it, not twice to reading+1. The bar keeps showing the reading.
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(reading) { pending = null }
    // A refused set leaves the reading unchanged, so also let go after a while: otherwise the
    // next press would step from a level the projector never took.
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(PENDING_LEVEL_MS)
            pending = null
        }
    }
    RecessedPanel(label = "Laser luminance") {
        LevelStepper(
            level = reading?.toIntOrNull(),
            max = LASER_LUMINANCE_MAX,
            onStep = { delta ->
                steppedLuminance((pending ?: reading?.toIntOrNull())?.toString(), delta)?.let {
                    viewModel.sendSetting(AwolCommands.laserLuminance(it))
                    pending = it
                }
            },
            decreaseDescription = "Laser luminance down",
            increaseDescription = "Laser luminance up",
        )
    }
}

@Composable
private fun SettingPanel(
    viewModel: ConnectionViewModel,
    title: String,
    options: List<AwolCommand>,
    columns: Int,
    readings: Map<String, String>,
    keyHeight: Dp,
) {
    RecessedPanel(label = title) {
        KeyGrid(options, columns = columns) { command, keyModifier ->
            TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings), height = keyHeight)
        }
    }
}
