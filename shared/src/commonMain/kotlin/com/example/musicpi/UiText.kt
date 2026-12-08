package com.example.musicpi

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A text that is made where Compose cannot look texts up (a view model, a coroutine) and shown later: which text and
 * its values. The screen shows it in the phone's language (composeResources/values and values-de).
 */
data class UiText(val res: StringResource, val args: List<Any> = emptyList())

/** [UiText] for [res] with its values, such as `uiText(Res.string.error_change_room, zone.name)`. */
fun uiText(res: StringResource, vararg args: Any): UiText = UiText(res, args.toList())

/** [UiText] in the phone's language. */
@Composable
fun UiText.text(): String = stringResource(res, *args.toTypedArray())
