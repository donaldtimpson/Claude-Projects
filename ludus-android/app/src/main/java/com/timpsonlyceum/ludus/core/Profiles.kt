package com.timpsonlyceum.ludus.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

// MARK: - Players on a shared tablet (Profiles.swift — the data model; the picker UI is ported
// with Home). Each child has their own save — coins, laurels, levels, best scores, album.
//
// The FIRST player keeps `LudusDefaults.standard` (where every save lived before profiles existed),
// so nothing needs migrating. Every later player gets their own file ("ludus.profile.<id>").
// Device-wide settings (sound) stay in `.standard`. All game state goes through
// `LudusStore.defaults`; never read `LudusDefaults.standard` for it.
//
// DEBUG: LUDUS_DEMO_PLAYERS=n swaps the whole store for a throwaway sandbox seeded with n demo
// players; LUDUS_DEMO_BANK=n gives the sandbox's first save a bank; LUDUS_SCREEN=players opens the
// picker; LUDUS_REASK_AFTER=s sets the seconds away before "Who's playing?" is asked again.

@Serializable
data class LudusProfile(
    val id: String,
    val name: String,
    val emblem: Int,   // index into `LudusProfiles.emblems`
    val wax: Int,      // index into `LudusProfiles.waxes`
)

/** `LudusProfiles.shared` in Swift: one object here (`LudusProfiles.shared` also works). Its
 *  fields are Compose state, so screens reading them recompose when the player changes. */
object LudusProfiles {
    val shared: LudusProfiles get() = this

    /** The id whose save is `.standard` (the pre-profiles player). */
    const val firstID = "main"
    // Append only: profiles store indices.
    val emblems = listOf("🦁", "🦅", "🐺", "🐬", "🦉", "🐎", "🐘", "🦊", "🐢", "🐝", "🐙", "🐉")
    val waxes = listOf(0xb3262d, 0x2f6fb0, 0x3f8a4a, 0x7b3fa0, 0xc9822b, 0x2a8c8c, 0xa63a6a, 0x6b4a2e)
    const val maxNameLength = 12

    private const val listKey = "ludus_profiles"
    private const val currentKey = "ludus_current_profile"
    private val json = Json { ignoreUnknownKeys = true }

    var all: List<LudusProfile> by mutableStateOf(emptyList())
        private set
    var currentID: String by mutableStateOf(firstID)
        private set
    /** Set to show the "Who's playing?" picker (launch with 2+ players, or "Switch player"). */
    var showPicker: Boolean by mutableStateOf(false)
    /** The picker can't be closed without choosing (launch with 2+ players, or after the current
     *  player was erased). Opening it via "Switch player" leaves this false. */
    var mustPick: Boolean by mutableStateOf(false)
        private set
    /** Bumped to rebuild the whole app tree before re-asking. */
    var session: Int by mutableStateOf(0)
        private set

    private var started = false
    private var leftAt: Double? = null

    /** Where the player list lives — and player one's save. `.standard`, except in a DEBUG sandbox. */
    val root: LudusDefaults by lazy { if (sandboxed) LudusDefaults("ludus.demo") else LudusDefaults.standard }
    val sandboxed: Boolean get() = LudusDebug.has("LUDUS_DEMO_PLAYERS")

    fun suiteName(id: String) = (if (sandboxed) "ludus.demo." else "") + "ludus.profile.$id"

    /** The save for `id`. */
    fun defaults(id: String): LudusDefaults = if (id == firstID) root else LudusDefaults(suiteName(id))

