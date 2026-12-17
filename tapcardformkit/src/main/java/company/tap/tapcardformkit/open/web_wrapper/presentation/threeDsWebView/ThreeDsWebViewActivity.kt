package company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView

import android.annotation.SuppressLint
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import company.tap.tapcardformkit.R
import company.tap.tapcardformkit.doAfterSpecificTime
import company.tap.tapcardformkit.getDeviceSpecs
import company.tap.tapcardformkit.open.CardDataConfiguration
import company.tap.tapcardformkit.open.web_wrapper.TapCardKit
import company.tap.tapcardformkit.open.web_wrapper.handleSSlError
import company.tap.tapcardformkit.open.web_wrapper.QuietWebChromeClient
import company.tap.tapcardformkit.open.web_wrapper.isHttpsUrl
import company.tap.taplocalizationkit.LocalizationManager
import java.util.*


const val delayTime = 2000L

class ThreeDsWebViewActivity : AppCompatActivity() {
    lateinit var threeDsBottomsheet: BottomSheetDialogFragment
    var loadedBottomSheet = false

    companion object {
        lateinit var tapCardKit: TapCardKit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val threeDsUrl = TapCardKit.threeDsUrlOrNull()?.takeIf { isHttpsUrl(it) }
        if (threeDsUrl == null) {
            CardDataConfiguration.getTapCardStatusListener()
                ?.onCardError("Failed to start authentication process")
            finish()
            return
        }
        setContentView(R.layout.activity_three_ds_web_view)
        LocalizationManager.setLocale(this, Locale(CardDataConfiguration.lanuage.toString()))

        val webView = WebView(this)
        webView.layoutParams = this.getDeviceSpecs().first.let {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                it
            )
        }
        with(webView) {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            isVerticalScrollBarEnabled = true
            requestFocus()
            webView.loadUrl(threeDsUrl)
            webViewClient = threeDsWebViewClient()
            webChromeClient = QuietWebChromeClient()
        }

        threeDsBottomsheet = ThreeDsBottomSheetFragment(webView, onCancel = {
            // Reloads the card form, then onCanceled, then the onCardError("User canceled 3ds")
            // merchants already read.
            tapCardKit.handleAuthenticationCanceled()
        })


        TapCardKit.alreadyEvaluated = false


    }

    inner class threeDsWebViewClient : WebViewClient() {
        @RequiresApi(Build.VERSION_CODES.O)
        override fun shouldOverrideUrlLoading(
            webView: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            // An empty keyword would match the first page the bank opens.
            val url = request?.url?.toString()
            val keyword: String? = TapCardKit.threeDsResponse.keyword
            if (url != null && !keyword.isNullOrBlank() && url.contains(keyword)) {
                threeDsBottomsheet.dialog?.dismiss()
                TapCardKit.generateTapAuthenticate(url)
            }
            return true

        }

        override fun onPageFinished(view: WebView, url: String) {
            if (loadedBottomSheet) {
                return
            } else {
                doAfterSpecificTime(time = delayTime) {
                    threeDsBottomsheet.show(supportFragmentManager, "")
                }
            }
            loadedBottomSheet = true
        }

        @SuppressLint("WebViewClientOnReceivedSslError")
        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler, error: SslError) {
            view?.handleSSlError(error, handler)
        }

    }


}
