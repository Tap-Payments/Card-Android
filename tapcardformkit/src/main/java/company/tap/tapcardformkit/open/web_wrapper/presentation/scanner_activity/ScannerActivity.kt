package company.tap.tapcardformkit.open.web_wrapper.presentation.scanner_activity

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import company.tap.cardlenskit.camera.CardlensCameraView
import company.tap.cardlenskit.camera.CardlensFrame
import company.tap.cardlenskit.scan.CardScanner
import company.tap.cardlenskit.scan.ScannedCard
import company.tap.tapcardformkit.R
import company.tap.tapcardformkit.open.CardDataConfiguration
import company.tap.tapcardformkit.open.web_wrapper.TapCardKit
import company.tap.taplocalizationkit.LocalizationManager
import java.lang.ref.WeakReference
import java.util.Locale

private const val CAMERA_PERMISSION_REQUEST_CODE = 200

/**
 * The card scanner: the back camera in a card-shaped frame, read on the phone by CardlensKit.
 *
 * CardlensCameraView reads the text in the frame, a few times a second, and CardScanner decides
 * when enough frames agree on the card. The corners light up as the scanner finds a card and reads
 * its number. Once it has the card, the number, name and expiry are drawn over the camera for a
 * second, with a success vibration, so the payer sees what was read, and then the card fills the
 * card form and the scanner closes.
 *
 * Only the frame is camera: the camera reads what the payer sees, so text around the card is not
 * read. The same screen as the iOS SDK's TapScannerViewController.
 */
class ScannerActivity : AppCompatActivity() {

    private val scanner = CardScanner()
    private var camera: CardlensCameraView? = null

    private lateinit var frame: FrameLayout
    private lateinit var brackets: ScanFrameView
    private lateinit var captured: View
    private lateinit var torchButton: ImageButton

    /** Waits out the moment the read card is shown, before handing it to the form. */
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openScanner = WeakReference(this)
        // The SDK's language, not the phone's, before any string is read: the buttons' labels
        // and the camera message.
        CardDataConfiguration.lanuage?.let { LocalizationManager.setLocale(this, Locale.forLanguageTag(it)) }
        setContentView(R.layout.scanner_activity)
        // Black behind the bars too. From Android 15 the screen is drawn edge to edge, under them.
        window.decorView.setBackgroundColor(Color.BLACK)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.BLACK
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.BLACK
        }

        val root = findViewById<View>(R.id.scanner_root)
        // Edge to edge on Android 15 and later: keep the buttons clear of the status bar and cutout.
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        frame = findViewById(R.id.scanner_frame)
        brackets = findViewById(R.id.scanner_brackets)
        captured = findViewById(R.id.scanner_captured)
        torchButton = findViewById(R.id.scanner_torch)

        val cornerRadius = 16 * resources.displayMetrics.density
        frame.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
            }
        }
        frame.clipToOutline = true

        findViewById<View>(R.id.scanner_close).setOnClickListener { finish() }

        // Only a camera with a flash gets the button.
        torchButton.visibility =
            if (packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) View.VISIBLE else View.GONE
        torchButton.setOnClickListener {
            camera?.let { it.torch = !it.torch }
            updateTorchButton()
        }
        updateTorchButton()

        if (hasCameraPermission()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST_CODE)
        }
    }

    override fun onResume() {
        super.onResume()
        if (scanner.card == null) brackets.startSweep()
    }

    override fun onPause() {
        brackets.stopSweep()
        super.onPause()
    }

    override fun onDestroy() {
        if (openScanner?.get() === this) openScanner = null
        handler.removeCallbacksAndMessages(null)
        camera?.release()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != CAMERA_PERMISSION_REQUEST_CODE) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            Toast.makeText(this, R.string.scanner_camera_denied, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** The camera goes under the brackets, filling the frame, and starts reading. */
    private fun startCamera() {
        if (camera != null) return
        val view = CardlensCameraView(this).apply {
            lifecycleOwner = this@ScannerActivity
            // A card-trained digit model alongside the text reader: ML Kit alone
            // misreads raised (embossed) card numbers.
            detectsDigits = true
            onFrameRead = ::read
        }
        frame.addView(view, 0, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        camera = view
    }

    // ---- Scanning

    /** Counts one frame, and hands the card on once the scanner has settled on it. */
    private fun read(cameraFrame: CardlensFrame) {
        val card = scanner.read(cameraFrame)
        if (card == null) {
            brackets.showPhase(scanner.phase)
            return
        }
        camera?.active = false
        showCaptured(card)
        frame.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY
        )
        handler.postDelayed({ fillForm(card) }, CardScanner.CAPTURED_HOLD_MS)
    }

    /**
     * The card into the card form: the number as digits only, the expiry as MM/YY, as the NFC
     * reader gives it. The payer types the CVV.
     */
    private fun fillForm(card: ScannedCard) {
        TapCardKit.fillCardNumber(
            cardNumber = card.number.filter { it in '0'..'9' },
            expiryDate = card.expiry.orEmpty(),
            cvv = "",
            cardHolderName = card.holderName.orEmpty(),
        )
        finish()
    }

    // ---- Drawing

    /**
     * What was read, over the camera: the number across the middle, the name and the expiry along
     * the bottom, where they sit on the card itself, on a scrim so the white text reads.
     */
    private fun showCaptured(card: ScannedCard) {
        brackets.showCaptured()
        findViewById<TextView>(R.id.scanner_captured_number).text = card.number
        findViewById<TextView>(R.id.scanner_captured_name).text = card.holderName.orEmpty()
        findViewById<TextView>(R.id.scanner_captured_expiry).text = card.expiry.orEmpty()
        captured.alpha = 0f
        captured.visibility = View.VISIBLE
        // A polite live region (the layout): showing it is what a screen reader announces.
        captured.animate().alpha(1f).setDuration(CAPTURED_FADE_MS).start()
    }

    private fun updateTorchButton() {
        val on = camera?.torch == true
        torchButton.setImageResource(if (on) R.drawable.ic_scanner_torch_on else R.drawable.ic_scanner_torch_off)
        torchButton.setColorFilter(if (on) TORCH_ON_COLOR else Color.WHITE)
        torchButton.contentDescription = getString(if (on) R.string.scanner_torch_off else R.string.scanner_torch_on)
    }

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

        /** How long the read card takes to fade in over the camera. */
        private const val CAPTURED_FADE_MS = 200L

        /** iOS's system yellow, the colour of a lit torch on the iOS scanner. */
        private val TORCH_ON_COLOR = Color.rgb(255, 204, 0)
    }
}
