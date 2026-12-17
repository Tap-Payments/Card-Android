package company.tap.tapcardformkit.open.web_wrapper.presentation.threeDsWebView.passkey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class PasskeyRedirectTest {

    private val decode: (String) -> ByteArray = { Base64.getDecoder().decode(it) }
    private fun urlSafe(text: String) =
        Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())

    @Test
    fun aPasskeyChallengeGoesToTheBrowser() {
        assertTrue(PasskeyRedirect.requiresSystemBrowser("https://acs.tap.company/passkey/auth_payer_abc", "auth_payer"))
    }

    @Test
    fun anyOtherChallengeStaysInTheSheet() {
        assertFalse(PasskeyRedirect.requiresSystemBrowser("https://acs.bank.com/challenge", "auth_payer"))
        assertFalse(PasskeyRedirect.requiresSystemBrowser("https://acs.tap.company/passkey/x", "tap_id"))
        assertFalse(PasskeyRedirect.requiresSystemBrowser(null, "auth_payer"))
        assertFalse(PasskeyRedirect.requiresSystemBrowser("https://acs.tap.company/passkey/x", null))
    }

    @Test
    fun theReturnLinkIsPayButtonsInAnyCase() {
        assertTrue(PasskeyRedirect.isCallback("tapcardwebsdk", "onpasskeyredirect"))
        assertTrue(PasskeyRedirect.isCallback("tapCardWebSDK", "onPasskeyRedirect"))
        assertFalse(PasskeyRedirect.isCallback("tapcardwebsdk", "onReady"))
        assertFalse(PasskeyRedirect.isCallback("https", "onpasskeyredirect"))
        assertFalse(PasskeyRedirect.isCallback(null, null))
    }

    @Test
    fun theIdentifierIsTheLastPartOfThePath() {
        assertEquals("auth_payer_sSMda29", PasskeyRedirect.authenticationIdentifier("https://acs.tap.company/v2/passkey/auth_payer_sSMda29/"))
        assertEquals("auth_payer_sSMda29", PasskeyRedirect.authenticationIdentifier("https://acs.tap.company/passkey/auth_payer_sSMda29?x=1"))
        assertNull(PasskeyRedirect.authenticationIdentifier("https://acs.tap.company"))
        assertNull(PasskeyRedirect.authenticationIdentifier(null))
    }

    @Test
    fun theKeywordIsTheIdentifierWithoutItsLastPart() {
        assertEquals("auth_payer", PasskeyRedirect.keywordFrom("auth_payer_sneBZ46"))
        assertNull(PasskeyRedirect.keywordFrom("nounderscore"))
        assertNull(PasskeyRedirect.keywordFrom(null))
    }

    @Test
    fun aUrlInDataIsHandedOverAsItIs() {
        val url = "https://sdk.tap.company/?auth_payer=auth_payer_1"

        assertEquals(url, redirection(data = url))
    }

    @Test
    fun aBase64UrlInDataIsDecodedFirst() {
        val url = "https://sdk.tap.company/?auth_payer=auth_payer_1&x=~"

        assertEquals(url, redirection(data = urlSafe(url)))
        assertEquals(url, redirection(data = Base64.getEncoder().encodeToString(url.toByteArray())))
    }

    @Test
    fun dataThatIsNotAUrlFallsBackToTheRebuiltReturnPage() {
        assertEquals(
            "https://sdk.dev.tap.company/?auth_payer=auth_payer_1",
            redirection(data = urlSafe("done"))
        )
        assertEquals("https://sdk.dev.tap.company/?auth_payer=auth_payer_1", redirection(data = null))
    }

    @Test
    fun anAddressOutsideTapAndTheReturnPageIsNotHandedOver() {
        val rebuilt = "https://sdk.dev.tap.company/?auth_payer=auth_payer_1"

        assertEquals(rebuilt, redirection(data = "https://evil.example/?auth_payer=x"))
        assertEquals(rebuilt, redirection(data = urlSafe("https://evil.example/?auth_payer=x")))
        assertEquals(rebuilt, redirection(data = "https://sdk.tap.company.evil.example/"))
        assertEquals(rebuilt, redirection(data = "http://sdk.tap.company/?auth_payer=x"))
        assertEquals(rebuilt, redirection(data = "javascript:alert(1)"))
    }

    @Test
    fun theMerchantsOwnReturnPageIsHandedOver() {
        val url = "https://merchant.example/return?auth_payer=auth_payer_1"

        assertEquals(
            url,
            PasskeyRedirect.redirectionUrl(url, "tapcardwebsdk://onpasskeyredirect",
                "https://merchant.example/return", "auth_payer", "auth_payer_1", decode)
        )
    }

    @Test
    fun aTrustedAddressIsTapOverHttpsOrTheReturnPagesOwnHost() {
        assertTrue(PasskeyRedirect.isTrustedReturnUrl("https://tap.company/x", null))
        assertTrue(PasskeyRedirect.isTrustedReturnUrl("https://SDK.TAP.COMPANY/x", null))
        assertTrue(PasskeyRedirect.isTrustedReturnUrl("https://shop.example/done", "https://shop.example/return"))

        assertFalse(PasskeyRedirect.isTrustedReturnUrl("https://eviltap.company/", null))
        assertFalse(PasskeyRedirect.isTrustedReturnUrl("https://evil.com\\@sdk.tap.company/", null))
        assertFalse(PasskeyRedirect.isTrustedReturnUrl("http://shop.example/done", "https://shop.example/return"))
        assertFalse(PasskeyRedirect.isTrustedReturnUrl("https://shop.example:8443/done", "https://shop.example/return"))
        assertFalse(PasskeyRedirect.isTrustedReturnUrl("https://other.example/done", "https://shop.example/return"))
        assertFalse(PasskeyRedirect.isTrustedReturnUrl(null, "https://shop.example/return"))
    }

    @Test
    fun withNothingToRebuildFromTheCallbackItselfIsHandedOver() {
        assertEquals(
            "tapcardwebsdk://onpasskeyredirect",
            PasskeyRedirect.redirectionUrl(null, "tapcardwebsdk://onpasskeyredirect", null, "auth_payer", "auth_payer_1", decode)
        )
    }

    @Test
    fun theRebuiltReturnPageReplacesItsQuery() {
        assertEquals(
            "https://merchant.example/return?auth_payer=auth_payer_1",
            PasskeyRedirect.assumedReturnUrl("https://merchant.example/return?old=1", "auth_payer", "auth_payer_1")
        )
        assertNull(PasskeyRedirect.assumedReturnUrl("not a url", "auth_payer", "auth_payer_1"))
        assertNull(PasskeyRedirect.assumedReturnUrl("https://x.com", "", "auth_payer_1"))
    }

    @Test
    fun textThatIsNotBase64DecodesToNothing() {
        assertNull(PasskeyRedirect.base64Text("not*base64", decode))
        // Valid base64, but not UTF-8 text.
        assertNull(PasskeyRedirect.base64Text(Base64.getEncoder().encodeToString(byteArrayOf(-1, -2, -3)), decode))
    }

    private fun redirection(data: String?) = PasskeyRedirect.redirectionUrl(
        data = data,
        callbackUrl = "tapcardwebsdk://onpasskeyredirect",
        redirectUrl = PasskeyRedirect.FALLBACK_RETURN_URL,
        keyword = "auth_payer",
        identifier = "auth_payer_1",
        decodeBase64 = decode
    )
}
