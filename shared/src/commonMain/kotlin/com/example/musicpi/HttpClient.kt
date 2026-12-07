package com.example.musicpi

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

/** An HTTP client that accepts only the certificates [trust] allows. Android and iOS check certificates differently. */
expect fun createHttpClient(trust: Trust, configure: HttpClientConfig<*>.() -> Unit): HttpClient
