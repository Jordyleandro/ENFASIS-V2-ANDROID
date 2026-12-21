package com.enfasis.v2

import android.content.Context
import android.os.Handler
import android.os.Looper

object ClickEngine {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile var running: Boolean = false
        private set
    @Volatile var paused: Boolean = false
        private set
    @Volatile var completedClicks: Int = 0
        private set
    private var targetClicks = 0
    private var intervalMs = 250L
    private var x = 0f
    private var y = 0f
    private val updateListeners = linkedMapOf<String, () -> Unit>()
    private val task = Runnable { performNext() }

    fun setUpdateListener(owner: String, listener: (() -> Unit)?) {
        if (listener == null) updateListeners.remove(owner) else updateListeners[owner] = listener
    }

    fun start(context: Context): Boolean {
        if (running) {
            return true
        }
        val prefs = context.getSharedPreferences("enfasis_config", Context.MODE_PRIVATE)
        x = prefs.getFloat("x", -1f)
        y = prefs.getFloat("y", -1f)
        intervalMs = prefs.getLong("interval", 250L).coerceIn(50L, 60000L)
        targetClicks = prefs.getInt("count", 0).coerceAtLeast(0)
        if (x < 0f || y < 0f || EnfasisAccessibilityService.instance == null) return false
        completedClicks = 0
        paused = false
        running = true
        notifyUpdate()
        performNext()
        return true
    }

    fun pause() {
        if (!running || paused) return
        paused = true
        handler.removeCallbacks(task)
        notifyUpdate()
    }

    fun resume() {
        if (!running || !paused) return
        paused = false
        notifyUpdate()
        handler.post(task)
    }

    fun togglePause() {
        if (paused) resume() else pause()
    }

    fun stop() {
        handler.removeCallbacks(task)
        running = false
        paused = false
        notifyUpdate()
    }

    private fun performNext() {
        if (!running || paused) return
        if (targetClicks > 0 && completedClicks >= targetClicks) {
            stop()
            return
        }
        val service = EnfasisAccessibilityService.instance
        if (service == null) {
            stop()
            return
        }
        service.tap(x, y) { success ->
            if (!running) return@tap
            if (!success) {
                stop()
                return@tap
            }
            completedClicks++
            notifyUpdate()
            if (targetClicks > 0 && completedClicks >= targetClicks) {
                stop()
            } else if (!paused) {
                handler.postDelayed(task, intervalMs)
            }
        }
    }

    private fun notifyUpdate() {
        handler.post { updateListeners.values.toList().forEach { it.invoke() } }
    }
}
