package company.tap.tapcardformkit.open.web_wrapper


import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.http.SslError
import android.os.Build
import android.util.AttributeSet
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.*
import androidx.annotation.RequiresApi
import com.tap.commondatamodels.TapTheme
import company.tap.nfcreader.open.utils.TapNfcUtils
import company.tap.tapcardformkit.*
import company.tap.tapcardformkit.open.CardDataConfiguration
import company.tap.tapcardformkit.open.web_wrapper.data.CardFormWebStatus
import company.tap.tapcardformkit.open.web_wrapper.data.CardWebUrlPrefix
import company.tap.tapcardformkit.open.web_wrapper.data.network.model.ThreeDsResponse
import company.tap.tapcardformkit.open.web_wrapper.presentation.nfc_activity.nfcbottomsheet.NFCBottomSheetActivity
import company.tap.tapcardformkit.open.web_wrapper.presentation.nfc_activity.nfcbottomsheet.NfcBottomSheet
import company.tap.tapcardformkit.open.web_wrapper.data.keyValueName
import company.tap.tapcardformkit.open.web_wrapper.data.headersKey
import company.tap.tapcardformkit.open.web_wrapper.data.network.CardConfigApi
import company.tap.tapcardformkit.open.web_wrapper.internal.ThemeManager
import company.tap.tapcardformkit.open.web_wrapper.internal.tapLog
import company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.passkey.PasskeyRedirect
import company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.passkey.ThreeDSPasskeySession
import company.tap.tapcardformkit.open.web_wrapper.presentation.scanner_activity.ScannerActivity
//import company.tap.tapcardformkit.open.web_wrapper.presentation.scanner_activity.ScannerActivity
import company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.ThreeDsWebViewActivity


import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URI
import java.net.URISyntaxException
import java.util.*


@RequiresApi(Build.VERSION_CODES.N)
@SuppressLint("ViewConstructor")
class TapCardKit : LinearLayout {
    lateinit var webViewFrame: FrameLayout
    private var cardPrefillPair: Pair<String, String> = Pair("", "")
    private var userIpAddress = ""
    private val retrofit2 = RetrofitClient.getClient2()
    private val ipAddressConfiguration = retrofit2.create(IPaddressApi::class.java)
    private val sdkScope = MainScope()

    /**
     * True once the web card reported onReady for the page that is currently loaded.
     * Lets a late IP lookup hand its result to the page instead of being dropped.
     */
    private var isCardReady = false

    // Declared before the init block that sets up the web view, so they hold their initial
    // values when it installs the copy and cut guard.
    private var copyCutGuardMode = CopyCutGuard.Mode.OFF
    private var copyCutScriptHandler: androidx.webkit.ScriptHandler? = null

    /**
     * Stops the payer from copying or cutting text out of the card fields (card number, expiry,
     * CVV, card holder name). Pasting still works. On by default.
     * Set it before `init` (or `TapCardConfiguration.configureWithTapCardDictionaryConfiguration`):
     * it applies from the next load of the card form.
     */
    var disableCopyAndCut: Boolean = true
        set(value) {
            field = value
            installCopyCutGuard()
        }

    /**
     * The card form the config api answered with for the current configuration. Loaded again
     * when the payer backs out of 3DS, as Card-iOS does, instead of asking the api again.
     */
    private var lastCardFormUrl: String? = null

    /** The config api call that is running, if any. A newer configuration replaces it. */
    private var cardFormRequest: Job? = null

    /**
     * The IP lookup starts as soon as the view exists, so it overlaps with the merchant's setup
     * and the config api call instead of running in front of the page load.
     */
    init {
        sdkScope.launch { getDeviceLocation() }
    }


