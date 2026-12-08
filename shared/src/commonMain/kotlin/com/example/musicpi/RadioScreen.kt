package com.example.musicpi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** The Pi's radio players: what each one plays, play and stop, and choosing another station. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(
    state: RadioUiState,
    onCommand: (RadioOutput, RadioCommand) -> Unit,
    search: suspend (String) -> Result<List<Station>>,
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
        Column(Modifier.background(gradients.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(output.output.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            Text(output.station ?: "No station chosen", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = when {
                    !output.playing -> "Stopped"
                    output.title != null -> output.title!!
                    else -> "Playing"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                val canPlay = output.playing || output.output.control?.hasStation == true
                Button(onClick = onPlay, enabled = !busy && canPlay && output.allows(if (output.playing) "stop" else "play")) {
                    Text(if (output.playing) "Stop" else "Play")
                }
                OutlinedButton(onClick = onChoose, enabled = !busy && output.allows("select_favorite")) { Text("Change station") }
            }
        }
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

/** Favorites first, then a TuneIn search when the Pi allows choosing stations from it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationSheet(
    output: RadioOutput,
    search: suspend (String) -> Result<List<Station>>,
    onChoose: (RadioCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Station>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun runSearch() {
        if (query.trim().length < 2 || searching) return
        searching = true
        problem = null
        scope.launch {
            search(query).onSuccess { results = it }.onFailure { problem = "The TuneIn search is unavailable right now." }
            searching = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
            item {
                Text(
                    "Station for ${output.output.label}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
                )
            }
            if (output.favorites.isNotEmpty()) {
                item { SheetHeading("Favorites") }
                items(output.favorites, key = { "favorite-${it.key}" }) { station ->
                    StationRow(station.name, null, current = station.key == output.output.selection?.key) {
                        onChoose(RadioCommand.Favorite(station))
                    }
                }
            }
            if (output.canSearch) {
                item {
                    SheetHeading("Find a station on TuneIn")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Station name") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                        )
                        Button(onClick = ::runSearch, enabled = query.trim().length >= 2 && !searching) {
                            Text(if (searching) "…" else "Search")
                        }
                    }
                    problem?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
                    if (results?.isEmpty() == true) Text("No station found.", modifier = Modifier.padding(top = 8.dp))
                }
                items(results.orEmpty(), key = { "found-${it.stationId}" }) { station ->
                    StationRow(station.name, station.description, current = station.stationId == output.output.selection?.stationId) {
                        onChoose(RadioCommand.TuneIn(station))
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun StationRow(name: String, detail: String?, current: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Text(name + if (current) "  ✓" else "", style = MaterialTheme.typography.bodyLarge,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        detail?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider()
}
