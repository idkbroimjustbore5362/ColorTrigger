package com.colortrigger.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.colortrigger.MainActivity
import com.colortrigger.R
import com.colortrigger.util.ColorMatcher
import com.colortrigger.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class ScreenCaptureService : Service() {
    
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    
    private var captureX = 0
    private var captureY = 0
    private var captureWidth = Constants.DEFAULT_CAPTURE_WIDTH
    private var captureHeight = Constants.DEFAULT_CAPTURE_HEIGHT
    
    private var swipeStartX = 0f
    private var swipeStartY = 0f
    
    private var screenWidth = 0
    private var screenHeight = 0
    
    private val isRunning = AtomicBoolean(false)
    private var cooldownUntil = 0L
    private val handler = Handler(Looper.getMainLooper())
    
    companion object {
        const val ACTION_START = "START_CAPTURE"
        const val ACTION_STOP = "STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_CAPTURE_X = "capture_x"
        const val EXTRA_CAPTURE_Y = "capture_y"
        const val EXTRA_CAPTURE_WIDTH = "capture_width"
        const val EXTRA_CAPTURE_HEIGHT = "capture_height"
        const val EXTRA_SWIPE_START_X = "swipe_start_x"
        const val EXTRA_SWIPE_START_Y = "swipe_start_y"
    }
    
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        
        val metrics = DisplayMetrics()
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager.defaultDisplay.getMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        
        swipeStartX = screenWidth * Constants.DEFAULT_SWIPE_START_X_PERCENT
        swipeStartY = screenHeight * Constants.DEFAULT_SWIPE_START_Y_PERCENT
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startCapture(intent)
            ACTION_STOP -> stopCapture()
        }
        return START_STICKY
    }
    
    private fun startCapture(intent: Intent) {
        if (isRunning.get()) return
        
        captureX = intent.getIntExtra(EXTRA_CAPTURE_X, 0)
        captureY = intent.getIntExtra(EXTRA_CAPTURE_Y, 0)
        captureWidth = intent.getIntExtra(EXTRA_CAPTURE_WIDTH, Constants.DEFAULT_CAPTURE_WIDTH)
        captureHeight = intent.getIntExtra(EXTRA_CAPTURE_HEIGHT, Constants.DEFAULT_CAPTURE_HEIGHT)
        
        intent.getFloatExtra(EXTRA_SWIPE_START_X, -1f).takeIf { it >= 0 }?.let { 
            swipeStartX = it 
        }
        intent.getFloatExtra(EXTRA_SWIPE_START_Y, -1f).takeIf { it >= 0 }?.let { 
            swipeStartY = it 
        }
        
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
        val resultData = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
        
        if (resultCode == -1 || resultData == null) {
            stopSelf()
            return
        }
        
        startForeground(Constants.NOTIFICATION_ID, createNotification())
        
        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = projectionManager.getMediaProjection(resultCode, resultData).apply {
            registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopCapture()
                }
            }, handler)
        }
        
        setupImageReader()
        isRunning.set(true)
        
        scope.launch {
            captureLoop()
        }
    }
    
    private fun setupImageReader() {
        imageReader = ImageReader.newInstance(
            captureWidth,
            captureHeight,
            PixelFormat.RGBA_8888,
            2
        ).apply {
            setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    processImage(image)
                } finally {
                    image.close()
                }
            }, handler)
        }
        
        val metrics = DisplayMetrics()
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager.defaultDisplay.getMetrics(metrics)
        
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ColorTriggerCapture",
            captureWidth,
            captureHeight,
            metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            handler
        )
    }
    
    private suspend fun captureLoop() {
        while (isActive && isRunning.get()) {
            delay(Constants.CAPTURE_INTERVAL_MS)
        }
    }
    
    private fun processImage(image: android.media.Image) {
        if (System.currentTimeMillis() < cooldownUntil) return
        
        val planes = image.planes
        val buffer = planes[0].buffer
        val pixelStride = planes[0].pixelStride
        val rowStride = planes[0].rowStride
        
        var matched = false
        var matchX = 0
        var matchY = 0
        
        for (y in 0 until min(captureHeight, image.height)) {
            if (matched) break
            
            for (x in 0 until min(captureWidth, image.width)) {
                val offset = y * rowStride + x * pixelStride
                val pixel = buffer.getInt(offset)
                
                if (ColorMatcher.matchesAnyTarget(pixel)) {
                    matched = true
                    matchX = x
                    matchY = y
                    break
                }
            }
        }
        
        if (matched) {
            val targetScreenX = (captureX + matchX).toFloat()
            val targetScreenY = (captureY + matchY).toFloat()
            
            triggerSwipe(targetScreenX, targetScreenY)
        }
    }
    
    private fun triggerSwipe(targetX: Float, targetY: Float) {
        val accessibilityService = AutoSwipeAccessibilityService.instance
        if (accessibilityService?.isReady() == true) {
            accessibilityService.performSwipe(
                startX = swipeStartX,
                startY = swipeStartY,
                targetX = targetX,
                targetY = targetY
            ) {
                val cooldown = Random.nextLong(Constants.COOLDOWN_MIN, Constants.COOLDOWN_MAX)
                cooldownUntil = System.currentTimeMillis() + cooldown
            }
        }
    }
    
    private fun stopCapture() {
        isRunning.set(false)
        scope.cancel()
        
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
        
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                Constants.CHANNEL_ID,
                "Color Trigger Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitoring screen for color triggers"
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, Constants.CHANNEL_ID)
            .setContentTitle("Color Trigger Active")
            .setContentText("Swipe from (%.0f, %.0f) to targets".format(swipeStartX, swipeStartY))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}