    companion object {
        var alreadyEvaluated = false
        var NFCopened: Boolean = false
        lateinit var threeDsResponse: ThreeDsResponse

        /** The 3DS page address, or null when no 3DS response is set (for example after process death). */
        fun threeDsUrlOrNull(): String? =
            if (::threeDsResponse.isInitialized) threeDsResponse.threeDsUrl else null
        lateinit var cardWebview: WebView
        var languageThemePair: Pair<String?, String?> = Pair("", "")

       // var card: Card? = null
        // Values reach the page as JSON literals, never pasted into the script source: a value
        // with a quote in it (a tampered IP lookup, a 3DS return URL) could otherwise run its own
        // script inside the card page.
        fun fillCardNumber(
            cardNumber: String,
            expiryDate: String,
            cvv: String,
            cardHolderName: String
        ) {
            val inputs = JSONObject()
                .put("cardNumber", cardNumber)
                .put("expiryDate", expiryDate)
                .put("cvv", cvv)
                .put("cardHolderName", cardHolderName)
            cardWebview.evaluateJavascript("window.fillCardInputs(${jsLiteral(inputs.toString())})", null)
        }

        fun setIpAddress(ipAddress: String) {
            if (!isIpAddress(ipAddress)) return
            cardWebview.evaluateJavascript("window.setIP(${jsLiteral(JSONObject.quote(ipAddress))})", null)
        }


        fun generateTapAuthenticate(authIdPayer: String) {
            cardWebview.evaluateJavascript(
                "window.loadAuthentication(${jsLiteral(JSONObject.quote(authIdPayer))})",
                null
            )
        }


    }

    /**
     * Simple constructor to use when creating a TapPayCardSwitch from code.
     *  @param context The Context the view is running in, through which it can
     *  access the current theme, resources, etc.
     **/
    constructor(context: Context) : super(context)

