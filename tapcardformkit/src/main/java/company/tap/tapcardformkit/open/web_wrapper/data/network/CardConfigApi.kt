package company.tap.tapcardformkit.open.web_wrapper.data.network

import com.google.gson.Gson
import company.tap.tapcardformkit.open.web_wrapper.data.HeadersApplication
import company.tap.tapcardformkit.open.web_wrapper.data.HeadersMdn
import company.tap.tapcardformkit.open.web_wrapper.data.headersKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Asks the config api for the card form, the way Card-iOS and Pay-Button-iOS do.
 *
 * The merchant's configuration is POSTed as the body, and the api answers with the `redirect_url`
 * of a card form that already knows it. So the configuration no longer travels inside the address
 * the web view loads (it used to be `…/card/wrapper?configurations=<the whole config>`).
 */
internal object CardConfigApi {

    /** The base url of the checkout middleware, the config api lives under it. */
    // TODO: dev only until the config api is deployed to production. Release blocker.
    const val CHECKOUT_MW_BASE_URL = "https://mw-sdk.dev.tap.company/v2/"

    /** The config api: takes the card configuration, answers with the card form to load. */
    const val CONFIG_API_URL = "${CHECKOUT_MW_BASE_URL}button/config"

    private const val REDIRECT_URL_KEY = "redirect_url"
    private const val TIMEOUT_SECONDS = 10L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    /** What the config api answered: the card form to load, or why there is none. */
    sealed class Result {
        data class CardForm(val url: String) : Result()
        data class Failure(val reason: String) : Result()
    }

    /**
     * The body sent to the config api: the configuration, with the `mdn` / `application` headers
     * inside it under `headers`, where the card form reads them.
     */
    fun requestBody(configuration: Map<String, Any?>, headers: Map<String, String>): String {
        val body = LinkedHashMap<String, Any?>(configuration)
        body[headersKey] = headers
        return Gson().toJson(body)
    }

    /**
     * Reads the config api's answer.
     * @param statusCode the http status code
     * @param body the response body, or null when there was none
     */
    fun parseResponse(statusCode: Int, body: String?): Result {
        val text = body.orEmpty()
        if (statusCode !in 200..299) {
            return Result.Failure("api error ${text.ifBlank { "status code $statusCode" }}")
        }
        val redirectUrl = try {
            JSONObject(text).optString(REDIRECT_URL_KEY, "")
        } catch (e: JSONException) {
            ""
        }
        if (redirectUrl.isBlank()) return Result.Failure("response error $text")
        return Result.CardForm(redirectUrl)
    }

    /**
     * The JSON handed to `onCardError` when the card form can't be loaded. Valid JSON, so a merchant
     * who parses what `onCardError` gives does not trip over it.
     */
    fun errorJson(reason: String): String = JSONObject().put("error", reason).toString()

    /**
     * A value OkHttp accepts as an http header. It throws on line breaks (base64 wrapped at 76
     * characters has them) and on anything outside printable ASCII (a device name can have it).
     * The body keeps the exact values, so only the copy on the request itself is cleaned.
     */
    fun headerValue(value: String?): String =
        value.orEmpty().filter { it in ' '..'~' }.trim()

    /**
     * Calls the config api. Runs on the IO dispatcher, safe to call from the main thread.
     * @param configuration the card configuration, as it should reach the card form
     * @param headers the `mdn` and `application` headers, encrypted with the keys built into the SDK
     */
    suspend fun requestCardFormUrl(
        configuration: Map<String, Any?>,
        headers: Map<String, String>
    ): Result = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder()
                .url(CONFIG_API_URL)
                .post(requestBody(configuration, headers).toRequestBody(JSON_MEDIA_TYPE))
                .addHeader("Accept", "application/json")
                .addHeader(HeadersApplication, headerValue(headers[HeadersApplication]))
                .addHeader(HeadersMdn, headerValue(headers[HeadersMdn]))
                .build()
        } catch (e: Exception) {
            return@withContext Result.Failure("request error ${e.message}")
        }
        try {
            client.newCall(request).execute().use { response ->
                parseResponse(response.code, response.body?.string())
            }
        } catch (e: IOException) {
            Result.Failure("network error ${e.message}")
        }
    }

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
}
