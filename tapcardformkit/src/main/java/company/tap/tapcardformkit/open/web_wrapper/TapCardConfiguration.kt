package company.tap.tapcardformkit.open.web_wrapper


import android.content.Context
import android.util.Log
import com.tap.commondatamodels.Headers
import company.tap.tapcardformkit.R
import company.tap.tapcardformkit.open.CardDataConfiguration
import company.tap.tapcardformkit.open.CardDataConfiguration.configurationsAsHashMap
import company.tap.tapcardformkit.open.TapCardStatusDelegate
import company.tap.tapcardformkit.open.web_wrapper.ApiService.BASE_URL
import company.tap.tapcardformkit.open.web_wrapper.data.*
import company.tap.tapcardformkit.open.web_wrapper.data.cache.pref.Pref
import company.tap.tapcardformkit.open.web_wrapper.data.network.model.TapSDKConfigUrlResponse
import company.tap.tapnetworkkit.connection.NetworkApp
import company.tap.tapnetworkkit.utils.CryptoUtil
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch


class TapCardConfiguration {

    companion object {
        private val retrofit3 = RetrofitClient.getClient3()
        private val tapSDKConfigsUrl = retrofit3.create(TapSDKConfigUrls::class.java)
        private var dynamicBaseUrlResponse: String? = null

        @OptIn(DelicateCoroutinesApi::class)
        fun configureWithTapCardDictionaryConfiguration(
            context: Context,
            tapCardInputViewWeb: TapCardKit?,
            tapMapConfiguration: java.util.HashMap<String, Any>,
            tapCardStatusDelegate: TapCardStatusDelegate? = null,
            cardNumber: String = "",
            cardExpiry: String = "",
        ) {

            MainScope().launch {
                val cachedConfig = readCachedSDKConfig(context)
                if (cachedConfig == null) {
                    // First launch: nothing to start from, so wait for the config as before.
                    getTapSDKConfigUrls(
                        tapMapConfiguration,
                        tapCardInputViewWeb,
                        context,
                        tapCardStatusDelegate,
                        cardNumber,
                        cardExpiry
                    )
                } else {
                    // Start at once with the config of the last launch, then refresh it for the
                    // next one. A change published on the CDN takes effect one launch later.
                    applySDKConfig(cachedConfig)
                    tapMapConfiguration.put("sdkVersion", 1)
                    startSDKWithConfigs(
                        tapMapConfiguration,
                        tapCardInputViewWeb,
                        context,
                        tapCardStatusDelegate,
                        cardNumber,
                        cardExpiry
                    )
                    try {
                        cacheSDKConfig(context, tapSDKConfigsUrl.getSDKConfigUrl())
                    } catch (e: Exception) {
                        Log.e("error Config", e.message.toString())
                    }
                }
            }


            /*  GlobalScope.launch {
           // delay(1800)

            with(tapMapConfiguration) {
                configurationsAsHashMap = tapMapConfiguration
                val operator = configurationsAsHashMap?.get(operatorKey) as HashMap<*, *>
                val publickKey = operator.get(publicKeyToGet)
                addOperatorHeaderField(
                    tapCardInputViewWeb,
                    context,
                    publickKey.toString()
                )
                DataConfiguration.addTapCardStatusDelegate(tapCardStatusDelegate)
                tapCardInputViewWeb?.init(cardNumber.filter { it.isDigit() }, cardExpiry)


            }*/
        }


        fun addOperatorHeaderField(
            tapCardInputViewWeb: TapCardKit?,
            context: Context,
            publicKey: String?
        ) {
            NetworkApp.initNetwork(
                tapCardInputViewWeb?.context,
                publicKey ?: "",
                context.packageName,
                BASE_URL.replace("wrapper?configurations=", ""),//adjusting as its not mattering now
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


        private suspend fun getTapSDKConfigUrls(
            tapMapConfiguration: HashMap<String, Any>,
            tapCardInputViewWeb: TapCardKit?,
            context: Context,
            tapCardStatusDelegate: TapCardStatusDelegate?,
            cardNumber: String,
            cardExpiry: String
        ) {

            try {
                /**
                 * request to get Tap configs
                 */

                val tapSDKConfigUrlResponse = tapSDKConfigsUrl.getSDKConfigUrl()
                applySDKConfig(tapSDKConfigUrlResponse)
                cacheSDKConfig(context, tapSDKConfigUrlResponse)

                tapMapConfiguration.put("sdkVersion",1)
                startSDKWithConfigs(
                    tapMapConfiguration,
                    tapCardInputViewWeb,
                    context,
                    tapCardStatusDelegate,
                    cardNumber,
                    cardExpiry
                )

            } catch (e: Exception) {
                BASE_URL = urlWebStarter

                startSDKWithConfigs(
                    tapMapConfiguration,
                    tapCardInputViewWeb,
                    context,
                    tapCardStatusDelegate,
                    cardNumber,
                    cardExpiry
                )
                Log.e("error Config", e.message.toString())
            }
        }

        /**
         * Takes the card page address from the CDN file only when it is on Tap's own https hosts.
         * The file isn't signed, so its encryption keys are never used: the keys ship with the
         * SDK (see [getPublicEncryptionKey]).
         */
        private fun applySDKConfig(config: TapSDKConfigUrlResponse) {
            if (isTapHostedHttpsUrl(config.baseURL)) urlWebStarter = config.baseURL
            BASE_URL = urlWebStarter
        }

        private fun cacheSDKConfig(context: Context, config: TapSDKConfigUrlResponse) {
            if (isTapHostedHttpsUrl(config.baseURL)) Pref.setValue(context, cachedBaseUrlKey, config.baseURL)
        }

        /** @return the page address stored by the last good download, or null if there is none. */
        private fun readCachedSDKConfig(context: Context): TapSDKConfigUrlResponse? {
            val baseUrl = Pref.getValue(context, cachedBaseUrlKey, "")
            if (!isTapHostedHttpsUrl(baseUrl)) return null
            return TapSDKConfigUrlResponse(baseUrl, "", "")
        }

        private const val cachedBaseUrlKey = "cachedSdkConfigBaseUrl"

        private fun startSDKWithConfigs(
            tapMapConfiguration: HashMap<String, Any>,
            tapCardInputViewWeb: TapCardKit?,
            context: Context,
            tapCardStatusDelegate: TapCardStatusDelegate? = null,
            cardNumber: String = "",
            cardExpiry: String = ""
        ) {
            with(tapMapConfiguration) {
                configurationsAsHashMap = tapMapConfiguration
                val operator = configurationsAsHashMap?.get(operatorKey) as HashMap<*, *>
                val publickKey = operator.get(publicKeyToGet)
                addOperatorHeaderField(
                    tapCardInputViewWeb,
                    context,
                    publickKey.toString()
                )
                CardDataConfiguration.addTapCardStatusDelegate(tapCardStatusDelegate)
                tapCardInputViewWeb?.init(cardNumber.filter { it.isDigit() }, cardExpiry)


            }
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




