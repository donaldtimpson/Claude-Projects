package com.timpson.sounditout.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.util.UUID

// Port of the persistence shell of DrawStudio.swift (SavedDrawing + DrawingStore).
// The studio itself (DrawArt rendering, GuidedDrawView, FreeDrawView, DrawHub,
// GalleryView) is ported separately — see README.

/** A point in unit space (0–1 square). Swift: CGPoint. */
@Serializable
data class Pt(val x: Float, val y: Float)

@Serializable
data class SavedDrawing(
    val id: String = UUID.randomUUID().toString().uppercase(),
    val picture: String? = null,           // null = a blank-page drawing
    /** Epoch milliseconds (Swift: Date). */
    val date: Long = System.currentTimeMillis(),
    val lines: List<Line> = emptyList(),
    val fills: Map<Int, Long> = emptyMap(),  // part index → colour
    val stickers: List<Placed> = emptyList(),
    /** Choose-your-own picks: part index → option. Optional so older saves still load. */
    val choices: Map<Int, Int>? = null,
) {
    @Serializable
    data class Line(
        val colour: Long,
        val width: Float,          // in unit space
        val points: List<Pt>,      // unit space (0–1 square)
        val part: Int? = null,     // a traced part's outline; null = a scribble
        val inside: Int? = null,   // a scribble drawn inside this (closed) part
    )

    @Serializable
    data class Placed(val emoji: String, val at: Pt, val size: Float)
}

/** Every drawing a child has kept, per profile, as JSON in the app's files dir. */
class DrawingStore {
    var drawings: List<SavedDrawing> by mutableStateOf(emptyList()); private set
    private var profile: String? = null
    /** Set by SoundItOutApp (context.filesDir). Null in JVM tests: nothing is persisted. */
    var dir: File? = null

    fun load(id: String?) {
        if (id == profile && drawings.isNotEmpty()) return
        profile = id
        drawings = file(id)?.takeIf { it.exists() }?.let { f ->
            runCatching { ReadingContent.json.decodeFromString(ListSerializer(SavedDrawing.serializer()), f.readText()) }.getOrNull()
        } ?: emptyList()
    }

    fun keep(d: SavedDrawing) {
        val list = drawings.filter { it.id != d.id }.toMutableList()
        list.add(0, d)
        drawings = if (list.size > LIMIT) list.take(LIMIT) else list
        save()
    }

    fun remove(d: SavedDrawing) { drawings = drawings.filter { it.id != d.id }; save() }

    fun removeAll(id: String?) {
        file(id)?.delete()
        if (id == profile) drawings = emptyList()
    }

    private fun save() {
        val f = file(profile) ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(ReadingContent.json.encodeToString(ListSerializer(SavedDrawing.serializer()), drawings))
            tmp.renameTo(f)   // atomic, as Data.write(options: .atomic)
        }
    }

    private fun file(id: String?): File? = dir?.let { File(it, "drawings-${id ?: "default"}.json") }

    companion object {
        val shared = DrawingStore()
        const val LIMIT = 120
    }
}
