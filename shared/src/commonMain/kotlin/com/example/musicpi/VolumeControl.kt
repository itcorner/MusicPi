package com.example.musicpi

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.icon_volume_down
import musicpi.shared.generated.resources.icon_volume_up
import musicpi.shared.generated.resources.volume
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A room's volume, 0 to 100 in steps of 2: a wide rounded bar that fills like a level, with the speaker icon and the
 * number inside. Tap a place to set it, or drag anywhere on it. [onChange] follows the finger; [onDone] sends the last
 * value, so the Pi gets one command per gesture rather than many.
 */
@Composable
fun VolumeControl(volume: Int, enabled: Boolean, onChange: (Int) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val current by rememberUpdatedState(volume)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val description = stringResource(Res.string.volume)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.onSurface.copy(alpha = 0.08f))
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(volume.toFloat(), 0f..100f, steps = 49)
                if (enabled) setProgress { target -> change(toVolumeStep(target)); done(); true } else disabled()
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    change(toVolumeStep(offset.x / size.width * 100f))
                    done()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = current.toFloat() },
                    onDragEnd = { done() },
                    onDragCancel = { done() },
                ) { _, amount ->
                    // Relative, so touching the bar does not make the volume jump to the finger.
                    dragged = (dragged + amount / size.width * 100f).coerceIn(0f, 100f)
                    change(toVolumeStep(dragged))
                }
            },
    ) {
        val fraction = volume / 100f
        Box(
            Modifier
                .fillMaxHeight()
                .width(maxWidth * fraction)
                .background(Brush.horizontalGradient(listOf(colors.primary.copy(alpha = 0.75f), colors.primary))),
        )
        Row(
            Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                painterResource(if (volume >= 50) Res.drawable.icon_volume_up else Res.drawable.icon_volume_down),
                contentDescription = null,
                tint = if (fraction > 0.08f) colors.onPrimary else colors.onSurfaceVariant,
            )
            Text(
                "$volume",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (fraction > 0.9f) colors.onPrimary else colors.onSurface,
            )
        }
    }
}
