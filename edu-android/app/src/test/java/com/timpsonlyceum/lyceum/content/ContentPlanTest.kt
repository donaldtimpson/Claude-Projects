package com.timpsonlyceum.lyceum.content

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentPlanTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val lessonsBody = """{"drills":[{"slug":"lesson-01","items":[]}]}""".toByteArray()
    private val worldBody = """{"viewBox":[0,0,1,1],"countries":[]}""".toByteArray()
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)

    private val manifest = json.decodeFromString(
        ContentPlan.Manifest.serializer(),
        """
        {"packs":[
          {"name":"grammar-lessons","file":"lessons.json","version":"${ContentPlan.version(lessonsBody)}","bytes":10,"url":"/api/mobile/v1/content/grammar-lessons"},
          {"name":"geo-world","file":"versions.json","version":"${ContentPlan.version(worldBody)}","bytes":10,"url":"/api/mobile/v1/content/geo-world"},
          {"name":"something-new","file":"new.json","version":"ccc","bytes":1,"url":"/api/mobile/v1/content/something-new"}
        ],
        "flags":[
          {"name":"us-ca.png","version":"${ContentPlan.version(png)}","bytes":5,"url":"/api/mobile/v1/asset/flags/us-ca.png"},
          {"name":"../us-tx.png","version":"f2","bytes":5,"url":"/api/mobile/v1/asset/flags/us-tx.png"}
        ],
        "extra":true}
        """,
    )
    private val entries = ContentPlan.entries(manifest)
    private fun entry(key: String) = entries.first { it.key == key }
    private val noBundle: (ContentPlan.Entry) -> String? = { null }

    @Test fun keepsOnlyKnownPacksAndSafeFlags() {
        assertEquals(listOf("pack:grammar-lessons", "pack:geo-world", "flag:us-ca.png"), entries.map { it.key })
        assertEquals("/api/mobile/v1/asset/flags/us-ca.png", entry("flag:us-ca.png").url)
        assertEquals("flags/us-ca.png", entry("flag:us-ca.png").file)
        assertEquals("drills/flags/us-ca.png", entry("flag:us-ca.png").asset)
    }

    @Test fun packsAreSavedUnderTheAppsOwnNamesNotTheManifests() {
        // The manifest says "versions.json" for geo-world: it must not be able to overwrite it.
        assertEquals("world-countries.json", entry("pack:geo-world").file)
        assertEquals("drills/world-countries.json", entry("pack:geo-world").asset)
        assertFalse(entries.any { it.file == "versions.json" })
    }

    @Test fun firstRunDownloadsEverythingTheBundleDoesNotMatch() {
        val plan = ContentPlan.plan(entries, emptyMap(), { false }, noBundle)
        assertEquals(3, plan.download.size)
        assertTrue(plan.dropCached.isEmpty())
    }

    @Test fun anUpToDateInstallDownloadsNothing() {
        // Bundled packs and flags hash to the server's versions: nothing to fetch.
        val plan = ContentPlan.plan(entries, emptyMap(), { false }) { it.version }
        assertTrue(plan.download.isEmpty())
        assertTrue(plan.dropCached.isEmpty())
    }

    @Test fun onlyWhatDiffersFromTheBundleDownloads() {
        val plan = ContentPlan.plan(entries, emptyMap(), { false }) { if (it.key == "flag:us-ca.png") it.version else "older" }
        assertEquals(listOf("pack:grammar-lessons", "pack:geo-world"), plan.download.map { it.key })
    }

    @Test fun unchangedVersionsWithFilesPresentDownloadNothing() {
        val local = entries.associate { it.key to it.version }
        val plan = ContentPlan.plan(entries, local, { true }, noBundle)
        assertTrue(plan.download.isEmpty() && plan.dropCached.isEmpty())
    }

    @Test fun changedVersionOrMissingFileIsStale() {
        val local = entries.associate { it.key to it.version } + ("pack:grammar-lessons" to "old")
        val plan = ContentPlan.plan(entries, local, { it != "flags/us-ca.png" }, noBundle)
        assertEquals(listOf("pack:grammar-lessons", "flag:us-ca.png"), plan.download.map { it.key })
    }

    @Test fun anOlderDownloadIsDroppedWhenTheBundleIsCurrent() {
        // Packs too: a download from an earlier build must not shadow a newer bundled pack.
        val local = mapOf("flag:us-ca.png" to "f0", "pack:grammar-lessons" to "old")
        val plan = ContentPlan.plan(entries, local, { it == "flags/us-ca.png" || it == "lessons.json" }) { it.version }
        assertEquals(listOf("pack:grammar-lessons", "flag:us-ca.png"), plan.dropCached.map { it.key })
        assertTrue(plan.download.isEmpty())
    }

    @Test fun acceptsOnlyBytesThatHashToThePromisedVersion() {
        assertTrue(ContentPlan.accept(entry("pack:grammar-lessons"), lessonsBody))
        assertTrue(ContentPlan.accept(entry("flag:us-ca.png"), png))
        // Right shape, wrong bytes: rejected, so no version is ever recorded for them.
        assertFalse(ContentPlan.accept(entry("pack:grammar-lessons"), """{"drills":[{"slug":"x"}]}""".toByteArray()))
        assertFalse(ContentPlan.accept(entry("flag:us-ca.png"), png + 0))
    }

    @Test fun rejectsTheWrongShapeEvenWhenTheHashMatches() {
        val html = "<html>429</html>".toByteArray()
        val e = entry("flag:us-ca.png").copy(version = ContentPlan.version(html))
        assertFalse(ContentPlan.accept(e, html))
        val emptyBank = """{"drills":[]}""".toByteArray()
        assertFalse(ContentPlan.accept(entry("pack:grammar-lessons").copy(version = ContentPlan.version(emptyBank)), emptyBank))
    }

    @Test fun aBadDownloadFallsBackToTheBundledCopy() {
        val parse: (String) -> List<String>? = { text ->
            json.decodeFromString<Map<String, List<String>>>(text)["drills"]?.ifEmpty { null }
        }
        // Unparseable download → bundled.
        assertEquals(listOf("a"), ContentPlan.firstUsable(listOf({ "not json" }, { """{"drills":["a"]}""" }), parse))
        // Parses but yields nothing → bundled.
        assertEquals(listOf("a"), ContentPlan.firstUsable(listOf({ """{"drills":[]}""" }, { """{"drills":["a"]}""" }), parse))
        // No download at all → bundled.
        assertEquals(listOf("a"), ContentPlan.firstUsable(listOf({ null }, { """{"drills":["a"]}""" }), parse))
        // A good download wins.
        assertEquals(listOf("d"), ContentPlan.firstUsable(listOf({ """{"drills":["d"]}""" }, { """{"drills":["a"]}""" }), parse))
        // A source that throws is skipped.
        assertEquals(listOf("a"), ContentPlan.firstUsable(listOf({ error("io") }, { """{"drills":["a"]}""" }), parse))
        assertNull(ContentPlan.firstUsable(listOf({ "x" }), parse))
    }

    @Test fun onlyAChecksThatReachedTheServerStartsTheThrottle() {
        val clock = ContentPlan.CheckClock(throttleMs = 1000)
        assertTrue(clock.due(now = 10))
        // An offline launch fails before succeeded(): the next attempt, moments later, still checks.
        assertTrue(clock.due(now = 20))
        clock.succeeded(now = 20)
        assertFalse(clock.due(now = 500))
        assertTrue(clock.due(now = 500, force = true))
        assertTrue(clock.due(now = 1020))
    }

    @Test fun everyPackMapsToABundledAsset() {
        assertEquals(
            setOf("grammar-lessons", "grammar-practice", "geo-capitals", "geo-us-states", "geo-world"),
            ContentPlan.bundledAssets.keys,
        )
    }

    @Test fun versionMatchesTheServerScheme() {
        // sha256("hello") = 2cf24dba5fb0a30e…
        assertEquals("2cf24dba5fb0a30e", ContentPlan.version("hello".toByteArray()))
    }

    @Test fun pngCheck() {
        assertTrue(ContentPlan.looksLikePng(png))
        assertFalse(ContentPlan.looksLikePng("<html>404</html>".toByteArray()))
        assertFalse(ContentPlan.looksLikePng(ByteArray(0)))
    }

    @Test fun flagNamesMatchTheIosRule() {
        assertTrue(ContentPlan.flagName("us-ca.png"))
        assertFalse(ContentPlan.flagName("US-CA.png"))
        assertFalse(ContentPlan.flagName("us ca.png"))
        assertFalse(ContentPlan.flagName("../us-ca.png"))
        assertFalse(ContentPlan.flagName("us-ca.PNG"))
        assertFalse(ContentPlan.flagName(".png"))
    }

    @Test fun unsafeNames() {
        assertFalse(ContentPlan.safeName("../x.json"))
        assertFalse(ContentPlan.safeName("a/b.json"))
        assertFalse(ContentPlan.safeName(""))
        assertTrue(ContentPlan.safeName("us-ca.png"))
    }
}
