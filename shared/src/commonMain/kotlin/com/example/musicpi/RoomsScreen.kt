package com.example.musicpi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.drag_handle
import musicpi.shared.generated.resources.icon_power
import org.jetbrains.compose.resources.painterResource
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsScreen(
    state: RoomsUiState,
    order: List<String>,
    onOrderChange: (List<String>) -> Unit,
    onPowerChange: (Zone, Boolean) -> Unit,
    onSourceChange: (Zone, Int) -> Unit,
    onVolumeChange: (Zone, Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** Switches every room off; asked first. */
    onAllOff: () -> Unit = {},
    /** The Pi did not answer and is being looked for at another address. */
    searching: Boolean = false,
    bottomBar: @Composable () -> Unit = {},
) {
    // Saveable, so that turning the phone keeps the user in the middle of arranging.
    var arranging by rememberSaveable { mutableStateOf(false) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = arranging,
        onBackCompleted = { arranging = false },
    )
    val zones = state.zones.inOrder(order)
    var confirmAllOff by remember { mutableStateOf(false) }
    val roomsOn = zones.filter { it.power }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        // No tabs while arranging: Done or Back ends it first.
        bottomBar = { if (!arranging) bottomBar() },
        topBar = {
            FadingTopBar {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = { ScreenTitle(if (arranging) "Arrange rooms" else "Rooms") },
                    actions = {
                        if (arranging) {
                            TextButton(onClick = { arranging = false }) { Text("Done") }
                        } else {
                            // Like the web page's System off; dimmed when every room is off already.
                            IconButton(onClick = { confirmAllOff = true }, enabled = roomsOn.isNotEmpty()) {
                                // Red while a room is on, so it is clear what it does; grey and dimmed when all are off.
                            Icon(
                                painterResource(Res.drawable.icon_power),
                                contentDescription = "Switch all rooms off",
                                tint = if (roomsOn.isNotEmpty()) MaterialTheme.colorScheme.error else LocalContentColor.current,
                            )
                            }
                            // One room has nothing to arrange.
                            if (zones.size > 1) TextButton(onClick = { arranging = true }) { Text("Arrange") }
                            TextButton(onClick = onOpenSettings) { Text("Settings") }
                        }
                    },
                )
            }
        },
    ) { barPadding ->
        if (arranging) {
            ArrangeList(zones, onOrderChange, Modifier.padding(barPadding))
        } else {
            RoomList(state, zones, searching, onPowerChange, onSourceChange, onVolumeChange, barPadding)
        }
    }
    if (confirmAllOff) {
        AlertDialog(
            onDismissRequest = { confirmAllOff = false },
            title = { Text("Switch all rooms off?") },
            text = {
                Text(
                    if (roomsOn.size == 1) "${roomsOn.first().name} is on." else
                        "${roomsOn.size} rooms are on: ${roomsOn.joinToString(", ") { it.name }}.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmAllOff = false
                    onAllOff()
                }) { Text("Switch off") }
            },
            dismissButton = { TextButton(onClick = { confirmAllOff = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RoomList(
    state: RoomsUiState,
    zones: List<Zone>,
    searching: Boolean,
    onPowerChange: (Zone, Boolean) -> Unit,
    onSourceChange: (Zone, Int) -> Unit,
    onVolumeChange: (Zone, Int) -> Unit,
    bars: PaddingValues,
) {
    val problem = problemText(state, searching)
    if (state.rooms == null && problem == null) {
        Box(modifier = Modifier.padding(bars).fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(bars),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (problem != null) {
            item(key = "problem") { ProblemCard(problem) }
        }
        items(zones, key = { it.key }) { zone ->
            ZoneCard(
                zone = zone,
                inputs = state.rooms?.inputs.orEmpty(),
                onPowerChange = { onPowerChange(zone, it) },
                onSourceChange = { onSourceChange(zone, it) },
                onVolumeChange = { onVolumeChange(zone, it) },
            )
        }
    }
}

/**
 * The rooms as short rows that can be dragged by their handle, or anywhere after a long press. Without the room's
 * controls, so that arranging cannot change a volume by accident.
 */
@Composable
private fun ArrangeList(zones: List<Zone>, onOrderChange: (List<String>) -> Unit, modifier: Modifier = Modifier) {
    // Follows the finger while dragging, and is saved when the finger lifts: saving at every step would write the
    // file many times per second.
    var keys by remember { mutableStateOf(zones.map { it.key }) }
    // Rooms the Pi adds or removes meanwhile show up or disappear here as well.
    val shown = zones.inOrder(keys)
    fun move(from: Int, to: Int) {
        keys = moved(shown.map { it.key }, from, to)
    }

    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        // By key and not by position, because the hint above the rooms takes the first position in the list.
        move(shown.indexOfFirst { it.key == from.key }, shown.indexOfFirst { it.key == to.key })
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hint") {
            Text(
                "Drag the rooms into the order you like. This order is saved on this phone only.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(shown, key = { it.key }) { zone ->
            ReorderableItem(reorderState, key = zone.key) { isDragging ->
                val index = shown.indexOf(zone)
                ArrangeRow(
                    zone = zone,
                    isDragging = isDragging,
                    onDragStopped = { onOrderChange(keys) },
                    // Screen readers cannot drag; they offer these actions instead.
                    actions = buildList {
                        if (index > 0) add(CustomAccessibilityAction("Move up") { move(index, index - 1); onOrderChange(keys); true })
                        if (index < shown.lastIndex) {
                            add(CustomAccessibilityAction("Move down") { move(index, index + 1); onOrderChange(keys); true })
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ReorderableCollectionItemScope.ArrangeRow(
    zone: Zone,
    isDragging: Boolean,
    onDragStopped: () -> Unit,
    actions: List<CustomAccessibilityAction>,
) {
    val gradients = LocalGradients.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .longPressDraggableHandle(onDragStopped = { onDragStopped() })
            .semantics { customActions = actions },
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        // The room under the finger gets the accent colour, so it is clear which one moves.
        border = if (isDragging) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, gradients.cardBorder)
        },
    ) {
        Row(
            modifier = Modifier.background(gradients.card).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(zone.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(
                painter = painterResource(Res.drawable.drag_handle),
                // The row's own actions describe what the handle does.
                contentDescription = null,
                modifier = Modifier
                    .draggableHandle(onDragStopped = { onDragStopped() })
                    .clearAndSetSemantics {}
                    .padding(16.dp),
            )
        }
    }
}

/** The most important problem to show, or null when everything works. */
internal fun problemText(state: RoomsUiState, searching: Boolean = false): String? = when {
    !state.serverReachable && searching -> "The Pi does not answer. Looking for it on the network…"
    !state.serverReachable -> "The Pi cannot be reached. Trying again…"
    state.rooms?.configRequired == true -> "Set up your rooms in the web interface first."
    state.rooms?.controllerStatus?.connected == false -> "The Russound controller does not answer."
    else -> state.commandError
}

@Composable
private fun ProblemCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Text(text = text, modifier = Modifier.padding(16.dp))
    }
}

@Preview
@Composable
private fun RoomsScreenPreview() {
    MusicPiTheme {
        RoomsScreen(
            state = RoomsUiState(rooms = Rooms(zones = fakeZones, inputs = fakeInputs), serverReachable = false),
            order = emptyList(),
            onOrderChange = {},
            onPowerChange = { _, _ -> },
            onSourceChange = { _, _ -> },
            onVolumeChange = { _, _ -> },
            onOpenSettings = {},
        )
    }
}
