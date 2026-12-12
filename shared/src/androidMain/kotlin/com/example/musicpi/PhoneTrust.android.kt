package com.example.musicpi

import java.security.KeyStore
import okio.ByteString.Companion.toByteString

/** Looks for the CA among the certificates the phone trusts: the built-in ones and those the user installed. */
internal actual fun phoneTrusts(ca: CaCertificate): Boolean = try {
    val store = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
    store.aliases().asSequence().any { alias -> store.getCertificate(alias)?.encoded?.toByteString() == ca.der }
} catch (_: Exception) {
    false
}
