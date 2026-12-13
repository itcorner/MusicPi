package com.example.musicpi

import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.sse
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Talks to the Pi's web API. The contract is `web/API.md` in the MPDRussoundPi repository. */
class RoomsApi(server: Server) : PiApi {
    private val serverUrl = server.url
    private val client = createHttpClient(server.trust) {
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

    override suspend fun rooms(): Rooms = client.get("$serverUrl/api/rooms").body()

    override suspend fun setPower(zone: Zone, power: Boolean): Rooms = change(zone, "power", JsonPrimitive(power))

    /** Switches every zone of every controller off (or on), as the web page's System off button does. */
    override suspend fun setSystemPower(power: Boolean): Rooms =
        client.post("$serverUrl/api/system/power") {
            contentType(ContentType.Application.Json)
            setBody(mapOf("power" to JsonPrimitive(power)))
        }.body()

    override suspend fun setSource(zone: Zone, source: Int): Rooms = change(zone, "source", JsonPrimitive(source))

    override suspend fun setVolume(zone: Zone, volume: Int): Rooms = change(zone, "volume", JsonPrimitive(volume))

    private suspend fun change(zone: Zone, setting: String, value: JsonPrimitive): Rooms =
        client.post("$serverUrl/api/controller/${zone.controller}/zone/${zone.zone}/$setting") {
            contentType(ContentType.Application.Json)
            setBody(mapOf(setting to value))
        }.body()

    /**
     * Emits [PiChange.Connected] once connected, then what changed. Ends when the server closes the stream, which it
     * does every five minutes. Signs of life (`: ping`) are not passed on.
     */
    override fun changes(): Flow<PiChange> = channelFlow {
        client.sse(
            urlString = "$serverUrl/api/events",
            request = {
                timeout {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    // The server sends a sign of life every 15 seconds; a few seconds more without one means the Pi
                    // or the way to it is gone. A change of the phone's network is noticed sooner (RoomsViewModel).
                    socketTimeoutMillis = 22_000
                }
            },
        ) {
            send(PiChange.Connected)
            incoming.collect { event -> PiChange.of(event.event, event.data)?.let { send(it) } }
        }
    }.conflate()

    /** The radio players; see [Playback]. */
    override suspend fun playback(): Playback = client.get("$serverUrl/api/playback").body()

    /** TuneIn stations for [query] (2 to 80 characters), found by the Pi. */
    override suspend fun searchStations(query: String): List<FoundStation> =
        client.get("$serverUrl/api/playback/catalogs/tunein/search") { parameter("q", query) }.body<StationSearch>().choosable

    /**
     * Sends [command] for [output] with the revisions it was shown with, so the Pi refuses it (409) if something
     * changed meanwhile. The key lets the Pi recognise a repeated request.
     */
    override suspend fun send(output: RadioOutput, command: RadioCommand, key: String): Operation {
        val body = buildJsonObject {
            put("action", command.action)
            put("expected_config_revision", output.snapshot.configRevision)
            put("expected_control_revision", output.output.controlRevision)
            put("idempotency_key", key)
            when (command) {
                is RadioCommand.Favorite -> put("key", command.station.key)
                is RadioCommand.TuneIn -> {
                    put("station_id", command.stationId)
                    put("station_name", command.name)
                }
                else -> Unit
            }
        }
        val path = "$serverUrl/api/playback/agents/${output.agent.agentId.encodeURLPathPart()}/outputs/" +
            output.output.id.encodeURLPathPart() + "/operations"
        return client.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }.body<OperationAnswer>().operation ?: error("No operation in the answer")
    }

    /**
     * Adds a favorite to or removes one from [output]'s agent, with the revisions of the favorites list as shown;
     * the Pi refuses it (409) if the list changed meanwhile. Follow it with [operation].
     */
    override suspend fun editFavorites(output: RadioOutput, edit: FavoriteEdit, key: String): Operation {
        val favorites = output.snapshot.favorites
        val body = buildJsonObject {
            put("action", edit.action)
            put("expected_config_revision", favorites?.configRevision ?: output.snapshot.configRevision)
            put("expected_control_revision", favorites?.controlRevision ?: output.output.controlRevision)
            put("idempotency_key", key)
            when (edit) {
                is FavoriteEdit.Add -> {
                    put("station_id", edit.stationId)
                    put("station_name", edit.name.take(120))
                }
                is FavoriteEdit.Remove -> put("key", edit.key)
                is FavoriteEdit.Move -> {
                    put("key", edit.key)
                    put("index", edit.index)
                }
            }
        }
        return client.post("$serverUrl/api/playback/agents/${output.agent.agentId.encodeURLPathPart()}/favorites/operations") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }.body<OperationAnswer>().operation ?: error("No operation in the answer")
    }

    override suspend fun operation(agentId: String, id: String): Operation =
        client.get("$serverUrl/api/playback/agents/${agentId.encodeURLPathPart()}/operations/${id.encodeURLPathPart()}")
            .body<OperationAnswer>().operation ?: Operation(id, "outcome_unknown")

    /** The Pi's software and whether a newer version is out; see [PiSoftware]. */
    suspend fun updateCheck(): UpdateCheck = client.get("$serverUrl/api/status/updates").body()

    /** Whether the Pi is installing an update right now. */
    suspend fun updateOperation(): UpdateOperation = client.get("$serverUrl/api/status/update-operation").body()

    override fun close() = client.close()
}
