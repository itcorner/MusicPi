package com.example.musicpi

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.source_number
import org.jetbrains.compose.resources.stringResource

@Composable
fun SourceSelector(
    inputs: List<Input>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    // The room can be set to an input that is disabled on the Pi and therefore not in the list.
    val selectedName = inputs.find { it.id == selectedId }?.displayName ?: stringResource(Res.string.source_number, selectedId)

    // The Box anchors the menu to the button.
    Box(modifier = modifier) {
        TextButton(onClick = { expanded = true }) {
            Text("$selectedName ▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            inputs.forEach { input ->
                DropdownMenuItem(
                    text = { Text(input.displayName) },
                    onClick = {
                        expanded = false
                        if (input.id != selectedId) onSelect(input.id)
                    },
                )
            }
        }
    }
}

@Preview
@Composable
private fun SourceSelectorPreview() {
    MusicPiTheme {
        SourceSelector(inputs = fakeInputs, selectedId = 1, onSelect = {})
    }
}
