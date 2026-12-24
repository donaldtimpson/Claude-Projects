package com.timpsonlyceum.lyceum.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.timpsonlyceum.lyceum.model.ProblemPart
import com.timpsonlyceum.lyceum.net.AppConfig
import com.timpsonlyceum.lyceum.ui.theme.ThemeState
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * The site that already embeds these videos on the web.
 *
 * The IFrame API validates the embedder's origin, and it has to be a real
 * external https origin that matches the page's base URL — *not* youtube.com
 * itself, which is self-referential and comes back as error 152. This one value
 * is the difference between a working player and an opaque failure, which is why
 * it is the production site's origin rather than the API base: pointing the app
 * at a dev server must not change the origin the player claims.
 */
private const val EMBED_ORIGIN = AppConfig.siteOrigin

/**
 * A virtual https origin backed by the APK's assets, used for every Markdown page.
 *
 * The bundled faces (Source Serif 4, Inter) have to be same-origin with the page
 * that asks for them: a `file://` URL referenced from an `https` document is
 * blocked, and base64-inlining a megabyte face into every note is worse.
 * [WebViewAssetLoader] serves `/assets/...` from the APK over this origin instead.
 */
private const val ASSET_ORIGIN = "https://appassets.androidplatform.net"

private val jsonEnc = Json

internal fun jsString(s: String): String = jsonEnc.encodeToString(String.serializer(), s)

/** Human-readable explanation of a YouTube IFrame Player API error code. */
fun youtubeErrorMessage(code: Int): String = when (code) {
    2 -> "Video unavailable (bad video ID). [YT error 2]"
    5 -> "Playback error in the HTML5 player. [YT error 5]"
    100 -> "This video was removed or is private. [YT error 100]"
    101, 150 -> "The owner doesn't allow this video to be played in embedded players. Watch it on YouTube. [YT error $code]"
    else -> "Video couldn't be played. [YT error $code]"
}

/**
 * Embedded YouTube player.
 *
 * Uses the IFrame Player API (`new YT.Player(...)`) rather than a bare
 * `<iframe src=…/embed>`, the same choice the iOS app made and for the same
 * reason: the bare embed frequently fails inside a system WebView with an
 * on-screen error that says nothing useful. Needs a network connection.
 *
 * [start] opens the film at that second (a transcript search hit's moment). The
 * page loads once per video and start; recomposition never reloads it.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayer(
    videoId: String,
    modifier: Modifier = Modifier,
    onError: (Int) -> Unit = {},
    start: Int? = null,
) {
    val currentOnError by rememberUpdatedState(onError)
    var fullScreen by remember { mutableStateOf<FullScreenVideo?>(null) }

    // Back leaves full screen before it leaves the lecture.
    BackHandler(enabled = fullScreen != null) { fullScreen?.exit() }
    DisposableEffect(Unit) { onDispose { fullScreen?.exit() } }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                // AndroidView gives a view WRAP_CONTENT params, and a wrap-content
                // WebView resolves percentage heights against its content (0), so the
                // player's height:100% iframe came out 0 px tall: a black box. The
                // Compose modifier sizes the view; the page must fill it.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                // Without this the player will not start until the user taps
                // twice — once to satisfy the gesture requirement, once to play.
                settings.mediaPlaybackRequiresUserGesture = false
                setBackgroundColor(AndroidColor.BLACK)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                webViewClient = WebViewClient()
                // The player's full-screen button hands its video view here; without a
                // chrome client that implements this, the button does nothing.
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        val activity = context.hostActivity()
                        if (activity == null || fullScreen != null) { callback.onCustomViewHidden(); return }
                        fullScreen = FullScreenVideo(activity, view, callback) { fullScreen = null }
                    }
                    override fun onHideCustomView() { fullScreen?.exit() }
                }
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun onError(code: Int) { post { currentOnError(code) } }
                }, "AndroidYT")
            }
        },
        update = { web ->
            val key = "$videoId@${start ?: 0}"
            if (web.tag != key) {
                web.tag = key
                web.loadDataWithBaseURL(EMBED_ORIGIN, playerHtml(videoId, start ?: 0), "text/html", "utf-8", null)
            }
        },
        onRelease = { it.destroy() },
    )
}

private tailrec fun android.content.Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.hostActivity()
    else -> null
}

/**
 * The player's video laid over the whole window, edge to edge on black, with the
 * system bars hidden (a swipe brings them back briefly) and the screen free to
 * turn to landscape whatever the rotation lock says. [exit] puts all of it back.
 */
