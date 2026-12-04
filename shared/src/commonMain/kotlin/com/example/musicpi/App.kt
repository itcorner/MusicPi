package com.example.musicpi

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun App() {
    MaterialTheme {
        val viewModel = viewModel { RoomsViewModel(RoomsApi(testServerUrl)) }
        val state by viewModel.state.collectAsStateWithLifecycle()

        // Connected while the app is visible, disconnected in the background.
        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(viewModel, lifecycleOwner) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.followServer() }
        }

        Surface(modifier = Modifier.fillMaxSize()) {
            RoomsScreen(
                state = state,
                onPowerChange = viewModel::setPower,
                onSourceChange = viewModel::setSource,
                onVolumeChange = viewModel::setVolume,
            )
        }
    }
}
