package com.example.musicpi

import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException

/** What came of trying to connect to an address. */
sealed interface ConnectResult {
    /** The web API answers and the certificate is trusted. */
    data class Connected(val server: Server) : ConnectResult

    /** The web API answers, but the user has to confirm the Pi's own CA first. */
    data class ConfirmCa(
        val server: Server,
        val ca: CaCertificate,
        /** The app already trusts another CA for this address. */
        val replacesTrustedCa: Boolean,
    ) : ConnectResult

    data object Unreachable : ConnectResult
}

/**
 * Tries to connect to [url]. A CA the user confirmed before is kept, and a new one is never trusted here:
 * that is up to the user.
 */
suspend fun connect(url: String, saved: Server?): ConnectResult {
    val trustedCa = saved?.ca?.takeIf { saved.url == url }
    val known = Server(url, trustedCa)
    if (answers(known)) return ConnectResult.Connected(known)
    if (trustedCa != null && answers(Server(url))) return ConnectResult.Connected(Server(url))

    val ca = downloadCa(url) ?: return ConnectResult.Unreachable
    val server = Server(url, ca)
    // Asking makes sense only if trusting this CA is all that is missing.
    if (ca == trustedCa || !answers(server)) return ConnectResult.Unreachable
    return ConnectResult.ConfirmCa(server, ca, replacesTrustedCa = trustedCa != null)
}

private suspend fun answers(server: Server): Boolean {
    val api = RoomsApi(server)
    try {
        return orNull { api.rooms() } != null
    } finally {
        api.close()
    }
}

/** Where the Pi offers its CA certificate; see `docs/documentation/web-ui-https.md` in the MPDRussoundPi repository. */
private suspend fun downloadCa(url: String): CaCertificate? {
    if (!url.startsWith("https://")) return null
    val client = createHttpClient(Trust.Unverified) {
        expectSuccess = true
        install(HttpTimeout) { requestTimeoutMillis = 10_000 }
    }
    try {
        return orNull { CaCertificate.fromPem(client.get("$url/ca/mpdrussoundpi-ca.crt").bodyAsText()) }
    } finally {
        client.close()
    }
}

private suspend fun <T> orNull(request: suspend () -> T?): T? = try {
    request()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
