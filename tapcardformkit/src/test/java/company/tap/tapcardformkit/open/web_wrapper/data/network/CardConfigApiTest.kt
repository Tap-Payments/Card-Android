package company.tap.tapcardformkit.open.web_wrapper.data.network

import com.google.gson.JsonParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardConfigApiTest {

    @Test
    fun theConfigApiIsTheButtonConfigEndpoint() {
        assertEquals("https://mw-sdk.dev.tap.company/v2/button/config", CardConfigApi.CONFIG_API_URL)
    }

    @Test
    fun theBodyIsTheConfigurationWithTheHeadersInside() {
        val configuration = mapOf(
            "operator" to mapOf("publicKey" to "pk_test_x"),
            "paymentMethod" to "card",
        )
        val body = JsonParser.parseString(
            CardConfigApi.requestBody(configuration, mapOf("mdn" to "m", "application" to "a"))
        ).asJsonObject

        assertEquals("pk_test_x", body.getAsJsonObject("operator").get("publicKey").asString)
        assertEquals("card", body.get("paymentMethod").asString)
        assertEquals("m", body.getAsJsonObject("headers").get("mdn").asString)
        assertEquals("a", body.getAsJsonObject("headers").get("application").asString)
    }

    @Test
    fun theHeadersSentReplaceAnyInTheConfiguration() {
        val body = JsonParser.parseString(
            CardConfigApi.requestBody(mapOf("headers" to mapOf("mdn" to "old")), mapOf("mdn" to "new"))
        ).asJsonObject

        assertEquals("new", body.getAsJsonObject("headers").get("mdn").asString)
    }

    @Test
    fun aRedirectUrlIsTheCardForm() {
        val result = CardConfigApi.parseResponse(200, """{"redirect_url":"https://sdk.tap.company/v2/card?id=1"}""")

        assertEquals(CardConfigApi.Result.CardForm("https://sdk.tap.company/v2/card?id=1"), result)
    }

    @Test
    fun anErrorStatusIsAFailureCarryingTheBody() {
        val result = CardConfigApi.parseResponse(400, """{"errors":[{"description":"bad key"}]}""")

        assertTrue(result is CardConfigApi.Result.Failure)
        assertTrue((result as CardConfigApi.Result.Failure).reason.contains("bad key"))
    }

    @Test
    fun anErrorStatusWithNoBodyNamesTheStatus() {
        val result = CardConfigApi.parseResponse(502, null)

        assertEquals(CardConfigApi.Result.Failure("api error status code 502"), result)
    }

    @Test
    fun aSuccessWithoutRedirectUrlIsAFailure() {
        assertTrue(CardConfigApi.parseResponse(200, """{"id":"x"}""") is CardConfigApi.Result.Failure)
        assertTrue(CardConfigApi.parseResponse(200, """{"redirect_url":""}""") is CardConfigApi.Result.Failure)
        assertTrue(CardConfigApi.parseResponse(200, "not json") is CardConfigApi.Result.Failure)
        assertTrue(CardConfigApi.parseResponse(200, null) is CardConfigApi.Result.Failure)
    }

    @Test
    fun theErrorHandedToTheMerchantIsValidJson() {
        val json = CardConfigApi.errorJson("response error {\"a\":\"b\"}\nline")

        assertEquals("response error {\"a\":\"b\"}\nline", JSONObject(json).getString("error"))
    }

    @Test
    fun headerValuesDropWhatOkHttpRejects() {
        assertEquals("abcDEF+/=", CardConfigApi.headerValue("abc\nDEF+/=\r\n"))
        assertEquals("device=Pixel", CardConfigApi.headerValue("device=Pixelé"))
        assertEquals("", CardConfigApi.headerValue(null))
    }
}
