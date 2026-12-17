package company.tap.tapcardformkit.open.web_wrapper

import org.junit.Assert.assertEquals
import org.junit.Test

class TapCardConfigurationTest {

    @Test
    fun theConfigApiIsToldThisIsTheCardFormInsideAnApp() {
        val fields = TapCardConfiguration.cardFormRequestFields()

        assertEquals("card", fields["paymentMethod"])
        assertEquals("mobile", fields["platform"])
        assertEquals(1, fields["sdkVersion"])
    }

    @Test
    fun theCancelErrorIsUnchangedForMerchantsWhoReadIt() {
        assertEquals("User canceled 3ds", USER_CANCELED_3DS)
    }
}
