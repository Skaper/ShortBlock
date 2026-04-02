package com.skaper.shortblock

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button

class OverlayManager(
    private val context: Context,
    private val service: AccessibilityService
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var overlayView: View? = null
    private var mutedByUs = false

    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
    }

    fun showOverlay() {
        if (overlayView != null) {
            Log.d(TAG, "Overlay already visible, skipping")
            return
        }
        try {
            val view = LayoutInflater.from(context).inflate(R.layout.overlay_blocked, null)
            view.findViewById<Button>(R.id.btn_go_back).setOnClickListener {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                hideOverlay()
            }
            windowManager.addView(view, layoutParams)
            overlayView = view
            Log.d(TAG, "Overlay shown")
            muteAudio()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show overlay: ${e.message}")
        }
    }

    fun hideOverlay() {
        val view = overlayView ?: return
        try {
            windowManager.removeView(view)
            Log.d(TAG, "Overlay hidden")
            unmuteAudio()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to hide overlay: ${e.message}")
        } finally {
            overlayView = null
        }
    }

    private fun muteAudio() {
        if (audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
            Log.d(TAG, "Audio already muted by user, not touching it")
            mutedByUs = false
            return
        }
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_MUTE,
            0
        )
        mutedByUs = true
        Log.d(TAG, "Audio muted")
    }

    private fun unmuteAudio() {
        if (!mutedByUs) {
            Log.d(TAG, "Audio was not muted by us, skipping unmute")
            return
        }
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_UNMUTE,
            0
        )
        mutedByUs = false
        Log.d(TAG, "Audio unmuted")
    }

    fun isShowing(): Boolean = overlayView != null

    companion object {
        private const val TAG = "ShortsBlocker"
    }
}
