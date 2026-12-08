package com.example.musicpi

/**
 * Finding the saved Pi again after its address changed (Wi-Fi and Ethernet, a new address from the router, another
 * network, a new name). See `docs/plans/general_open_app-finds-its-pi.md` in the MPDRussoundPi repository.
 *
 * What the Pis on the network announce is only a hint: anyone can announce any name or ID. The app switches to
 * another address on its own only when the Pi there has a certificate from the CA the user confirmed, because only
 * that Pi has one. A Pi that announces the saved ID but has a different CA was probably set up again from a backup;
 * then the user decides.
 */
sealed interface FindResult {
    /** The same Pi at another address: switch without asking. */
    data class Moved(val server: Server) : FindResult

    /** A Pi with the saved installation ID but a new CA: ask the user, showing the new CA's fingerprint. */
    data class Reinstalled(val name: String, val server: Server, val ca: CaCertificate) : FindResult

    data object NotFound : FindResult
}

/**
 * Looks for [saved] among [found]. Pis that announce the saved ID are tried first, then those that announce none;
 * a Pi that announces another ID is not the one. [probe] asks a Pi for its rooms through a server's trust
 * ([answer] in the app), [confirm] connects without a trusted CA ([connect] in the app); both are parameters
 * so that tests need no network.
 */
suspend fun findAgain(
    saved: Server,
    found: List<FoundServer>,
    probe: suspend (Server) -> Rooms? = ::answer,
    confirm: suspend (String) -> ConnectResult = { url -> connect(url, saved = null) },
): FindResult {
    val savedId = saved.installationId
    val candidates = found
        .filter { savedId == null || it.installationId == null || it.installationId == savedId }
        .sortedBy { if (savedId != null && it.installationId == savedId) 0 else 1 }
    for (candidate in candidates) {
        for (url in candidate.urls) {
            val rooms = probe(Server(url, saved.ca)) ?: continue
            if (saved.ca != null) {
                // The CA proves it is the Pi the user trusted; its ID may have changed with a restore.
                return FindResult.Moved(Server(url, saved.ca, rooms.installationId ?: savedId))
            }
            // A Pi the phone trusts by itself (no CA of its own confirmed): only its ID tells it apart.
            if (savedId != null && rooms.installationId == savedId) return FindResult.Moved(Server(url, null, savedId))
        }
    }
    if (savedId == null || saved.ca == null) return FindResult.NotFound
    for (candidate in candidates.filter { it.installationId == savedId }) {
        for (url in candidate.urls) {
            val result = confirm(url)
            if (result is ConnectResult.ConfirmCa && result.server.installationId == savedId) {
                return FindResult.Reinstalled(candidate.name, result.server, result.ca)
            }
        }
    }
    return FindResult.NotFound
}
