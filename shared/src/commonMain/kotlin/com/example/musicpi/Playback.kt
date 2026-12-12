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

/** The agent's favorites, shared by all its outputs, with the revisions an edit of them must name. */
@Serializable
data class Favorites(
    @SerialName("config_revision") val configRevision: String? = null,
    @SerialName("control_revision") val controlRevision: String? = null,
    val stations: List<Station> = emptyList(),
)

/** A favorite station of the agent: chosen by [key]; TuneIn favorites also carry their [stationId]. */
@Serializable
data class Station(
    val key: String? = null,
    val name: String = "",
    @SerialName("station_id") val stationId: String? = null,
    /** `tunein`, or `url` for a stream from the Pi's configuration, which the app cannot add back once removed. */
    val type: String? = null,
)

/**
 * A TuneIn search result. Unlike favorites, the Pi names its station ID `id` here
 * (`GET /api/playback/catalogs/tunein/search`).
 */
@Serializable
data class FoundStation(
    val id: String = "",
    val name: String = "",
    /** For example what is on now, the genre or the city. */
    val description: String? = null,
    val formats: String? = null,
    @SerialName("bitrate_kbps") val bitrateKbps: Int? = null,
) {
    /** What the result list shows below the name, or null. */
    val details: String?
        get() = listOfNotNull(
            description?.takeIf { it.isNotBlank() },
            formats?.takeIf { it.isNotBlank() }?.uppercase()?.replace(",", "/\u2060"), // "MP3/AAC", kept on one line
            bitrateKbps?.let { "$it\u00A0kbps" }, // Never "128" at the end of one line and "kbps" on the next.
        ).joinToString(" · ").ifEmpty { null }
}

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
data class PlaybackValue(
    val value: PlayerState? = null,
    /**
     * Whether MPD plays the chosen station: false for a moment after a station change, which the Pi saves before MPD
     * switches. Null when the Pi does not know or is older than this field.
     */
    @SerialName("matches_selection") val matchesSelection: Boolean? = null,
)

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
    /** The TuneIn ID of the station chosen now, for its logo, or null. */
    val stationId: String? get() = output.selection?.stationId
    val playing: Boolean get() = output.playback?.value?.state == "play"
    /** MPD still plays the previous station while it switches to the chosen one. */
    val switching: Boolean get() = playing && output.playback?.matchesSelection == false
    /** What is on, never the previous station's song while switching. */
    val title: String? get() = output.playback?.value?.nowPlaying?.title?.takeIf { it.isNotBlank() && !switching }
    val favorites: List<Station> get() = snapshot.favorites?.stations.orEmpty()
    val canSearch: Boolean get() = "set_tunein_station" in agent.writeOperations
    /** Keys of the favorites, such as `tunein:s8007`. */
    val favoriteKeys: Set<String> get() = favorites.mapNotNull { it.key }.toSet()
    val favoritesFull: Boolean get() = favorites.size >= MAX_FAVORITES
    fun allows(action: String): Boolean = action in agent.writeOperations
}

/** At most this many favorites per agent, as the Pi allows. */
const val MAX_FAVORITES = 20

/** The favorite key of a TuneIn station, as the Pi forms it. */
fun tuneInKey(stationId: String): String = "tunein:$stationId"

/** A change of the favorites list: the action and its own fields, without the revisions. */
sealed interface FavoriteEdit {
    val action: String

    /** The favorite this edit adds or removes. */
    val key: String

    data class Add(val stationId: String, val name: String) : FavoriteEdit {
        override val action = "add_favorite"
        override val key get() = tuneInKey(stationId)
    }

    data class Remove(override val key: String) : FavoriteEdit { override val action = "remove_favorite" }

    /** Moves the favorite to [index] (0 is the first), counted in the list without it. */
    data class Move(override val key: String, val index: Int) : FavoriteEdit { override val action = "move_favorite" }
}

/** [stations] in the order of [keys]; stations that are not listed follow in their own order. */
fun List<Station>.inOrder(keys: List<String>?): List<Station> {
    if (keys == null) return this
    val position = keys.withIndex().associate { (index, key) -> key to index }
    return sortedBy { position[it.key] ?: Int.MAX_VALUE }
}

/** What a station change sends: the action and its own fields, without the revisions. */
sealed interface RadioCommand {
    val action: String

    data object Play : RadioCommand { override val action = "play" }
    data object Stop : RadioCommand { override val action = "stop" }
    data class Favorite(val station: Station) : RadioCommand { override val action = "select_favorite" }
    data class TuneIn(val stationId: String, val name: String) : RadioCommand { override val action = "set_tunein_station" }
}

@Serializable
data class OperationAnswer(val operation: Operation? = null)

@Serializable
data class Operation(val id: String = "", val status: String = "")

@Serializable
data class StationSearch(val stations: List<FoundStation> = emptyList()) {
    /** The stations that can be chosen: with an ID, each once (the list is keyed by it). */
    val choosable: List<FoundStation> get() = stations.filter { it.id.isNotBlank() }.distinctBy { it.id }
}

/** A TuneIn station ID as the logo addresses accept it, such as `s8007`; anything else has no logo. */
fun tuneInLogoId(stationId: String?): String? = stationId?.takeIf { Regex("s[0-9]{1,12}").matches(it) }

/** Operation states after which nothing changes any more. */
internal val finishedStates = setOf("applied", "failed", "expired", "superseded", "outcome_unknown")

/** What the Pi's event stream (`GET /api/events`) reports. */
enum class PiChange {
    /** The stream (re)connected: anything may have changed meanwhile. */
    Connected,

    /** Rooms changed: power, source, volume or the configuration (`state-change`). */
    Rooms,

    /** A radio player changed (`playback-change`). The Pi currently sends one every few seconds, also without a change. */
    Playback;

    companion object {
        /** Null for signs of life without data. Unknown kinds count as rooms changes, as older Pis send no name. */
        fun of(name: String?, data: String?): PiChange? = when {
            data == null -> null
            name == "playback-change" -> Playback
            else -> Rooms
        }
    }
}