private class FullScreenVideo(
    private val activity: Activity,
    private val view: View,
    private val callback: WebChromeClient.CustomViewCallback,
    private val onExit: () -> Unit,
) {
    private val decor = activity.window.decorView as ViewGroup
    private val priorOrientation = activity.requestedOrientation
    private val controller = WindowCompat.getInsetsController(activity.window, decor)
    private val priorBehavior = controller.systemBarsBehavior
    private var done = false

    init {
        view.setBackgroundColor(AndroidColor.BLACK)
        decor.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
    }

    fun exit() {
        if (done) return
        done = true
        decor.removeView(view)
        controller.show(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = priorBehavior
        activity.requestedOrientation = priorOrientation
        callback.onCustomViewHidden()
        onExit()
    }
}

private fun playerHtml(videoId: String, start: Int): String = """
<!doctype html><html><head>
<meta name='viewport' content='width=device-width, initial-scale=1'>
<style>html,body{margin:0;background:#000;height:100%;overflow:hidden}
#player{position:absolute;top:0;left:0;width:100%;height:100%}</style></head>
<body><div id='player'></div>
<script src='https://www.youtube.com/iframe_api'></script>
<script>
var AT=${com.timpsonlyceum.lyceum.net.DebugOverrides.videoAt ?: -1.0}, slowed=false;
function onYouTubeIframeAPIReady(){
  new YT.Player('player',{
    width:'100%',height:'100%',videoId:'$videoId',
    playerVars:{playsinline:1,rel:0,modestbranding:1,start:$start,origin:'$EMBED_ORIGIN',controls:(AT>=0?0:1)},
    events:{
      onReady:function(e){if(AT>=0){e.target.seekTo(AT,true);e.target.playVideo()}},
      onStateChange:function(e){if(AT>=0&&e.data==1&&!slowed){slowed=true;var p=e.target;p.setPlaybackRate(0.25);p.seekTo(AT,true);setInterval(function(){if(p.getCurrentTime()>AT+2)p.seekTo(AT,true)},200)}},
      onError:function(e){try{AndroidYT.onError(e.data)}catch(err){}}
    }
  });
}
</script></body></html>
""".trimIndent()

/**
 * Shared Markdown + KaTeX rendering for notes, quiz prompts, problem sets and the
 * printable export — iOS `NoteWeb`, so none of them can drift apart.
 *
 * Uses `marked-katex-extension`, which tokenises `${'$'}…${'$'}` as math *before*
 * markdown escaping runs. Plain `marked` CommonMark-escapes ASCII punctuation
 * inside math — turning `\,` into a comma and `\\` line breaks into a single
 * backslash — because it has no idea where the math is. The extension hands
 * KaTeX the raw source, which is what the web app's remark-math pipeline does.
 *
 * The KaTeX version is pinned to the web app's on purpose: when the iOS app
 * trailed at 0.16 the same markdown rendered clean on the site and red in the
 * app, because 0.16 rejects things 0.17 accepts.
 */
internal object NoteWeb {
    const val head = """
<link rel='stylesheet' href='https://cdn.jsdelivr.net/npm/katex@0.17.0/dist/katex.min.css'>
<script src='https://cdn.jsdelivr.net/npm/marked/marked.min.js'></script>
<script src='https://cdn.jsdelivr.net/npm/katex@0.17.0/dist/katex.min.js'></script>
<script src='https://cdn.jsdelivr.net/npm/marked-katex-extension@5/lib/index.umd.js'></script>
"""

    /** The app's faces, served from assets over [ASSET_ORIGIN]. */
    const val fonts = """
@font-face{font-family:'Source Serif 4';src:url('/assets/fonts/source_serif4.ttf') format('truetype');font-weight:200 900;font-style:normal;font-display:swap}
@font-face{font-family:'Source Serif 4';src:url('/assets/fonts/source_serif4_italic.ttf') format('truetype');font-weight:200 900;font-style:italic;font-display:swap}
@font-face{font-family:'Inter';src:url('/assets/fonts/inter.ttf') format('truetype');font-weight:100 900;font-style:normal;font-display:swap}
"""

    /**
     * Content styling shared by notes, the syllabus, quiz prompts and problem sets:
     * Source Serif 4 to read, Inter for subheads, and the app's light or dark
     * colours. iOS switches with `prefers-color-scheme`; an Android WebView only
     * reports that reliably with algorithmic darkening, so the palette is chosen
     * here from the app's own appearance and the page reloads when it flips.
     */
    // h3 and strong are 700 here, not the 600 / 650 the iOS stylesheet asks for:
    // WKWebView has only the app's static Source Serif cuts and draws both as Bold,
    // while this variable font would honour them and come out visibly lighter.
    fun css(dark: Boolean): String {
        val vars = if (dark)
            ":root{--ink:#f5ecd8;--soft:#c9b596;--rule:#4a1a1a;--tint:#2d1212;--accent:#ddb954;--link:#cfa135;--ornament:#cfa135;--card:#1a0909}"
        else
            ":root{--ink:#1d1814;--soft:#5a4f46;--rule:#ddd2c3;--tint:#f0eae1;--accent:#8a1f1f;--link:#8f2222;--ornament:#b8860b;--card:#ffffff}"
        return fonts + vars + """
html,body{margin:0;background:transparent;color:var(--ink);-webkit-text-size-adjust:100%}
body{font:17px/1.6 'Source Serif 4',Georgia,serif;padding:2px}
p,li{margin:.55em 0}
h1{font-size:20px;font-weight:700;margin:1em 0 .4em}
h2{font:600 13px/1.4 'Inter',sans-serif;letter-spacing:.06em;text-transform:uppercase;color:var(--soft);margin:1.6em 0 .5em}
h3{font-size:17px;font-weight:700;margin:1.2em 0 .3em}
h1:first-child,h2:first-child,h3:first-child{margin-top:0}
strong{font-weight:700}
a{color:var(--link)}
code{background:var(--tint);padding:1px 4px;border-radius:4px;font-size:.9em}
pre{background:var(--tint);padding:10px;border-radius:8px;overflow-x:auto}
blockquote{margin:.8em 0;padding-left:12px;border-left:3px solid var(--ornament);color:var(--soft)}
hr{border:0;border-top:1px solid var(--rule);margin:1.2em 0}
table{border-collapse:collapse;width:100%;margin:14px 0;font-size:15px;display:block;overflow-x:auto}
th,td{border-bottom:1px solid var(--rule);padding:7px 10px;text-align:left;vertical-align:top}
th{font:600 13px 'Inter',sans-serif}
td{color:var(--soft)}
.katex{font-size:1.06em;color:var(--ink)}
.katex-display{overflow-x:auto;overflow-y:hidden;max-width:100%;padding-bottom:4px}
""" + opticalSizes
    }

    /**
     * Optical size, pinned to what iOS draws. Both faces have an `opsz` axis; Chrome's
     * automatic optical sizing uses the CSS px size, but WebKit (the iOS notes) uses
     * 4/3 of it, so the same 17px body came out about 4% wider here and wrapped
     * differently. Each sized selector gets WebKit's value; `body` prefixes outrank the
     * problem-set page's later `font:` shorthands, which would otherwise reset it.
     */
    private const val opticalSizes = """
body{font-variation-settings:'opsz' 22.67}
body h1{font-variation-settings:'opsz' 26.67}
body h2,body th{font-variation-settings:'opsz' 17.33}
body h3{font-variation-settings:'opsz' 22.67}
body table{font-variation-settings:'opsz' 20}
body details.sol summary{font-variation-settings:'opsz' 20}
body .eyebrow{font-variation-settings:'opsz' 16}
"""

    /**
     * Renders the JSON-encoded markdown [payload] into #c, then reports the content
     * height to the named JavaScript interface once fonts have settled. [pre] runs
     * before parsing (the printable page sets its title). `throwOnError:false`
     * keeps one bad equation from blanking the whole note.
     */
    fun script(payload: String, handler: String, delayMs: Int, pre: String = ""): String = """
<script>
var md=$payload;
$pre
try{marked.use(markedKatex({throwOnError:false,nonStandard:true}));document.getElementById('c').innerHTML=marked.parse(md);}
catch(e){document.getElementById('c').textContent=md;}
window.addEventListener('load',function(){setTimeout(function(){try{$handler.setHeight(document.body.scrollHeight)}catch(err){}},$delayMs);});
</script>
"""
}


/**
 * Whether a content WebView may draw. A note or problem set can be many thousand
 * pixels tall, and while its screen fades in or out of a navigation transition
 * the WebView's GL functor is drawn into an offscreen layer that size — which
 * the render thread can't allocate, and it crashes (SIGSEGV in
 * GLFunctorDrawable). Navigation caps a transitioning entry at STARTED, so the
 * page is drawn only while its screen is RESUMED; it is kept (INVISIBLE, not
 * removed) so nothing reloads and an opened solution stays open.
 */
@Composable
internal fun webContentVisible(): Boolean {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    return state.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
}

/** A WebView that serves `/assets/` from the APK over [ASSET_ORIGIN]. */
@SuppressLint("SetJavaScriptEnabled")
internal fun assetWebView(context: Context): WebView = WebView(context).apply {
    settings.javaScriptEnabled = true
    setBackgroundColor(AndroidColor.TRANSPARENT)
    isVerticalScrollBarEnabled = false
    isHorizontalScrollBarEnabled = false
    val loader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()
    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
            loader.shouldInterceptRequest(request.url)
    }
}

