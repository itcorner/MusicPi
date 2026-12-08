package com.example.musicpi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The Pi's radio players, as returned by `GET /api/playback` (see `docs/documentation/mpd-playback-operations-api.md`
 * in the MPDRussoundPi repository). Each playback output is one stream that a Russound input plays.
 */
@Serializable
data class Playback(val agents: List<PlaybackAgent> = emptyList()) {
    /** Every output of every agent that answers, with what the app needs to change it. */
    val outputs: List<RadioOutput>
        get() = agents.flatMap { agent ->
            val snapshot = agent.snapshot ?: return@flatMap emptyList()
            if (agent.status != "ok") return@flatMap emptyList()
            snapshot.outputs.map { output -> RadioOutput(agent, snapshot, output) }
        }
}

@Serializable
data class PlaybackAgent(
    @SerialName("agent_id") val agentId: String,
    val status: String = "",
    /** The operations this agent allows, such as `select_favorite` or `set_tunein_station`. */
    @SerialName("write_operations") val writeOperations: List<String> = emptyList(),
    val snapshot: PlaybackSnapshot? = null,
)

@Serializable
data class PlaybackSnapshot(
    @SerialName("config_revision") val configRevision: String? = null,
    val favorites: Favorites? = null,
    val outputs: List<PlaybackOutput> = emptyList(),
    val stale: Boolean = false,
)

@Serializable
data class Favorites(val stations: List<Station> = emptyList())

/** A radio station: a favorite (with [key]) or a TuneIn search result (with [stationId]). */
@Serializable
data class Station(
    val key: String? = null,
    val name: String = "",
    @SerialName("station_id") val stationId: String? = null,
    /** Only for search results: for example the genre or city. */
    val description: String? = null,
)

@Serializable
data class PlaybackOutput(
    val id: String,
    val label: String = "",
    @SerialName("control_revision") val controlRevision: String? = null,
    val selection: Selection? = null,
    val playback: PlaybackValue? = null,
    val control: Control? = null,
)

@Serializable
data class Selection(
    val key: String? = null,
    val label: String? = null,
    @SerialName("station_id") val stationId: String? = null,
    @SerialName("station_name") val stationName: String? = null,
)

@Serializable
data class PlaybackValue(val value: PlayerState? = null)

@Serializable
data class PlayerState(
    val state: String? = null,
    @SerialName("now_playing") val nowPlaying: NowPlaying? = null,
)

@Serializable
data class NowPlaying(val title: String? = null, val artist: String? = null)

@Serializable
data class Control(@SerialName("desired_state") val desiredState: String? = null, @SerialName("has_station") val hasStation: Boolean = false)

/** One output as the radio screen shows it. */
data class RadioOutput(val agent: PlaybackAgent, val snapshot: PlaybackSnapshot, val output: PlaybackOutput) {
    val key: String get() = "${agent.agentId}/${output.id}"
    val station: String? get() = output.selection?.stationName ?: output.selection?.label
    val playing: Boolean get() = output.playback?.value?.state == "play"
    val title: String? get() = output.playback?.value?.nowPlaying?.title?.takeIf { it.isNotBlank() }
    val favorites: List<Station> get() = snapshot.favorites?.stations.orEmpty()
    val canSearch: Boolean get() = "set_tunein_station" in agent.writeOperations
    fun allows(action: String): Boolean = action in agent.writeOperations
}

/** What a station change sends: the action and its own fields, without the revisions. */
sealed interface RadioCommand {
    val action: String

    data object Play : RadioCommand { override val action = "play" }
    data object Stop : RadioCommand { override val action = "stop" }
    data class Favorite(val station: Station) : RadioCommand { override val action = "select_favorite" }
    data class TuneIn(val station: Station) : RadioCommand { override val action = "set_tunein_station" }
}

@Serializable
data class OperationAnswer(val operation: Operation? = null)

@Serializable
data class Operation(val id: String = "", val status: String = "")

@Serializable
data class StationSearch(val stations: List<Station> = emptyList())

/** Operation states after which nothing changes any more. */
internal val finishedStates = setOf("applied", "failed", "expired", "superseded", "outcome_unknown")
