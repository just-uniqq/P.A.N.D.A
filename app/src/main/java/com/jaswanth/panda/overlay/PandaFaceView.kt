package com.jaswanth.panda.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.provider.Settings
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.sin

enum class PopupState {
    IDLE,
    WAKE,
    LISTENING,
    PROCESSING,
    SUCCESS,
    FAILURE
}

class PandaFaceView(context: Context) : View(context) {

    var state: PopupState = PopupState.IDLE
        private set

    var loudness: Float = 0.0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            if (state == PopupState.LISTENING) {
                invalidate()
            }
        }

    var commandName: String? = null
        private set

    var failureReason: String? = null
        private set

    private var scaleMultiplier: Float = 1.0f
    private var shakeOffsetX: Float = 0.0f
    private var processingDotIndex: Int = 0

    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val blackFeaturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A1A1A")
        style = Paint.Style.FILL
    }

    private val eyeWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4DD0E1")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CAF50")
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
        textAlign = Paint.Align.CENTER
        setShadowLayer(8f, 0f, 2f, Color.BLACK)
    }

    private val reasonTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF8A80")
        textSize = 28f
        textAlign = Paint.Align.CENTER
        setShadowLayer(6f, 0f, 2f, Color.BLACK)
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80DEEA")
        style = Paint.Style.FILL
    }

    private var wakeAnimator: ValueAnimator? = null
    private var shakeAnimator: ValueAnimator? = null
    private var processingAnimator: ValueAnimator? = null

    init {
        contentDescription = "Panda voice assistant popup"
        isFocusable = false
        isClickable = false
    }

    private fun areAnimationsEnabled(): Boolean {
        val duration = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
        } catch (_: Exception) {
            1.0f
        }
        return duration > 0f
    }

    fun setState(newState: PopupState, label: String? = null) {
        state = newState
        when (newState) {
            PopupState.WAKE -> {
                commandName = null
                failureReason = null
                shakeOffsetX = 0f
                if (areAnimationsEnabled()) {
                    wakeAnimator?.cancel()
                    wakeAnimator = ValueAnimator.ofFloat(0.3f, 1.0f).apply {
                        duration = 450
                        interpolator = OvershootInterpolator(1.8f)
                        addUpdateListener {
                            scaleMultiplier = it.animatedValue as Float
                            alpha = it.animatedFraction
                            invalidate()
                        }
                        start()
                    }
                } else {
                    scaleMultiplier = 1.0f
                    alpha = 1.0f
                    invalidate()
                }
            }
            PopupState.LISTENING -> {
                wakeAnimator?.cancel()
                shakeAnimator?.cancel()
                processingAnimator?.cancel()
                commandName = null
                failureReason = null
                shakeOffsetX = 0f
                alpha = 1.0f
                invalidate()
            }
            PopupState.PROCESSING -> {
                commandName = label
                failureReason = null
                shakeOffsetX = 0f
                processingAnimator?.cancel()
                if (areAnimationsEnabled()) {
                    processingAnimator = ValueAnimator.ofInt(0, 3).apply {
                        duration = 800
                        repeatCount = ValueAnimator.INFINITE
                        addUpdateListener {
                            processingDotIndex = it.animatedValue as Int
                            invalidate()
                        }
                        start()
                    }
                } else {
                    invalidate()
                }
            }
            PopupState.SUCCESS -> {
                processingAnimator?.cancel()
                commandName = label
                failureReason = null
                shakeOffsetX = 0f
                scaleMultiplier = 1.0f
                postDelayed({
                    if (state == PopupState.SUCCESS) {
                        setState(PopupState.LISTENING)
                    }
                }, 600)
                invalidate()
            }
            PopupState.FAILURE -> {
                processingAnimator?.cancel()
                commandName = null
                failureReason = label ?: "Failed"
                if (areAnimationsEnabled()) {
                    shakeAnimator?.cancel()
                    shakeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 600
                        addUpdateListener {
                            val fraction = it.animatedFraction
                            shakeOffsetX = (sin(fraction * Math.PI * 8.0) * 16.0 * (1.0 - fraction)).toFloat()
                            invalidate()
                        }
                        start()
                    }
                } else {
                    shakeOffsetX = 0f
                    invalidate()
                }
                postDelayed({
                    if (state == PopupState.FAILURE) {
                        setState(PopupState.LISTENING)
                    }
                }, 600)
            }
            PopupState.IDLE -> {
                wakeAnimator?.cancel()
                shakeAnimator?.cancel()
                processingAnimator?.cancel()
                commandName = null
                failureReason = null
                scaleMultiplier = 1.0f
                shakeOffsetX = 0f
                invalidate()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == PopupState.IDLE) return

        canvas.save()
        canvas.translate(shakeOffsetX, 0f)

        val cx = width / 2f
        val cy = (height * 0.44f)

        // Dynamic scale based on loudness (1.0x to 1.6x)
        val dynamicScale = if (state == PopupState.LISTENING) {
            val breath = (sin(System.currentTimeMillis() / 400.0) * 0.03).toFloat()
            scaleMultiplier * (1.0f + (loudness * 0.6f) + breath)
        } else {
            scaleMultiplier
        }

        canvas.scale(dynamicScale, dynamicScale, cx, cy)

        val faceRadius = width * 0.28f

        // Draw Soft Ring in Listening / Processing states
        when (state) {
            PopupState.LISTENING -> {
                val ringRadius = faceRadius * (1.25f + loudness * 0.25f)
                ringPaint.color = Color.parseColor("#4DD0E1")
                ringPaint.strokeWidth = 6f + (loudness * 8f)
                canvas.drawCircle(cx, cy, ringRadius, ringPaint)
            }
            PopupState.PROCESSING -> {
                // Ring becomes 3 dots
                val dotRadius = 9f
                val spacing = 32f
                val dotY = cy + faceRadius * 1.35f
                for (i in 0..2) {
                    dotPaint.alpha = if (i == processingDotIndex) 255 else 90
                    canvas.drawCircle(cx + (i - 1) * spacing, dotY, dotRadius, dotPaint)
                }
            }
            PopupState.SUCCESS -> {
                ringPaint.color = Color.parseColor("#4CAF50")
                ringPaint.strokeWidth = 8f
                canvas.drawCircle(cx, cy, faceRadius * 1.25f, ringPaint)
            }
            PopupState.FAILURE -> {
                ringPaint.color = Color.parseColor("#E53935")
                ringPaint.strokeWidth = 8f
                canvas.drawCircle(cx, cy, faceRadius * 1.25f, ringPaint)
            }
            else -> {}
        }

        // Draw Ears (Black circles)
        val earRadius = faceRadius * 0.38f
        val earOffsetX = faceRadius * 0.72f
        val earOffsetY = -faceRadius * 0.72f
        canvas.drawCircle(cx - earOffsetX, cy + earOffsetY, earRadius, blackFeaturePaint)
        canvas.drawCircle(cx + earOffsetX, cy + earOffsetY, earRadius, blackFeaturePaint)

        // Draw Face Base (White circle)
        canvas.drawCircle(cx, cy, faceRadius, facePaint)

        // Draw Eye Patches (Tilted black ovals)
        val patchW = faceRadius * 0.46f
        val patchH = faceRadius * 0.58f
        val eyeSpacing = faceRadius * 0.40f
        val eyeLevelY = cy - faceRadius * 0.08f

        // Left eye patch
        canvas.save()
        canvas.rotate(-22f, cx - eyeSpacing, eyeLevelY)
        val leftPatchRect = RectF(
            cx - eyeSpacing - patchW / 2f,
            eyeLevelY - patchH / 2f,
            cx - eyeSpacing + patchW / 2f,
            eyeLevelY + patchH / 2f
        )
        canvas.drawOval(leftPatchRect, blackFeaturePaint)
        canvas.restore()

        // Right eye patch
        canvas.save()
        canvas.rotate(22f, cx + eyeSpacing, eyeLevelY)
        val rightPatchRect = RectF(
            cx + eyeSpacing - patchW / 2f,
            eyeLevelY - patchH / 2f,
            cx + eyeSpacing + patchW / 2f,
            eyeLevelY + patchH / 2f
        )
        canvas.drawOval(rightPatchRect, blackFeaturePaint)
        canvas.restore()

        // Draw White Eyes & Black Pupils
        val eyeRadius = faceRadius * 0.12f
        val pupilRadius = eyeRadius * 0.55f

        canvas.drawCircle(cx - eyeSpacing, eyeLevelY, eyeRadius, eyeWhitePaint)
        canvas.drawCircle(cx + eyeSpacing, eyeLevelY, eyeRadius, eyeWhitePaint)
        canvas.drawCircle(cx - eyeSpacing, eyeLevelY, pupilRadius, pupilPaint)
        canvas.drawCircle(cx + eyeSpacing, eyeLevelY, pupilRadius, pupilPaint)

        // Draw Nose (Black rounded triangle/oval)
        val noseW = faceRadius * 0.22f
        val noseH = faceRadius * 0.14f
        val noseY = cy + faceRadius * 0.22f
        val noseRect = RectF(cx - noseW / 2f, noseY - noseH / 2f, cx + noseW / 2f, noseY + noseH / 2f)
        canvas.drawOval(noseRect, blackFeaturePaint)

        // Draw Mouth (Subtle gentle smile curve)
        val mouthY = noseY + faceRadius * 0.16f
        val mouthPath = Path().apply {
            moveTo(cx - faceRadius * 0.18f, mouthY)
            quadTo(cx, mouthY + faceRadius * 0.12f, cx + faceRadius * 0.18f, mouthY)
        }
        val mouthPaint = Paint(blackFeaturePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(mouthPath, mouthPaint)

        // Success State: Green checkmark over the face
        if (state == PopupState.SUCCESS) {
            val checkPath = Path().apply {
                moveTo(cx - faceRadius * 0.35f, cy)
                lineTo(cx - faceRadius * 0.08f, cy + faceRadius * 0.28f)
                lineTo(cx + faceRadius * 0.40f, cy - faceRadius * 0.22f)
            }
            canvas.drawPath(checkPath, checkPaint)
        }

        canvas.restore()

        // Draw Matched Command Name or Failure Reason below the panda
        val bannerY = height * 0.88f
        if (!commandName.isNullOrBlank() && state != PopupState.LISTENING) {
            canvas.drawText(commandName!!, cx, bannerY, textPaint)
        } else if (!failureReason.isNullOrBlank() && state == PopupState.FAILURE) {
            canvas.drawText(failureReason!!, cx, bannerY, reasonTextPaint)
        }
    }
}
