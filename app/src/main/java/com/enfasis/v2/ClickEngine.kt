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
    private var autoPauseEveryClicks = 0
    private var autoPauseDurationMs = 0L
    private var intervalMs = 250L
    private var delayMs = 0L
    private var paceProtectionEnabled = false
    private var x = 0f
    private var y = 0f
    private val updateListeners = linkedMapOf<String, () -> Unit>()
    private val task = Runnable { performNext() }
    private val autoResumeTask = Runnable {
        if (running && paused) {
            paused = false
            notifyUpdate()
            handler.post(task)
        }
    }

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
        delayMs = prefs.getLong("delay_ms", 0L).coerceIn(0L, 60000L)
        paceProtectionEnabled = prefs.getBoolean("pace_protection", false)
        targetClicks = prefs.getInt("count", 0).coerceAtLeast(0)
        autoPauseEveryClicks = prefs.getInt("auto_pause_every", 0).coerceAtLeast(0)
        autoPauseDurationMs = prefs.getLong("auto_pause_duration", 0L).coerceIn(0L, 600000L)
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
        handler.removeCallbacks(autoResumeTask)
        notifyUpdate()
    }

    fun resume() {
        if (!running || !paused) return
        handler.removeCallbacks(autoResumeTask)
        paused = false
        notifyUpdate()
        handler.post(task)
    }

    fun togglePause() {
        if (paused) resume() else pause()
    }

    fun stop() {
        handler.removeCallbacks(task)
        handler.removeCallbacks(autoResumeTask)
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
            } else if (!paused && autoPauseEveryClicks > 0 &&
                autoPauseDurationMs >= 1000L &&
                completedClicks % autoPauseEveryClicks == 0
            ) {
                paused = true
                notifyUpdate()
                handler.postDelayed(autoResumeTask, autoPauseDurationMs)
            } else if (!paused && paceProtectionEnabled && completedClicks % 50 == 0) {
                paused = true
                notifyUpdate()
                handler.postDelayed(autoResumeTask, 3000L)
            } else if (!paused) {
                val configuredWait = intervalMs + delayMs
                val protectedWait = if (paceProtectionEnabled) configuredWait.coerceAtLeast(500L) else configuredWait
                handler.postDelayed(task, protectedWait)
            }
        }
    }

    private fun notifyUpdate() {
        handler.post { updateListeners.values.toList().forEach { it.invoke() } }
    }
}
