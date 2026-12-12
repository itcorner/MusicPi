package com.example.musicpi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.arrange
import musicpi.shared.generated.resources.arrange_favorites
import musicpi.shared.generated.resources.arrange_favorites_hint
import musicpi.shared.generated.resources.change_station
import musicpi.shared.generated.resources.chosen_stopped
import musicpi.shared.generated.resources.clear_search
import musicpi.shared.generated.resources.close
import musicpi.shared.generated.resources.done
import musicpi.shared.generated.resources.drag_handle
import musicpi.shared.generated.resources.favorite_add
import musicpi.shared.generated.resources.favorite_remove
import musicpi.shared.generated.resources.favorites
import musicpi.shared.generated.resources.favorites_count
import musicpi.shared.generated.resources.favorites_full
import musicpi.shared.generated.resources.icon_close
import musicpi.shared.generated.resources.icon_play
import musicpi.shared.generated.resources.icon_search
import musicpi.shared.generated.resources.icon_star
import musicpi.shared.generated.resources.icon_star_border
import musicpi.shared.generated.resources.keep
import musicpi.shared.generated.resources.move_down
import musicpi.shared.generated.resources.move_up
import musicpi.shared.generated.resources.nav_radio
import musicpi.shared.generated.resources.no_favorites
import musicpi.shared.generated.resources.no_favorites_search
import musicpi.shared.generated.resources.no_players
import musicpi.shared.generated.resources.no_station_found
import musicpi.shared.generated.resources.on_tunein
import musicpi.shared.generated.resources.play
import musicpi.shared.generated.resources.playing
import musicpi.shared.generated.resources.playing_now
import musicpi.shared.generated.resources.switching_to
import musicpi.shared.generated.resources.remove
import musicpi.shared.generated.resources.remove_configured
import musicpi.shared.generated.resources.remove_question
import musicpi.shared.generated.resources.search_placeholder
import musicpi.shared.generated.resources.search_unavailable
import musicpi.shared.generated.resources.searching
import musicpi.shared.generated.resources.station_for
import musicpi.shared.generated.resources.stopped
import musicpi.shared.generated.resources.tab_radio
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** The Pi's radio players: what each one plays, play and stop, and choosing another station. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(
    state: RadioUiState,
    onCommand: (RadioOutput, RadioCommand) -> Unit,
    onFavorite: (RadioOutput, FavoriteEdit) -> Unit,
    onMoveFavorite: (RadioOutput, String, Int, List<String>) -> Unit,
    search: suspend (String) -> Result<List<FoundStation>>,
    onOpenSettings: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** A dot on Settings: the Pi has an update not yet seen. */
    updateDot: Boolean = false,
) {
    var choosingFor by remember { mutableStateOf<String?>(null) }
    val outputs = state.playback?.outputs.orEmpty()
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            FadingTopBar {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = { ScreenTitle(stringResource(Res.string.tab_radio)) },
                    actions = { SettingsButton(dot = updateDot, onClick = onOpenSettings) },
                )
            }
        },
        bottomBar = bottomBar,
    ) { padding ->
        if (state.playback == null && state.reachable) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = listPadding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // A Pi that does not answer is shown by the reconnect dialog in front of this screen.
            val problem = state.error
            if (problem != null) item(key = "problem") { NoticeCard(problem.text(), error = true) }
            if (state.playback != null && outputs.isEmpty()) {
                item(key = "none") { NoticeCard(stringResource(Res.string.no_players), error = false) }
            }
            items(outputs, key = { it.key }) { output ->
                OutputCard(
                    output = output,
                    busy = output.key in state.busy,
                    onPlay = { onCommand(output, RadioCommand.Play) },
                    onChoose = { choosingFor = output.key },
                )
            }
        }
    }
    val choosing = outputs.firstOrNull { it.key == choosingFor }
    if (choosing != null) {
        StationSheet(
            output = choosing,
            favorites = state.favorites(choosing),
            onMoveFavorite = { key, index, order -> onMoveFavorite(choosing, key, index, order) },
            isFavorite = { key -> state.isFavorite(choosing, key) },
            changingFavorite = { key -> key in state.favoriteChanges },
            onFavorite = { edit -> onFavorite(choosing, edit) },
            search = search,
            onChoose = { command ->
                choosingFor = null
                onCommand(choosing, command)
            },
            onDismiss = { choosingFor = null },
        )
    }
}

