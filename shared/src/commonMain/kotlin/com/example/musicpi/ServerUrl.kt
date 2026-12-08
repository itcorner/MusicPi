package com.example.musicpi

import io.ktor.http.URLProtocol
import io.ktor.http.parseUrl

/** Where the test environment on the Mac is, seen from this platform's emulator or simulator. */
expect val testServerUrl: String

/**
 * Turns what the user typed into an address like `https://musicpi.local`, or null if it is not one.
 * Without `http://` or `https://` it is taken as HTTPS, which the Pi uses.
 */
fun toServerUrl(input: String): String? {
    val text = input.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return null
    val url = parseUrl(if ("://" in text) text else "https://$text") ?: return null
    val isWebAddress = url.protocol == URLProtocol.HTTP || url.protocol == URLProtocol.HTTPS
    // Only the server counts; a page copied from the browser, such as /system, is cut off.
    if (!isWebAddress || url.host.isEmpty()) return null
    val port = if (url.port == url.protocol.defaultPort) "" else ":${url.port}"
    return "${url.protocol.name}://${url.host.lowercase()}$port"
}
