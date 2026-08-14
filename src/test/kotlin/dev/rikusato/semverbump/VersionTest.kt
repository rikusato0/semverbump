package dev.rikusato.semverbump

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VersionTest {

    @Test
    fun `parses plain versions`() {
        assertEquals(Version(1, 4, 2), Version.parse("1.4.2"))
    }

    @Test
    fun `parses build numbers and pre-releases`() {
        assertEquals(Version(1, 4, 2, build = 37), Version.parse("1.4.2+37"))
        assertEquals(Version(1, 4, 0, preRelease = "beta.3"), Version.parse("1.4.0-beta.3"))
        assertEquals(Version(1, 4, 0, "rc.1", 9), Version.parse("1.4.0-rc.1+9"))
    }

    @Test
    fun `round-trips through toString`() {
        for (text in listOf("0.0.1", "1.4.2+37", "1.4.0-beta.3", "2.0.0-rc.1+9")) {
            assertEquals(text, Version.parse(text).toString())
        }
    }

    @Test
    fun `rejects malformed input`() {
        for (bad in listOf("1.4", "v1.4.2", "1.4.2.3", "", "1.4.2+", "1.4.2+abc")) {
            assertFailsWith<IllegalArgumentException>("should reject '$bad'") { Version.parse(bad) }
        }
    }

    @Test
    fun `major bump resets minor and patch`() {
        assertEquals(Version(2, 0, 0), Version.parse("1.4.2").bump(Part.MAJOR))
    }

    @Test
    fun `minor bump resets patch only`() {
        assertEquals(Version(1, 5, 0), Version.parse("1.4.2").bump(Part.MINOR))
    }

    @Test
    fun `patch bump advances patch`() {
        assertEquals(Version(1, 4, 3), Version.parse("1.4.2").bump(Part.PATCH))
    }

    @Test
    fun `build number never resets on a version bump`() {
        // App stores reject a build number lower than one already uploaded, even
        // under a new version name — so it climbs on every kind of bump.
        assertEquals("2.0.0+38", Version.parse("1.4.2+37").bump(Part.MAJOR).toString())
        assertEquals("1.5.0+38", Version.parse("1.4.2+37").bump(Part.MINOR).toString())
        assertEquals("1.4.3+38", Version.parse("1.4.2+37").bump(Part.PATCH).toString())
    }

    @Test
    fun `build bump touches only the build number`() {
        assertEquals("1.4.2+38", Version.parse("1.4.2+37").bump(Part.BUILD).toString())
    }

    @Test
    fun `build bump starts at one when there is no build number`() {
        assertEquals("1.4.2+1", Version.parse("1.4.2").bump(Part.BUILD).toString())
    }

    @Test
    fun `a version without a build number does not grow one`() {
        assertEquals("1.4.3", Version.parse("1.4.2").bump(Part.PATCH).toString())
    }

    @Test
    fun `patch bump resolves a pre-release rather than advancing it`() {
        // 1.4.0-beta.3 was staging 1.4.0; shipping it means 1.4.0, not 1.4.1.
        assertEquals("1.4.0", Version.parse("1.4.0-beta.3").bump(Part.PATCH).toString())
    }

    @Test
    fun `major and minor bumps drop the pre-release`() {
        assertEquals("2.0.0", Version.parse("1.4.0-beta.3").bump(Part.MAJOR).toString())
        assertEquals("1.5.0", Version.parse("1.4.0-beta.3").bump(Part.MINOR).toString())
    }

    @Test
    fun `part names are case-insensitive`() {
        assertEquals(Part.PATCH, Part.from("patch"))
        assertEquals(Part.PATCH, Part.from("PATCH"))
        assertFailsWith<IllegalArgumentException> { Part.from("pacth") }
    }
}
