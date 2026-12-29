package com.easycontrol.grandma

import android.net.TrafficStats
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Measures real live Wi-Fi download and upload throughput in Mbps using TrafficStats.
 * Subtracting mobile bytes ensures cellular traffic is not counted as Wi-Fi speed.
 * Reports 0.00 Mbps when Wi-Fi is disconnected or idle — never shows simulated values.
 */
class WifiSpeedMonitor(
    private val isWifiConnected: () -> Boolean,
    private val onSpeedUpdated: (downloadMbps: Double, uploadMbps: Double) -> Unit
) {

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private var lastRxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastTxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastSampleTimeMs: Long = 0L

    private val sampleRunnable = object : Runnable {
        override fun run() {
            if (!running) return

            if (!isWifiConnected()) {
                resetBaseline()
                onSpeedUpdated(0.0, 0.0)
            } else {
                val nowMs = SystemClock.elapsedRealtime()
                val currentRx = getWifiRxBytes()
                val currentTx = getWifiTxBytes()

                if (currentRx != TrafficStats.UNSUPPORTED.toLong() &&
                    currentTx != TrafficStats.UNSUPPORTED.toLong() &&
                    lastRxBytes != TrafficStats.UNSUPPORTED.toLong() &&
                    lastTxBytes != TrafficStats.UNSUPPORTED.toLong() &&
                    lastSampleTimeMs > 0L
                ) {
                    val elapsedSeconds = (nowMs - lastSampleTimeMs) / 1000.0
                    if (elapsedSeconds > 0.0) {
                        val deltaRx = (currentRx - lastRxBytes).coerceAtLeast(0L)
                        val deltaTx = (currentTx - lastTxBytes).coerceAtLeast(0L)

                        val downloadMbps = (deltaRx * 8.0) / elapsedSeconds / 1_000_000.0
                        val uploadMbps = (deltaTx * 8.0) / elapsedSeconds / 1_000_000.0
                        onSpeedUpdated(downloadMbps, uploadMbps)
                    }
                } else {
                    onSpeedUpdated(0.0, 0.0)
                }

                lastRxBytes = currentRx
                lastTxBytes = currentTx
                lastSampleTimeMs = nowMs
            }

            handler.postDelayed(this, SAMPLE_INTERVAL_MS)
        }
    }

    fun start() {
        if (running) return
        running = true
        resetBaseline()
        handler.post(sampleRunnable)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(sampleRunnable)
        resetBaseline()
    }

    private fun resetBaseline() {
        lastRxBytes = getWifiRxBytes()
        lastTxBytes = getWifiTxBytes()
        lastSampleTimeMs = SystemClock.elapsedRealtime()
    }

    private fun getWifiRxBytes(): Long {
        val total = TrafficStats.getTotalRxBytes()
        if (total == TrafficStats.UNSUPPORTED.toLong()) return TrafficStats.UNSUPPORTED.toLong()
        val mobile = TrafficStats.getMobileRxBytes()
        return if (mobile == TrafficStats.UNSUPPORTED.toLong()) {
            total
        } else {
            (total - mobile).coerceAtLeast(0L)
        }
    }

    private fun getWifiTxBytes(): Long {
        val total = TrafficStats.getTotalTxBytes()
        if (total == TrafficStats.UNSUPPORTED.toLong()) return TrafficStats.UNSUPPORTED.toLong()
        val mobile = TrafficStats.getMobileTxBytes()
        return if (mobile == TrafficStats.UNSUPPORTED.toLong()) {
            total
        } else {
            (total - mobile).coerceAtLeast(0L)
        }
    }

    companion object {
        private const val SAMPLE_INTERVAL_MS = 1000L
    }
}
