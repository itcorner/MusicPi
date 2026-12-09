package com.example.musicpi

/** How the Pi announces itself on the network; see `docs/documentation/mdns-hostname.md` in the MPDRussoundPi repository. */
internal const val SERVICE_TYPE = "_mpdrussoundpi._tcp"

/** A Pi that announced itself. Anyone on the network can do that, so this proves nothing until the certificate is checked. */
data class FoundServer(
    val name: String,
    /**
     * Addresses to try in this order: the Pi's name, then its IP addresses, for phones that cannot look up `.local`
     * names and for later, when the name cannot be looked up (over a VPN, see [Server.addresses]).
     */
    val urls: List<String>,
    /** The installation ID the Pi announces (TXT `id`), or null for a Pi that announces none. Only a hint. */
    val installationId: String? = null,
)

/** Builds the entry from what was announced, or null if it contains no usable address. */
internal fun foundServer(
    name: String,
    announcedUrl: String?,
    ipAddresses: List<String>,
    port: Int,
    announcedId: String? = null,
): FoundServer? {
    val urls = (
        listOfNotNull(announcedUrl?.let(::toServerUrl)?.takeIf { it.startsWith("https://") }) +
            ipAddresses.mapNotNull { toServerUrl("https://$it:$port") }
        ).distinct()
    return if (urls.isEmpty()) null else FoundServer(name, urls, announcedId?.takeIf(::isInstallationId))
}

/** 32 lowercase hexadecimal characters, as the Pi writes its installation ID. */
internal fun isInstallationId(value: String): Boolean = value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }
