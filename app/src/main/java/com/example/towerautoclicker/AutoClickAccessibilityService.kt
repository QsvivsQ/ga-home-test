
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

    private var running: Boolean = false
    private var clickCount: Int = 0
    private var maxClicks: Int = 0
    private var factor: Double = 1.0145
    private var currentIntervalMs: Double = 1200.0

    private val clickTask: Runnable = Runnable {
        performClick()
    }

    private fun performClick() {
        if (!running) return

        if (maxClicks > 0 && clickCount >= maxClicks) {
            stopLoop()

            Toast.makeText(
                this,
                "Лимит кликов достигнут",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val displayMetrics = resources.displayMetrics
        val x = displayMetrics.widthPixels / 2f
        val y = displayMetrics.heightPixels / 2f

        val path = Path()
        path.moveTo(x, y)

        val gesture = GestureDescription.Builder()
            .addStroke(
                GestureDescription.StrokeDescription(
                    path,
                    0L,
                    45L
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

                    scheduleNextClick()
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

    private fun scheduleNextClick() {
        if (running) {
            handler.postDelayed(
                clickTask,
                currentIntervalMs.toLong()
            )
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
