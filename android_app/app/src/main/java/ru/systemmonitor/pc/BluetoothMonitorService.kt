package ru.systemmonitor.pc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.lang.reflect.Method

/**
 * Foreground Service: держит Bluetooth-соединение с ПК,
 * получает JSON, рассылает данные в приложение.
 */
class BluetoothMonitorService : Service() {

    private val binder = LocalBinder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var connectionJob: Job? = null
    private var currentSocket: android.bluetooth.BluetoothSocket? = null

    var connectionState: ConnectionState = ConnectionState.Disconnected
        private set
    var lastError: String? = null
        private set

    inner class LocalBinder : Binder() {
        fun getService(): BluetoothMonitorService = this@BluetoothMonitorService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val address = intent.getStringExtra(EXTRA_DEVICE_ADDRESS)
                if (address != null) {
                    startForeground(NOTIFICATION_ID, createNotification("Подключение..."))
                    connect(address)
                } else {
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                disconnect()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {}
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        disconnect()
        scope.cancel()
        super.onDestroy()
    }

    fun connect(deviceAddress: String) {
        connectionJob?.cancel()
        connectionJob = scope.launch {
            runConnection(deviceAddress)
        }
    }

    fun disconnect() {
        connectionJob?.cancel()
        connectionJob = null
        try {
            currentSocket?.close()
        } catch (_: Exception) {}
        currentSocket = null
        connectionState = ConnectionState.Disconnected
    }

    private suspend fun runConnection(deviceAddress: String) = withContext(Dispatchers.IO) {
        connectionState = ConnectionState.Connecting
        updateNotification("Подключение к ПК...")

        try {
            val adapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
                ?: throw IOException("Bluetooth недоступен")
            val device = adapter.getRemoteDevice(deviceAddress)
            val socket = connectRfcomm(device)
            currentSocket = socket
            connectionState = ConnectionState.Connected
            lastError = null
            updateNotification("Подключено")

            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            val buffer = StringBuilder()

            while (scope.isActive) {
                val c = reader.read()
                if (c == -1) break
                if (c == '\n'.code) {
                    val line = buffer.toString().trim()
                    buffer.clear()
                    if (line.isNotEmpty()) {
                        val data = MonitorData.fromJson(line)
                        if (data != null) {
                            broadcastData(data)
                        }
                    }
                } else {
                    buffer.append(c.toChar())
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Bluetooth error", e)
            lastError = e.message
            connectionState = ConnectionState.Disconnected
            updateNotification("Ошибка: ${e.message}")
        } finally {
            currentSocket = null
        }
    }

    /** Подключается по RFCOMM с fallback для Windows ПК (каналы 4–8, затем 1–3). */
    private fun connectRfcomm(device: android.bluetooth.BluetoothDevice): android.bluetooth.BluetoothSocket {
        var socket = device.createRfcommSocketToServiceRecord(UUID.fromString(SPP_UUID))
        try {
            socket.connect()
            return socket
        } catch (e: IOException) {
            try { socket.close() } catch (_: Exception) {}
        }
        val createRfcommSocket: Method = device.javaClass.getMethod(
            "createRfcommSocket", Int::class.javaPrimitiveType
        )
        val channels = intArrayOf(4, 5, 6, 7, 8, 1, 2, 3)
        var lastError: IOException? = null
        for (channel in channels) {
            socket = try {
                @Suppress("UNCHECKED_CAST")
                createRfcommSocket.invoke(device, channel) as android.bluetooth.BluetoothSocket
            } catch (e: Exception) {
                lastError = IOException("Не удалось создать сокет", e)
                continue
            }
            try {
                socket.connect()
                return socket
            } catch (e: IOException) {
                lastError = e
                try { socket.close() } catch (_: Exception) {}
            }
        }
        throw lastError ?: IOException("Не удалось подключиться по Bluetooth")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Монитор ПК",
                NotificationManager.IMPORTANCE_LOW
            ).apply { setShowBadge(false) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Системный монитор")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, createNotification(text))
    }

    private fun broadcastData(data: MonitorData) {
        val intent = Intent(ACTION_DATA).apply {
            setPackage(packageName)
            putExtra(EXTRA_CPU, data.cpuTemp ?: -1)
            putExtra(EXTRA_GPU, data.gpuTemp ?: -1)
            putExtra(EXTRA_LAYOUT, data.keyboardLayout)
            // Добавляем новые данные из объекта MonitorData:
            putExtra(EXTRA_AI_STATUS, data.aiStatus) 
            putExtra(EXTRA_AI_TPS, data.aiTps)
        }
        sendBroadcast(intent)
    }

    enum class ConnectionState {
        Disconnected,
        Connecting,
        Connected
    }

    companion object {
        const val TAG = "BtMonitorService"
        const val ACTION_START = "ru.systemmonitor.pc.START"
        const val ACTION_STOP = "ru.systemmonitor.pc.STOP"
        const val ACTION_DATA = "ru.systemmonitor.pc.DATA"
        const val EXTRA_DEVICE_ADDRESS = "device_address"
        const val EXTRA_CPU = "cpu_temp"
        const val EXTRA_GPU = "gpu_temp"
        const val EXTRA_LAYOUT = "keyboard_layout"
        const val EXTRA_AI_STATUS = "ai_status"
        const val EXTRA_AI_TPS = "ai_tps"

        private const val CHANNEL_ID = "monitor_channel"
        private const val NOTIFICATION_ID = 1001
        private const val SPP_UUID = "00001101-0000-1000-8000-00805F9B34FB"
    }
}