@Composable
private fun OutputCard(output: RadioOutput, busy: Boolean, onPlay: () -> Unit, onChoose: () -> Unit) {
    val gradients = LocalGradients.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, gradients.cardBorder),
    ) {
        Column(Modifier.background(gradients.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StationLogo(output.stationId, output.station ?: output.output.label, 64.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        output.output.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        output.station ?: "No station chosen",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NowPlaying(output)
                }
                // No stop from the app for now: a stopped player can be started, a playing one shows only that it plays.
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                } else if (!output.playing) {
                    FilledIconButton(
                        onClick = onPlay,
                        enabled = output.output.control?.hasStation == true && output.allows("play"),
                        modifier = Modifier.size(52.dp),
                    ) {
                        Icon(painterResource(Res.drawable.icon_play), contentDescription = stringResource(Res.string.play))
                    }
                }
            }
            FilledTonalButton(
                onClick = onChoose,
                enabled = !busy && output.allows("select_favorite"),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(Res.drawable.nav_radio), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.change_station))
            }
        }
    }
}

/** "Playing" with what is on, or "Stopped". */
@Composable
private fun NowPlaying(output: RadioOutput) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (output.playing) {
            EqualizerBars(MaterialTheme.colorScheme.primary, 14.dp)
        }
        Text(
            text = when {
                !output.playing -> stringResource(Res.string.stopped)
                output.switching -> stringResource(Res.string.switching_to, output.station.orEmpty())
                output.title != null -> output.title!!
                else -> stringResource(Res.string.playing)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NoticeCard(text: String, error: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) { Text(text, modifier = Modifier.padding(16.dp)) }
}

/**
 * Choosing a station for one player: what it plays now on top, then a TuneIn search when the Pi allows it. Without
 * a search the favorites show; while searching, the results replace them. Searching starts while typing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationSheet(
    output: RadioOutput,
    favorites: List<Station>,
    onMoveFavorite: (key: String, index: Int, order: List<String>) -> Unit,
    isFavorite: (String?) -> Boolean,
    changingFavorite: (String) -> Boolean,
    onFavorite: (FavoriteEdit) -> Unit,
    search: suspend (String) -> Result<List<FoundStation>>,
    onChoose: (RadioCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoundStation>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<UiText?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val searched = query.trim()
    // A configured stream cannot be added back from the app: removing one is asked first.
    var confirmRemove by remember { mutableStateOf<Station?>(null) }
    val canAdd = output.allows("add_favorite")
    val canRemove = output.allows("remove_favorite")
    var arranging by rememberSaveable { mutableStateOf(false) }
    val canArrange = output.allows("move_favorite") && favorites.size > 1

    LaunchedEffect(searched) {
        problem = null
        if (searched.length < MIN_QUERY) {
            results = null
            searching = false
            return@LaunchedEffect
        }
        delay(SEARCH_DELAY_MS) // Typing on cancels this and starts again.
        searching = true
        search(searched)
            .onSuccess { results = it }
            .onFailure { results = null; problem = uiText(Res.string.search_unavailable) }
        searching = false
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Slides down first, then goes: as when it is dragged away.
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // A fixed height, so the sheet does not jump while results come and go. It leaves a dimmed strip at the top
        // that closes it when tapped: dragging down alone was hard when the list took the gesture.
        Column(Modifier.fillMaxWidth().fillMaxHeight(SHEET_HEIGHT).padding(horizontal = 20.dp)) {
            SheetHeader(output, onClose = ::close)
            if (arranging) {
                SectionLabel(stringResource(Res.string.arrange_favorites), action = stringResource(Res.string.done) to { arranging = false })
                ArrangeFavorites(favorites, onMoveFavorite, Modifier.fillMaxWidth().weight(1f))
                return@Column
            }
            if (output.canSearch) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(80) },
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    placeholder = { Text(stringResource(Res.string.search_placeholder)) },
                    leadingIcon = { Icon(painterResource(Res.drawable.icon_search), contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(painterResource(Res.drawable.icon_close), contentDescription = stringResource(Res.string.clear_search))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                )
            }
            Box(Modifier.fillMaxWidth().height(3.dp).padding(horizontal = 24.dp)) {
                if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (searched.length < MIN_QUERY) {
                    item(key = "favorites") {
                        SectionLabel(
                            stringResource(Res.string.favorites),
                            detail = if (favorites.isEmpty()) null else stringResource(Res.string.favorites_count, favorites.size, MAX_FAVORITES),
                            action = if (canArrange) stringResource(Res.string.arrange) to { arranging = true } else null,
                        )
                    }
                    if (favorites.isEmpty()) {
                        item(key = "no-favorites") {
                            Hint(
                            if (output.canSearch && canAdd) stringResource(Res.string.no_favorites_search)
                            else stringResource(Res.string.no_favorites),
                        )
                        }
                    }
                    itemsIndexed(favorites, key = { index, station -> "favorite-$index-${station.key}" }) { _, station ->
                        StationRow(
                            name = station.name,
                            details = null,
                            stationId = station.stationId,
                            current = station.key != null && station.key == output.output.selection?.key,
                            playing = output.playing,
                            favorite = station.key?.let { key ->
                                val starred = isFavorite(key)
                                FavoriteStar(
                                    starred = starred,
                                    // Unstarred, only a TuneIn station can be added back; a configured stream cannot.
                                    enabled = !changingFavorite(key) &&
                                        if (starred) canRemove else canAdd && station.stationId != null && station.type == "tunein",
                                    onToggle = {
                                        when {
                                            starred && station.type != "tunein" -> confirmRemove = station
                                            starred -> onFavorite(FavoriteEdit.Remove(key))
                                            else -> onFavorite(FavoriteEdit.Add(station.stationId!!, station.name))
                                        }
                                    },
                                )
                            },
                        ) { onChoose(RadioCommand.Favorite(station)) }
                    }
                } else {
                    item(key = "results") { SectionLabel(stringResource(Res.string.on_tunein)) }
                    if (canAdd && output.favoritesFull) {
                        item(key = "full") { Hint(stringResource(Res.string.favorites_full, MAX_FAVORITES)) }
                    }
                    problem?.let { item(key = "problem") { Hint(it.text(), error = true) } }
                    if (searching && results == null) item(key = "searching") { Hint(stringResource(Res.string.searching)) }
                    if (results?.isEmpty() == true) item(key = "none") { Hint(stringResource(Res.string.no_station_found, searched)) }
                    items(results.orEmpty(), key = { "found-${it.id}" }) { station ->
                        StationRow(
                            name = station.name,
                            details = station.details,
                            stationId = station.id,
                            current = station.id == output.stationId,
                            playing = output.playing,
                            favorite = if (!canAdd) null else tuneInKey(station.id).let { key ->
                                val starred = isFavorite(key)
                                FavoriteStar(
                                    starred = starred,
                                    enabled = !changingFavorite(key) && if (starred) canRemove else !output.favoritesFull,
                                    onToggle = {
                                        onFavorite(if (starred) FavoriteEdit.Remove(key) else FavoriteEdit.Add(station.id, station.name))
                                    },
                                )
                            },
                        ) { onChoose(RadioCommand.TuneIn(station.id, station.name)) }
                    }
                }
            }
        }
    }
    confirmRemove?.let { station ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(stringResource(Res.string.remove_question, station.name)) },
            text = {
                Text(stringResource(Res.string.remove_configured))
            },
            confirmButton = {
                TextButton(onClick = {
                    station.key?.let { onFavorite(FavoriteEdit.Remove(it)) }
                    confirmRemove = null
                }) { Text(stringResource(Res.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text(stringResource(Res.string.keep)) } },
        )
    }
}

/** The star of a station row: filled for a favorite. */
private class FavoriteStar(val starred: Boolean, val enabled: Boolean, val onToggle: () -> Unit)

private const val MIN_QUERY = 2

/** Of the screen's height, leaving room above the sheet to tap. */
private const val SHEET_HEIGHT = 0.9f
private const val SEARCH_DELAY_MS = 450L

/** The player and what it plays now. */
@Composable
private fun SheetHeader(output: RadioOutput, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StationLogo(output.stationId, output.station ?: output.output.label, 56.dp)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.station_for, output.output.label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                output.station ?: "No station chosen",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NowPlaying(output)
        }
        FilledTonalIconButton(onClick = onClose, modifier = Modifier.align(Alignment.Top)) {
            Icon(painterResource(Res.drawable.icon_close), contentDescription = stringResource(Res.string.close))
        }
    }
}

