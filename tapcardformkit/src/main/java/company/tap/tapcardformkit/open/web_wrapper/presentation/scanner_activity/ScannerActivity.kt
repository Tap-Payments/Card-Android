package company.tap.tapcardformkit.open.web_wrapper.presentation.scanner_activity

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.webkit.WebView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.lang.ref.WeakReference


import company.tap.tapcardformkit.open.web_wrapper.internal.scanner.TapScannerCallback
import company.tap.tapcardformkit.open.web_wrapper.internal.scanner.TapTextRecognitionCallBack
import company.tap.tapcardformkit.open.web_wrapper.internal.scanner.TapCard
import company.tap.tapcardformkit.open.web_wrapper.internal.scanner.CameraFragment
import company.tap.tapcardformkit.open.web_wrapper.internal.scanner.TapTextRecognitionML

import company.tap.tapcardformkit.R
import company.tap.tapcardformkit.open.web_wrapper.TapCardKit
import company.tap.tapcardformkit.open.web_wrapper.TapCardKit.Companion.fillCardNumber

private const val SCAN_CARD_ID = 101
private const val CAMERA_PERMISSION_REQUEST_CODE = 200

class ScannerActivity : AppCompatActivity(), TapTextRecognitionCallBack, TapScannerCallback{
    //InlineViewCallback {
    lateinit var webView: WebView
    private var textRecognitionML: TapTextRecognitionML? = null

    companion object {
        private var openScanner: WeakReference<ScannerActivity>? = null

        /** True while a scanner the card opened is on screen. One at a time. */
        internal val isOpen: Boolean
            get() = openScanner?.get()?.isFinishing == false

        /** Closes the scanner, when one is open. Used when the card is set up again. */
        internal fun close() {
            openScanner?.get()?.finish()
            openScanner = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openScanner = WeakReference(this)
        setContentView(company.tap.tapcardformkit.R.layout.scanner_activity)

        textRecognitionML = TapTextRecognitionML(this)
        textRecognitionML?.addTapScannerCallback(this)

//
//        val chooseImageIntent = Intent(
//            this,
//            CameraActivity::class.java
//        )
//        startActivity(chooseImageIntent)
      //  val intent = ScanCardIntent.Builder(this).build()
      //  startActivityForResult(intent, SCAN_CARD_ID)
        if (isCameraPermissionGranted()) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.inline_container, CameraFragment())
                .commit()

        }else  requestCameraPermission()

//        supportFragmentManager
//            .beginTransaction()
//            .replace(company.tap.tapcardformkit.R.id.inline_container, CameraFragment())
//            .commit()
//

    }

    override fun onRestart() {
        super.onRestart()
        //finish()
    }


    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            SCAN_CARD_ID -> if (resultCode == Activity.RESULT_OK) {
               /* val card = data!!.getParcelableExtra<Card>(ScanCardIntent.RESULT_PAYCARDS_CARD)
                if (card != null) {
                    fillCardNumber(cardNumber = card?.cardNumber.toString(), cardHolderName =card?.cardHolderName ?: "" , cvv ="" , expiryDate =card?.expirationDate ?: "" )
                    setResult(Activity.RESULT_OK, data)
                    finish()
                }*/
            }
            else -> super.onActivityResult(requestCode, resultCode, data)
        }
    }



    override fun onRecognitionSuccess(card: TapCard?) {
      //  if (card?.cardNumber != null && card.cardHolder != null && card.expirationDate != null) {
        if (card?.cardNumber != null ) {
            fillCardNumber(
                cardNumber = card?.cardNumber.toString(),
                cardHolderName = card?.cardHolder ?: "",
                cvv = "",
                expiryDate = card.expirationDate ?: ""
            )
          //  incrementalCount = 0
        }
    }

    override fun onRecognitionFailure(error: String?) {
        Toast.makeText(this@ScannerActivity, error?.toString(), Toast.LENGTH_LONG).show()
    }

    override fun onReadSuccess(card: TapCard?) {
//        Toast.makeText(this@ScannerActivity, card?.cardNumber.toString(), Toast.LENGTH_LONG).show()
        //  if (card?.cardNumber != null && card.cardHolder != null && card.expirationDate != null) {
        if (card?.cardNumber != null && card.expirationDate !=null ) {
            fillCardNumber(
                cardNumber = card?.cardNumber.toString(),
                cardHolderName = card?.cardHolder ?: "",
                cvv = "",
                expiryDate = card.expirationDate ?: ""
            )
            //  incrementalCount = 0
        }
        finish()

    }

    override fun onReadFailure(error: String?) {
        Toast.makeText(this@ScannerActivity, error?.toString(), Toast.LENGTH_LONG).show()

    }

  /*  override fun onScanCardFailed(e: Exception?) {
        Toast.makeText(this@ScannerActivity, e?.message.toString(), Toast.LENGTH_LONG).show()
    }

    override fun onScanCardFinished(card: Card?, cardImage: ByteArray?) {
        Toast.makeText(this@ScannerActivity, card?.cardNumber.toString(), Toast.LENGTH_LONG).show()

    }*/
    override fun onDestroy() {
        if (openScanner?.get() === this) openScanner = null
        super.onDestroy()
    }

    override fun onBackPressed() {
        super.onBackPressed()
        finish()

    }
    private fun isCameraPermissionGranted(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestCameraPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.CAMERA),
            CAMERA_PERMISSION_REQUEST_CODE
        )
    }

    private fun openCameraFragment() {
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.inline_container, CameraFragment())
            .commit()
    }
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCameraFragment()
            } else {
                Toast.makeText(this, "Camera permission denied", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }



}
