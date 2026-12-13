package com.timpsonlyceum.ludus.home

import androidx.compose.runtime.Composable
import com.timpsonlyceum.ludus.album.Album
import com.timpsonlyceum.ludus.album.albumHintKey
import com.timpsonlyceum.ludus.album.hintDue
import com.timpsonlyceum.ludus.album.hintSeen

// MARK: - What the home bar needs from the Album (Album/AlbumGlyphs.swift, AlbumView.swift)
//
// The Album port owns the album's save; the home bar only asks it three things (is something ready —
// the gold dot; is the "Your villa became an album" welcome due; draw that welcome card). Those go
// through `HomeAlbum`, whose defaults keep the map working on its own: `installAlbum()` sets
//   HomeAlbum.homeBadge   = { Album.homeBadge }
//   HomeAlbum.welcomeDue  = { Album.load().welcome == true }
//   HomeAlbum.clearWelcome = { val s = Album.load(); s.welcome = null; Album.store(s) }
//   HomeAlbum.welcomeCard = { onOpen, onClose -> AlbumWelcomeCard(onOpen, onClose) }
// The bar's pictures (the card fan `AlbumGlyph`, the laurel wreath `LaurelGlyph`) and the one-time
// hint (`AlbumHinted`) are the Album's own, in album/AlbumGlyphs.kt (one copy, as on iOS).

object HomeAlbum {
    /** `Album.homeBadge`: something in the album is ready (a grey card to answer, a tarnished card,
     *  or a stall card the child can afford) — the gold dot on the bar's album corner. */
    var homeBadge: () -> Boolean = { false }
    /** `Album.load().welcome == true`: show "Your villa became an album" once on the map. */
    var welcomeDue: () -> Boolean = { false }
    /** Clears the welcome (`s.welcome = nil`). */
    var clearWelcome: () -> Unit = {}
    /** `AlbumWelcomeCard(onOpen:onClose:)` (full screen, its own dimmer). */
    var welcomeCard: (@Composable (onOpen: () -> Unit, onClose: () -> Unit) -> Unit)? = null

    const val hintKey = albumHintKey
    /** `Album.hintDue`: after the child's first game, until they've opened the album once. */
    val hintDue: Boolean get() = Album.hintDue
    fun hintSeen() = Album.hintSeen()
}
