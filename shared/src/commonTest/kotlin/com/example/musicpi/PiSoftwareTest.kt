package com.example.musicpi

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PiSoftwareTest {
    private val json = Json { ignoreUnknownKeys = true }

    // A trimmed answer of the dev Pi's GET /api/status/updates on 2026-12-12: a development build, up to date.
    private val developmentUpToDate = """
        {"api_version": 1, "state": "up_to_date", "channel": "dev",
         "installed": {"image": "itcornernet/mpdrussoundpi-web", "revision": "e01d651",
                       "version": "dev-e01d651e1bd21002f63dc88df948c40abbb5fe9c"},
         "build": {"built_at": "2026-12-08T17:20:35Z", "revision": "e01d651e1bd21002f63dc88df948c40abbb5fe9c"},
         "result": {"state": "up_to_date", "available": {"revision": "e01d651",
                    "version": "dev-e01d651e1bd21002f63dc88df948c40abbb5fe9c"}}}
    """

    private val releaseWithUpdate = """
        {"state": "update_available", "installed": {"version": "1.0.0-rc.4", "revision": "a1b2c3d"},
         "result": {"available": {"version": "1.0.0", "revision": "f00ba12"}}}
    """

    private fun check(answer: String) = json.decodeFromString<UpdateCheck>(answer)

    @Test
    fun aDevelopmentBuildIsNamedByItsCommit() {
        val software = PiSoftware.of(check(developmentUpToDate), UpdateOperation(configured = true, phase = "succeeded"))
        assertEquals(PiSoftware(PiVersion.Development("e01d651"), update = null, updating = false), software)
    }

    @Test
    fun aNewerReleaseIsAnUpdate() {
        val software = PiSoftware.of(check(releaseWithUpdate), null)
        assertEquals(PiVersion.Release("1.0.0-rc.4"), software?.version)
        assertEquals(PiVersion.Release("1.0.0"), software?.update)
        assertEquals("1.0.0", software?.update?.key)
    }

    @Test
    fun aLocalBuildIsNamedByItsRevision() {
        // Not published, so the Pi cannot check it: no installed version, only the running build.
        val local = check("""{"state": "unsupported", "installed": null, "build": {"revision": "0123456789abcdef"}}""")
        assertEquals(PiVersion.Local("0123456"), PiSoftware.of(local, null)?.version)
    }

    @Test
    fun anInstallingUpdateIsShown() {
        assertTrue(PiSoftware.of(check(releaseWithUpdate), UpdateOperation(true, "running"))!!.updating)
        assertTrue(PiSoftware.of(null, UpdateOperation(true, "restoring"))!!.updating)
    }

    @Test
    fun aPiThatTellsNothingShowsNothing() {
        assertNull(PiSoftware.of(null, null), "an older Pi without these pages")
        assertNull(PiSoftware.of(check("""{"state": "disabled"}"""), UpdateOperation(false, "idle")))
    }
}
