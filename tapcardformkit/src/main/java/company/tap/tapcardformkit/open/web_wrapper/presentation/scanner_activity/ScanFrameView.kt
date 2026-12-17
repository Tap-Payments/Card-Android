package company.tap.tapcardformkit.open.web_wrapper.presentation.scanner_activity

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import company.tap.cardlenskit.scan.CardScanner

/**
 * What is drawn over the camera while it scans: a bracket in each corner of the frame, lit up as
 * the scanner gets further, and a line sweeping the frame so the camera reads as scanning, not as
 * a still picture. The same as the iOS scanner's.
 *
 * The line does not move when the phone's animations are turned off (Settings → Accessibility →
 * Remove animations), Android's Reduce Motion.
 */
internal class ScanFrameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density

    /** How far in from the frame's edge the brackets sit, how long each arm is, and how thick. */
    private val bracketInset = 12 * density
    private val bracketArm = 28 * density

    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(179, 255, 255, 255)
    }
    private val brackets = Path()

    /** Where the sweeping line is, from 0 (top) to 1 (bottom); null when it is not shown. */
    private var sweep: Float? = null
    private var sweepAnimator: ValueAnimator? = null

    init {
        // Nothing here takes a touch: the buttons around the frame stay the only targets.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        showPhase(CardScanner.Phase.SEARCHING)
    }

    /**
     * The corners light up as the scanner gets further: faint while it looks, half once it sees a
     * card, fully once it is reading a number.
     */
    fun showPhase(phase: CardScanner.Phase) {
        bracketPaint.color = when (phase) {
            CardScanner.Phase.SEARCHING -> Color.argb(153, 255, 255, 255)
            CardScanner.Phase.ANALYSING -> withAlpha(GREEN, 153)
            CardScanner.Phase.READING -> GREEN
        }
        invalidate()
    }

    /** The card is read: full green, and the line stops. */
    fun showCaptured() {
        bracketPaint.color = GREEN
        stopSweep()
    }

    fun startSweep() {
        if (sweepAnimator != null || !animationsEnabled()) return
        sweepAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SWEEP_MS
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                sweep = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopSweep() {
        sweepAnimator?.cancel()
        sweepAnimator = null
        sweep = null
        invalidate()
    }

    override fun onDetachedFromWindow() {
        stopSweep()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        val left = bracketInset
        val top = bracketInset
        val right = width - bracketInset
        val bottom = height - bracketInset
        brackets.reset()
        brackets.moveTo(left, top + bracketArm)
        brackets.lineTo(left, top)
        brackets.lineTo(left + bracketArm, top)
        brackets.moveTo(right - bracketArm, top)
        brackets.lineTo(right, top)
        brackets.lineTo(right, top + bracketArm)
        brackets.moveTo(right, bottom - bracketArm)
        brackets.lineTo(right, bottom)
        brackets.lineTo(right - bracketArm, bottom)
        brackets.moveTo(left + bracketArm, bottom)
        brackets.lineTo(left, bottom)
        brackets.lineTo(left, bottom - bracketArm)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        sweep?.let { progress ->
            val y = bracketInset + (height - bracketInset * 2) * progress
            canvas.drawRect(bracketInset, y - density, width - bracketInset, y + density, sweepPaint)
        }
        canvas.drawPath(brackets, bracketPaint)
    }

    /** False when the payer has turned animations off, the closest Android has to Reduce Motion. */
    private fun animationsEnabled(): Boolean =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

    private companion object {
        /** One pass of the line, top to bottom. */
        const val SWEEP_MS = 1_600L

        /** iOS's system green, the colour the iOS scanner's corners turn. */
        val GREEN = Color.rgb(52, 199, 89)

        fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
