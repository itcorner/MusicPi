package com.example.musicpi

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.sse
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/** Talks to the Pi's web API. The contract is `web/API.md` in the MPDRussoundPi repository. */
class RoomsApi(private val serverUrl: String) {
    private val client = HttpClient {
        expectSuccess = true
        install(ContentNegotiation) {
            // Newer servers may add fields that this version of the app does not know.
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = 15_000
        }
        install(SSE)
    }

    suspend fun rooms(): Rooms = client.get("$serverUrl/api/rooms").body()

    suspend fun setPower(zone: Zone, power: Boolean): Rooms = change(zone, "power", JsonPrimitive(power))

    suspend fun setSource(zone: Zone, source: Int): Rooms = change(zone, "source", JsonPrimitive(source))

    suspend fun setVolume(zone: Zone, volume: Int): Rooms = change(zone, "volume", JsonPrimitive(volume))

    private suspend fun change(zone: Zone, setting: String, value: JsonPrimitive): Rooms =
        client.post("$serverUrl/api/controller/${zone.controller}/zone/${zone.zone}/$setting") {
            contentType(ContentType.Application.Json)
            setBody(mapOf(setting to value))
        }.body()

    /**
     * Emits once connected and then whenever something changed, so the caller should load [rooms] again.
     * Ends when the server closes the stream, which it does every five minutes.
     */
    fun changes(): Flow<Unit> = channelFlow {
        client.sse(
            urlString = "$serverUrl/api/events",
            request = {
                timeout {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    // The server sends a sign of life every 15 seconds.
                    socketTimeoutMillis = 40_000
                }
            },
        ) {
            send(Unit)
            incoming.collect { send(Unit) }
        }
    }.conflate()

    fun close() = client.close()
}

/** Whether the web API answers at this address. */
suspend fun serverAnswers(serverUrl: String): Boolean {
    val api = RoomsApi(serverUrl)
    return try {
        api.rooms()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    } finally {
        api.close()
    }
}
