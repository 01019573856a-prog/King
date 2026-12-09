package com.example.ui.components

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.os.Build
import android.util.Rational
import androidx.media3.common.VideoSize

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun VideoSize?.toSafePipRational(): Rational {
    val w = this?.width ?: 16
    val h = this?.height ?: 9
    if (w <= 0 || h <= 0) return Rational(16, 9)
    val ratio = w.toDouble() / h.toDouble()
    return when {
        ratio > 2.35 -> Rational(235, 100)
        ratio < 0.43 -> Rational(100, 235)
        else -> Rational(w, h)
    }
}

fun buildPipParams(
    videoSize: VideoSize?,
    autoEnter: Boolean,
    sourceRect: Rect? = null,
): PictureInPictureParams? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(videoSize.toSafePipRational())
    if (sourceRect != null && !sourceRect.isEmpty) {
        builder.setSourceRectHint(sourceRect)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnter)
    }
    return builder.build()
}

fun Context.enterVideoPipMode(videoSize: VideoSize?, sourceRect: Rect? = null): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val activity = findActivity() ?: return false
    val params = buildPipParams(videoSize = videoSize, autoEnter = true, sourceRect = sourceRect)
        ?: return false
    return runCatching {
        activity.enterPictureInPictureMode(params)
    }.getOrDefault(false)
}
