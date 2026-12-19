
package com.example.towerautoclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import kotlin.math.max

class AutoClickAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    private var running = false
    private var clickCount = 0
    private var maxClicks = 0
    private var factor = 1.0145
    private var currentIntervalMs = 1200.0

    private val clickTask = object : Runnable {
        override fun run() {
            if (!running) return

            if (maxClicks > 0 && clickCount >= maxClicks) {
                stopLoop()

                Toast.makeText(
                    this@AutoClickAccessibilityService,
                    "Лимит кликов достигнут",
                    Toast.LENGTH_SHORT
                ).show()

                return
            }

            val dm = resources.displayMetrics
            val x = dm.widthPixels / 2f
            val y = dm.heightPixels / 2f

            val path = Path().apply {
                moveTo(x, y)
            }

            val gesture = GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(
                        path,
                        0,
                        45
                    )
                )
                .build()

            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {

                    override fun onCompleted(
                        gestureDescription: GestureDescription?
                    ) {
                        if (!running) return

                        clickCount++

                        currentIntervalMs = max(
                            150.0,
                            currentIntervalMs / factor
                        )

                        handler.postDelayed(
                            clickTask,
                            currentIntervalMs.toLong()
                        )
                    }

                    override fun onCancelled(
                        gestureDescription: GestureDescription?
                    ) {
                        stopLoop()
                    }
                },
                null
            )

            if (!accepted) {
                stopLoop()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    fun startLoop(
        intervalMs: Long,
        accelerationFactor: Double,
        limit: Int
    ) {
        stopLoop()

        clickCount = 0
        maxClicks = limit
        factor = accelerationFactor
        currentIntervalMs = intervalMs.toDouble()

        running = true
        handler.post(clickTask)
    }

    fun stopLoop() {
        running = false
        handler.removeCallbacks(clickTask)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // События специальных возможностей не используются.
    }

    override fun onInterrupt() {
        stopLoop()
    }

    override fun onDestroy() {
        stopLoop()

        if (instance === this) {
            instance = null
        }

        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: AutoClickAccessibilityService? = null
            private set
    }
}
