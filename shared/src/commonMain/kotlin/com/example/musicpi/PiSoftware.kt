package com.example.musicpi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** The Pi's software as the settings show it: which version runs, whether a newer one is out, whether one installs. */
data class PiSoftware(
    /** Null when the Pi does not say (an older Pi, or one without the update service). */
    val version: PiVersion?,
    /** The newer version the Pi found, or null. */
    val update: PiVersion?,
    /** An update or a restore is being installed right now. */
    val updating: Boolean,
) {
    companion object {
        /** From the Pi's answers to `GET /api/status/updates` and `GET /api/status/update-operation` (either may be missing). */
        fun of(check: UpdateCheck?, operation: UpdateOperation?): PiSoftware? {
            val version = check?.let { PiVersion.of(it.installed?.version, it.installed?.revision ?: it.build?.revision) }
            val update = check?.takeIf { it.state == "update_available" }?.result?.available
                ?.let { PiVersion.of(it.version, it.revision) }
            val updating = operation?.phase in INSTALLING
            return if (version == null && update == null && !updating) null else PiSoftware(version, update, updating)
        }

        private val INSTALLING = setOf("running", "restoring")
    }
}

/** A version of the Pi's software. */
sealed interface PiVersion {
    /** Stays the same for the same version: remembers which update notice was seen. */
    val key: String

    /** A release, such as `1.0.0` or `1.0.0-rc.4`. */
    data class Release(val name: String) : PiVersion {
        override val key get() = name
    }

    /** A development build, by its commit (seven characters). */
    data class Development(val revision: String) : PiVersion {
        override val key get() = "dev-$revision"
    }

    /** A build made on a computer and not published. */
    data class Local(val revision: String) : PiVersion {
        override val key get() = "local-$revision"
    }

    companion object {
        /** From the Pi's `version` (`1.0.0`, `dev-<commit>`) and `revision`, or null when neither says anything. */
        fun of(version: String?, revision: String?): PiVersion? = when {
            version != null && RELEASE.matches(version) -> Release(version)
            version != null && version.startsWith("dev-") && version.length > 4 -> Development(version.removePrefix("dev-").take(7))
            !revision.isNullOrBlank() -> Local(revision.take(7))
            else -> null
        }

        private val RELEASE = Regex("""\d+\.\d+\.\d+(-rc\.\d+)?""")
    }
}

@Serializable
data class UpdateCheck(
    val state: String? = null,
    val installed: PublishedBuild? = null,
    val build: PublishedBuild? = null,
    val result: CheckResult? = null,
)

@Serializable
data class PublishedBuild(val version: String? = null, val revision: String? = null)

@Serializable
data class CheckResult(val available: PublishedBuild? = null)

@Serializable
data class UpdateOperation(val configured: Boolean = false, val phase: String? = null)

/**
 * Whether the phone itself trusts certificates from [ca], without the app's own exception: then the phone's browser
 * opens the Pi's pages without a warning. (Firefox on Android keeps its own list and may still warn.)
 */
internal expect fun phoneTrusts(ca: CaCertificate): Boolean

/** The Pi's System page, where updates are installed. */
internal fun systemPageUrl(server: Server): String = "${server.url}/system"

/**
 * The Pi's software, read each time the app comes to the front and whenever [reload] changes (opening the settings);
 * null until known or for a Pi that does not tell.
 */
@Composable
internal fun rememberPiSoftware(server: Server?, reload: Any?): PiSoftware? {
    var software by remember(server?.url, server?.ca) { mutableStateOf<PiSoftware?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(server?.url, server?.ca, reload, lifecycleOwner) {
        if (server == null) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            loadPiSoftware(server)?.let { software = it }
        }
    }
    return software
}

private suspend fun loadPiSoftware(server: Server): PiSoftware? {
    val api = RoomsApi(server)
    return try {
        PiSoftware.of(orNull { api.updateCheck() }, orNull { api.updateOperation() })
    } finally {
        api.close()
    }
}

/** What [read] answers, or null when it fails: a Pi without the update service has neither of these pages. */
private suspend fun <T> orNull(read: suspend () -> T): T? = try {
    read()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
