package company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.passkey

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Catches the link the browser opens when a passkey is done
 * (`tapcardwebsdk://onpasskeyredirect?data=…`, declared in the SDK's manifest), hands it to the
 * running [ThreeDSPasskeySession], and closes at once. It draws nothing.
 */
class ThreeDSPasskeyRedirectActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handle(intent)
        finish()
        overridePendingTransition(0, 0)
    }

    private fun handle(intent: Intent?) {
        val callback = intent?.data ?: return
        // Exported, so anything can open it: only the passkey's own link is passed on.
        if (!PasskeyRedirect.isCallback(callback.scheme, callback.host)) return
        ThreeDSPasskeySession.handleCallback(callback)
    }
}
