package com.timpsonlyceum.lyceum.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.JavascriptInterface
import android.webkit.WebView

/**
 * Notes (or a problem set) as a printable, light-themed page — the Android side of
 * iOS `NotesPDFExporter`. iOS renders a PDF and hands it to the share sheet, whose
 * first rows are Print and Save to Files; Android's print framework is the same
 * thing in one system screen (Save as PDF, Print, Drive), so the page goes there.
 *
 * Dark text on white whatever the app's appearance, so it reads well on paper.
 * Needs a network connection (KaTeX and marked come from the CDN, as in the app).
 */
object NotesPrint {
    // The offscreen WebView has to outlive this call until the print system has
    // laid it out; keeping it here stops it being collected mid-job.
    private var pending: WebView? = null

    /** Renders [markdown] under [title] and opens the system print screen. [onReady] fires once it's up (or gave up). */
    fun export(context: Context, markdown: String, title: String, onReady: () -> Unit) {
        val activity = context.findActivity()
        if (activity == null) { onReady(); return }
        val web = assetWebView(activity)
        pending = web
        var done = false
        val main = Handler(Looper.getMainLooper())
        fun go() {
            if (done) return
            done = true
            val name = title.replace(Regex("""[/\\:?%*|"<>]"""), "-").trim().ifEmpty { "Notes" }
            val pm = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            pm?.print(
                name,
                web.createPrintDocumentAdapter(name),
                PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.NA_LETTER).build(),
            )
            onReady()
        }
        web.addJavascriptInterface(object {
            @JavascriptInterface
            fun setHeight(@Suppress("UNUSED_PARAMETER") px: Int) { main.post { go() } }
        }, "AndroidPrint")
        // A failed CDN load must not hang the button.
        main.postDelayed({ go() }, 6_000)
        web.loadAssetPage(printHtml(markdown, title))
    }

    private fun printHtml(markdown: String, title: String): String = """
<!doctype html><html><head>
<meta name='viewport' content='width=device-width, initial-scale=1'>
${NoteWeb.head}
<style>
${NoteWeb.fonts}
html,body{margin:0;background:#ffffff;color:#1a1512;font:16px/1.65 'Source Serif 4',Georgia,'Times New Roman',serif}
body{padding:36px}
h1.doc-title{font-size:24px;color:#7a1420;border-bottom:2px solid #b8860b;padding-bottom:10px;margin:0 0 22px}
h2{font-size:20px;color:#7a1420;margin-top:26px}
h3{font-size:17px;color:#7a1420}
a{color:#7a1420}
code{background:#f2ede0;color:#6e2020;padding:1px 4px;border-radius:4px}
pre{background:#f7f3ea;padding:12px;border-radius:8px;overflow-x:auto}
.katex{color:#1a1512}
.katex-display{overflow-x:auto;overflow-y:hidden}
</style></head>
<body>
<h1 class='doc-title' id='t'></h1>
<div id='c'></div>
${NoteWeb.script(jsString(markdown), "AndroidPrint", 300, pre = "document.getElementById('t').textContent=${jsString(title)};")}
</body></html>
"""
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