@Composable
private fun SectionLabel(text: String, detail: String? = null, action: Pair<String, () -> Unit>? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp, start = 4.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        detail?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        action?.let { (label, onClick) -> TextButton(onClick = onClick) { Text(label) } }
    }
}

/**
 * The favorites as rows to drag by their handle, or anywhere after a long press, like arranging the rooms. Each
 * move is sent when the finger lifts; the Pi keeps the order for all phones and the web page.
 */
@Composable
private fun ArrangeFavorites(
    favorites: List<Station>,
    onMove: (key: String, index: Int, order: List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Follows the finger; favorites added or removed meanwhile (on another phone) show up or disappear here too.
    var keys by remember { mutableStateOf(favorites.mapNotNull { it.key }) }
    val shown = favorites.filter { it.key != null }.inOrder(keys)
    var dragged by remember { mutableStateOf<String?>(null) }
    fun move(from: Int, to: Int) {
        keys = moved(shown.map { it.key!! }, from, to)
    }
    fun send(key: String) = onMove(key, keys.indexOf(key), keys)

    val haptics = LocalHapticFeedback.current
    // Read here: the accessibility actions are built outside of composition.
    val moveUp = stringResource(Res.string.move_up)
    val moveDown = stringResource(Res.string.move_down)
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        // The first move names the row under the finger; it is the one sent when the finger lifts.
        if (dragged == null) dragged = from.key as String
        move(shown.indexOfFirst { it.key == from.key }, shown.indexOfFirst { it.key == to.key })
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "hint") { Hint(stringResource(Res.string.arrange_favorites_hint)) }
        items(shown, key = { it.key!! }) { station ->
            ReorderableItem(reorderState, key = station.key!!) { isDragging ->
                val index = shown.indexOf(station)
                ArrangeFavoriteRow(
                    station = station,
                    isDragging = isDragging,
                    onDragStopped = {
                        dragged?.let { send(it) }
                        dragged = null
                    },
                    // Screen readers cannot drag; they offer these actions instead.
                    actions = buildList {
                        if (index > 0) add(CustomAccessibilityAction(moveUp) { move(index, index - 1); send(station.key!!); true })
                        if (index < shown.lastIndex) {
                            add(CustomAccessibilityAction(moveDown) { move(index, index + 1); send(station.key!!); true })
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ReorderableCollectionItemScope.ArrangeFavoriteRow(
    station: Station,
    isDragging: Boolean,
    onDragStopped: () -> Unit,
    actions: List<CustomAccessibilityAction>,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (isDragging) 8.dp else 0.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            // The favorite under the finger gets the accent colour, so it is clear which one moves.
            .background(if (isDragging) colors.primaryContainer else colors.surfaceContainer.copy(alpha = 0.5f))
            .longPressDraggableHandle(onDragStopped = { onDragStopped() })
            .semantics { customActions = actions }
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StationLogo(station.stationId, station.name, 40.dp)
        Text(
            station.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(Res.drawable.drag_handle),
            // The row's own actions describe what the handle does.
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier
                .draggableHandle(onDragStopped = { onDragStopped() })
                .clearAndSetSemantics {}
                .padding(16.dp),
        )
    }
}

@Composable
private fun Hint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
    )
}

/** One station: logo, name and details. Tapping it plays it; the one chosen now is highlighted. */
@Composable
private fun StationRow(
    name: String,
    details: String?,
    stationId: String?,
    current: Boolean,
    playing: Boolean,
    favorite: FavoriteStar? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (current) colors.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(onClickLabel = stringResource(Res.string.play), onClick = onClick)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StationLogo(stationId, name, 48.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (current) {
                Text(
                    if (playing) stringResource(Res.string.playing_now) else stringResource(Res.string.chosen_stopped),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
            }
            details?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        favorite?.let { star ->
            IconToggleButton(
                checked = star.starred,
                onCheckedChange = { star.onToggle() },
                enabled = star.enabled,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painterResource(if (star.starred) Res.drawable.icon_star else Res.drawable.icon_star_border),
                    contentDescription = if (star.starred) stringResource(Res.string.favorite_remove, name) else stringResource(Res.string.favorite_add, name),
                    // Not a favorite yet: an outline in a dimmer gold. A favorite: filled, bright gold.
                    tint = when {
                        !star.enabled -> colors.onSurfaceVariant.copy(alpha = 0.38f)
                        star.starred -> FavoriteGold
                        else -> FavoriteGold.copy(alpha = 0.6f)
                    },
                )
            }
        }
        // The same size in every row, so the stars line up; the current station's is filled.
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (current) colors.primary else colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            if (current && playing) {
                EqualizerBars(colors.onPrimary, 16.dp)
            } else {
                Icon(
                    painterResource(Res.drawable.icon_play),
                    contentDescription = null,
                    tint = if (current) colors.onPrimary else colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** The favorite star's colour, warm against the app's blues. */
private val FavoriteGold = Color(0xFFF5B301)
