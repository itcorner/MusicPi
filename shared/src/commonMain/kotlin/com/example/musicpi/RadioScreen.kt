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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.icon_close
import musicpi.shared.generated.resources.icon_equalizer
import musicpi.shared.generated.resources.icon_play
import musicpi.shared.generated.resources.icon_search
import musicpi.shared.generated.resources.icon_stop
import musicpi.shared.generated.resources.nav_radio
import org.jetbrains.compose.resources.painterResource

/** The Pi's radio players: what each one plays, play and stop, and choosing another station. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(
    state: RadioUiState,
    onCommand: (RadioOutput, RadioCommand) -> Unit,
    search: suspend (String) -> Result<List<FoundStation>>,
    onOpenSettings: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosingFor by remember { mutableStateOf<String?>(null) }
    val outputs = state.playback?.outputs.orEmpty()
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { ScreenTitle("Radio") },
                actions = { TextButton(onClick = onOpenSettings) { Text("Settings") } },
            )
        },
        bottomBar = bottomBar,
    ) { padding ->
        if (state.playback == null && state.reachable) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val problem = when {
                !state.reachable -> "The Pi cannot be reached. Trying again…"
                else -> state.error
            }
            if (problem != null) item(key = "problem") { NoticeCard(problem, error = true) }
            if (state.playback != null && outputs.isEmpty()) {
                item(key = "none") { NoticeCard("This Pi has no radio players, or they do not answer right now.", error = false) }
            }
            items(outputs, key = { it.key }) { output ->
                OutputCard(
                    output = output,
                    busy = output.key in state.busy,
                    onPlay = { onCommand(output, if (output.playing) RadioCommand.Stop else RadioCommand.Play) },
                    onChoose = { choosingFor = output.key },
                )
            }
        }
    }
    val choosing = outputs.firstOrNull { it.key == choosingFor }
    if (choosing != null) {
        StationSheet(
            output = choosing,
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
                val canPlay = output.playing || output.output.control?.hasStation == true
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    } else {
                        FilledIconButton(
                            onClick = onPlay,
                            enabled = canPlay && output.allows(if (output.playing) "stop" else "play"),
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(
                                painterResource(if (output.playing) Res.drawable.icon_stop else Res.drawable.icon_play),
                                contentDescription = if (output.playing) "Stop" else "Play",
                            )
                        }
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
                Text("Change station")
            }
        }
    }
}

/** "Playing" with what is on, or "Stopped". */
@Composable
private fun NowPlaying(output: RadioOutput) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (output.playing) {
            Icon(
                painterResource(Res.drawable.icon_equalizer),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = when {
                !output.playing -> "Stopped"
                output.title != null -> output.title!!
                else -> "Playing"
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
    search: suspend (String) -> Result<List<FoundStation>>,
    onChoose: (RadioCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoundStation>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val searched = query.trim()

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
            .onFailure { results = null; problem = "The TuneIn search is unavailable right now. Try again later." }
        searching = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Full height, so the sheet does not jump while results come and go.
        Column(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 20.dp)) {
            SheetHeader(output)
            if (output.canSearch) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(80) },
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    placeholder = { Text("Search for a station on TuneIn") },
                    leadingIcon = { Icon(painterResource(Res.drawable.icon_search), contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(painterResource(Res.drawable.icon_close), contentDescription = "Clear the search")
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
                    item(key = "favorites") { SectionLabel("Favorites") }
                    if (output.favorites.isEmpty()) {
                        item(key = "no-favorites") {
                            Hint(if (output.canSearch) "No favorites on this Pi yet. Search for a station above." else "No favorites on this Pi yet.")
                        }
                    }
                    itemsIndexed(output.favorites, key = { index, station -> "favorite-$index-${station.key}" }) { _, station ->
                        StationRow(
                            name = station.name,
                            details = null,
                            stationId = station.stationId,
                            current = station.key != null && station.key == output.output.selection?.key,
                            playing = output.playing,
                        ) { onChoose(RadioCommand.Favorite(station)) }
                    }
                } else {
                    item(key = "results") { SectionLabel("On TuneIn") }
                    problem?.let { item(key = "problem") { Hint(it, error = true) } }
                    if (searching && results == null) item(key = "searching") { Hint("Searching\u2026") }
                    if (results?.isEmpty() == true) item(key = "none") { Hint("No station found for \u201c$searched\u201d.") }
                    items(results.orEmpty(), key = { "found-${it.id}" }) { station ->
                        StationRow(
                            name = station.name,
                            details = station.details,
                            stationId = station.id,
                            current = station.id == output.stationId,
                            playing = output.playing,
                        ) { onChoose(RadioCommand.TuneIn(station.id, station.name)) }
                    }
                }
            }
        }
    }
}

private const val MIN_QUERY = 2
private const val SEARCH_DELAY_MS = 450L

/** The player and what it plays now. */
@Composable
private fun SheetHeader(output: RadioOutput) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StationLogo(output.stationId, output.station ?: output.output.label, 56.dp)
        Column(Modifier.weight(1f)) {
            Text(
                "Station for ${output.output.label}",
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
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp, start = 4.dp).semantics { heading() },
    )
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
private fun StationRow(name: String, details: String?, stationId: String?, current: Boolean, playing: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (current) colors.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(onClickLabel = "Play", onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StationLogo(stationId, name, 48.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            details?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (current) {
            Row(
                Modifier.clip(CircleShape).background(colors.primary).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (playing) Icon(painterResource(Res.drawable.icon_equalizer), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(12.dp))
                Text(if (playing) "Playing" else "Chosen", style = MaterialTheme.typography.labelSmall, color = colors.onPrimary)
            }
        } else {
            Icon(
                painterResource(Res.drawable.icon_play),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.12f)).padding(8.dp),
            )
        }
    }
}
