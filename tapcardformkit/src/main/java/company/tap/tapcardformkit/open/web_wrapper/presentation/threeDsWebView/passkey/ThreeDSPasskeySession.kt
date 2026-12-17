package company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.passkey

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import company.tap.tapcardformkit.getActivity
import company.tap.tapcardformkit.open.web_wrapper.internal.tapLog

/**
 * Runs a passkey 3DS challenge in the payer's browser, the way Pay-Button-Android does: the card's
 * web view has no `navigator.credentials`, so it can't serve a passkey.
 *
 * The browser hands the answer back through `tapcardwebsdk://onpasskeyredirect?data=…`, which
 * [ThreeDSPasskeyRedirectActivity] catches and passes to [handleCallback].
 *
 * Unlike iOS's `ASWebAuthenticationSession`, Android doesn't say when the payer closes the
 * browser. So a cancel is read from the card's own screen: if it comes back to the front and no
 * answer arrived, the payer left the passkey without finishing it.
 */
internal class ThreeDSPasskeySession private constructor(
    private val redirectUrl: String?,
    private val keyword: String?,
    private val authenticationIdentifier: String?,
    private val listener: Listener
) {

    interface Listener {
        /** The browser came back. [redirectionUrl] goes to the card form's `loadAuthentication`. */
        fun onSucceeded(redirectionUrl: String)

        /** The payer came back to the app without finishing the passkey. */
        fun onCanceled()

        /** The browser could not be opened. */
        fun onFailed(reason: String)
    }

    private var reported = false
    private var hostActivity: Activity? = null
    private var hostLeft = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cancelCheck = Runnable {
        if (!reported && current === this) {
            tapLog("ThreeDSPasskeySession: back in the app with no answer, the payer canceled")
            report { it.onCanceled() }
        }
    }

    private val lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityPaused(activity: Activity) {
            if (activity === hostActivity) hostLeft = true
        }

        override fun onActivityResumed(activity: Activity) {
            if (activity !== hostActivity || !hostLeft) return
            // The return link reaches ThreeDSPasskeyRedirectActivity before the card's screen
            // resumes, but give a slow browser hand-off a moment before calling it a cancel.
            mainHandler.removeCallbacks(cancelCheck)
            mainHandler.postDelayed(cancelCheck, CANCEL_GRACE_MS)
        }

        override fun onActivityDestroyed(activity: Activity) {
            if (activity === hostActivity) cancel()
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    }

    /** Takes the browser's answer. Ignored once an outcome was reported. */
    private fun onCallback(callback: Uri) {
        if (reported) return
        val url = PasskeyRedirect.redirectionUrl(
            data = callback.getQueryParameter("data"),
            callbackUrl = callback.toString(),
            redirectUrl = redirectUrl,
            keyword = keyword,
            identifier = authenticationIdentifier,
            decodeBase64 = { Base64.decode(it, Base64.DEFAULT) }
        )
        tapLog("ThreeDSPasskeySession: the browser came back")
        report { it.onSucceeded(url) }
    }

    /** Drops the session without telling the listener: the payment it belonged to is over. */
    fun cancel() {
        if (reported) return
        tapLog("ThreeDSPasskeySession: closed from the SDK side, the listener is not told")
        reported = true
        release()
    }

    private fun report(outcome: (Listener) -> Unit) {
        if (reported) return
        reported = true
        release()
        outcome(listener)
    }

    private fun release() {
        mainHandler.removeCallbacks(cancelCheck)
        hostActivity?.application?.unregisterActivityLifecycleCallbacks(lifecycleCallbacks)
        hostActivity = null
        if (current === this) current = null
    }

    companion object {
        private const val CANCEL_GRACE_MS = 1000L

        /** The passkey that is running, if any. One at a time. */
        var current: ThreeDSPasskeySession? = null
            private set

        /**
         * Opens [threeDsUrl] in the browser.
         * @return false when a passkey is already running, so this one was ignored
         */
        fun start(
            context: Context,
            threeDsUrl: String,
            redirectUrl: String?,
            keyword: String?,
            listener: Listener
        ): Boolean {
            // The card form can announce the same challenge more than once: one browser is enough.
            if (current != null) {
                tapLog("ThreeDSPasskeySession: a passkey is already running, ignoring this one")
                return false
            }
            val identifier = PasskeyRedirect.authenticationIdentifier(threeDsUrl)
            val session = ThreeDSPasskeySession(
                redirectUrl = redirectUrl?.takeIf { it.isNotBlank() } ?: PasskeyRedirect.FALLBACK_RETURN_URL,
                keyword = keyword?.takeIf { it.isNotBlank() } ?: PasskeyRedirect.keywordFrom(identifier),
                authenticationIdentifier = identifier,
                listener = listener
            )
            current = session

            val activity = context.getActivity()
            session.hostActivity = activity
            activity?.application?.registerActivityLifecycleCallbacks(session.lifecycleCallbacks)

            tapLog("ThreeDSPasskeySession: opening the passkey in the browser")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(threeDsUrl))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            if (activity == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                (activity ?: context).startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                tapLog("ThreeDSPasskeySession: no browser to open the passkey in")
                session.report { it.onFailed("Failed to start authentication process") }
            }
            return true
        }

        /** Called by [ThreeDSPasskeyRedirectActivity] with the return link. */
        fun handleCallback(callback: Uri) {
            val session = current
            if (session == null) {
                tapLog("ThreeDSPasskeySession: a return link arrived with no passkey running")
                return
            }
            session.onCallback(callback)
        }
    }
}
