package company.tap.tapcardformkit.open


import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.util.Log
import com.tap.commondatamodels.Customer
import com.tap.commondatamodels.TapAuthentication
import com.tap.commondatamodels.TapCardConfigurations
import company.tap.tapcardformkit.R
import company.tap.tapcardformkit.open.web_wrapper.TapCardConfiguration
import company.tap.tapcardformkit.open.web_wrapper.TapCardKit
import company.tap.tapcardformkit.open.web_wrapper.internal.ThemeManager
import company.tap.taplocalizationkit.LocalizationManager

import java.util.*

/**
 * Created by AhlaamK on 3/23/22.

Copyright (c) 2022    Tap Payments.
All rights reserved.
 **/
@SuppressLint("StaticFieldLeak")
object CardDataConfiguration {

    private var tapCardStatusDelegate: TapCardStatusDelegate? = null

    var configurations: TapCardConfigurations? = null
        get() = field
        set(value) {
            field = value
        }

    var customerExample: Customer? = null
        get() = field
        set(value) {
            field = value
        }

    var authenticationExample: TapAuthentication? = null
        get() = field
        set(value) {
            field = value
        }


    var configurationsAsHashMap: HashMap<String, Any>? = null
        get() = field
        set(value) {
            field = value
        }

    var lanuage: String? = null
        get() = field
        set(value) {
            field = value
        }


    fun setTheme(
        context: Context?,
        resources: Resources?,
        urlString: String?,
        urlPathLocal: Int?,
        fileName: String?
    ) {
        if (resources != null && urlPathLocal != null) {
            if (fileName != null && fileName.contains("dark")) {
                if (urlPathLocal != null) {
                    ThemeManager.loadTapTheme(resources, urlPathLocal, "darktheme")
                }
            } else {
                if (urlPathLocal != null) {
                    ThemeManager.loadTapTheme(resources, urlPathLocal, "lighttheme")
                }
            }
        } else if (urlString != null) {
            if (context != null) {
                ThemeManager.loadTapTheme(context, urlString, "lighttheme")
            }
        }

    }

    fun setLocale(
        context: Context,
        languageString: String,
        urlString: String?,
        resources: Resources?,
        urlPathLocal: Int?
    ) {
        LocalizationManager.setLocale(context, Locale(languageString))
        lanuage = languageString
        if (resources != null && urlPathLocal != null) {
            LocalizationManager.loadTapLocale(resources, R.raw.lang)
        } else if (urlString != null) {
            if (context != null) {
                LocalizationManager.loadTapLocale(context, urlString)

            }
        }

    }

    fun setCustomer(customer: Customer) {
        customerExample = customer
    }


    fun setTapAuthentication(tapAuthentication: TapAuthentication) {
        authenticationExample = tapAuthentication
    }

    fun addTapCardStatusDelegate(_tapCardStatuDelegate: TapCardStatusDelegate?) {
        this.tapCardStatusDelegate = _tapCardStatuDelegate


    }

    fun getTapCardStatusListener(): TapCardStatusDelegate? {
        return tapCardStatusDelegate
    }

    fun generateToken(tapCardKit: TapCardKit) {
        tapCardKit.generateTapToken()
    }

    fun initializeSDK(
        activity: Activity,
        configurations: HashMap<String, Any>,
        tapCardStatusDelegate: TapCardStatusDelegate ,
        tapCardKit: TapCardKit,
        cardNumber: String = "",
        cardExpiry: String = ""
    ) {
        TapCardConfiguration.configureWithTapCardDictionaryConfiguration(
            context = activity,
            tapCardInputViewWeb = tapCardKit,
            tapMapConfiguration = configurations,
            tapCardStatusDelegate = tapCardStatusDelegate,
            cardNumber = cardNumber ?: "", cardExpiry = cardExpiry ?: ""
        )

    }


}

interface TapCardStatusDelegate {

    fun onCardSuccess(data: String)


    fun onCardReady() {}

    fun onCardFocus() {}

    fun onBindIdentification(data: String) {}

    fun onValidInput(isValid: String)

    fun onInValidInput(isValid: Boolean)


    fun onCardError(error: String)

    fun onHeightChange(heightChange: String) {}

    fun onChangeSaveCard(enabled: Boolean) {}

    /**
     * The payer backed out of 3DS (its Back button) or of a passkey (came back to the app without
     * finishing it). The card form is loaded again. [onCardError] with "User canceled 3ds" still
     * follows, as before, for merchants who already read it to spot a cancel.
     */
    fun onCanceled() {}

    /** The payer tapped the scan-card button. The scanner opens after this. */
    fun onScannerClick() {}

    /**
     * A 3DS page is about to open.
     * @param data the redirect details the card form sent, as JSON: `threeDsUrl`, `redirectUrl`,
     * `keyword` and `powered`
     */
    fun onThreeDSRedirect(data: String) {}


}
