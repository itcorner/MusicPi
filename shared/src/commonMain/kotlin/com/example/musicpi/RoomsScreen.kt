package com.example.musicpi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsScreen(
    state: RoomsUiState,
    onPowerChange: (Zone, Boolean) -> Unit,
    onSourceChange: (Zone, Int) -> Unit,
    onVolumeChange: (Zone, Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Rooms") },
                actions = { TextButton(onClick = onOpenSettings) { Text("Settings") } },
            )
        },
    ) { barPadding ->
        RoomList(state, onPowerChange, onSourceChange, onVolumeChange, Modifier.padding(barPadding))
    }
}

@Composable
private fun RoomList(
    state: RoomsUiState,
    onPowerChange: (Zone, Boolean) -> Unit,
    onSourceChange: (Zone, Int) -> Unit,
    onVolumeChange: (Zone, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val problem = problemText(state)
    if (state.rooms == null && problem == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (problem != null) {
            item(key = "problem") { ProblemCard(problem) }
        }
        items(state.zones, key = { "${it.controller}-${it.zone}" }) { zone ->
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

/** The most important problem to show, or null when everything works. */
internal fun problemText(state: RoomsUiState): String? = when {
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
            onPowerChange = { _, _ -> },
            onSourceChange = { _, _ -> },
            onVolumeChange = { _, _ -> },
            onOpenSettings = {},
        )
    }
}
