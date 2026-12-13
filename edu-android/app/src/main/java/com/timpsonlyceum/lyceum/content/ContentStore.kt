package com.timpsonlyceum.lyceum.content

import android.content.Context
import android.content.res.AssetManager
import android.os.SystemClock
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.timpsonlyceum.lyceum.BuildConfig
import com.timpsonlyceum.lyceum.drills.DrillEngine
import com.timpsonlyceum.lyceum.drills.GeoAtlas
import com.timpsonlyceum.lyceum.drills.GeoCapitals
import com.timpsonlyceum.lyceum.drills.GrammarDrills
import com.timpsonlyceum.lyceum.net.AppConfig
import com.timpsonlyceum.lyceum.ui.screens.FlagImages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * The drill content the app keeps on the device — the grammar lesson and practice
 * banks, the capitals, the two map files, and the state flags — kept current from the
 * server instead of waiting on an app release.
 *
 * On launch and on returning to the foreground (at most every 15 minutes after a check
 * that reached the server) it reads the content manifest (edu-web
 * app/api/mobile/v1/content), downloads only what differs from both the downloaded and
 * the bundled copies, and reloads the drill catalogues. Readers go through [read] and
 * [openFlag]: the downloaded copy when it is usable, else the copy shipped in the APK,
 * so a first launch offline still has every drill.
 *
 * Work runs in a process-level scope, so leaving the activity mid-download can't strand
 * downloaded files unapplied. New content is parsed off the main thread and swapped in
 * on it — but never under a drill in progress: while a drill is open (see [drillOpened])
 * it waits, and lands when the last drill closes.
 */
object ContentStore {
    private const val TAG = "ContentStore"
    private const val THROTTLE_MS = 15 * 60 * 1000L
    private const val APP_BUILD_KEY = "app:build"

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val versionsSerializer = MapSerializer(String.serializer(), String.serializer())

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Outlives any screen: a download finishes and applies even if the activity goes. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshLock = Mutex()
    private val clock = ContentPlan.CheckClock(THROTTLE_MS)

    @Volatile private var dir: File? = null
    @Volatile private var versions: Map<String, String> = emptyMap()
    private var assets: AssetManager? = null
    private val bundledVersions = HashMap<String, String?>()

    /** Bumped each time new content is applied, so screens that list drills recompose. */
    var revision by mutableIntStateOf(0)
        private set

    // Main thread only.
    private var openDrills = 0
    /** Each apply takes a ticket; a swap whose ticket is older than the last installed one is dropped. */
    private val applyTickets = java.util.concurrent.atomic.AtomicLong(0)
    private var installedTicket = 0L
    private var pending = false

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        val app = context.applicationContext
        assets = app.assets
        val d = File(app.filesDir, "content").apply { mkdirs() }
        versions = runCatching {
            json.decodeFromString(versionsSerializer, File(d, "versions.json").readText())
        }.getOrDefault(emptyMap())
        // Every install or update ships its own bundled content; downloads kept from an
        // earlier build must not shadow it. Start clean; the next check fetches only what
        // is newer than the bundle. (lastUpdateTime changes on every install and update,
        // even when versionCode doesn't.)
        val build = "${BuildConfig.VERSION_CODE}:" +
            runCatching { app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        if (versions[APP_BUILD_KEY] != build) {
            d.deleteRecursively()
            d.mkdirs()
            versions = mapOf(APP_BUILD_KEY to build)
            saveVersions(d)
        }
        File(d, "flags").mkdirs()
        dir = d
    }

    /**
     * A bundled JSON asset ("drills/lessons.json") parsed by [parse] — from the downloaded
     * copy if it parses to something usable (non-null), else from the bundled asset.
     */
    fun <T> read(context: Context, asset: String, parse: (String) -> T?): T? =
        ContentPlan.firstUsable(
            listOf(
                { cached(asset.substringAfterLast('/'))?.readText() },
                { context.assets.open(asset).bufferedReader().use { it.readText() } },
            ),
            parse,
        )

    /** A state flag ("us-ca"), downloaded or bundled. */
    fun openFlag(context: Context, name: String): InputStream =
        cached("flags/$name.png")?.inputStream() ?: context.assets.open("drills/flags/$name.png")

    private fun cached(relative: String): File? = dir?.let { File(it, relative) }?.takeIf { it.isFile && it.length() > 0 }