    /**
     *  @param context The Context the view is running in, through which it can
     *  access the current theme, resources, etc.
     *  @param attrs The attributes of the XML Button tag being used to inflate the view.
     *
     */
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)


    init {
        LayoutInflater.from(context).inflate(R.layout.activity_card_web_wrapper, this)
        initWebView()
    }

    private fun initWebView() {
        cardWebview = findViewById(R.id.webview)
        webViewFrame = findViewById(R.id.webViewFrame)
        with(cardWebview) {
            with(settings) {
                javaScriptEnabled = true
                domStorageEnabled = true
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(true)
                cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                useWideViewPort = true
                loadWithOverviewMode = true
                allowFileAccess = false
                allowContentAccess = false
            }
            // Disable scrollbars visually
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
            webViewClient = MyWebViewClient()
            webChromeClient = QuietWebChromeClient()
            // Keep the default hardware layer. A software layer (an old workaround for
            // transparent WebViews) makes Chromium paint the CVV input squished.
            setBackgroundColor(Color.TRANSPARENT)
        }
        installCopyCutGuard()
    }

    private fun installCopyCutGuard() {
        val webView = findViewById<WebView>(R.id.webview) ?: return
        val (mode, handler) = CopyCutGuard.install(webView, disableCopyAndCut, copyCutScriptHandler)
        copyCutGuardMode = mode
        copyCutScriptHandler = handler
    }


    fun init(
        cardNumber: String = "",
        cardExpiry: String = ""
    ) {

        cardPrefillPair = Pair(cardNumber, cardExpiry)
        loadCard()
    }

    /**
     * Asks the config api for the card form, then loads it. The IP lookup is never waited for:
     * the page does not need the IP to render, and it is handed over on onReady or as soon as it
     * arrives after that.
     */
    private fun loadCard() {
        cardFormRequest?.cancel()
        lastCardFormUrl = null
        cardFormRequest = sdkScope.launch {
            isCardReady = false
            applyThemeForShimmer()
            val configuration: Map<String, Any?> =
                HashMap(CardDataConfiguration.configurationsAsHashMap ?: hashMapOf())
            val headers = (configuration[headersKey] as? Map<*, *>)
                ?.entries
                ?.associate { it.key.toString() to it.value.toString() }
                .orEmpty()
            tapLog("TapCard: asking the config api for the card form")
            when (val result = CardConfigApi.requestCardFormUrl(configuration, headers)) {
                is CardConfigApi.Result.Failure -> cardFormFailed(result.reason)
                is CardConfigApi.Result.CardForm -> {
                    // The card view only ever shows Tap's own pages: anything else would stay
                    // blank behind the navigation guard, so tell the merchant instead.
                    if (!isTapHostedHttpsUrl(result.url)) {
                        cardFormFailed("the config api answered with a page outside tap.company")
                    } else {
                        tapLog("TapCard: loading the card form")
                        lastCardFormUrl = result.url
                        cardWebview.loadUrl(result.url)
                    }
                }
            }
        }
    }

    private fun cardFormFailed(reason: String) {
        // Only the kind of failure (api / response / network error): the reason can carry the
        // server's whole answer, which is never logged. The merchant gets all of it.
        tapLog("TapCard: the card form did not load, ${reason.substringBefore(' ')} error")
        CardDataConfiguration.getTapCardStatusListener()?.onCardError(CardConfigApi.errorJson(reason))
    }

    /** Loads the current card form again, or asks the config api again when there is none yet. */
    private fun reloadCardForm() {
        val url = lastCardFormUrl
        if (url == null) {
            loadCard()
        } else {
            isCardReady = false
            cardWebview.loadUrl(url)
        }
    }

    /**
     * Closes what the last configuration left open: the scanner and a running passkey. A 3DS
     * page is left as it was. Called before a new configuration is loaded.
     */
    internal fun teardown() {
        ScannerActivity.close()
        ThreeDSPasskeySession.current?.cancel()
    }

    /**
     * The payer backed out of 3DS or of a passkey. The card form is loaded again, and the
     * merchant gets onCanceled, then the onCardError merchants already read to spot a cancel.
     */
    internal fun handleAuthenticationCanceled() {
        tapLog("TapCard: the payer canceled the 3ds")
        reloadCardForm()
        CardDataConfiguration.getTapCardStatusListener()?.onCanceled()
        CardDataConfiguration.getTapCardStatusListener()?.onCardError(USER_CANCELED_3DS)
    }

    /** Runs a passkey challenge in the browser: the card's web view can't serve one. */
    private fun startPasskey(response: ThreeDsResponse) {
        ThreeDSPasskeySession.start(
            context = context,
            threeDsUrl = response.threeDsUrl,
            redirectUrl = response.redirectUrl,
            keyword = response.keyword,
            listener = object : ThreeDSPasskeySession.Listener {
                override fun onSucceeded(redirectionUrl: String) {
                    tapLog("TapCard: the passkey came back, handing it to the card form")
                    generateTapAuthenticate(redirectionUrl)
                }

                override fun onCanceled() = handleAuthenticationCanceled()

                override fun onFailed(reason: String) {
                    CardDataConfiguration.getTapCardStatusListener()?.onCardError(reason)
                }
            }
        )
    }

    private suspend fun getDeviceLocation() {
        try {
            /**
             * request to get GeoLocation, ip address of device
             */

            val geoLocationResponse = ipAddressConfiguration.getGeoLocation()
            userIpAddress = geoLocationResponse.IPv4
            // The page got ready before the lookup finished: hand the IP over now.
            if (isCardReady && userIpAddress.isNotEmpty()) {
                setIpAddress(userIpAddress)
            }

        } catch (e: Exception) {
            Log.e("error", e.message.toString())
        }
    }

    private fun applyThemeForShimmer() {
        /**
         * need to be refactored : mulitple copies of same code
         */

        val tapInterface = CardDataConfiguration.configurationsAsHashMap?.get("interface") as? Map<*, *>
        var lanugage =
            tapInterface?.get("locale")?.toString() ?: getDeviceLocale()?.language
        if (lanugage == "dynamic") {
            lanugage = getDeviceLocale()?.language
        }
        var theme = tapInterface?.get("theme")?.toString() ?: context.getDeviceTheme()
        if (theme == "dynamic") {
            theme = context.getDeviceTheme()
        }
        languageThemePair = Pair(lanugage, theme)
        if (TapNfcUtils.isNfcAvailable(context)) NfcBottomSheet.preloadAnimation(context)
        setTapThemeAndLanguage(
            this.context,
            language = lanugage,
            themeMode = theme
        )
    }


    private fun setTapThemeAndLanguage(context: Context, language: String?, themeMode: String?) {
        when (themeMode) {
            TapTheme.light.name -> {
                CardDataConfiguration.setTheme(
                    context, context.resources, null,
                    R.raw.defaultlighttheme, TapTheme.light.name
                )
                ThemeManager.currentThemeName = TapTheme.light.name
            }

            TapTheme.dark.name -> {
                CardDataConfiguration.setTheme(
                    context, context.resources, null,
                    R.raw.defaultdarktheme, TapTheme.dark.name
                )
                ThemeManager.currentThemeName = TapTheme.dark.name
            }

            else -> {}
        }
        CardDataConfiguration.setLocale(
            this.context,
            language ?: "en",
            null,
            this@TapCardKit.context.resources,
            R.raw.lang
        )

    }


    inner class MyWebViewClient : WebViewClient() {
        @RequiresApi(Build.VERSION_CODES.O)
        override fun shouldOverrideUrlLoading(
            webView: WebView?,
            request: WebResourceRequest?
        ): Boolean {

            /**
             * main checker if url start with "tapCardWebSDK://"
             */
            if (request?.url.toString().startsWith(CardWebUrlPrefix, ignoreCase = true)) {
                // Older WebViews only: covers a card fields' iframe that reloaded since.
                CopyCutGuard.applyToLoadedPage(webView, copyCutGuardMode)
                /**
                 * listen for states of cardWebStatus of onReady , onValidInput .. etc
                 */
                if (request?.url.toString().contains(CardFormWebStatus.onReady.name)) {
                    isCardReady = true
                    CardDataConfiguration.getTapCardStatusListener()?.onCardReady()
                    /**
                     * here we send ip Address to front end
                     */
                    if (userIpAddress.isNotEmpty()) {
                        setIpAddress(userIpAddress)
                    }
                    /**
                     * here we ensure prefilling card with numbers passed from merchant
                     * commented for now
                     */

                    when (cardPrefillPair.first.isNotBlank()) {
                        true -> {
                            if (cardPrefillPair.first.length >= 7) {
                                fillCardNumber(
                                    cardNumber = cardPrefillPair.first,
                                    expiryDate = cardPrefillPair.second,
                                    "",
                                    ""
                                )
                            }
                        }

                        false -> {}
                    }


                }
                if (request?.url.toString().contains(CardFormWebStatus.onValidInput.name)) {
                    val validInputValue =
                        request?.url?.getQueryParameterFromUri(keyValueName).toString()
                    when (validInputValue.toBoolean()) {
                        true -> {
                            CardDataConfiguration.getTapCardStatusListener()?.onValidInput(
                                request?.url?.getQueryParameterFromUri(keyValueName).toString()
                            )

                        }

                        false -> {}
                    }

                }
                if (request?.url.toString().contains(CardFormWebStatus.onInvalidInput.name)) {
                    val InvalidInputValue =
                        request?.url?.getQueryParameterFromUri(keyValueName).toString()
                    CardDataConfiguration.getTapCardStatusListener()?.onInValidInput(
                                request?.url?.getQueryParameterFromUri(keyValueName).toBoolean()
                            )

                        }

                if (request?.url.toString().contains(CardFormWebStatus.onError.name)) {
                    CardDataConfiguration.getTapCardStatusListener()
                        ?.onCardError(request?.url?.getQueryParameterFromUri(keyValueName).toString())
                }
                if (request?.url.toString().contains(CardFormWebStatus.onFocus.name)) {
                    CardDataConfiguration.getTapCardStatusListener()?.onCardFocus()

                }
                if (request?.url.toString().contains(CardFormWebStatus.onSuccess.name)) {
                    CardDataConfiguration.getTapCardStatusListener()
                        ?.onCardSuccess(request?.url?.getQueryParameterFromUri(keyValueName).toString())
                }
                if (request?.url.toString().contains(CardFormWebStatus.onHeightChange.name)) {
                    val newHeight = request?.url?.getQueryParameter(keyValueName)
                    val params: ViewGroup.LayoutParams? = webViewFrame.layoutParams
                    params?.height = webViewFrame.context.getDimensionsInDp(
                        newHeight?.toDoubleOrNull()?.toInt()?.plus(15) ?: 95
                    )
                    webViewFrame.layoutParams = params

                    CardDataConfiguration.getTapCardStatusListener()
                        ?.onHeightChange(newHeight.toString())


                }
                if (request?.url.toString().contains(CardFormWebStatus.onBinIdentification.name)) {
                    CardDataConfiguration.getTapCardStatusListener()
                        ?.onBindIdentification(
                            request?.url?.getQueryParameterFromUri(keyValueName).toString()
                        )
                }

                if (request?.url.toString().contains(CardFormWebStatus.on3dsRedirect.name)) {
                    /**
                     * navigate to 3ds Activity
                     */
                    val queryParams =
                        request?.url?.getQueryParameterFromUri(keyValueName).toString()
                    CardDataConfiguration.getTapCardStatusListener()?.onThreeDSRedirect(queryParams)
                    val response = try {
                        queryParams.getModelFromJson()
                    } catch (e: Exception) {
                        null
                    }
                    // The https check comes first, for the passkey too.
                    if (response != null && isHttpsUrl(response.threeDsUrl)) {
                        threeDsResponse = response
                        if (PasskeyRedirect.requiresSystemBrowser(response.threeDsUrl, response.keyword)) {
                            startPasskey(response)
                        } else {
                            navigateTo3dsActivity()
                        }
                    } else {
                        CardDataConfiguration.getTapCardStatusListener()
                            ?.onCardError("Failed to start authentication process")
                    }


                }
                if (request?.url.toString().contains(CardFormWebStatus.onChangeSaveCardLater.name)) {
                    CardDataConfiguration.getTapCardStatusListener()
                        ?.onChangeSaveCard(request?.url?.getQueryParameterFromUri(keyValueName).toBoolean())
                }
                if (request?.url.toString().contains(CardFormWebStatus.onScannerClick.name)) {
                    CardDataConfiguration.getTapCardStatusListener()?.onScannerClick()
                    // One scanner at a time: a second tap while it opens does nothing.
                    if (ScannerActivity.isOpen) {
                        tapLog("TapCard: the scanner is already open")
                    } else {
                        tapLog("TapCard: opening the scanner")
                        val intent = Intent(context, ScannerActivity::class.java)
                        (context).startActivity(intent)
                    }

                }
                if (request?.url.toString().contains(CardFormWebStatus.onNfcClick.name)) {
                    /**
                     * navigate to NFC Activity
                     */
                    if (TapNfcUtils.isNfcAvailable(context)) {
                        NFCopened = true
                        /**
                         * old NFCLauncher
                         */
//                        val intent = Intent(context,NFCLaunchActivity::class.java)
                        /**
                         * new NFC act as bottomSheet
                         */
                        val intent = Intent(context, NFCBottomSheetActivity()::class.java)
                        (context).startActivity(intent)
                    } else {
                        CardDataConfiguration.getTapCardStatusListener()
                            ?.onCardError("NFC is not supported on this device")
                    }


                }
                return true

            } else {
                // Keep the card view on Tap's own pages: a web page outside tap.company is not
                // loaded where the payer types card data.
                val url = request?.url
                val isWebPage = url?.scheme.equals("http", ignoreCase = true) ||
                    url?.scheme.equals("https", ignoreCase = true)
                return request?.isForMainFrame == true && isWebPage && !isTapHostedHttpsUrl(url.toString())
            }
        }

        @SuppressLint("WebViewClientOnReceivedSslError")
        override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?
        ) {
            view?.handleSSlError(error,handler)
        }
        override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            // ✅ Disable scrolling within the web page content
            view.evaluateJavascript(
                "document.body.style.overflow='hidden';document.documentElement.style.overflow='hidden';",
                null
            )
            drawClippedCardShadow(view)
            CopyCutGuard.applyToLoadedPage(view, copyCutGuardMode)
        }

        /**
         * The card is rendered inside an iframe (#tap-card-iframe) and fills its full
         * width, so the card's box-shadow is cut flat at the left and right: an iframe
         * can never paint outside its own box. The page sizes the inputs from the
         * iframe's width, so the iframe cannot be widened to make room without the
         * inputs re-flowing.
         *
         * Instead, this draws only the part of the shadow the iframe cuts off: two
         * strips behind the iframe, in the outer page, copying the card's own
         * box-shadow and corner radius and clipped to the band outside the card.
         * Nothing inside the card is touched, so no field or icon moves. The strips
         * follow the card as it resizes (card holder row, CVV, theme reloads).
         */
        private fun drawClippedCardShadow(view: WebView) {
            view.evaluateJavascript(
                """
                (function () {
                  if (window.__tapSideShadow) return;
                  window.__tapSideShadow = true;
                  var strips = ['left', 'right'].map(function (side) {
                    var s = document.createElement('div');
                    s.setAttribute('data-tap-side-shadow', side);
                    s.style.position = 'absolute';
                    s.style.zIndex = '-1';
                    s.style.pointerEvents = 'none';
                    s.style.clipPath = side === 'left'
                      ? 'inset(-16px 100% -16px -16px)'
                      : 'inset(-16px -16px -16px 100%)';
                    document.body.appendChild(s);
                    return s;
                  });
                  function sync() {
                    try {
                      var frame = document.getElementById('tap-card-iframe');
                      var doc = frame && frame.contentDocument;
                      var card = doc && doc.getElementById('card-inputs-container');
                      if (!card) { strips.forEach(function (s) { s.style.display = 'none'; }); return; }
                      var fr = frame.getBoundingClientRect(), r = card.getBoundingClientRect();
                      var cs = doc.defaultView.getComputedStyle(card);
                      strips.forEach(function (s) {
                        s.style.display = 'block';
                        s.style.left = (fr.left + r.left + window.scrollX) + 'px';
                        s.style.top = (fr.top + r.top + window.scrollY) + 'px';
                        s.style.width = r.width + 'px';
                        s.style.height = r.height + 'px';
                        s.style.borderRadius = cs.borderRadius;
                        s.style.boxShadow = cs.boxShadow;
                      });
                    } catch (e) { /* cross-origin or mid-navigation: try again next tick */ }
                  }
                  sync();
                  setInterval(sync, 250);
                })();
                """.trimIndent(),
                null
            )
        }

    }

    fun navigateTo3dsActivity() {
        /**
         * navigate to 3ds Activity
         */
        val intent = Intent(context, ThreeDsWebViewActivity::class.java)
        (context).startActivity(intent)
        ThreeDsWebViewActivity.tapCardKit = this@TapCardKit

    }

    fun generateTapToken() {
        cardWebview.evaluateJavascript("window.generateTapToken()", null)
    }
    override fun onDetachedFromWindow() {
        cardFormRequest?.cancel()
        cardWebview.destroy()
        super.onDetachedFromWindow()
    }
}

