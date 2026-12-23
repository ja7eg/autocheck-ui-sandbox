package com.handleprobe.clicker

import android.content.Context
import android.content.res.Configuration

data class DisplaySignature(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val orientation: String
)

object TargetManager {

    fun currentDisplaySignature(context: Context): DisplaySignature {
        val metrics = context.resources.displayMetrics
        val orient = if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            "landscape"
        } else {
            "portrait"
        }
        return DisplaySignature(
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels,
            densityDpi = metrics.densityDpi,
            orientation = orient
        )
    }

    fun isCalibrationValid(
        calibration: TargetCalibrationRecord?,
        current: DisplaySignature
    ): Boolean {
        if (calibration == null) return true
        return calibration.screenWidth == current.widthPx &&
            calibration.screenHeight == current.heightPx &&
            calibration.densityDpi == current.densityDpi &&
            calibration.orientation == current.orientation
    }
}
