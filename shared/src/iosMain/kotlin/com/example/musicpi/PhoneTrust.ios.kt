package com.example.musicpi

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFRelease
import platform.Security.SecCertificateCreateWithData
import platform.Security.SecPolicyCreateBasicX509
import platform.Security.SecTrustCreateWithCertificates
import platform.Security.SecTrustEvaluateWithError
import platform.Security.SecTrustRefVar
import platform.Security.errSecSuccess

/**
 * Asks iOS whether it trusts the CA by itself, as Safari does: a CA installed as a profile counts only once it is
 * switched on under Settings → General → About → Certificate Trust Settings.
 */
@OptIn(ExperimentalForeignApi::class)
internal actual fun phoneTrusts(ca: CaCertificate): Boolean {
    val bytes = ca.der.toByteArray().asUByteArray()
    val data = bytes.usePinned { CFDataCreate(null, it.addressOf(0), bytes.size.toLong()) } ?: return false
    val certificate = SecCertificateCreateWithData(null, data)
    CFRelease(data)
    if (certificate == null) return false
    val policy = SecPolicyCreateBasicX509()
    val trusted = memScoped {
        val trust = alloc<SecTrustRefVar>()
        val created = SecTrustCreateWithCertificates(certificate, policy, trust.ptr) == errSecSuccess
        val result = created && trust.value != null && SecTrustEvaluateWithError(trust.value, null)
        trust.value?.let { CFRelease(it) }
        result
    }
    policy?.let { CFRelease(it) }
    CFRelease(certificate)
    return trusted
}
