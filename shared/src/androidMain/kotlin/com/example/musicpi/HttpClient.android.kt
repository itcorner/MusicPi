package com.example.musicpi

import android.annotation.SuppressLint
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

actual fun createHttpClient(trust: Trust, configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp) {
    configure()
    engine {
        config {
            when (trust) {
                Trust.System -> {}
                is Trust.Only -> useTrustManager(trustManagerFor(trust.ca))
                Trust.Unverified -> {
                    useTrustManager(AcceptsEverything)
                    hostnameVerifier { _, _ -> true }
                }
            }
        }
    }
}

private fun okhttp3.OkHttpClient.Builder.useTrustManager(trustManager: X509TrustManager) {
    val context = SSLContext.getInstance("TLS")
    context.init(null, arrayOf(trustManager), null)
    sslSocketFactory(context.socketFactory, trustManager)
}

/** Android's normal certificate check, but with the Pi's CA as the only trusted one. */
private fun trustManagerFor(ca: CaCertificate): X509TrustManager {
    val certificate = CertificateFactory.getInstance("X.509").generateCertificate(ca.der.toByteArray().inputStream())
    val trusted = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
        load(null)
        setCertificateEntry("pi", certificate)
    }
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(trusted) }
    return factory.trustManagers.filterIsInstance<X509TrustManager>().single()
}

/** See [Trust.Unverified]. */
@SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
private object AcceptsEverything : X509TrustManager {
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
