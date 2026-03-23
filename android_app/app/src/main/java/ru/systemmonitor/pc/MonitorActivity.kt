package ru.systemmonitor.pc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MonitorActivity : AppCompatActivity() {

    private lateinit var tvCpu: TextView
    private lateinit var tvGpu: TextView
    private lateinit var tvLayout: TextView
    private lateinit var tvAiStatus: TextView
    private lateinit var tvAiTps: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnBack: Button

    // Таймер для проверки связи (Watchdog)
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private val disconnectRunnable = Runnable { showDisconnectedState() }
    private val WATCHDOG_TIMEOUT = 3000L // 3 секунды без данных = разрыв

    private val dataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothMonitorService.ACTION_DATA) return

            // Сбрасываем старый таймер и запускаем новый
            watchdogHandler.removeCallbacks(disconnectRunnable)
            watchdogHandler.postDelayed(disconnectRunnable, WATCHDOG_TIMEOUT)

            val cpu = intent.getIntExtra(BluetoothMonitorService.EXTRA_CPU, -1)
            val gpu = intent.getIntExtra(BluetoothMonitorService.EXTRA_GPU, -1)
            val layout = intent.getStringExtra(BluetoothMonitorService.EXTRA_LAYOUT) ?: "?"
            val aiStatus = intent.getStringExtra(BluetoothMonitorService.EXTRA_AI_STATUS) ?: "Ожидание"
            val aiTps = intent.getStringExtra(BluetoothMonitorService.EXTRA_AI_TPS) ?: ""

            updateDisplay(cpu, gpu, layout, aiStatus, aiTps)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFullScreen()
        setContentView(R.layout.activity_monitor)

        tvCpu = findViewById(R.id.monitor_cpu_value)
        tvGpu = findViewById(R.id.monitor_gpu_value)
        tvLayout = findViewById(R.id.monitor_layout_value)
        tvStatus = findViewById(R.id.monitor_status)
        btnBack = findViewById(R.id.btn_back)
        tvAiStatus = findViewById(R.id.tvAiStatus)
        tvAiTps = findViewById(R.id.tvAiTps)

        btnBack.setOnClickListener { disconnectAndExit() }

        // Сразу показываем, что ждем данных
        showDisconnectedState()
    }

    private fun updateDisplay(cpu: Int, gpu: Int, layout: String, aiStatus: String, aiTps: String) {
        val effectiveLayout = when {
            layout.contains("RU", ignoreCase = true) -> "RU"
            layout.contains("EN", ignoreCase = true) -> "EN"
            else -> "???"
        }

        tvCpu.text = formatTemp(cpu)
        tvGpu.text = formatTemp(gpu)
        tvLayout.text = effectiveLayout
        tvAiStatus.text = "AI: $aiStatus"
        tvAiTps.text = aiTps

        tvStatus.text = "Подключено"
        tvStatus.setTextColor(Color.GREEN) // Для наглядности

        updateBackgroundColor(effectiveLayout)
    }

    private fun showDisconnectedState() {
        tvStatus.text = "Соединение потеряно"
        tvStatus.setTextColor(Color.RED)
        tvLayout.text = "???"
        tvCpu.text = "—"
        tvGpu.text = "—"
        updateBackgroundColor("OFF") // Сбросит в черный
    }

    private fun updateBackgroundColor(effectiveLayout: String) {
        val color = when (effectiveLayout) {
            "RU" -> Color.rgb(0, 20, 60)
            "EN" -> Color.rgb(80, 0, 0)
            else -> Color.BLACK
        }

        runOnUiThread {
            window.decorView.setBackgroundColor(color)
            findViewById<View>(android.R.id.content).setBackgroundColor(color)
        }
    }

    // Остальные методы (formatTemp, onResume, onPause, setFullScreen, stopMonitorService) остаются прежними
    // ...

    override fun onPause() {
        super.onPause()
        unregisterReceiver(dataReceiver)
        watchdogHandler.removeCallbacks(disconnectRunnable) // Останавливаем таймер
    }

    private fun formatTemp(temp: Int): String = if (temp < 0) "—" else "${temp}°C"

    private fun disconnectAndExit() {
        stopMonitorService()
        finish()
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(BluetoothMonitorService.ACTION_DATA)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Для Android 13+ (API 33+) явно указываем безопасность
            registerReceiver(dataReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(dataReceiver, filter)
        }
    }

    private fun setFullScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun stopMonitorService() {
        val intent = Intent(this, BluetoothMonitorService::class.java).apply {
            action = BluetoothMonitorService.ACTION_STOP
        }
        startService(intent)
    }
}