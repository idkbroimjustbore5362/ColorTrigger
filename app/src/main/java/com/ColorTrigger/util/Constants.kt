package com.colortrigger.util

import android.graphics.Color

object Constants {
    const val DEFAULT_CAPTURE_WIDTH = 150
    const val DEFAULT_CAPTURE_HEIGHT = 150
    const val COLOR_TOLERANCE = 15
    const val CAPTURE_INTERVAL_MS = 16L
    const val DELAY_BEFORE_SWIPE_MIN = 100L
    const val DELAY_BEFORE_SWIPE_MAX = 250L
    const val SWIPE_DURATION_MIN = 150L
    const val SWIPE_DURATION_MAX = 400L
    const val COOLDOWN_MIN = 500L
    const val COOLDOWN_MAX = 1200L
    const val DEFAULT_SWIPE_START_X_PERCENT = 0.15f
    const val DEFAULT_SWIPE_START_Y_PERCENT = 0.5f
    
    val TARGET_COLORS = listOf(
        Color.rgb(222, 132, 255),
        Color.rgb(238, 143, 211),
        Color.rgb(253, 118, 255),
        Color.rgb(255, 150, 235)
    )
    
    const val CHANNEL_ID = "ColorTriggerService"
    const val NOTIFICATION_ID = 1
}