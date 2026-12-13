package com.timpson.sounditout.core

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.util.UUID

// Port of Profiles.swift.
// Several children, one phone. No password, no email, nothing to remember: a
// three-year-old signs in by pointing at their own face. That is the only
// authentication a pre-reader can perform, and it is all this needs — the app
// stores nothing worth protecting and sends nothing anywhere.
@Serializable
data class Profile(
    /** Upper-case UUID string, as Swift's uuidString. */
    val id: String = newId(),
    val name: String,
    val face: String,            // an emoji the child picks and recognises
    val colour: Long,            // their colour, so the picker is readable pre-literacy
    /** The theme this child last chose. Worlds are earned per child (see
     *  Progress.worlds), so the place they play in should be theirs too — switch to
     *  their card and their world comes back with it. Null = "no choice yet"
     *  (→ classroom). */
    val world: String? = null,
) {
    companion object { fun newId(): String = UUID.randomUUID().toString().uppercase() }
}

class Profiles(private val store: KeyValueStore) {
    var all: List<Profile> by mutableStateOf(emptyList()); private set
    var currentID: String? by mutableStateOf(null); private set

    val current: Profile? by derivedStateOf { all.firstOrNull { it.id == currentID } }

    init {
        store.getString(KEY)?.let {
            runCatching { ReadingContent.json.decodeFromString(ListSerializer(Profile.serializer()), it) }
                .getOrNull()?.let { list -> all = list }
        }
        store.getString(CURRENT_KEY)?.let { currentID = it }
        if (currentID == null) currentID = all.firstOrNull()?.id
        // A first run should just work. One child is the common case, so a default
        // player is made silently rather than gating a three-year-old behind a
        // setup screen; the picker only matters once there is a second child.
        if (all.isEmpty()) {
            val p = Profile(name = "Me", face = faces.dealtElement("profile.face")!!, colour = colours.dealtElement("profile.colour")!!)
            all = listOf(p); currentID = p.id; save()
        }
    }

    private fun save() {
        store.putString(KEY, ReadingContent.json.encodeToString(ListSerializer(Profile.serializer()), all))
        store.putString(CURRENT_KEY, currentID)
    }

    fun add(name: String, face: String, colour: Long): Profile {
        val p = Profile(name = name, face = face, colour = colour)
        all = all + p; currentID = p.id; save(); return p
    }

    fun select(p: Profile) { currentID = p.id; save() }

    fun remove(p: Profile) {
        all = all.filter { it.id != p.id }
        DrawingStore.shared.removeAll(p.id)
        if (currentID == p.id) currentID = all.firstOrNull()?.id
        save()
    }

    /** Edit a card's look in one call — the editor changes name, face and colour
     *  together, so there is no reason to poke at them one at a time. */
    fun update(p: Profile, name: String, face: String, colour: Long) {
        if (all.none { it.id == p.id }) return
        all = all.map { if (it.id == p.id) it.copy(name = name, face = face, colour = colour) else it }
        save()
    }

    /** Remember the world the current child is playing in, so it returns with them. */
    fun setWorld(id: String) {
        if (all.none { it.id == currentID }) return
        all = all.map { if (it.id == currentID) it.copy(world = id) else it }
        save()
    }

    companion object {
        const val KEY = "sound-it-out.profiles.v1"
        const val CURRENT_KEY = "sound-it-out.profile.current"

        // A wide, cheerful set — picking a face is half the fun, so give real choice.
        val faces = listOf(
            "🦊", "🐻", "🐼", "🐨", "🦁", "🐯", "🐸", "🐵", "🐰", "🐶", "🐱", "🦄",
            "🐴", "🐮", "🐷", "🐧", "🐥", "🦉", "🐢", "🐝", "🦋", "🐬", "🐙", "🦖",
        )
        val colours: List<Long> = listOf(
            0xE0724E, 0x4E8FBF, 0x6FA368, 0xC77CB0,
            0xC98A3E, 0x7A5EA8, 0x3E8FA8, 0xD9646E,
            0x4CA6A0, 0x8E7CC3, 0x5B8C5A, 0xD98CA0,
        )
    }
}
