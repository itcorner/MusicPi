package com.example.musicpi

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A Pi made up inside the app, for trying it without one: rooms that switch on and off, two radio players with real
 * stations whose songs change now and then, favorites and a station search. Nothing plays and nothing is saved: every
 * demo starts as it was made. [roomNames] are in the phone's language; [clock] and [answerDelayMs] are for tests.
 */
class DemoPi(
    roomNames: List<String>,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val answerDelayMs: Long = ANSWER_DELAY_MS,
) : PiApi {
    private class Player(val id: String, val label: String, var station: Station, var playing: Boolean, var since: TimeMark) {
        /** MPD still plays the previous station until then; see [PlaybackValue.matchesSelection]. */
        var switchedAt: TimeMark = since
    }

    // The screens call from several coroutines at once.
    private val lock = Mutex()
    private val changes = MutableSharedFlow<PiChange>(extraBufferCapacity = 16)

    private var zones = roomNames.take(START_ROOMS.size).mapIndexed { index, name ->
        val (power, source, volume) = START_ROOMS[index]
        Zone(controller = 1, zone = index + 1, name = name, power = power, source = source, volume = volume)
    }
    private var roomsRevision = 1
    private val players = listOf(
        Player("radio_1", "Radio 1", station(RADIO_886), playing = true, since = clock.markNow()),
        Player("radio_2", "Radio 2", station(JAZZ24), playing = true, since = clock.markNow()),
    )
    private val favorites = START_FAVORITES.map(::station).toMutableList()
    private var playbackRevision = 1
    private var operations = 0

    override suspend fun rooms(): Rooms {
        delay(answerDelayMs)
        return lock.withLock { currentRooms() }
    }

    override suspend fun setPower(zone: Zone, power: Boolean): Rooms = changeZone(zone) { it.copy(power = power) }

    override suspend fun setSystemPower(power: Boolean): Rooms = changeRooms { zones = zones.map { it.copy(power = power) } }

    override suspend fun setSource(zone: Zone, source: Int): Rooms = changeZone(zone) { it.copy(source = source) }

    override suspend fun setVolume(zone: Zone, volume: Int): Rooms = changeZone(zone) { it.copy(volume = volume.coerceIn(0, 100)) }

    private suspend fun changeZone(zone: Zone, change: (Zone) -> Zone): Rooms = changeRooms {
        zones = zones.map { if (it.controller == zone.controller && it.zone == zone.zone) change(it) else it }
    }

    private suspend fun changeRooms(change: () -> Unit): Rooms {
        delay(answerDelayMs)
        val rooms = lock.withLock {
            change()
            roomsRevision++
            currentRooms()
        }
        changes.tryEmit(PiChange.Rooms)
        return rooms
    }

    /** The two radio inputs are named after what their player plays, as on a real Pi. */
    private fun currentRooms() = Rooms(
        zones = zones,
        inputs = players.mapIndexed { index, player -> Input(index + 1, player.station.name) } + Input(players.size + 1, "TV"),
        revision = roomsRevision,
        epoch = "demo",
    )

    /** Connected at once; then what changes, and now and then a radio change, as songs change. Never ends. */
    override fun changes(): Flow<PiChange> = flow {
        emit(PiChange.Connected)
        val ticks = flow {
            while (true) {
                delay(TICK_MS)
                emit(PiChange.Playback)
            }
        }
        merge(changes, ticks).collect { emit(it) }
    }

    override suspend fun playback(): Playback {
        delay(answerDelayMs)
        return lock.withLock {
            val revision = "demo-$playbackRevision"
            val outputs = players.mapIndexed { index, player ->
                val switching = player.playing && player.switchedAt.hasNotPassedNow()
                PlaybackOutput(
                    id = player.id,
                    label = player.label,
                    controlRevision = revision,
                    selection = Selection(
                        key = player.station.key,
                        label = player.station.name,
                        stationId = player.station.stationId,
                        stationName = player.station.name,
                    ),
                    playback = PlaybackValue(
                        value = PlayerState(
                            state = if (player.playing) "play" else "stop",
                            nowPlaying = if (player.playing) NowPlaying(title = song(player, index)) else null,
                        ),
                        matchesSelection = !switching,
                    ),
                    control = Control(desiredState = if (player.playing) "play" else "stop", hasStation = true),
                )
            }
            Playback(
                listOf(
                    PlaybackAgent(
                        agentId = AGENT_ID,
                        status = "ok",
                        writeOperations = WRITE_OPERATIONS,
                        snapshot = PlaybackSnapshot(
                            configRevision = revision,
                            favorites = Favorites(revision, revision, favorites.toList()),
                            outputs = outputs,
                        ),
                    ),
                ),
            )
        }
    }

    /** The song on now: each station goes through its list, one song every [SONG_MS], the players not in step. */
    private fun song(player: Player, index: Int): String {
        val songs = CATALOG.firstOrNull { it.id == player.station.stationId }?.songs ?: POP
        val played = (player.since.elapsedNow().inWholeMilliseconds / SONG_MS).toInt()
        return songs[(played + index * 2) % songs.size]
    }

    override suspend fun searchStations(query: String): List<FoundStation> {
        delay(SEARCH_DELAY_MS)
        val wanted = query.trim().lowercase()
        return CATALOG
            .filter { station -> station.name.lowercase().contains(wanted) || station.tags.any { it.contains(wanted) } }
            .map { FoundStation(id = it.id, name = it.name, formats = it.formats, bitrateKbps = it.kbps) }
    }

    override suspend fun send(output: RadioOutput, command: RadioCommand, key: String): Operation {
        delay(answerDelayMs)
        lock.withLock {
            val player = players.first { it.id == output.output.id }
            when (command) {
                RadioCommand.Play -> if (!player.playing) {
                    player.playing = true
                    player.since = clock.markNow()
                    player.switchedAt = player.since
                }
                RadioCommand.Stop -> player.playing = false
                is RadioCommand.Favorite -> choose(player, command.station)
                is RadioCommand.TuneIn -> choose(player, Station(tuneInKey(command.stationId), command.name, command.stationId, "tunein"))
            }
            playbackRevision++
        }
        changes.tryEmit(PiChange.Playback)
        // The input shows the new station in the rooms too.
        changes.tryEmit(PiChange.Rooms)
        return applied()
    }

    /** Like on a real Pi, a playing player goes on with the previous station for a moment. */
    private fun choose(player: Player, station: Station) {
        val wasPlaying = player.playing
        player.station = station
        player.playing = true
        player.since = clock.markNow()
        player.switchedAt = if (wasPlaying) player.since + SWITCH_MS.milliseconds else player.since
        roomsRevision++
    }

    override suspend fun editFavorites(output: RadioOutput, edit: FavoriteEdit, key: String): Operation {
        delay(answerDelayMs)
        lock.withLock {
            when (edit) {
                is FavoriteEdit.Add -> if (favorites.none { it.key == edit.key } && favorites.size < MAX_FAVORITES) {
                    favorites += Station(edit.key, edit.name, edit.stationId, "tunein")
                }
                is FavoriteEdit.Remove -> favorites.removeAll { it.key == edit.key }
                is FavoriteEdit.Move -> {
                    val index = favorites.indexOfFirst { it.key == edit.key }
                    if (index >= 0) {
                        val station = favorites.removeAt(index)
                        favorites.add(edit.index.coerceIn(0, favorites.size), station)
                    }
                }
            }
            playbackRevision++
        }
        changes.tryEmit(PiChange.Playback)
        return applied()
    }

    /** Everything is done at once, so every operation is finished when it is asked about. */
    override suspend fun operation(agentId: String, id: String): Operation = Operation(id, "applied")

    private suspend fun applied(): Operation = lock.withLock { Operation("demo-${++operations}", "applied") }

    /** Nothing to close; the demo lives as long as the app shows it. */
    override fun close() = Unit

    private class DemoStation(
        val id: String,
        val name: String,
        val songs: List<String>,
        /** Search words besides the name, lower case. */
        val tags: List<String>,
        val formats: String = "mp3",
        val kbps: Int = 128,
    )

    private companion object {
        const val AGENT_ID = "demo"
        const val ANSWER_DELAY_MS = 150L
        const val SEARCH_DELAY_MS = 400L
        const val SWITCH_MS = 1_500L
        const val SONG_MS = 40_000L
        const val TICK_MS = 10_000L

        /** What a real Pi allows, so every button of the radio screen works. */
        val WRITE_OPERATIONS = listOf(
            "play", "stop", "set_tunein_station", "select_favorite", "add_favorite", "remove_favorite", "move_favorite",
        )

        /** Power, source and volume of the rooms at the start: two of them playing the radio. */
        val START_ROOMS = listOf(
            Triple(true, 1, 32),
            Triple(true, 2, 24),
            Triple(false, 1, 20),
            Triple(false, 2, 18),
            Triple(false, 1, 15),
        )

        const val RADIO_886 = "s25744"
        const val JAZZ24 = "s34682"
        val START_FAVORITES = listOf(RADIO_886, "s8007", "s8235", "s25028", JAZZ24)

        val POP = listOf(
            "Dua Lipa - Levitating", "Harry Styles - As It Was", "The Weeknd - Blinding Lights",
            "Ed Sheeran - Shape of You", "Coldplay - Viva La Vida", "Adele - Rolling in the Deep",
        )
        val ROCK = listOf(
            "Queen - Bohemian Rhapsody", "The Rolling Stones - Start Me Up", "AC/DC - Highway to Hell",
            "Foreigner - Head Games", "Deep Purple - Smoke on the Water", "Led Zeppelin - Whole Lotta Love",
        )
        val ALTERNATIVE = listOf(
            "Arctic Monkeys - Do I Wanna Know?", "Bilderbuch - Maschin", "Wanda - Bologna",
            "Florence + The Machine - Dog Days Are Over", "Tame Impala - The Less I Know the Better",
        )
        val CLASSICAL = listOf(
            "Wolfgang Amadeus Mozart - Eine kleine Nachtmusik", "Antonio Vivaldi - Der Frühling",
            "Ludwig van Beethoven - Mondscheinsonate", "Johann Strauss II - An der schönen blauen Donau",
            "Claude Debussy - Clair de Lune",
        )
        val JAZZ = listOf(
            "Miles Davis - So What", "Dave Brubeck - Take Five", "John Coltrane - Naima", "Ella Fitzgerald - Summertime",
            "Chet Baker - My Funny Valentine", "Herbie Hancock - Cantaloupe Island",
        )
        val LOUNGE = listOf(
            "Air - La femme d'argent", "Bonobo - Kerala", "Zero 7 - In the Waiting Line",
            "Thievery Corporation - Lebanese Blonde", "Kruder & Dorfmeister - High Noon",
        )
        val ELECTRONIC = listOf(
            "Daft Punk - One More Time", "Fred again.. - Delilah", "Disclosure - Latch", "Robin Schulz - Sugar",
            "Purple Disco Machine - Hypnotized",
        )
        val VIENNA = listOf(
            "Falco - Rock Me Amadeus", "STS - Fürstenfeld", "Wolfgang Ambros - Schifoan", "Rainhard Fendrich - Strada del Sole",
        )

        /** Real TuneIn stations (their IDs bring their logos), with made-up songs. */
        val CATALOG = listOf(
            DemoStation(RADIO_886, "Radio 88.6", ROCK, listOf("rock", "wien", "vienna")),
            DemoStation("s8007", "ORF Hitradio Ö3", POP, listOf("pop", "hits", "austria", "österreich"), kbps = 192),
            DemoStation("s8235", "ORF Radio FM4", ALTERNATIVE, listOf("alternative", "indie", "austria", "österreich"), kbps = 192),
            DemoStation("s25028", "Klassik Radio", CLASSICAL, listOf("classical", "klassik"), "mp3,aac", 192),
            DemoStation(JAZZ24, "Jazz24", JAZZ, listOf("jazz", "seattle")),
            DemoStation("s328971", "One Jazz", JAZZ, listOf("jazz")),
            DemoStation("s320475", "Klassik Radio Feel Good Klassik", CLASSICAL, listOf("classical", "klassik"), "mp3,aac", 192),
            DemoStation("s131131", "LoungeFM Wien", LOUNGE, listOf("lounge", "chill", "wien", "vienna")),
            DemoStation("s358923", "Chill fm", LOUNGE, listOf("chill", "lounge"), kbps = 192),
            DemoStation("s193294", "eight.", ELECTRONIC, listOf("electronic", "house", "dance"), "aac", 256),
            DemoStation("s9211", "ENERGY ÖSTERREICH", POP, listOf("pop", "hits", "austria", "österreich")),
            DemoStation("s44255", "ORF Radio Wien", VIENNA, listOf("wien", "vienna", "austria", "österreich"), kbps = 192),
            DemoStation("s309509", "ROCK ANTENNE 70er Rock", ROCK, listOf("rock", "70s"), "mp3,aac"),
            DemoStation("s8041", "STAR FM Maximum Rock Berlin", ROCK, listOf("rock", "berlin"), "mp3,aac", 192),
        )

        fun station(id: String): Station {
            val station = CATALOG.first { it.id == id }
            return Station(tuneInKey(id), station.name, id, "tunein")
        }
    }
}
