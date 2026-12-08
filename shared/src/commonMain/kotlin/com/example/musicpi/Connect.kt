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
 * that is up to the user. The confirmed CA belongs to the Pi, not to one address, so it is tried at any
 * address: only that Pi has a certificate it issued.
 */
suspend fun connect(url: String, saved: Server?): ConnectResult {
    val trustedCa = saved?.ca
    val known = Server(url, trustedCa)
    answer(known)?.let { return ConnectResult.Connected(known.copy(installationId = it.installationId)) }
    if (trustedCa != null) {
        answer(Server(url))?.let { return ConnectResult.Connected(Server(url, installationId = it.installationId)) }
    }

    val ca = downloadCa(url) ?: return ConnectResult.Unreachable
    // Asking makes sense only if trusting this CA is all that is missing.
    if (ca == trustedCa) return ConnectResult.Unreachable
    val rooms = answer(Server(url, ca)) ?: return ConnectResult.Unreachable
    return ConnectResult.ConfirmCa(Server(url, ca, rooms.installationId), ca, replacesTrustedCa = trustedCa != null)
}

/** The Pi's answer through [server]'s trust, or null when it does not answer or is not trusted. */
internal suspend fun answer(server: Server): Rooms? {
    val api = RoomsApi(server)
    try {
        return orNull { api.rooms() }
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
