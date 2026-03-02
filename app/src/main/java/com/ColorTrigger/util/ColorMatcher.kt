package com.colortrigger.util

import kotlin.math.abs

object ColorMatcher {
    
    fun matchesAnyTarget(pixelColor: Int, tolerance: Int = Constants.COLOR_TOLERANCE): Boolean {
        val r = (pixelColor shr 16) and 0xFF
        val g = (pixelColor shr 8) and 0xFF
        val b = pixelColor and 0xFF
        
        return Constants.TARGET_COLORS.any { targetColor ->
            val tr = (targetColor shr 16) and 0xFF
            val tg = (targetColor shr 8) and 0xFF
            val tb = targetColor and 0xFF
            
            abs(r - tr) <= tolerance &&
            abs(g - tg) <= tolerance &&
            abs(b - tb) <= tolerance
        }
    }
}