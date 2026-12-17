package com.example.tapcardwebsdk.select_choice


import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import com.chillibits.simplesettings.core.SimpleSettings
import com.chillibits.simplesettings.core.SimpleSettingsConfig
import com.chillibits.simplesettings.tool.getPrefBooleanValue
import com.chillibits.simplesettings.tool.getPrefObserver
import com.chillibits.simplesettings.tool.getPrefStringValue
import com.chillibits.simplesettings.tool.getPrefs
import com.example.tapcardwebsdk.R
import com.example.tapcardwebsdk.main_activity.MainActivity
import com.tap.commondatamodels.TapTheme
import company.tap.tapcardformkit.getRandomNumbers
import company.tap.tapcardformkit.getRandomTrx
import company.tap.tapcardformkit.open.CardDataConfiguration

class SettingsActivity : AppCompatActivity(), SimpleSettingsConfig.PreferenceCallback {
    lateinit var settings:FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.settings_activity)
        settings = findViewById(R.id.settings)

        val configuration = SimpleSettingsConfig.Builder()
            .setActivityTitle("Configuration")
            .setPreferenceCallback(this)
            .displayHomeAsUpEnabled(false)
            .build()

//            SimpleSettings(this,configuration).show {
//
//
//
//            Section {
//                title = context.getString(R.string.operation)
//                InputPref {
//                    title = context.getString(R.string.sandbox_key)
//                    summary = "REPLACE_WITH_YOUR_KEY"
//                    defaultValue = "REPLACE_WITH_YOUR_KEY"
//                //    key="publicKey"
//
//                }
//            }
//            Section {
//                title = context.getString(R.string.scope_title)
//                DropDownPref {
//                    title = context.getString(R.string.Token)
//                    summary = "Token"
//                    simpleSummaryProvider = true
//                    entries =
//                        listOf("Token", "AuthenticatedToken", "SaveToken", "SaveAuthenticatedToken")
//                    values =
//                        listOf("Token", "AuthenticatedToken", "SaveToken", "SaveAuthenticatedToken")
//                    key="scopeKey"
//                    defaultIndex=0
//
//                }
//            }
//            Section {
//
//                title = context.getString(R.string.purpose)
//                DropDownPref {
//                    title = context.getString(R.string.purpose)
//                    summary = "PAYMENT_TRANSACTION"
//                    simpleSummaryProvider = true
//                    entries = resources.getStringArray(R.array.PurposeList).toList()
//                    values = resources.getStringArray(R.array.PurposeList).toList()
//
//                    key="purposeKey"
//                    defaultIndex=0
//
//                }
//
//            }
//            Section {
//
//
//                title = context.getString(R.string.transaction)
//                InputPref {
//                    title = context.getString(R.string.payment_agreement_id)
//                    simpleSummaryProvider = true
//                    summary = ""
//                    defaultValue = "test"
//                    key="paymentAgreementID"
//
//                }
//
//
//                InputPref {
//                    title = context.getString(R.string.payment_agreement_contract)
//                    simpleSummaryProvider = true
//                    summary = ""
//                    defaultValue = "test"
//                    key="paymentAgreementContract"
//
//                }
//            }
//            Section {
//                title = context.getString(R.string.order)
//                InputPref {
//                    title = context.getString(R.string.order_id)
//                    key="orderIdKey"
//
//                }
//                InputPref {
//                    title = context.getString(R.string.amount)
//                    summary = "2"
//                    key="amountKey"
//                    defaultValue="2"
//
//
//
//                }
//                InputPref {
//                    title = context.getString(R.string.order_desc)
//                    summary = "test"
//                    key="orderDescKey"
//                    defaultValue="test"
//
//                }
//                InputPref {
//                    title = context.getString(R.string.trans_refrence)
//                    key="transRefKey2"
//                    simpleSummaryProvider = true
//
//
//                }
//            }
//            Section {
//                title = context.getString(R.string.currency)
//                DropDownPref {
//                    entries = listOf("KWD", "AED", "SAR", "BHD")
//                    simpleSummaryProvider = true
//
//                    values = listOf("KWD", "AED", "SAR", "BHD")
//                    summary="KWD"
//                    key="selectedCurrencyKey"
//                    defaultIndex=0
//
//
//                }
//
//            }
//            Section {
//                title = context.getString(R.string.invoice)
//                InputPref {
//                    title = context.getString(R.string.invoice_id)
//                    key="invoiceIdKey"
//
//
//                }
//                InputPref {
//                    title = context.getString(R.string.merchant_id)
//                   key="merchantIdKey"
//
//
//                }
//
//            }
//
//            Section {
//                title = context.getString(R.string.features)
//                for (i in 0 until 6) {
//                    SwitchPref {
//                        title =
//                            if (i == 0) context.getString(R.string.loading) else if (i == 1) context.getString(
//                                R.string.display_payment_brands
//                            ) else if (i == 2) context.getString(R.string.display_card_scanning) else if (i == 3) context.getString(
//                                R.string.display_nfc
//                            )
//                            else if (i == 4) context.getString(R.string.saveCard) else context.getString(
//                                R.string.autoSaveCard
//                            )
//                        defaultValue = true
//                        key=if (i == 0) "showLoadingKey" else if (i == 1)"displayPymtBrndKey" else if (i == 2) "displayScannerKey" else if (i == 3) "displayNFCKey"
//                        else if (i == 4) "displaySaveCardKey" else "displayAutosaveCardKey"
//                    }
//                }
//
//            }
//            Section {
//                title = context.getString(R.string.acceptance)
//                ListPref {
//                    title = context.getString(R.string.supportedFundSource)
//                    simpleSummaryProvider = true
//                    entries = listOf("All", "Credit", "Debit")
//                    values = listOf("ALL", "CREDIT", "DEBIT")
//                    defaultIndex=2
//                    key="supportedFundSourceKey"
//
//
//                }
//                ListPref {
//                    title = context.getString(R.string.supportedPaymentAuthentications)
//                    simpleSummaryProvider = true
//                    entries = listOf("3DS")
//                    values = listOf("3DS")
//                    defaultIndex = 0
//
//                }
//                MSListPref {
//                    title = context.getString(R.string.supported_brands)
//                    simpleSummaryProvider = true
//                    entries = listOf("mada", "visa", "masterCard", "AMERICAN_EXPRESS", "omanNet", "meeza")
//                    key="selectedBrandsKey"
//
//                }
//
//            }
//            Section {
//                title = context.getString(R.string.fields)
//                SwitchPref {
//                        title =
//                           context.getString(R.string.display_holdername)
//                        defaultValue = true
//                        key="displayHoldernameKey"
//                    }
//                    SwitchPref {
//                        title =
//                           context.getString(
//                                R.string.display_CVV
//                            )
//                        defaultValue = true
//                        key="displayCVVKey"
//                    }
//
//
//            }
//            Section {
//                title = context.getString(R.string.interface_)
//                ListPref {
//                    title = context.getString(R.string.choose_language)
//                    simpleSummaryProvider = true
//                    entries = listOf("English", "العربية")
//                    values=  listOf("en", "ar")
//                   // entries=  listOf("en", "ar")
//                   defaultIndex = values.indexOf("en")
//                    key="selectedlangKey"
//
//                }
//                ListPref {
//                    title = context.getString(R.string.choose_theme)
//                    simpleSummaryProvider = true
//                    entries = listOf("Dark", "Light", "Dynamic")
//                    values = listOf("dark", "light", "dynamic")
//                    defaultIndex = 1
//                    key="selectedthemeKey"
//
//                }
//
//                ListPref {
//                    title = context.getString(R.string.card_edges)
//                    simpleSummaryProvider = true
//                    entries = listOf("Curved", "Flat")
//                    values = listOf("curved", "flat")
//                    defaultIndex = 1
//                    key="selectedcardedgeKey"
//
//                }
//                ListPref {
//                    title = context.getString(R.string.card_directions)
//                    simpleSummaryProvider = true
//                    entries = listOf("LTR", "Dynamic")
//                    values = listOf("ltr", "dynamic")
//                    defaultIndex = 1
//                    key="selectedcardirectKey"
//
//                }
//                ListPref {
//                    title = context.getString(R.string.colorStyle)
//                    simpleSummaryProvider = true
//                    entries = listOf("Colored", "Monochrome")
//                    values = listOf("colored", "monochrome")
//                    defaultIndex = 0
//                    key="selectedcolorstyleKey"
//
//                }
//                SwitchPref {
//                    title = context.getString(R.string.display_powerdby_logo)
//                    defaultValue = true
//                    key="displayPoweredByKey"
//                }
//
//            }
//            Section {
//                title = context.getString(R.string.redirect)
//                InputPref {
//                    title = context.getString(R.string.redirect_url)
//                    key="redirectUrlKey"
//
//
//                }
//
//            }
//            Section {
//                title = context.getString(R.string.post)
//                InputPref {
//                    title = context.getString(R.string.post_url)
//                    key="posturlKey"
//
//
//                }
//
//            }
//             Section {
//                    title = ""
//                    TextPref {
//                        title="Done"
//                        onClick = Preference.OnPreferenceClickListener {
//                        startTokenizationactivity()
//                            true
//                        }
//                    }
//                }
//
//
//
//        }



        migrateDefaults()

       SimpleSettings(this, configuration).show(R.xml.preferences)

        // Open the card screen straight away so a test build does not need the
        // "Done" tap first. Settings stay on the back stack: press Back to come
        // here and tweak the configuration, then it reopens with the new values.
        if (savedInstanceState == null && !autoOpenedCardScreen) {
            autoOpenedCardScreen = true
            startTokenizationactivity(finishSettings = false)
        }


