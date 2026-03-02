package com.colortrigger.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.colortrigger.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

class AutoSwipeAccessibilityService : AccessibilityService() {
    
    private val handler = Handler(Looper.getMainLooper())
    private var isSwiping = false
    
    companion object {
        var instance: AutoSwipeAccessibilityService? = null
            private set
    }
    
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }
    
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    
    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }
    
    fun performSwipe(
        startX: Float, 
        startY: Float,
        targetX: Float,
        targetY: Float,
        onComplete: (() -> Unit)? = null
    ) {
        if (isSwiping) return
        
        isSwiping = true
        
        CoroutineScope(Dispatchers.Main).launch {
            delay(Random.nextLong(
                Constants.DELAY_BEFORE_SWIPE_MIN, 
                Constants.DELAY_BEFORE_SWIPE_MAX
            ))
            
            val path = Path().apply {
                moveTo(startX, startY)
                val controlX = (startX + targetX) / 2 + Random.nextFloat() * 50f - 25f
                val controlY = (startY + targetY) / 2 + Random.nextFloat() * 50f - 25f
                quadTo(controlX, controlY, targetX, targetY)
            }
            
            val duration = Random.nextLong(
                Constants.SWIPE_DURATION_MIN, 
                Constants.SWIPE_DURATION_MAX
            )
            
            val gesture = GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(
                        path,
                        0,
                        duration
                    )
                )
                .build()
            
            dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    isSwiping = false
                    onComplete?.invoke()
                }
                
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    isSwiping = false
                    onComplete?.invoke()
                }
            }, handler)
        }
    }
    
    fun isReady(): Boolean = !isSwiping
}