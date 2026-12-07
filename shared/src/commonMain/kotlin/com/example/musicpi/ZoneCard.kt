package com.example.musicpi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun ZoneCard(
    zone: Zone,
    inputs: List<Input>,
    onPowerChange: (Boolean) -> Unit,
    onSourceChange: (Int) -> Unit,
    onVolumeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Set only while the finger is on the slider; otherwise the zone's own volume is shown.
    var dragVolume by remember { mutableStateOf<Int?>(null) }
    val shownVolume = dragVolume ?: zone.volume

    val sliderState = rememberSliderState(value = shownVolume.toFloat(), trackRange = 0f..100f)
    sliderState.value = shownVolume.toFloat()

    val gradients = LocalGradients.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, gradients.cardBorder),
    ) {
        Column(modifier = Modifier.background(gradients.card).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = zone.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = zone.power, onCheckedChange = onPowerChange)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Source:")
                SourceSelector(inputs = inputs, selectedId = zone.source, onSelect = onSourceChange)
            }
            Text("Volume: $shownVolume")
            Slider(
                state = sliderState,
                onValueChange = { dragVolume = toVolumeStep(it) },
                onValueChangeFinished = {
                    dragVolume?.let(onVolumeChange)
                    dragVolume = null
                },
                enabled = zone.power,
            )
        }
    }
}

/** The web UI changes the volume in steps of 2, so the app does too. */
internal fun toVolumeStep(value: Float): Int = (value / 2).roundToInt() * 2

@Preview
@Composable
private fun ZoneCardPreview() {
    MusicPiTheme {
        ZoneCard(
            zone = fakeZones.first(),
            inputs = fakeInputs,
            onPowerChange = {},
            onSourceChange = {},
            onVolumeChange = {},
        )
    }
}
