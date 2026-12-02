package com.solhelper.app

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.solhelper.app.capture.ScreenCaptureService

class MainActivity : AppCompatActivity() {
    private val requestCapture = 701
    private val requestNotifications = 702
    private lateinit var status: TextView

    private val ocrReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val text = intent?.getStringExtra("text").orEmpty()
            if (text.isNotBlank() && ::status.isInitialized) {
                status.text = "نصوص OCR المرشحة (تحتاج مراجعة): $text"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        // Android 15 (targetSdk 35) draws edge-to-edge: keep content clear of system bars.
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(24 + bars.left, 36 + bars.top, 24 + bars.right, 24 + bars.bottom)
            insets
        }
        root.addView(TextView(this).apply {
            text = "SolHelper"; textSize = 30f; setTextColor(0xff103d2d.toInt()); gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "مساعد Solitaire يعمل محلياً دون API Key"
            textSize = 16f; gravity = Gravity.CENTER; setPadding(0, 12, 0, 24)
        })
        status = TextView(this).apply {
            text = "الحالة: لم يبدأ التقاط الشاشة."; textSize = 15f; setPadding(0, 12, 0, 20)
        }
        root.addView(status)
        root.addView(Button(this).apply {
            text = "السماح بالتقاط الشاشة"
            setOnClickListener {
                requestNotificationPermissionIfNeeded()
                val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                @Suppress("DEPRECATION")
                startActivityForResult(mgr.createScreenCaptureIntent(), requestCapture)
            }
        })
        root.addView(Button(this).apply {
            text = "إعداد خدمة Accessibility"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "إيقاف الالتقاط"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                status.text = "الحالة: تم إيقاف الالتقاط."
            }
        })
        root.addView(TextView(this).apply {
            text = "تنبيه: OCR الحالي يقرأ النصوص المرشحة فقط. لا يعتبر ذلك تعرفاً موثوقاً على الرمز أو حالة اللعبة. لا توجد نقرات تلقائية حتى يتم التحقق من اللوحة والحركة."
            textSize = 13f; setPadding(0, 24, 0, 0)
        })
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(ScreenCaptureService.ACTION_OCR_RESULT)
        ContextCompat.registerReceiver(this, ocrReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        unregisterReceiver(ocrReceiver)
        super.onStop()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), requestNotifications)
        }
    }

    @Deprecated("Deprecated in Android API but still supported")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestCapture && resultCode == Activity.RESULT_OK && data != null) {
            val i = Intent(this, ScreenCaptureService::class.java)
                .putExtra("resultCode", resultCode).putExtra("data", data)
            ContextCompat.startForegroundService(this, i)
            status.text = "الحالة: تمت الموافقة وبدأت خدمة التقاط الشاشة."
        }
    }
}
