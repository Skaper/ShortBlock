package com.skaper.shortblock

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ShortsBlockerService : AccessibilityService() {

    private lateinit var overlayManager: OverlayManager
    private val handler = Handler(Looper.getMainLooper())
    private var debounceRunnable: Runnable? = null

    companion object {
        private const val TAG = "ShortsBlocker"
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayManager = OverlayManager(this, this)

        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            packageNames = arrayOf(YOUTUBE_PACKAGE)
            notificationTimeout = 100
        }
        serviceInfo = info

        Log.d(TAG, "Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        if (pkg != YOUTUBE_PACKAGE) {
            if (overlayManager.isShowing()) {
                Log.d(TAG, "Left YouTube (pkg=$pkg) — hiding overlay")
                handler.post { overlayManager.hideOverlay() }
            }
            return
        }

        val eventTypeName = AccessibilityEvent.eventTypeToString(event.eventType)
        val className = event.className?.toString() ?: ""
        Log.d(TAG, "Event: type=$eventTypeName | class=$className")

        debounceRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable { analyzeScreen(event) }
        debounceRunnable = runnable
        handler.post(runnable)
    }

    private fun analyzeScreen(event: AccessibilityEvent) {
        try {
            val byClassName = checkEventClass(event)
            val byShortsTab = checkShortsTabSelected()

            val shortsDetected = byClassName || byShortsTab

            Log.d(TAG, "Analysis: byClassName=$byClassName | byShortsTab=$byShortsTab → detected=$shortsDetected")

            if (shortsDetected) {
                overlayManager.showOverlay()
            } else if (overlayManager.isShowing()) {
                overlayManager.hideOverlay()
            }
        } catch (e: Exception) {
            Log.d(TAG, "Detection error: ${e.message}")
        }
    }

    // Variant 2: className from the event contains "shorts"
    private fun checkEventClass(event: AccessibilityEvent): Boolean {
        val className = event.className?.toString() ?: return false
        val matched = className.contains("shorts", ignoreCase = true)
        if (matched) {
            Log.d(TAG, "[V2] className match: $className")
        }
        return matched
    }

    // Variant 1: the "Shorts" tab in the bottom nav bar is selected
    private fun checkShortsTabSelected(): Boolean {
        val root = rootInActiveWindow ?: run {
            Log.d(TAG, "[V1] rootInActiveWindow is null")
            return false
        }
        return try {
            findShortsTabSelected(root)
        } finally {
            root.recycle()
        }
    }

    private fun findShortsTabSelected(node: AccessibilityNodeInfo): Boolean {
        val text = node.text?.toString() ?: ""
        val desc = node.contentDescription?.toString() ?: ""
        val viewId = node.viewIdResourceName ?: ""
        val selected = node.isSelected
        val checked = node.isChecked

        // Log every node that mentions "shorts" so we can see its state
        if (text.contains("shorts", ignoreCase = true) ||
            desc.contains("shorts", ignoreCase = true) ||
            viewId.contains("shorts", ignoreCase = true)
        ) {
            Log.d(TAG, "[V1] Shorts node → text='$text' desc='$desc' viewId='$viewId' selected=$selected checked=$checked class=${node.className}")
            if (selected || checked) {
                Log.d(TAG, "[V1] Shorts tab is SELECTED")
                return true
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findShortsTabSelected(child)
            child.recycle()
            if (found) return true
        }
        return false
    }

    override fun onInterrupt() {
        Log.d(TAG, "Service interrupted")
        overlayManager.hideOverlay()
    }

    override fun onDestroy() {
        super.onDestroy()
        debounceRunnable?.let { handler.removeCallbacks(it) }
        overlayManager.hideOverlay()
        Log.d(TAG, "Service destroyed")
    }
}
