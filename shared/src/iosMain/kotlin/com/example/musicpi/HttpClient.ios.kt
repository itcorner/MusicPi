package com.example.musicpi

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import platform.CoreFoundation.CFArrayAppendValue
import platform.CoreFoundation.CFArrayCreateMutable
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFTypeArrayCallBacks
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSessionAuthChallengeCancelAuthenticationChallenge
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionAuthChallengeUseCredential
import platform.Foundation.credentialForTrust
import platform.Foundation.serverTrust
import platform.Security.SecCertificateCreateWithData
import platform.Security.SecTrustEvaluateWithError
import platform.Security.SecTrustRef
import platform.Security.SecTrustSetAnchorCertificates
import platform.Security.SecTrustSetAnchorCertificatesOnly

@OptIn(ExperimentalForeignApi::class)
actual fun createHttpClient(trust: Trust, configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(Darwin) {
    configure()
    if (trust == Trust.System) return@HttpClient
    engine {
        // iOS asks here whether to accept the server's certificate.
        handleChallenge { _, _, challenge, answer ->
            val serverTrust = challenge.protectionSpace.serverTrust
            if (challenge.protectionSpace.authenticationMethod != NSURLAuthenticationMethodServerTrust || serverTrust == null) {
                answer(NSURLSessionAuthChallengePerformDefaultHandling, null)
            } else if (trust is Trust.Only && !isIssuedBy(serverTrust, trust.ca)) {
                answer(NSURLSessionAuthChallengeCancelAuthenticationChallenge, null)
            } else {
                answer(NSURLSessionAuthChallengeUseCredential, NSURLCredential.credentialForTrust(serverTrust))
            }
        }
    }
}

/** iOS's normal certificate check, including the address, but with the Pi's CA as the only trusted one. */
@OptIn(ExperimentalForeignApi::class)
private fun isIssuedBy(serverTrust: SecTrustRef, ca: CaCertificate): Boolean {
    val bytes = ca.der.toByteArray().asUByteArray()
    val data = bytes.usePinned { CFDataCreate(null, it.addressOf(0), bytes.size.toLong()) }
    val certificate = SecCertificateCreateWithData(null, data)
    CFRelease(data)
    if (certificate == null) return false
    val anchors = CFArrayCreateMutable(null, 1, kCFTypeArrayCallBacks.ptr)
    CFArrayAppendValue(anchors, certificate)
    SecTrustSetAnchorCertificates(serverTrust, anchors)
    SecTrustSetAnchorCertificatesOnly(serverTrust, true)
    val trusted = SecTrustEvaluateWithError(serverTrust, null)
    CFRelease(anchors)
    CFRelease(certificate)
    return trusted
}
