package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {

    fun formatBytes(bytes: Long): String {
        val absB = abs(bytes).toDouble()
        return when {
            absB >= 1_073_741_824.0 -> String.format(Locale.US, "%.2f GB", absB / 1_073_741_824.0)
            absB >= 1_048_576.0 -> String.format(Locale.US, "%.1f MB", absB / 1_048_576.0)
            absB >= 1024.0 -> String.format(Locale.US, "%.0f KB", absB / 1024.0)
            else -> "${absB.toLong()} B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        val b = bytesPerSec.coerceAtLeast(0L).toDouble()
        return when {
            b >= 1_048_576.0 -> String.format(Locale.US, "%.2f MB/s", b / 1_048_576.0)
            b >= 1024.0 -> String.format(Locale.US, "%.1f KB/s", b / 1024.0)
            else -> "${b.toLong()} B/s"
        }
    }

    fun formatDuration(elapsedMs: Long): String {
        val totalSec = (elapsedMs / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatTimeShort(timestampMs: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))

    fun formatExpiryRemaining(expireEpochSeconds: Long): String {
        if (expireEpochSeconds <= 0L) return "نامحدود"
        val nowSec = System.currentTimeMillis() / 1000L
        val diff = expireEpochSeconds - nowSec
        if (diff <= 0L) return "منقضی شده"
        val days = diff / 86_400L
        val hours = (diff % 86_400L) / 3_600L
        return if (days > 0) "$days روز مانده" else "$hours ساعت مانده"
    }

    fun formatRelativeTime(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "هنوز همگام نشده"
        val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60 -> "چند لحظه پیش"
            diffSec < 3600 -> "${diffSec / 60} دقیقه پیش"
            diffSec < 86400 -> "${diffSec / 3600} ساعت پیش"
            else -> "${diffSec / 86400} روز پیش"
        }
    }
}
