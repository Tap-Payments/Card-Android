package company.tap.tapcardformkit.open.web_wrapper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityChecksTest {

    @Test
    fun tapHostedPageAddresses() {
        assertTrue(isTapHostedHttpsUrl("https://sdk.beta.tap.company/v2/card/wrapper?configurations="))
        assertTrue(isTapHostedHttpsUrl("https://tap.company/x"))
        assertTrue(isTapHostedHttpsUrl("HTTPS://SDK.TAP.COMPANY/v2"))
    }

    @Test
    fun otherPageAddressesAreRejected() {
        assertFalse(isTapHostedHttpsUrl(null))
        assertFalse(isTapHostedHttpsUrl(""))
        assertFalse(isTapHostedHttpsUrl("http://sdk.beta.tap.company/v2/card/wrapper"))
        assertFalse(isTapHostedHttpsUrl("https://google.com/wrapper?configurations="))
        assertFalse(isTapHostedHttpsUrl("https://sdk.tap.company.evil.com/"))
        assertFalse(isTapHostedHttpsUrl("https://eviltap.company/"))
        assertFalse(isTapHostedHttpsUrl("https://evil.com\\@sdk.tap.company/"))
        assertFalse(isTapHostedHttpsUrl("javascript:alert(1)"))
    }

    @Test
    fun threeDsAddresses() {
        assertTrue(isHttpsUrl("https://acs.somebank.com/challenge?x=1"))
        assertFalse(isHttpsUrl("http://acs.somebank.com/"))
        assertFalse(isHttpsUrl("javascript:alert(1)"))
        assertFalse(isHttpsUrl("not a url"))
        assertFalse(isHttpsUrl(null))
    }

    @Test
    fun ipAddresses() {
        assertTrue(isIpAddress("1.2.3.4"))
        assertTrue(isIpAddress("2001:db8::1"))
        assertFalse(isIpAddress("1.2.3.4');document.body.style.background='red';('"))
        assertFalse(isIpAddress("256.1.1.1"))
        assertFalse(isIpAddress(""))
    }
}
