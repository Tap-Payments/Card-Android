package company.tap.tapcardformkit.open.web_wrapper.internal

import android.util.Log
import company.tap.tapcardformkit.BuildConfig

private const val TAG = "TapCard"

/**
 * Logs one step of the card's flow (config api, form load, scanner, passkey, cancel), in debug
 * builds of the SDK only. Never pass a whole server response or card data to it.
 */
internal fun tapLog(message: String) {
    if (BuildConfig.DEBUG) Log.d(TAG, message)
}
