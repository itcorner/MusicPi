package com.example.musicpi

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.all_off
import musicpi.shared.generated.resources.arrange
import musicpi.shared.generated.resources.icon_power
import musicpi.shared.generated.resources.icon_settings
import musicpi.shared.generated.resources.icon_swap_vert
import musicpi.shared.generated.resources.settings
import musicpi.shared.generated.resources.settings_update_available
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The title bar of Rooms and Radio: the title at the start (with the Demo label in the demo), [center] (System off)
 * in the middle and [actions] (icons) at the end. Where each goes is decided by [titleBarPlacement], from the
 * measured widths, so it works on every phone, in every language and at every text size.
 */
@Composable
internal fun MainTitleBar(
    title: String,
    center: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    val demo = LocalDemo.current
    Layout(
        contents = listOf(
            {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            },
            { if (demo != null) DemoBadge() },
            { center?.invoke() },
            { Row(content = actions) },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
    ) { (titles, badges, centers, actionRows), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val width = constraints.maxWidth
        val actionsPlaced = actionRows.firstOrNull()?.measure(loose)
        val centerPlaced = centers.firstOrNull()?.measure(loose)
        val badgePlaced = badges.firstOrNull()?.measure(loose)
        val spacing = TitleBarSpacing(START.roundToPx(), END.roundToPx(), GAP.roundToPx(), BADGE_SPACING.roundToPx())
        val iconsStart = width - spacing.end - (actionsPlaced?.width ?: 0)
        // The title takes what is left beside System off and the icons; a very long one ends with "…".
        val titleRoom = iconsStart - spacing.start - spacing.gap - (centerPlaced?.let { it.width + spacing.gap } ?: 0)
        val titlePlaced = titles.first().measure(loose.copy(maxWidth = titleRoom.coerceAtLeast(0)))
        val placement = titleBarPlacement(
            width = width,
            titleWidth = titlePlaced.width,
            badgeWidth = badgePlaced?.width,
            centerWidth = centerPlaced?.width,
            actionsWidth = actionsPlaced?.width ?: 0,
            spacing = spacing,
        )
        val lineHeight = maxOf(
            MIN_HEIGHT.roundToPx(),
            titlePlaced.height,
            centerPlaced?.height ?: 0,
            actionsPlaced?.height ?: 0,
            if (placement.badgeInline) badgePlaced?.height ?: 0 else 0,
        )
        val secondLine = if (badgePlaced != null && !placement.badgeInline) badgePlaced.height + BELOW_BADGE.roundToPx() else 0
        layout(width, lineHeight + secondLine) {
            fun middle(height: Int) = (lineHeight - height) / 2
            titlePlaced.place(spacing.start, middle(titlePlaced.height))
            badgePlaced?.let {
                if (placement.badgeInline) it.place(spacing.start + titlePlaced.width + spacing.badge, middle(it.height))
                else it.place(spacing.start, lineHeight)
            }
            centerPlaced?.let { it.place(placement.centerX ?: 0, middle(it.height)) }
            actionsPlaced?.let { it.place(iconsStart, middle(it.height)) }
        }
    }
}

/** The bar's spacing, in pixels of this screen. */
internal data class TitleBarSpacing(val start: Int, val end: Int, val gap: Int, val badge: Int)

/** Where the Demo label and System off go. */
internal data class TitleBarPlacement(
    /** The label beside the title (true) or on a line of its own below it (false). */
    val badgeInline: Boolean,
    /** Where System off starts, or null without it. */
    val centerX: Int?,
)

/**
 * The rules of the title bar. The Demo label stays beside the title if it fits with System off and the icons, each
 * [TitleBarSpacing.gap] apart; otherwise it goes below the title. System off sits in the middle of the screen, unless
 * that brings it closer than the gap to the title or the icons: then it goes to the middle of the space between them.
 */
internal fun titleBarPlacement(
    width: Int,
    titleWidth: Int,
    badgeWidth: Int?,
    centerWidth: Int?,
    actionsWidth: Int,
    spacing: TitleBarSpacing,
): TitleBarPlacement {
    val iconsStart = width - spacing.end - actionsWidth
    val centerNeeds = centerWidth?.let { it + spacing.gap } ?: 0
    val withBadge = spacing.start + titleWidth + (badgeWidth?.let { spacing.badge + it } ?: 0)
    val badgeInline = badgeWidth == null || withBadge + spacing.gap + centerNeeds <= iconsStart
    val titleEnd = if (badgeInline) withBadge else spacing.start + titleWidth
    val centerX = centerWidth?.let { center ->
        val middle = (width - center) / 2
        if (middle >= titleEnd + spacing.gap && middle + center <= iconsStart - spacing.gap) middle
        else (titleEnd + iconsStart - center) / 2
    }
    return TitleBarPlacement(badgeInline, centerX)
}

private val START = 16.dp
private val END = 4.dp
private val GAP = 16.dp
private val BADGE_SPACING = 12.dp
private val BELOW_BADGE = 8.dp
private val MIN_HEIGHT = 64.dp

/** Switches every room off. Red on a light red circle, so it is never taken for one of the other icons. */
@Composable
internal fun SystemOffButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = colors.errorContainer,
            contentColor = colors.error,
            // All rooms off: grey and dimmed, but the same circle in the same place.
            disabledContainerColor = colors.surfaceContainer.copy(alpha = 0.6f),
            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.6f),
        ),
    ) {
        Icon(painterResource(Res.drawable.icon_power), contentDescription = stringResource(Res.string.all_off))
    }
}

/** Starts arranging the rooms. */
@Composable
internal fun ArrangeButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painterResource(Res.drawable.icon_swap_vert),
            contentDescription = stringResource(Res.string.arrange),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Opens the settings. With [dot] it carries a small dot: the Pi has an update that was not seen in the settings yet
 * (only on phones that asked for update notices).
 */
@Composable
internal fun SettingsButton(dot: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        val description = stringResource(if (dot) Res.string.settings_update_available else Res.string.settings)
        BadgedBox(badge = { if (dot) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
            Icon(painterResource(Res.drawable.icon_settings), contentDescription = description, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** For tests: the dp values as pixels at one pixel per dp. */
internal val TITLE_BAR_SPACING_DP = TitleBarSpacing(START.px1(), END.px1(), GAP.px1(), BADGE_SPACING.px1())

private fun Dp.px1() = value.toInt()