internal fun WebView.loadAssetPage(html: String) =
    loadDataWithBaseURL("$ASSET_ORIGIN/assets/page.html", html, "text/html", "utf-8", null)

/**
 * The scrolling column a long page sits in. A note or problem set can be tens of
 * thousands of pixels tall; a WebView sized to all of that is one giant surface,
 * and scrolling it up and down blows the render thread's tile memory and kills the
 * app (SIGSEGV in RenderThread). With a host, a page is laid out at its full
 * height as before — same card, same column, same scrolling — but the WebView
 * itself is only as tall as the viewport, slides along inside that space to stay
 * on screen, and scrolls its own document to match. Nothing on screen changes.
 */
class WebScrollHost(val scroll: ScrollState) {
    internal var viewportTop by mutableFloatStateOf(0f)
    internal var viewportHeight by mutableIntStateOf(0)
}

val LocalWebScrollHost = staticCompositionLocalOf<WebScrollHost?> { null }

/** Remembers a [WebScrollHost] for [scroll]. */
@Composable
fun rememberWebScrollHost(scroll: ScrollState): WebScrollHost = remember(scroll) { WebScrollHost(scroll) }

/** Marks the viewport of [host]'s scroll; put it before `verticalScroll(host.scroll)`. */
fun Modifier.webScrollViewport(host: WebScrollHost): Modifier = onGloballyPositioned {
    host.viewportTop = it.positionInRoot().y
    host.viewportHeight = it.size.height
}

