package com.example.musicpi

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackTest {
    // A trimmed answer of the dev Pi's GET /api/playback on 2026-12-08 (stream addresses are cut by the Pi).
    private val answer = """
        {"agents": [{"agent_id": "musicpi-rc", "status": "ok", "write_operations": ["play", "pause", "stop", "set_gain",
         "set_tunein_station", "select_favorite", "add_favorite", "remove_favorite", "move_favorite"],
         "snapshot": {"config_revision": "e02fe3bd", "stale": false,
          "favorites": {"config_revision": "fc0nf1g", "control_revision": "c0ntr0l",
                        "stations": [{"key": "tunein:s25744", "name": "Radio 88.6", "station_id": "s25744", "type": "tunein"},
                                     {"key": "tunein:s8007", "name": "ORF Hitradio Ö3", "station_id": "s8007", "type": "tunein"},
                                     {"key": "radio886", "name": "Radio 88.6 (stream)", "station_id": null, "type": "url"}]},
          "outputs": [{"id": "stereo_centerlfe", "label": "Stereo CenterLFE",
            "selection": {"key": "tunein:s8007", "label": "ORF Hitradio Ö3", "provider": "tunein",
                          "source": "https://orf-live.ors-shoutcast.at/...", "station_id": "s8007", "station_name": "ORF Hitradio Ö3"},
            "playback": {"status": "ok", "stale": false, "value": {"now_playing": {"artist": null, "station": null,
                         "title": "Bruno Mars - Locked out of Heaven"}, "state": "play"}},
            "control": {"desired_state": "play", "has_station": true, "mode": "manual"}, "control_revision": "74f7ac1d"},
           {"id": "stereo_front", "label": "Stereo Front", "selection": null,
            "playback": {"status": "ok", "value": {"now_playing": {"title": ""}, "state": "stop"}},
            "control": {"desired_state": "stop", "has_station": false, "mode": "manual"}, "control_revision": "74f7ac1d"}]}},
         {"agent_id": "other", "status": "unavailable", "snapshot": null}]}
    """

    private val playback = Json { ignoreUnknownKeys = true }.decodeFromString<Playback>(answer)

    @Test
    fun readsThePisRadioPlayers() {
        val outputs = playback.outputs
        assertEquals(listOf("musicpi-rc/stereo_centerlfe", "musicpi-rc/stereo_front"), outputs.map { it.key },
            "an agent that does not answer has no outputs to show")
        val first = outputs[0]
        assertEquals("ORF Hitradio Ö3", first.station)
        assertEquals("Bruno Mars - Locked out of Heaven", first.title)
        assertTrue(first.playing)
        assertTrue(first.canSearch)
        assertEquals(listOf("Radio 88.6", "ORF Hitradio Ö3", "Radio 88.6 (stream)"), first.favorites.map { it.name })
        assertEquals("e02fe3bd", first.snapshot.configRevision)
        assertEquals("74f7ac1d", first.output.controlRevision)
    }

    @Test
    fun aStoppedOutputWithoutAStation() {
        val second = playback.outputs[1]
        assertEquals(null, second.station)
        assertEquals(null, second.title, "an empty title counts as none")
        assertEquals(false, second.playing)
        assertEquals(false, second.output.control?.hasStation)
    }

    /** One playing output of FM4 as the Pi reports it, with [matches] as its matches_selection (absent if null). */
    private fun fm4(matches: String?, title: String = "Ravyn Lenae - Love Me Not"): RadioOutput {
        val field = matches?.let { "\"matches_selection\": $it, " }.orEmpty()
        val answer = """
            {"agents": [{"agent_id": "musicpi", "status": "ok", "snapshot": {"outputs": [{"id": "stereo_rear",
              "selection": {"key": "tunein:s8235", "station_id": "s8235", "station_name": "ORF Radio FM4"},
              "playback": {"status": "ok", $field"value": {"state": "play", "now_playing": {"title": "$title"}}}}]}}]}
        """
        return Json { ignoreUnknownKeys = true }.decodeFromString<Playback>(answer).outputs.single()
    }

    @Test
    fun whileMpdStillPlaysThePreviousStationTheOutputIsSwitching() {
        // Pis with this field leave the song empty meanwhile; the app does not rely on it.
        val switching = fm4("false", title = "Song of the previous station")
        assertTrue(switching.switching)
        assertEquals(null, switching.title, "the previous station's song is never shown with the new station")
        assertEquals("ORF Radio FM4", switching.station)
    }

    @Test
    fun onceMpdPlaysTheChosenStationItsSongIsShown() {
        val output = fm4("true")
        assertEquals(false, output.switching)
        assertEquals("Ravyn Lenae - Love Me Not", output.title)
    }

    @Test
    fun aPiWithoutTheFieldIsNeverSwitching() {
        for (output in listOf(fm4(null), fm4("null"))) {
            assertEquals(false, output.switching)
            assertEquals("Ravyn Lenae - Love Me Not", output.title)
        }
    }

    @Test
    fun commandsNameTheActionsOfThePlaybackApi() {
        assertEquals(listOf("play", "stop", "select_favorite", "set_tunein_station"),
            listOf(RadioCommand.Play, RadioCommand.Stop, RadioCommand.Favorite(Station()), RadioCommand.TuneIn("s8007", "Ö3")).map { it.action })
    }

    // A trimmed answer of the dev Pi's GET /api/playback/catalogs/tunein/search?q=radio%20wien on 2026-12-08: the
    // station ID is "id" here, not "station_id" as in favorites. Reading it as station_id crashed the app, because every
    // result then had the same list key.
    private val found = Json { ignoreUnknownKeys = true }.decodeFromString<StationSearch>("""
        {"api_version": 1, "provider": "tunein", "stations": [
         {"bitrate_kbps": 128, "description": "Radio Wien ( Professionell).", "formats": "mp3", "id": "s359238", "name": "Radio Wien"},
         {"bitrate_kbps": 192, "description": "Radio Wien Chor", "formats": "mp3", "id": "s44255", "name": "ORF Radio Wien"},
         {"bitrate_kbps": 192, "description": "again", "formats": "mp3", "id": "s44255", "name": "ORF Radio Wien"},
         {"name": "Without an ID"}]}
    """)

    @Test
    fun readsTuneInSearchResults() {
        assertEquals(listOf("s359238", "s44255"), found.choosable.map { it.id }, "each station once, only those with an ID")
        assertEquals("Radio Wien ( Professionell). · MP3 · 128\u00A0kbps", found.choosable[0].details)
        assertEquals("AAC/\u2060MP3", FoundStation(id = "s1", formats = "aac,mp3").details)
        assertEquals(null, FoundStation(id = "s1", name = "x").details)
    }

    @Test
    fun onlyTuneInIdsHaveALogo() {
        assertEquals("s8007", tuneInLogoId("s8007"))
        assertEquals(null, tuneInLogoId("radio886"))
        assertEquals(null, tuneInLogoId("s1/../x"))
        assertEquals(null, tuneInLogoId(null))
    }

    @Test
    fun initialsForStationsWithoutALogo() {
        assertEquals("OH", initials("ORF Hitradio Ö3"))
        assertEquals("R", initials("Radio"))
        assertEquals("♪", initials(" "))
    }

    @Test
    fun readsWhatThePisEventStreamReports() {
        assertEquals(PiChange.Playback, PiChange.of("playback-change", """{"event": "playback-change", "revision": 8}"""))
        assertEquals(PiChange.Rooms, PiChange.of("state-change", """{"revision": 7, "epoch": "f3a8"}"""))
        assertEquals(PiChange.Rooms, PiChange.of(null, """{"revision": 7}"""), "an event without a name is a rooms change")
        assertEquals(null, PiChange.of(null, null), "signs of life are not changes")
    }

    @Test
    fun theBarsStayVisibleAndMove() {
        val levels = (0..300).map { step -> (0..2).map { barLevel(it, step * 0.033f) } }
        assertTrue(levels.flatten().all { it in 0.25f..1f }, "never empty, never higher than the box")
        assertTrue((0..2).all { bar -> levels.map { it[bar] }.toSet().size > 50 }, "each bar moves")
        val steps = levels.zipWithNext { a, b -> (0..2).maxOf { kotlin.math.abs(a[it] - b[it]) } }
        assertTrue(steps.max() < 0.25f, "no jumps between two frames")
    }

    @Test
    fun readsTheFavoritesAndTheirRevisions() {
        val output = playback.outputs[0]
        assertEquals(setOf("tunein:s25744", "tunein:s8007", "radio886"), output.favoriteKeys)
        assertEquals("fc0nf1g", output.snapshot.favorites?.configRevision)
        assertEquals("c0ntr0l", output.snapshot.favorites?.controlRevision)
        assertEquals("url", output.favorites.last().type, "a configured stream, which the app cannot add back")
        assertEquals(false, output.favoritesFull)
        val full = output.copy(snapshot = output.snapshot.copy(
            favorites = Favorites(stations = List(MAX_FAVORITES) { Station(key = "tunein:s$it") }),
        ))
        assertTrue(full.favoritesFull)
    }

    @Test
    fun favoriteEditsNameTheActionsAndKeysOfThePlaybackApi() {
        assertEquals("add_favorite" to "tunein:s8235", FavoriteEdit.Add("s8235", "FM4").let { it.action to it.key })
        assertEquals("remove_favorite" to "radio886", FavoriteEdit.Remove("radio886").let { it.action to it.key })
        assertEquals("move_favorite" to 0, FavoriteEdit.Move("tunein:s8007", 0).let { it.action to it.index })
    }

    @Test
    fun theStarShowsAChangeOnItsWayAtOnce() {
        val output = playback.outputs[0]
        val quiet = RadioUiState(playback = playback)
        assertTrue(quiet.isFavorite(output, "tunein:s8007"))
        assertEquals(false, quiet.isFavorite(output, "tunein:s8235"))
        assertEquals(false, quiet.isFavorite(output, null))
        val changing = quiet.copy(favoriteChanges = mapOf("tunein:s8235" to true, "tunein:s8007" to false))
        assertTrue(changing.isFavorite(output, "tunein:s8235"), "being added")
        assertEquals(false, changing.isFavorite(output, "tunein:s8007"), "being removed")
    }

    @Test
    fun favoritesShowTheArrangedOrderUntilThePiHasIt() {
        val output = playback.outputs[0]
        val names = { state: RadioUiState -> state.favorites(output).map { it.name } }
        val quiet = RadioUiState(playback = playback)
        assertEquals(listOf("Radio 88.6", "ORF Hitradio Ö3", "Radio 88.6 (stream)"), names(quiet))
        val moving = quiet.copy(favoriteOrders = mapOf("musicpi-rc" to listOf("radio886", "tunein:s25744", "tunein:s8007")))
        assertEquals(listOf("Radio 88.6 (stream)", "Radio 88.6", "ORF Hitradio Ö3"), names(moving))
        val partly = quiet.copy(favoriteOrders = mapOf("musicpi-rc" to listOf("tunein:s8007")))
        assertEquals(listOf("ORF Hitradio Ö3", "Radio 88.6", "Radio 88.6 (stream)"), names(partly),
            "favorites the order does not know follow in the Pi's order")
    }
}