    /** Call when a drill opens (main thread); new content waits until it closes. */
    fun drillOpened() {
        openDrills++
    }

    fun drillClosed(context: Context) {
        openDrills = (openDrills - 1).coerceAtLeast(0)
        if (openDrills == 0 && pending) {
            val app = context.applicationContext
            scope.launch { applyNow(app) }
        }
    }

    /** Starts a content check in the background; safe to call from onStart. */
    fun refreshInBackground(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        scope.launch { refresh(app, force) }
    }

    /**
     * Checks the server for new content. Does nothing within 15 minutes of the last check
     * that reached the server, and never throws — offline just means later.
     */
    suspend fun refresh(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        init(app)
        val d = dir ?: return
        val changed = refreshLock.withLock {
            if (!clock.due(SystemClock.elapsedRealtime(), force)) return
            withContext(Dispatchers.IO) {
                runCatching { download(d) }.getOrElse {
                    Log.i(TAG, "content check skipped: ${it.message}")
                    false
                }
            }
        }
        if (changed) applyNow(app)
    }

    /** Downloads every stale file; true if the files on disk changed. */
    private fun download(d: File): Boolean {
        val manifest = json.decodeFromString(ContentPlan.Manifest.serializer(), fetch("/api/mobile/v1/content").decodeToString())
        clock.succeeded(SystemClock.elapsedRealtime())
        val plan = ContentPlan.plan(ContentPlan.entries(manifest), versions, { File(d, it).isFile }, ::bundledVersion)
        var landed = 0
        for (e in plan.dropCached) {
            File(d, e.file).delete()
            versions = versions - e.key
            landed++
        }
        if (plan.dropCached.isNotEmpty()) saveVersions(d)
        if (plan.download.isEmpty()) {
            Log.i(TAG, "content up to date (${manifest.packs.size} packs, ${manifest.flags.size} flags)")
            return landed > 0
        }
        for (e in plan.download) {
            val bytes = try {
                fetch(e.url)
            } catch (ex: Exception) {
                Log.w(TAG, "download ${e.key} failed: ${ex.message}")
                continue
            }
            if (!ContentPlan.accept(e, bytes)) {
                Log.w(TAG, "download ${e.key} rejected: not the promised content")
                continue
            }
            write(File(d, e.file), bytes)
            versions = versions + (e.key to e.version)
            saveVersions(d)
            landed++
        }
        Log.i(TAG, "content: ${plan.download.size} changed, $landed applied")
        return landed > 0
    }

    private fun saveVersions(d: File) =
        write(File(d, "versions.json"), json.encodeToString(versionsSerializer, versions).toByteArray())

    /**
     * The version of the copy shipped in the app. The server's version is a hash of the
     * exact bytes it serves, and the bundled files are byte-identical to those bodies
     * (edu-web tests/content.test.ts), so an up-to-date install downloads nothing.
     */
    private fun bundledVersion(e: ContentPlan.Entry): String? = synchronized(bundledVersions) {
        bundledVersions.getOrPut(e.key) {
            runCatching { assets!!.open(e.asset).use { ContentPlan.version(it.readBytes()) } }.getOrNull()
        }
    }

    private fun fetch(path: String): ByteArray {
        val request = Request.Builder().url(AppConfig.baseUrl + path).get().build()
        http.newCall(request).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code} for $path")
            return r.body?.bytes() ?: error("empty body for $path")
        }
    }

    /** Writes through AtomicFile: a temp file, fsynced, then renamed into place. */
    private fun write(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val file = AtomicFile(target)
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    /**
     * Parses the current files off the main thread, then swaps them in on it — unless a
     * drill is open, in which case it waits for [drillClosed].
     */
    private suspend fun applyNow(context: Context) {
        val ticket = applyTickets.incrementAndGet()
        val swaps = withContext(Dispatchers.IO) {
            listOf(GrammarDrills.prepare(context), GeoAtlas.prepare(context), GeoCapitals.prepare(context))
        }
        withContext(Dispatchers.Main) {
            if (openDrills > 0) {
                pending = true
                return@withContext
            }
            if (ticket < installedTicket) return@withContext   // a newer apply already landed
            installedTicket = ticket
            pending = false
            swaps.forEach { it() }
            DrillEngine.resetAllBags()
            FlagImages.clear()
            revision++
            Log.i(TAG, "content applied (revision $revision, ${GrammarDrills.lessonSlugs.size} lessons)")
        }
    }
}
