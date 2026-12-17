package company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.passkey

import java.net.URI
import java.net.URISyntaxException
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * The decisions behind a passkey 3DS, kept free of Android so they can be unit tested: when a 3DS
 * page has to leave the web view for the browser, and what to hand the card form when the
 * browser comes back. Mirrors Card-iOS's `ThreeDSPasskeySession` and Pay-Button-Android's.
 */
internal object PasskeyRedirect {

    /**
     * The link the return page bounces to when the passkey is done, ex
     * `tapcardwebsdk://onpasskeyredirect?data=…`. The same one Pay-Button-Android listens on.
     * Lowercase on purpose: Android matches intent-filter schemes case-sensitively, and the
     * browser lowercases the scheme and host of `tapCardWebSDK://onPasskeyRedirect`.
     */
    const val CALLBACK_SCHEME = "tapcardwebsdk"
    const val CALLBACK_HOST = "onpasskeyredirect"

    /** The keyword the card form waits for when the challenge is a passkey. */
    const val PASSKEY_KEYWORD = "auth_payer"

    /**
     * The return page used when the card form sends none, the same as Card-iOS.
     * TODO: dev only, like the config api. Release blocker.
     */
    const val FALLBACK_RETURN_URL = "https://sdk.dev.tap.company/"

    /**
     * True when the 3DS page is a passkey challenge. The card's web view can't run one, so it
     * opens in the browser instead.
     */
    fun requiresSystemBrowser(threeDsUrl: String?, keyword: String?): Boolean =
        threeDsUrl != null && threeDsUrl.contains("passkey") && keyword == PASSKEY_KEYWORD

    /** True when [scheme] and [host] are the passkey's return link. Case doesn't matter. */
    fun isCallback(scheme: String?, host: String?): Boolean =
        CALLBACK_SCHEME.equals(scheme, ignoreCase = true) &&
            CALLBACK_HOST.equals(host, ignoreCase = true)

    /** The id the 3DS page carries as the last part of its path, ex `auth_payer_sSMda29…`. */
    fun authenticationIdentifier(threeDsUrl: String?): String? {
        if (threeDsUrl.isNullOrBlank()) return null
        val path = try {
            URI(threeDsUrl).path
        } catch (e: URISyntaxException) {
            return null
        } ?: return null
        return path.split('/').lastOrNull { it.isNotEmpty() }
    }

    /** Reads the keyword back out of an identifier: `auth_payer_sneBZ46` gives `auth_payer`. */
    fun keywordFrom(identifier: String?): String? {
        val parts = identifier?.split('_') ?: return null
        if (parts.size < 2) return null
        return parts.dropLast(1).joinToString("_")
    }

    /**
     * What to hand the card form (`window.loadAuthentication`) once the browser came back.
     *
     * The return page bounces to `tapcardwebsdk://onpasskeyredirect?data=…`. A url in `data` is
     * handed over as it is, a base64 one is decoded first, but only when it is a page we expect
     * (see [isTrustedReturnUrl]). Anything else falls back to the return page rebuilt from the
     * keyword and the id the 3DS page was given.
     * @param data the `data` query parameter of the callback, or null
     * @param callbackUrl the whole callback, the last resort
     * @param decodeBase64 decodes standard (not url-safe) base64, and throws on bad input
     */
    fun redirectionUrl(
        data: String?,
        callbackUrl: String,
        redirectUrl: String?,
        keyword: String?,
        identifier: String?,
        decodeBase64: (String) -> ByteArray
    ): String {
        if (!data.isNullOrEmpty()) {
            val unwrapped = base64Text(data, decodeBase64) ?: data
            if (isTrustedReturnUrl(unwrapped, redirectUrl)) return unwrapped
        }
        return assumedReturnUrl(redirectUrl, keyword, identifier) ?: callbackUrl
    }

    /** The return page with `?<keyword>=<identifier>`, the address the 3DS page would have ended on. */
    fun assumedReturnUrl(redirectUrl: String?, keyword: String?, identifier: String?): String? {
        if (redirectUrl.isNullOrBlank() || keyword.isNullOrBlank() || identifier.isNullOrBlank()) {
            return null
        }
        val uri = try {
            URI(redirectUrl)
        } catch (e: URISyntaxException) {
            return null
        }
        if (uri.scheme == null || uri.rawAuthority == null) return null
        val query = "${encode(keyword)}=${encode(identifier)}"
        val path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        return "${uri.scheme}://${uri.rawAuthority}$path?$query"
    }

    /** Decodes [value] as base64 (url-safe or not, padded or not) to UTF-8 text, or null. */
    fun base64Text(value: String, decodeBase64: (String) -> ByteArray): String? {
        var standard = value.replace('-', '+').replace('_', '/')
        if (standard.length % 4 != 0) standard += "=".repeat(4 - standard.length % 4)
        val bytes = try {
            decodeBase64(standard)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (e: CharacterCodingException) {
            null
        }
    }

    /**
     * True when [url] may be handed to the card form as the passkey's answer: an https page on
     * `tap.company` or a subdomain, or a page on the same scheme and host as the return page the
     * card form sent ([redirectUrl]).
     *
     * The return link has to be exported so the browser can open it, which means any app on the
     * phone can open it too, with a `data` of its own. This keeps such an app from choosing the
     * address the card form loads.
     */
    fun isTrustedReturnUrl(url: String?, redirectUrl: String?): Boolean {
        val uri = parse(url) ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (uri.scheme.equals("https", ignoreCase = true) &&
            (host == TAP_HOST || host.endsWith(".$TAP_HOST"))
        ) {
            return true
        }
        val returnPage = parse(redirectUrl) ?: return false
        val returnHost = returnPage.host?.lowercase() ?: return false
        val webScheme = uri.scheme.equals("https", true) || uri.scheme.equals("http", true)
        return webScheme && uri.scheme.equals(returnPage.scheme, ignoreCase = true) &&
            host == returnHost && uri.port == returnPage.port
    }

    private fun parse(url: String?): URI? {
        if (url.isNullOrBlank()) return null
        return try {
            URI(url).takeIf { it.scheme != null && !it.host.isNullOrBlank() }
        } catch (e: URISyntaxException) {
            null
        }
    }

    private const val TAP_HOST = "tap.company"

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
