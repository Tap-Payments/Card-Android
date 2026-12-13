package company.tap.tapcardformkit.open.web_wrapper

import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Stops the payer from copying or cutting text out of the card fields (card number, expiry,
 * CVV, card holder name). It cancels the `copy` and `cut` events, which the text selection
 * menu's Copy and Cut and the keyboard shortcuts fire: nothing from a field reaches the
 * clipboard, and Cut leaves the text in place. Pasting is left alone.
 *
 * The fields live in an iframe of the card page. Where the WebView supports document-start
 * scripts, the script runs at the start of every document in every frame, so it also covers
 * the iframe each time it reloads (for example on a theme change). Older WebViews get a script
 * that guards the page and its same-site iframes and checks again four times a second; it is
 * evaluated when the page finishes loading and on every card event.
 */
internal object CopyCutGuard {

    /** How the guard reaches the card page. */
    enum class Mode { OFF, DOCUMENT_START_SCRIPT, EVALUATED_SCRIPT }

    /** The same script Card-iOS runs in every frame. */
    const val DOCUMENT_SCRIPT =
        "(function () {" +
            "  function block(e) { e.preventDefault(); e.stopImmediatePropagation(); }" +
            "  window.addEventListener('copy', block, true);" +
            "  window.addEventListener('cut', block, true);" +
            "})();"

    /** The same script card_flutter evaluates on Android. Running it again is harmless. */
    const val EVALUATED_SCRIPT =
        "(function () {" +
            "  if (window.__tapCopyCutGuard) return;" +
            "  window.__tapCopyCutGuard = true;" +
            "  function block(e) { e.preventDefault(); e.stopImmediatePropagation(); }" +
            "  function guard(doc, depth) {" +
            "    if (!doc || depth > 3) return;" +
            "    if (!doc.__tapCopyCutGuard) {" +
            "      doc.__tapCopyCutGuard = true;" +
            "      doc.addEventListener('copy', block, true);" +
            "      doc.addEventListener('cut', block, true);" +
            "    }" +
            "    var frames = doc.getElementsByTagName('iframe');" +
            "    for (var i = 0; i < frames.length; i++) {" +
            "      try { guard(frames[i].contentDocument, depth + 1); } catch (e) { /* another site's frame */ }" +
            "    }" +
            "  }" +
            "  function sync() { guard(document, 0); }" +
            "  sync();" +
            "  setInterval(sync, 250);" +
            "})();"

    /** Every origin: the card page, its iframe, and any page the card view shows. */
    private val ALL_ORIGINS = setOf("*")

    fun mode(enabled: Boolean, documentStartScriptSupported: Boolean): Mode = when {
        !enabled -> Mode.OFF
        documentStartScriptSupported -> Mode.DOCUMENT_START_SCRIPT
        else -> Mode.EVALUATED_SCRIPT
    }

    /**
     * Sets the web view up for [enabled], replacing what an earlier call set up, and returns the
     * mode in use with the handle of the document-start script, if one was added. Takes effect
     * from the next document the web view loads.
     */
    fun install(webView: WebView, enabled: Boolean, previous: ScriptHandler?): Pair<Mode, ScriptHandler?> {
        previous?.remove()
        val mode = mode(enabled, WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
        val handler = if (mode == Mode.DOCUMENT_START_SCRIPT) {
            WebViewCompat.addDocumentStartJavaScript(webView, DOCUMENT_SCRIPT, ALL_ORIGINS)
        } else {
            null
        }
        return mode to handler
    }

    /** For WebViews without document-start scripts: guards the page that is loaded now. */
    fun applyToLoadedPage(webView: WebView?, mode: Mode) {
        if (mode == Mode.EVALUATED_SCRIPT) webView?.evaluateJavascript(EVALUATED_SCRIPT, null)
    }
}