/**
 * A content-height box for a page-length WebView. Within a [WebScrollHost] the view
 * is the visible window of the box (see the host); without one it is the whole box.
 */
@Composable
private fun WindowedWebView(
    heightDp: Int,
    modifier: Modifier,
    factory: (Context) -> WebView,
    update: (WebView) -> Unit,
) {
    val host = LocalWebScrollHost.current
    // The box's top in root coordinates at scroll 0 — constant while scrolling.
    var anchor by remember { mutableFloatStateOf(Float.NaN) }
    val web = remember { arrayOfNulls<WebView>(1) }
    Box(
        modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .onPlaced { if (host != null) anchor = it.positionInRoot().y + host.scroll.value },
    ) {
        AndroidView(
            modifier = Modifier.layout { measurable, constraints ->
                val full = constraints.maxHeight
                val width = constraints.maxWidth
                if (host == null || host.viewportHeight <= 0) {
                    val p = measurable.measure(Constraints.fixed(width, full))
                    return@layout layout(width, full) { p.place(0, 0) }
                }
                val window = minOf(full, host.viewportHeight)
                // Reading the scroll here re-runs only this layout as the page moves.
                val boxTop = if (anchor.isNaN()) host.viewportTop else anchor - host.scroll.value
                val start = (host.viewportTop - boxTop).roundToInt().coerceIn(0, full - window)
                val p = measurable.measure(Constraints.fixed(width, window))
                web[0]?.let { if (it.scrollY != start) it.scrollTo(0, start) }
                layout(width, full) { p.place(0, start) }
            },
            factory = { context -> factory(context).also { web[0] = it } },
            update = update,
            onRelease = { web[0] = null; it.destroy() },
        )
    }
}

