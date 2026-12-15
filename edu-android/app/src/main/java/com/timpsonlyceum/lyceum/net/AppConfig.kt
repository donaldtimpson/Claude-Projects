package com.timpsonlyceum.lyceum.net

/**
 * Single source of truth for the backend base URL, shared by [ApiClient] (which
 * appends /api/mobile/v1) and by screens that load site pages and images.
 *
 * The iOS app keys off the simulator and points at the Mac's dev server; here we
 * default to production instead, because it works from an emulator, a physical
 * device, and CI alike with no LAN address to keep in sync. Point [override] at
 * http://10.0.2.2:3000 to reach `npm run dev` on the host from an emulator.
 */
object AppConfig {
    var override: String? = null

    val baseUrl: String
        get() = override ?: "https://timpson-lyceum.vercel.app"

    /**
     * The production site's origin. Web content (the YouTube embed, KaTeX) loads
     * against it even in development, because YouTube checks the embedding origin.
     */
    const val siteOrigin = "https://timpson-lyceum.vercel.app"

    /** URL for a page served from the site root, e.g. "/privacy". */
    fun assetUrl(path: String): String = baseUrl + path

    /**
     * A category's plate. The five plates ship in the app (assets/categories): the
     * site serves its /categories plates behind Vercel's bot challenge (HTTP 429 to any
     * non-browser client), so a fetched plate came back blank. A category added
     * later without a bundled plate still tries the site.
     */
    fun categoryImage(slug: String): String =
        if (slug in bundledCategories) "file:///android_asset/categories/$slug.jpg"
        else imageUrl("/categories/$slug.png")

    private val bundledCategories = setOf("history", "language", "mathematics", "philosophy", "science")

    /**
     * URL for a site image the app shows, e.g. "/categories/history.png". Served through the
     * mobile API: the site's bot protection challenges app requests for static files.
     */
    fun imageUrl(path: String): String = baseUrl + "/api/mobile/v1/asset" + path
}
