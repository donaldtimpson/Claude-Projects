package com.timpsonlyceum.lyceum.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * The pure half of [ContentStore] — no Android, no I/O — so the decisions about what
 * to download and what to trust can be unit-tested on the JVM.
 */
internal object ContentPlan {

    /** The server's content manifest (edu-web app/api/mobile/v1/content). */
    @Serializable
    data class Manifest(val packs: List<Pack> = emptyList(), val flags: List<Flag> = emptyList())

    @Serializable
    data class Pack(val name: String, val file: String, val version: String, val url: String, val bytes: Long = 0)

    @Serializable
    data class Flag(val name: String, val version: String, val url: String, val bytes: Long = 0)

    /**
     * One downloadable file: a pack or a flag image. [file] is where it is saved (relative to
     * the content directory) and [asset] the copy shipped in the app — both taken from this
     * app's own table, never from the server, so a manifest can't aim a write anywhere else.
     */
    data class Entry(val key: String, val file: String, val version: String, val url: String, val asset: String)

    /** The local name each pack is cached under, and the bundled asset it replaces. */
    val bundledAssets: Map<String, String> = mapOf(
        "grammar-lessons" to "drills/lessons.json",
        "grammar-practice" to "drills/grammar.json",
        "geo-capitals" to "drills/capitals.json",
        "geo-us-states" to "drills/us-states.json",
        "geo-world" to "drills/world-countries.json",
    )

    /** Every file the manifest offers that this app knows how to use. Unknown packs are ignored. */
    fun entries(m: Manifest): List<Entry> =
        m.packs.mapNotNull { p ->
            val asset = bundledAssets[p.name] ?: return@mapNotNull null
            Entry("pack:${p.name}", asset.substringAfterLast('/'), p.version, p.url, asset)
        } +
            m.flags.filter { flagName(it.name) }
                .map { Entry("flag:${it.name}", "flags/${it.name}", it.version, it.url, "drills/flags/${it.name}") }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Whether downloaded bytes may be kept: they must hash to the version the manifest
     * promised (so a version is never recorded for other bytes), and look right — a flag a
     * PNG, a pack a JSON object, a grammar pack one with at least one drill.
     */
    fun accept(e: Entry, bytes: ByteArray): Boolean {
        if (version(bytes) != e.version) return false
        if (e.key.startsWith("flag:")) return looksLikePng(bytes)
        return runCatching {
            val root = json.parseToJsonElement(bytes.decodeToString()) as JsonObject
            val isGrammar = e.key.startsWith("pack:grammar-")
            if (isGrammar) (root["drills"] as JsonArray).isNotEmpty() else true
        }.getOrDefault(false)
    }

    /**
     * The first source whose text parses to something usable — the downloaded copy, then
     * the bundled one — so a bad download falls back instead of emptying a catalogue.
     * A source returning null, a parse returning null, and an exception all mean "next".
     */
    fun <T> firstUsable(sources: List<() -> String?>, parse: (String) -> T?): T? {
        for (source in sources) {
            val parsed = runCatching { source()?.let(parse) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    /**
     * The 15-minute throttle on content checks. Only a check that actually reached the
     * server counts, so an offline launch doesn't hold off the next one once online.
     */
    class CheckClock(private val throttleMs: Long) {
        private var lastSuccess = 0L
        fun due(now: Long, force: Boolean = false): Boolean =
            force || lastSuccess == 0L || now - lastSuccess >= throttleMs
        fun succeeded(now: Long) { lastSuccess = now }
    }

    /** What to fetch, and which downloaded copies to delete because the bundled copy is current. */
    data class Plan(val download: List<Entry>, val dropCached: List<Entry>)

    /**
     * Compares the server's versions with what the device has. An entry is current if
     * its recorded version matches and the file is there, or — with nothing downloaded —
     * if the copy shipped in the app already has the server's version ([bundled]; known
     * for flags, whose hash is of the raw bytes). When the bundled copy is current, any
     * older download is dropped so it can't shadow the newer bundled file.
     */
    fun plan(
        entries: List<Entry>,
        local: Map<String, String>,
        exists: (String) -> Boolean,
        bundled: (Entry) -> String?,
    ): Plan {
        val download = mutableListOf<Entry>()
        val drop = mutableListOf<Entry>()
        for (e in entries) {
            val have = exists(e.file)
            when {
                local[e.key] == e.version && have -> Unit
                bundled(e) == e.version -> if (have || e.key in local) drop += e
                else -> download += e
            }
        }
        return Plan(download, drop)
    }

    /** The server's version scheme: the first 16 hex digits of the SHA-256 of the bytes. */
    fun version(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }.take(16)

    private val FLAG_NAME = Regex("^[a-z0-9-]+\\.png$")

    /** A flag file name from the server: lower-case letters, digits, hyphens, ".png" (as on iOS). */
    fun flagName(name: String): Boolean = FLAG_NAME.matches(name)

    /** A file name from the server is used only if it can't escape the content directory. */
    fun safeName(name: String): Boolean =
        name.isNotEmpty() && !name.contains('/') && !name.contains('\\') && name != "." && name != ".."

    private val PNG_MAGIC = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    /** A downloaded flag is kept only if it really is a PNG. */
    fun looksLikePng(bytes: ByteArray): Boolean =
        bytes.size > PNG_MAGIC.size && PNG_MAGIC.indices.all { bytes[it] == PNG_MAGIC[it] }
}