//        findViewById<Preference>(R.id.dialog_preference).setOnPreferenceClickListener {
//            startTokenizationactivity()
//            true
//        }




    }


    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        val inflater = menuInflater
        inflater.inflate(R.menu.menumain, menu)
        return true
    }

    // actions on click menu items
    override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {

        R.id.action_generateRandom -> {
            findViewById<EditText>(R.id.trans_refrence).setText(getRandomTrx())
            findViewById<EditText>(R.id.order_id).setText(getRandomNumbers(17))

            Log.e("data", CardDataConfiguration.authenticationExample.toString())
            true

        }

        else -> {
            super.onOptionsItemSelected(item)
        }
    }

    override fun onPreferenceClick(context: Context, key: String): Preference.OnPreferenceClickListener? {
        return when(key) {
            "dialog_preference" ->Preference.OnPreferenceClickListener {
                startTokenizationactivity()
                true
            }
            "cardNumberKey" ->{
                Preference.OnPreferenceClickListener {
                    (it as EditTextPreference).setOnBindEditTextListener { editText ->
                        editText.inputType =
                            InputType.TYPE_CLASS_NUMBER // set only numbers allowed to input
                        editText.selectAll() // select all text
                        val maxLength = 16
                        editText.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(maxLength)) // set maxLength to 2
                    }
                    true
                }
            }
            else -> super.onPreferenceClick(context, key)
        }
    }
    /**
     * Bound from settings_activity.xml with android:onClick, which resolves by
     * reflection and needs the View overload - without it the button throws.
     */
    fun startTokenizationactivity(view: View) = startTokenizationactivity()

    fun startTokenizationactivity(finishSettings: Boolean = true) {


        getPrefObserver(this@SettingsActivity, "amountKey", Observer<String> { value ->
            println("vall"+value)
        })

        println("vall ss"+getPrefs().getString("selectedlangKey","en"))
            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("languageSelected", if (getPrefStringValue("selectedlangKey","") == "0") "en" else getPrefStringValue("selectedlangKey", default = "en"))
            // "device" means follow the system; an explicit light/dark choice is kept.
            intent.putExtra("themeSelected", getPrefStringValue("selectedthemeKey", "device"))
            intent.putExtra("selectedCardBrand", getPrefBooleanValue("displayPymtBrndKey",true))
            intent.putExtra("showHideScanner", getPrefBooleanValue("displayScannerKey",true))
            intent.putExtra("showHideNFC", getPrefBooleanValue("displayNFCKey",true))
            intent.putExtra("selectedCurrency", getPrefStringValue("selectedCurrencyKey","KWD"))
            intent.putExtra("selectedCardType", getPrefStringValue("supx`portedFundSourceKey","ALL"))
            intent.putExtra("showLoadingState", getPrefBooleanValue("showLoadingKey",true))
            intent.putExtra("selectedCardEdge", getPrefStringValue("selectedcardedgeKey", "curved"))
            intent.putExtra("selectedCardDirection", if (getPrefStringValue("selectedcardirectKey","") == "0") "ltr" else getPrefStringValue("selectedcardirectKey","dynamic"))
            /**
             * new configs
             */
            intent.putExtra("orderId", getPrefStringValue("orderIdKey",""))
            intent.putExtra("orderDescription", getPrefStringValue("orderDescKey","test"))
            intent.putExtra("transactionRefrence",getPrefStringValue("orderTransactionRefrence",""))
            intent.putExtra("invoiceId",getPrefStringValue("invoiceIdKey",""))
            intent.putExtra("postUrl", getPrefStringValue("posturlKey",""))

            /**
             * added newly
             */

            Log.e("cardBrands",  getPrefs().getStringSet("selectedBrandsKey",null).toString())
            intent.putExtra("amount", getPrefStringValue("amountKey","1"))
        val cardBrandArrayList = arrayListOf<String>()
        getPrefs().getStringSet("selectedBrandsKey",null)?.forEachIndexed { index, s ->
            cardBrandArrayList.add(s)

        }

        val cardFundSources = arrayListOf<String>()
        getPrefs().getStringSet("supportedFundSourceKey",null)?.forEachIndexed { index, s ->
            cardFundSources.add(s)

        }




        intent.putStringArrayListExtra("cardBrands", cardBrandArrayList)
        intent.putStringArrayListExtra("cardFundSources", cardFundSources)


            intent.putExtra("showPowerdBy", getPrefBooleanValue("displayPoweredByKey",true))
            // The sandbox key the Card-iOS example uses: with the placeholder the card form
            // answers "invalid api key".
            intent.putExtra("publicKey", getPrefStringValue("publicKey", SANDBOX_PUBLIC_KEY))
            intent.putExtra("merchantId", getPrefStringValue("merchantIdKey","1124340"))

            /**
             * new config
             */
            intent.putExtra("scope", getPrefStringValue("scopeKey","Token"))

            intent.putExtra("purpose", getPrefStringValue("purposeKey","PAYMENT_TRANSACTION"))
            intent.putExtra("saveCard", getPrefBooleanValue("displaySaveCardKey",true))
            intent.putExtra("autoSaveCard", getPrefBooleanValue("displayAutosaveCardKey",true))
            intent.putExtra("redirectURL", getPrefStringValue("redirectUrlKey",""))
            intent.putExtra("selectedColorStyle", getPrefStringValue("selectedcolorstyleKey","colored"))
            intent.putExtra("cardHolder",  getPrefBooleanValue("displayHoldernameKey",true))
            intent.putExtra("cvv",getPrefBooleanValue("displayCVVKey",true))
        intent.putExtra("custIdKey",getPrefStringValue("custIdKey",""))
        intent.putExtra("cardNumberKey",getPrefStringValue("cardNumberKey",""))
        intent.putExtra("cardNameKey",getPrefStringValue("cardNameKey",""))
        intent.putExtra("cardExpiryKey", if (getPrefStringValue("cardExpiryKey","") == "1") "" else  getPrefStringValue("cardExpiryKey",""))



            if (finishSettings) finish()
            startActivity(intent)



    }

    /**
     * Earlier builds persisted "light" and "flat" as the dropdown defaults, which would
     * otherwise read as a deliberate user choice forever. Move those installs onto the
     * new defaults once; anything the user picks afterwards is kept.
     */
    private fun migrateDefaults() {
        val prefs = getPrefs()
        // preferences.xml used to default the key to a placeholder, and the settings screen saves
        // an XML default the first time it opens, so older installs have the placeholder on disk.
        if (prefs.getString(PUBLIC_KEY_PREF, null) == PLACEHOLDER_PUBLIC_KEY) {
            prefs.edit().putString(PUBLIC_KEY_PREF, SANDBOX_PUBLIC_KEY).apply()
        }
        if (prefs.getBoolean(MIGRATED_KEY, false)) return
        prefs.edit()
            .putString("selectedthemeKey", "device")
            .putString("selectedcardedgeKey", "curved")
            .putBoolean(MIGRATED_KEY, true)
            .apply()
    }

    private companion object {
        /** Survives Back from the card screen, so the auto-open happens once per launch. */
        private var autoOpenedCardScreen = false
        private const val MIGRATED_KEY = "defaultsMigratedToDeviceTheme"
        private const val PUBLIC_KEY_PREF = "publicKey"
        private const val PLACEHOLDER_PUBLIC_KEY = "REPLACE_WITH_YOUR_KEY"
        /** Keep in step with the publicKey default in res/xml/preferences.xml. */
        private const val SANDBOX_PUBLIC_KEY = "pk_test_YhUjg9PNT8oDlKJ1aE2fMRz7"
    }
}
