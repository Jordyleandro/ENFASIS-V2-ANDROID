package com.enfasis.v2

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Measures TCP connection setup time to BoomBang's public HTTPS host.
 * This is a connectivity indicator, not the game's internal/server tick ping.
 */
object PingMonitor {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var requestInProgress = false

    fun measure(onResult: (Long?) -> Unit) {
        if (requestInProgress) return
        requestInProgress = true
        executor.execute {
            val result = try {
                val startedAt = SystemClock.elapsedRealtime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("boombang.tv", 443), 3000)
                }
                (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            } catch (_: Exception) {
                null
            } finally {
                requestInProgress = false
            }
            mainHandler.post { onResult(result) }
        }
    }
}