    /** Picks the player's save before any screen reads it (MainActivity, after the debug hooks). */
    fun start() {
        if (started) return
        started = true
        seedDemo()
        val d = root
        d.string(listKey)?.let { s ->
            runCatching { json.decodeFromString<List<LudusProfile>>(s) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { all = it }
        }
        currentID = d.string(currentKey) ?: firstID
        if (all.none { it.id == currentID }) currentID = all.firstOrNull()?.id ?: firstID
        LudusStore.defaults = defaults(currentID)
        // More than one child on this device: ask who's playing at every launch.
        showPicker = all.size > 1
        // A debug hook straight into a game / screen / world skips the launch question.
        if (listOf("LUDUS_GAME", "LUDUS_SCREEN", "LUDUS_WORLD").any { LudusDebug.has(it) }) showPicker = false
        mustPick = showPicker
        if (LudusDebug.env("LUDUS_SCREEN") == "players") { showPicker = true; mustPick = false }
    }

    val current: LudusProfile? get() = all.firstOrNull { it.id == currentID }

    // MARK: Re-asking on return

    val reaskAfter: Double get() = LudusDebug.double("LUDUS_REASK_AFTER") ?: (10 * 60.0)

    /** The activity came to the foreground (true) or left it (false). Closes a paused run (so what
     *  it earned lands in the right save) and re-asks after `reaskAfter` with 2+ players. */
    fun sceneChanged(active: Boolean, closeLiveRun: () -> Unit) {
        if (!active) {
            if (leftAt == null) leftAt = Main.now()
            return
        }
        val t = leftAt
        leftAt = null
        if (t == null || Main.now() - t < reaskAfter || all.size <= 1 || showPicker) return
        closeLiveRun()
        session += 1
        mustPick = true
        Main.after(0.3) { showPicker = true }
    }

    fun select(id: String) {
        if (all.none { it.id == id }) return
        setCurrent(id)
        mustPick = false
        showPicker = false
    }

    /** Adds a player. The very first one named takes over the existing (pre-profiles) save. */
    fun add(name: String, emblem: Int, wax: Int): LudusProfile {
        val id = if (all.isEmpty()) firstID else UUID.randomUUID().toString().uppercase()
        val p = LudusProfile(id, clean(name), emblem, wax)
        // A brand-new player starts on today's economy (nothing to migrate).
        if (id != firstID) defaults(id).set(AlbumRuns.versionKey, AlbumRuns.economyVersion)
        all = all + p; save()
        setCurrent(id)
        return p
    }

    fun update(p: LudusProfile) {
        val i = all.indexOfFirst { it.id == p.id }
        if (i < 0) return
        all = all.toMutableList().also { it[i] = p.copy(name = clean(p.name)) }
        save()
    }

    /** Removes a player and erases their save (never the last player). */
    fun remove(id: String) {
        val i = all.indexOfFirst { it.id == id }
        if (all.size <= 1 || i < 0) return
        val d = defaults(id)
        val keep = setOf(listKey, currentKey, LudusSettings.soundKey, "ludus_grownup_pin", "ludus_reset_pin")
        for (k in d.keys) {
            if (k.startsWith("ludus_") && k !in keep && !k.startsWith("ludus_family_") && !k.startsWith("ludus_pin_")) d.remove(k)
        }
        if (id != firstID) LudusDefaults(suiteName(id)).clear()
        all = all.toMutableList().also { it.removeAt(i) }
        save()
        if (currentID == id) {
            setCurrent(all[0].id)
            mustPick = true
        }
    }

    /** Trimmed, single-spaced, at most `maxNameLength` characters. */
    fun clean(s: String): String = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ").take(maxNameLength)

    private fun setCurrent(id: String) {
        currentID = id
        root.set(currentKey, id)
        LudusStore.defaults = defaults(id)
    }

    private fun save() = root.set(listKey, json.encodeToString(all))

    /**
     * Proves the saves are separate (Profiles.swift `selfTest`). Runs only in the sandbox, on a fresh
     * one (LUDUS_DEMO_PLAYERS=0) whose pre-profiles save holds LUDUS_DEMO_BANK. Returns the failures
     * (empty = pass). Shown by `ProfileSelfTestView` (LUDUS_PROFILE_SELFTEST=1).
     */
    fun selfTest(): List<String> {
        val fails = mutableListOf<String>()
        fun check(ok: Boolean, what: String) { if (!ok) fails.add(what) }
        if (!sandboxed || all.isNotEmpty()) return listOf("needs LUDUS_DEMO_PLAYERS=0")
        val preBank = LudusStore.denarii
        check(preBank > 0, "pre-existing bank seeded (LUDUS_DEMO_BANK)")

        val one = add("  Prima   Ludens ", 0, 0)
        check(one.id == firstID, "player one takes the pre-profiles save")
        check(one.name == "Prima Ludens", "name cleaned")
        check(LudusStore.denarii == preBank, "player one still has the pre-existing bank")
        LudusProgress.record(3, "ballista")
        com.timpsonlyceum.ludus.album.Album.store(com.timpsonlyceum.ludus.album.AlbumSave(
            cards = mapOf("num_i" to com.timpsonlyceum.ludus.album.CardState(got = Main.wallMillis() / 1000.0))))

        val two = add("Secunda", 1, 1)
        select(two.id)
        check(LudusStore.defaults !== root, "player two has a separate store")
        check(LudusStore.denarii == 0, "player two starts with an empty bank (got ${LudusStore.denarii})")
        check(LudusProgress.maxLevel("ballista") == 0 && com.timpsonlyceum.ludus.album.Album.load().cards.isEmpty(), "player two starts fresh")
        LudusStore.award(50)
        check(LudusStore.denarii == 50, "award lands in player two's bank")

        select(one.id)
        check(LudusStore.denarii == preBank, "player one's bank untouched by player two's award")
        check(LudusProgress.maxLevel("ballista") == 3, "player one's level survives")
        LudusStore.award(5)
        select(two.id)
        check(LudusStore.denarii == 50, "player two's bank untouched by player one's award")

        remove(two.id)
        check(all.size == 1 && currentID == one.id, "erasing the current player falls back to player one")
        check(LudusDefaults(suiteName(two.id)).integer(LudusStore.denariiKey) == 0, "erased player's save is gone")
        check(LudusStore.denarii == preBank + 5, "player one's save survives erasing player two")
        remove(one.id)
        check(all.size == 1, "the last player can't be erased")
        select(one.id)
        return fails
    }

    /** Wipes the sandbox and seeds it (DEBUG `LUDUS_DEMO_PLAYERS=n`). */
    private fun seedDemo() {
        if (!sandboxed) return
        val n = LudusDebug.int("LUDUS_DEMO_PLAYERS") ?: return
        val d = root
        d.string(listKey)?.let { s ->
            runCatching { json.decodeFromString<List<LudusProfile>>(s) }.getOrNull()?.forEach {
                if (it.id != firstID) LudusDefaults(suiteName(it.id)).clear()
            }
        }
        d.clear()
        LudusDebug.int("LUDUS_DEMO_BANK")?.let { d.set(LudusStore.denariiKey, it) }
        val names = listOf("Marcus", "Julia", "Tiberius", "Livia", "Octavia", "Gaius", "Claudia", "Felix")
        val demo = (0 until minOf(n, names.size)).map { i ->
            LudusProfile(if (i == 0) firstID else "demo$i", names[i], (i * 5) % emblems.size, i % waxes.size)
        }
        if (demo.isNotEmpty()) d.set(listKey, json.encodeToString(demo))
    }
}
