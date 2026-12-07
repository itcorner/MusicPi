package com.example.musicpi

/** How the Pi announces itself on the network; see `docs/documentation/mdns-hostname.md` in the MPDRussoundPi repository. */
internal const val SERVICE_TYPE = "_mpdrussoundpi._tcp"

/** A Pi that announced itself. Anyone on the network can do that, so this proves nothing until the certificate is checked. */
data class FoundServer(
    val name: String,
    /** Addresses to try in this order: the Pi's name, then its IP address for phones that cannot look up `.local` names. */
    val urls: List<String>,
)

/** Builds the entry from what was announced, or null if it contains no usable address. */
internal fun foundServer(name: String, announcedUrl: String?, ipAddress: String?, port: Int): FoundServer? {
    val urls = listOfNotNull(
        announcedUrl?.let(::toServerUrl)?.takeIf { it.startsWith("https://") },
        ipAddress?.let { toServerUrl("https://$it:$port") },
    ).distinct()
    return if (urls.isEmpty()) null else FoundServer(name, urls)
}
