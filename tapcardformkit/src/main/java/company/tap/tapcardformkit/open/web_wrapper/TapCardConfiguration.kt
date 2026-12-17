package company.tap.tapcardformkit.open.web_wrapper


import android.content.Context
import com.tap.commondatamodels.Headers
import company.tap.tapcardformkit.R
import company.tap.tapcardformkit.open.CardDataConfiguration
import company.tap.tapcardformkit.open.CardDataConfiguration.configurationsAsHashMap
import company.tap.tapcardformkit.open.TapCardStatusDelegate
import company.tap.tapcardformkit.open.web_wrapper.data.*
import company.tap.tapcardformkit.open.web_wrapper.data.network.CardConfigApi
import company.tap.tapnetworkkit.connection.NetworkApp
import company.tap.tapnetworkkit.utils.CryptoUtil


class TapCardConfiguration {

    companion object {

        /**
         * Sets the card up with the merchant's configuration and loads the card form.
         *
         * The form comes from the config api (see [CardConfigApi]): nothing is downloaded from the
         * CDN first any more, so the card starts loading at once.
         */
        fun configureWithTapCardDictionaryConfiguration(
            context: Context,
            tapCardInputViewWeb: TapCardKit?,
            tapMapConfiguration: java.util.HashMap<String, Any>,
            tapCardStatusDelegate: TapCardStatusDelegate? = null,
            cardNumber: String = "",
            cardExpiry: String = "",
        ) {
            // Whatever the last configuration left open (a scanner, a passkey) does not belong
            // to this one.
            tapCardInputViewWeb?.teardown()
            tapMapConfiguration.putAll(cardFormRequestFields())
            startSDKWithConfigs(
                tapMapConfiguration,
                tapCardInputViewWeb,
                context,
                tapCardStatusDelegate,
                cardNumber,
                cardExpiry
            )
        }

        /**
         * The fields the SDK adds to the merchant's configuration. `paymentMethod` and `platform`
         * tell the config api which form to answer with, and that it is shown inside an app.
         */
        internal fun cardFormRequestFields(): Map<String, Any> = mapOf(
            "sdkVersion" to 1,
            "paymentMethod" to "card",
            "platform" to "mobile",
        )


        fun addOperatorHeaderField(
            tapCardInputViewWeb: TapCardKit?,
            context: Context,
            publicKey: String?
        ) {
            NetworkApp.initNetwork(
                tapCardInputViewWeb?.context,
                publicKey ?: "",
                context.packageName,
                CardConfigApi.CHECKOUT_MW_BASE_URL,
                "android-cardFromKit",
                true,
                getPublicEncryptionKey(publicKey, tapCardInputViewWeb),
                null
            )
            val headers = Headers(
                application = NetworkApp.getApplicationInfo(),
                mdn = CryptoUtil.encryptJsonString(
                    context.packageName.toString(),
                    getPublicEncryptionKey(publicKey, tapCardInputViewWeb)
                )
            )

            val hashMapHeader = HashMap<String, Any>()
            hashMapHeader[HeadersMdn] = headers.mdn.toString()
            hashMapHeader[HeadersApplication] = headers.application.toString()
            configurationsAsHashMap?.put(headersKey, hashMapHeader)


        }

        private fun startSDKWithConfigs(
            tapMapConfiguration: HashMap<String, Any>,
            tapCardInputViewWeb: TapCardKit?,
            context: Context,
            tapCardStatusDelegate: TapCardStatusDelegate? = null,
            cardNumber: String = "",
            cardExpiry: String = ""
        ) {
            configurationsAsHashMap = tapMapConfiguration
            val operator = tapMapConfiguration[operatorKey] as? Map<*, *>
            val publickKey = operator?.get(publicKeyToGet)?.toString()
            CardDataConfiguration.addTapCardStatusDelegate(tapCardStatusDelegate)
            addOperatorHeaderField(
                tapCardInputViewWeb,
                context,
                publickKey
            )
            tapCardInputViewWeb?.init(cardNumber.filter { it.isDigit() }, cardExpiry)
        }


        private fun getPublicEncryptionKey(
            publicKey: String?,
            tapCardInputViewWeb: TapCardKit?
        ): String? {
            return if (publicKey?.contains("test") == true) {
                tapCardInputViewWeb?.context?.resources?.getString(R.string.enryptkey)
            } else {
                tapCardInputViewWeb?.context?.resources?.getString(R.string.prodenryptkey)
            }
        }

    }

}