/** What onCardError says after onCanceled, unchanged so merchants who check it keep working. */
internal const val USER_CANCELED_3DS = "User canceled 3ds"

/**
 * A certificate error on the card page or the 3DS page means the connection can't be trusted:
 * someone may be intercepting it. Never continue past it, not even when the payer asks to.
 */
fun WebView.handleSSlError(error: SslError?, handler: SslErrorHandler?) {
    handler?.cancel()
    CardDataConfiguration.getTapCardStatusListener()
        ?.onCardError("The secure connection to the card page failed (SSL error ${error?.primaryError}).")
}

/**
 * JSON is valid JavaScript except for the line and paragraph separators, which older JavaScript
 * engines reject inside string literals.
 */
internal fun jsLiteral(json: String): String =
    json.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")

private val IPV4 = Regex("^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$")
private val IPV6 = Regex("^[0-9A-Fa-f:.]{2,45}$")

/** True for a plain IPv4 or IPv6 address literal, the only thing the page expects from the IP lookup. */
internal fun isIpAddress(value: String): Boolean =
    IPV4.matches(value) || (value.contains(':') && IPV6.matches(value))

/**
 * True when [url] is an https address on tap.company or one of its subdomains. A page address
 * that arrives from outside the SDK (the CDN files, which aren't signed) is used only if it is
 * one; anything else keeps the built-in page, so a tampered file can't send card data elsewhere.
 */
internal fun isTapHostedHttpsUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val uri = try {
        URI(url)
    } catch (e: URISyntaxException) {
        return false
    }
    val host = uri.host?.lowercase(Locale.ROOT) ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        (host == "tap.company" || host.endsWith(".tap.company"))
}

/**
 * Without a WebChromeClient that handles them, Chromium writes the page's console messages to
 * logcat together with the page address, and the page may log card or customer details. The 3DS
 * page is a bank's. Consume them.
 */
internal class QuietWebChromeClient : WebChromeClient() {
    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
}

/** True when [url] parses as an https address with a host. Used for the 3DS page, which is a bank's. */
internal fun isHttpsUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val uri = try {
        URI(url)
    } catch (e: URISyntaxException) {
        return false
    }
    return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
}
