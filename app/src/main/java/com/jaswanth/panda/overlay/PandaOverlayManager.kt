package com.jaswanth.panda.overlay

import android.content.Context
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager

class PandaOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val prefs: SharedPreferences = context.getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var popupView: PandaFaceView? = null
    private var isViewAttached = false

    companion object {
        @Volatile
        private var instance: PandaOverlayManager? = null

        fun getInstance(context: Context): PandaOverlayManager {
            return instance ?: synchronized(this) {
                instance ?: PandaOverlayManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private fun isPopupAllowed(): Boolean {
        val enabled = prefs.getBoolean("popup_enabled", true)
        if (!enabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    private fun getOverlayDimensionPx(): Int {
        val sizeSetting = prefs.getString("popup_size", "medium") ?: "medium"
        val dp = when (sizeSetting) {
            "small" -> 120f
            "large" -> 200f
            else -> 160f
        }
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            context.resources.displayMetrics
        ).toInt()
    }

    private fun ensureAttached() {
        if (!isPopupAllowed() || windowManager == null) return
        if (isViewAttached && popupView != null) return

        val size = getOverlayDimensionPx()
        val layoutParams = WindowManager.LayoutParams(
            size,
            size + (size * 0.25f).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                48f,
                context.resources.displayMetrics
            ).toInt()
        }

        val view = PandaFaceView(context)
        popupView = view

        try {
            windowManager.addView(view, layoutParams)
            isViewAttached = true
        } catch (e: Exception) {
            android.util.Log.e("PandaOverlay", "Error adding overlay view", e)
            isViewAttached = false
            popupView = null
        }
    }

    fun showWake() {
        mainHandler.post {
            if (!isPopupAllowed()) return@post
            ensureAttached()
            popupView?.setState(PopupState.WAKE)
        }
    }

    fun showListening() {
        mainHandler.post {
            if (!isPopupAllowed()) return@post
            ensureAttached()
            popupView?.setState(PopupState.LISTENING)
        }
    }

    fun updateLoudness(loudness: Float) {
        mainHandler.post {
            if (isViewAttached) {
                popupView?.loudness = loudness
            }
        }
    }

    fun showProcessing(commandText: String? = null) {
        mainHandler.post {
            if (!isPopupAllowed()) return@post
            ensureAttached()
            popupView?.setState(PopupState.PROCESSING, commandText)
        }
    }

    fun showSuccess(commandName: String) {
        mainHandler.post {
            if (!isPopupAllowed()) return@post
            ensureAttached()
            popupView?.setState(PopupState.SUCCESS, commandName)
        }
    }

    fun showFailure(reason: String) {
        mainHandler.post {
            if (!isPopupAllowed()) return@post
            ensureAttached()
            popupView?.setState(PopupState.FAILURE, reason)
        }
    }

    fun hide() {
        mainHandler.post {
            if (isViewAttached && popupView != null && windowManager != null) {
                try {
                    popupView?.setState(PopupState.IDLE)
                    windowManager.removeView(popupView)
                } catch (e: Exception) {
                    android.util.Log.e("PandaOverlay", "Error removing overlay view", e)
                } finally {
                    isViewAttached = false
                    popupView = null
                }
            }
        }
    }
}
