package com.solhelper.app.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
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
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.solhelper.app.R
import com.solhelper.app.vision.CardTextReader

class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var lastOcrAt = 0L
    private var ocrBusy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("SolHelper")
            .setContentText("التقاط الشاشة بموافقتك")
            .setOngoing(true)
            .build()
        // Must be called before getMediaProjection() on Android 14+.
        val fgsType = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)

        val code = intent?.getIntExtra("resultCode", 0) ?: 0
        val data: Intent? = intent?.let { IntentCompat.getParcelableExtra(it, "data", Intent::class.java) }
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startCapture(code, data)
        return START_NOT_STICKY
    }

    private fun startCapture(code: Int, data: Intent) {
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mgr.getMediaProjection(code, data) ?: run { stopSelf(); return }
        projection = proj
        // Android 14+ requires a callback to be registered before creating the virtual display.
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, Handler(Looper.getMainLooper()))

        val dm = resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val imageReader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader = imageReader
        display = proj.createVirtualDisplay(
            "SolHelperCapture", w, h, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.surface, null, null
        )
        imageReader.setOnImageAvailableListener({ src ->
            val img = src.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val now = SystemClock.elapsedRealtime()
                // Throttle: at most one OCR pass every OCR_INTERVAL_MS, never overlapping.
                if (ocrBusy || now - lastOcrAt < OCR_INTERVAL_MS) return@setOnImageAvailableListener
                ocrBusy = true
                lastOcrAt = now
                val plane = img.planes[0]
                val full = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, img.height, Bitmap.Config.ARGB_8888)
                full.copyPixelsFromBuffer(plane.buffer)
                val cropped = Bitmap.createBitmap(full, 0, 0, w, h)
                if (cropped !== full) full.recycle()
                CardTextReader.read(cropped) { candidates ->
                    ocrBusy = false
                    cropped.recycle()
                    sendBroadcast(
                        Intent(ACTION_OCR_RESULT).setPackage(packageName)
                            .putExtra("text", candidates.joinToString(" | ") { it.text })
                    )
                }
            } finally {
                img.close()
            }
        }, Handler(Looper.getMainLooper()))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Screen capture", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        display?.release()
        reader?.close()
        projection?.stop()
        super.onDestroy()
    }

    companion object {
        const val ACTION_OCR_RESULT = "com.solhelper.app.OCR_RESULT"
        private const val CHANNEL_ID = "capture"
        private const val NOTIFICATION_ID = 41
        private const val OCR_INTERVAL_MS = 1500L
    }
}
