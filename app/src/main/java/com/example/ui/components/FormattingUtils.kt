package com.example.ui.components

import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "حجم غير معروف"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    return "${formatBytes(bytesPerSec)}/ث"
}

fun formatEta(remainingBytes: Long, speedBytesPerSec: Long): String {
    if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return ""
    val seconds = (remainingBytes / speedBytesPerSec).coerceAtLeast(1L)
    return when {
        seconds < 60L -> "متبقي $seconds ث"
        seconds < 3600L -> "متبقي ${seconds / 60L} د ${seconds % 60L} ث"
        else -> "متبقي ${seconds / 3600L} س ${(seconds % 3600L) / 60L} د"
    }
}