/**
 * Renders Markdown + KaTeX math (the same `${'$'}…${'$'}` / `${'$'}${'$'}…${'$'}${'$'}`
 * content as the web app) at its full height, so it sits inside a scrolling parent
 * instead of scrolling within a scroll (drawn through a window when the parent
 * provides a [WebScrollHost]). Follows the app's light or dark appearance.
 */
@Composable
fun MathWebView(markdown: String, modifier: Modifier = Modifier, extraCss: String = "") {
    var height by remember(markdown) { mutableIntStateOf(240) }
    val dark = ThemeState.dark
    val visible = webContentVisible()

    WindowedWebView(
        heightDp = height,
        modifier = modifier,
        factory = { context ->
            assetWebView(context).apply {
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun setHeight(px: Int) {
                        post { height = px + 6 }
                    }
                }, "AndroidNote")
            }
        },
        update = { web ->
            web.visibility = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE
            val key = "$dark|$markdown|$extraCss"
            if (web.tag != key) {
                web.tag = key
                web.loadAssetPage(noteHtml(markdown, dark, extraCss))
            }
        },
    )
}

private fun noteHtml(markdown: String, dark: Boolean, extraCss: String = ""): String = """
<!doctype html><html><head>
<meta name='viewport' content='width=device-width, initial-scale=1'>
${NoteWeb.head}
<style>${NoteWeb.css(dark)}
html{touch-action:pan-x}$extraCss</style></head>
<body><div id='c'></div>
${NoteWeb.script(jsString(markdown), "AndroidNote", 250)}
</body></html>
"""

/**
 * A whole problem set — problems with their worked solutions attached — in ONE
 * WebView, as on iOS: each solution is a `<details>` under its problem, so the set
 * costs one page and one KaTeX load, and "reveal all" is a one-line JS call that
 * leaves any solution the student opened by hand alone until it's flipped.
 */
@Composable
fun ProblemSetWebView(
    parts: List<ProblemPart>,
    problemsPreamble: String?,
    revealAll: Boolean,
    modifier: Modifier = Modifier,
) {
    var height by remember(parts) { mutableIntStateOf(400) }
    val dark = ThemeState.dark
    // The theme isn't part of the signature: flipping it restyles the loaded page in
    // place, so a solution the student opened stays open (iOS keeps it too).
    val signature = parts.joinToString("|") { it.key }
    val visible = webContentVisible()

    WindowedWebView(
        heightDp = height,
        modifier = modifier,
        factory = { context ->
            assetWebView(context).apply {
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun setHeight(px: Int) {
                        post { height = px + 6 }
                    }
                }, "AndroidPS")
            }
        },
        update = { web ->
            web.visibility = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE
            val state = (web.tag as? PsState) ?: PsState().also { web.tag = it }
            if (state.signature != signature) {
                state.signature = signature
                state.revealAll = revealAll
                state.dark = dark
                web.loadAssetPage(problemSetHtml(parts, problemsPreamble, dark, revealAll))
            } else if (state.dark != dark) {
                state.dark = dark
                web.evaluateJavascript("document.getElementById('theme').textContent=${jsString(problemSetThemeCss(dark))}", null)
            }
            if (state.revealAll != revealAll) {
                state.revealAll = revealAll
                web.evaluateJavascript("setAll(${if (revealAll) "true" else "false"})", null)
            }
        },
    )
}

