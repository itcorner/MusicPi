package com.example.musicpi

import okio.ByteString
import okio.ByteString.Companion.decodeBase64

/** A Pi the app connects to. */
data class Server(
    /** For example `https://musicpi.local`. */
    val url: String,
    /** The Pi's own certificate authority, once the user has confirmed it; null to trust what the phone trusts. */
    val ca: CaCertificate? = null,
    /**
     * Which installation this is (`installation_id` of the Pi), once known. It finds the Pi again at another
     * address; trust still comes only from [ca].
     */
    val installationId: String? = null,
    /**
     * Other addresses of the same Pi: where it answered before and what it announced, such as its IP addresses next
     * to `musicpi.local`. When [url] does not answer they are tried directly, without the announcements, which do not
     * pass through a VPN or a network that blocks them. Trust still comes only from [ca].
     */
    val addresses: List<String> = emptyList(),
) {
    val trust: Trust get() = if (ca == null) Trust.System else Trust.Only(ca)

    /** [url] first, then the [addresses]. */
    val allUrls: List<String> get() = (listOf(url) + addresses).distinct()

    /** The same Pi, also remembering [urls]. */
    fun withAddresses(urls: List<String>): Server = copy(addresses = (addresses + urls).distinct() - url)

    /** The same Pi at [newUrl], keeping the address it had until now among the others. */
    fun movedTo(newUrl: String): Server = copy(url = newUrl, addresses = (allUrls - newUrl))
}

/** A certificate authority (CA): whoever holds its key can issue certificates for the Pi's address. */
data class CaCertificate(val der: ByteString) {
    /** Like the Pi prints it: `FC:5E:A3:…`. Two certificates never share a fingerprint. */
    val fingerprint: String get() = der.sha256().hex().uppercase().chunked(2).joinToString(":")

    companion object {
        /** Reads the text form in which the Pi offers its certificate, or returns null. */
        fun fromPem(pem: String): CaCertificate? {
            val content = pem.substringAfter("-----BEGIN CERTIFICATE-----", "").substringBefore("-----END CERTIFICATE-----", "")
            val der = content.filterNot { it.isWhitespace() }.decodeBase64() ?: return null
            return if (der.size == 0) null else CaCertificate(der)
        }
    }
}

/** Which certificates a connection accepts. */
sealed interface Trust {
    /** What the phone trusts, as in the browser. */
    data object System : Trust

    /** Certificates issued by this CA and nothing else, not even what the phone trusts. */
    data class Only(val ca: CaCertificate) : Trust

    /** Any certificate. Only for downloading the CA, which the user then checks; never for anything else. */
    data object Unverified : Trust
}
