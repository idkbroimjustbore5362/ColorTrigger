package com.colortrigger.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.PointF
import android.graphics.Rect
import androidx.lifecycle.AndroidViewModel
import com.colortrigger.service.ScreenCaptureService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TriggerState(
    val isRunning: Boolean = false,
    val isConfigured: Boolean = false,
    val detectionRect: Rect? = null,
    val swipeStartPoint: PointF? = null,
    val isSelectingDetection: Boolean = false,
    val isSelectingSwipeStart: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    
    private val _state = MutableStateFlow(TriggerState())
    val state: StateFlow<TriggerState> = _state.asStateFlow()
    
    fun startSelectingDetectionArea() {
        _state.update { it.copy(isSelectingDetection = true) }
    }
    
    fun startSelectingSwipeStart() {
        _state.update { it.copy(isSelectingSwipeStart = true) }
    }
    
    fun setDetectionArea(rect: Rect) {
        _state.update { current ->
            val newState = current.copy(
                detectionRect = rect,
                isSelectingDetection = false
            )
            newState.copy(
                isConfigured = newState.detectionRect != null && newState.swipeStartPoint != null
            )
        }
    }
    
    fun setSwipeStartPoint(point: PointF) {
        _state.update { current ->
            val newState = current.copy(
                swipeStartPoint = point,
                isSelectingSwipeStart = false
            )
            newState.copy(
                isConfigured = newState.detectionRect != null && newState.swipeStartPoint != null
            )
        }
    }
    
    fun startService(resultCode: Int, resultData: Intent) {
        val currentState = _state.value
        val detectionRect = currentState.detectionRect ?: return
        val swipeStart = currentState.swipeStartPoint ?: PointF(
            getScreenWidth() * 0.15f,
            getScreenHeight() * 0.5f
        )
        
        val context = getApplication<Application>()
        val intent = Intent(context, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_START
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, resultData)
            putExtra(ScreenCaptureService.EXTRA_CAPTURE_X, detectionRect.left)
            putExtra(ScreenCaptureService.EXTRA_CAPTURE_Y, detectionRect.top)
            putExtra(ScreenCaptureService.EXTRA_CAPTURE_WIDTH, detectionRect.width())
            putExtra(ScreenCaptureService.EXTRA_CAPTURE_HEIGHT, detectionRect.height())
            putExtra(ScreenCaptureService.EXTRA_SWIPE_START_X, swipeStart.x)
            putExtra(ScreenCaptureService.EXTRA_SWIPE_START_Y, swipeStart.y)
        }
        
        context.startForegroundService(intent)
        _state.update { it.copy(isRunning = true) }
    }
    
    fun stopService() {
        val context = getApplication<Application>()
        val intent = Intent(context, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        }
        context.startService(intent)
        _state.update { it.copy(isRunning = false) }
    }
    
    private fun getScreenWidth(): Float {
        return getApplication<Application>().resources.displayMetrics.widthPixels.toFloat()
    }
    
    private fun getScreenHeight(): Float {
        return getApplication<Application>().resources.displayMetrics.heightPixels.toFloat()
    }
    
    override fun onCleared() {
        super.onCleared()
        if (_state.value.isRunning) {
            stopService()
        }
    }
}