private class PsState(var signature: String? = null, var revealAll: Boolean = false, var dark: Boolean = false)

/** The parts of a problem set's stylesheet that follow light / dark. */
private fun problemSetThemeCss(dark: Boolean): String =
    NoteWeb.css(dark) + if (dark) "" else ".part{box-shadow:0 1px 2px rgba(60,40,20,.05),0 2px 8px rgba(60,40,20,.04)}"

private fun problemSetHtml(parts: List<ProblemPart>, preamble: String?, dark: Boolean, openAll: Boolean): String {
    val blocks = parts.mapIndexed { idx, part ->
        val cls = if (part.isSection) "part section" else "part"
        val sol = part.solution?.let {
            "<details class='sol'${if (openAll) " open" else ""}><summary><span class='show'>Show</span><span class='hide'>Hide</span> solution ${escapeHtml(part.label)}</summary>" +
                "<div class='solbody'><div class='eyebrow'>Solution</div><div data-md='s$idx'></div></div></details>"
        } ?: ""
        "<div class='$cls'><div data-md='p$idx'></div>$sol</div>"
    }.joinToString("")

    val payloads = buildList {
        parts.forEachIndexed { idx, part ->
            add("p$idx:${jsString(part.problem)}")
            part.solution?.let { add("s$idx:${jsString(it)}") }
        }
        if (!preamble.isNullOrEmpty()) add("pre:${jsString(preamble)}")
    }
    val preambleDiv = if (!preamble.isNullOrEmpty()) "<div class='preamble' data-md='pre'></div>" else ""

    return """
<!doctype html><html><head>
<meta name='viewport' content='width=device-width, initial-scale=1'>
${NoteWeb.head}
<style id='theme'>${problemSetThemeCss(dark)}</style>
<style>
html{touch-action:pan-x}
body{padding:1px 0}
.preamble{margin-bottom:14px;color:var(--soft)}
.part{border:1px solid var(--rule);background:var(--card);border-radius:12px;padding:2px 16px 14px;margin:0 0 16px}
.part.section{border-color:var(--ornament);margin-top:26px}
details.sol{margin-top:4px}
details.sol summary{cursor:pointer;list-style:none;display:inline-block;font:600 15px/1.2 'Inter',sans-serif;color:var(--link);padding:6px 0;-webkit-tap-highlight-color:transparent}
details.sol summary::before{content:'▸';display:inline-block;width:1.1em}
details[open].sol summary::before{content:'▾'}
details.sol summary::-webkit-details-marker{display:none}
details.sol .hide{display:none} details[open].sol .show{display:none} details[open].sol .hide{display:inline}
.solbody{border-left:3px solid var(--ornament);padding:2px 0 2px 14px;margin-top:8px}
.eyebrow{font:600 12px/1.4 'Inter',sans-serif;letter-spacing:.07em;text-transform:uppercase;color:var(--soft);margin-top:6px}
</style></head>
<body><div id='c'>$preambleDiv$blocks</div>
<script>
var MD={${payloads.joinToString(",")}};
try{
  marked.use(markedKatex({throwOnError:false,nonStandard:true}));
  document.querySelectorAll('[data-md]').forEach(function(el){
    var k=el.getAttribute('data-md');
    if(MD[k]!==undefined) el.innerHTML=marked.parse(MD[k]);
  });
}catch(e){}
function post(){try{AndroidPS.setHeight(document.body.scrollHeight)}catch(err){}}
function setAll(open){
  document.querySelectorAll('details.sol').forEach(function(d){d.open=open;});
  setTimeout(post,60);
}
document.addEventListener('toggle',function(){setTimeout(post,60);},true);
window.addEventListener('load',function(){setTimeout(post,250);});
</script>
</body></html>
"""
}

private fun escapeHtml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
