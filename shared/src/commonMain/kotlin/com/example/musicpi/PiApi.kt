package com.example.musicpi

import kotlinx.coroutines.flow.Flow

/**
 * What the rooms and the radio need from a Pi. [RoomsApi] asks a real one over the network; [DemoPi] is one made up
 * inside the app, for trying it without a Pi. The screens do not know which of the two they talk to.
 */
interface PiApi {
    suspend fun rooms(): Rooms

    suspend fun setPower(zone: Zone, power: Boolean): Rooms

    /** Switches every zone of every controller off (or on), as the web page's System off button does. */
    suspend fun setSystemPower(power: Boolean): Rooms

    suspend fun setSource(zone: Zone, source: Int): Rooms

    suspend fun setVolume(zone: Zone, volume: Int): Rooms

    /**
     * Emits [PiChange.Connected] once connected, then what changed. May end (a real Pi closes its stream every five
     * minutes); the caller then starts it again.
     */
    fun changes(): Flow<PiChange>

    /** The radio players; see [Playback]. */
    suspend fun playback(): Playback

    /** TuneIn stations for [query] (2 to 80 characters). */
    suspend fun searchStations(query: String): List<FoundStation>

    /**
     * Sends [command] for [output] with the revisions it was shown with, so the Pi refuses it (409) if something
     * changed meanwhile. The key lets the Pi recognise a repeated request. Follow it with [operation].
     */
    suspend fun send(output: RadioOutput, command: RadioCommand, key: String): Operation

    /** Adds, removes or moves a favorite of [output]'s agent. Follow it with [operation]. */
    suspend fun editFavorites(output: RadioOutput, edit: FavoriteEdit, key: String): Operation

    suspend fun operation(agentId: String, id: String): Operation

    fun close()
}
