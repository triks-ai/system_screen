package ru.systemmonitor.pc

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var listView: ListView
    private lateinit var btnConnect: Button
    private lateinit var btnDisconnect: Button
    private var selectedAddress: String? = null
    private var pairedAddresses: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        listView = findViewById(R.id.device_list)
        btnConnect = findViewById(R.id.btn_connect)
        btnDisconnect = findViewById(R.id.btn_disconnect)

        requestPermissionsIfNeeded()
        loadPairedDevices()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        updateUiState()
    }

    private fun requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                    REQ_BLUETOOTH
                )
            }
        }
    }

    private fun loadPairedDevices() {
        val adapter = getBluetoothAdapter() ?: run {
            listView.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, listOf("Bluetooth недоступен"))
            return
        }
        if (!adapter.isEnabled) {
            listView.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, listOf("Включите Bluetooth"))
            return
        }
        val paired = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                emptySet<BluetoothDevice>()
            } else {
                adapter.bondedDevices
            }
        } else {
            @Suppress("DEPRECATION")
            adapter.bondedDevices
        }
        val items = paired.map { "${it.name ?: "Устройство"} (${it.address})" }
        pairedAddresses = paired.map { it.address }
        listView.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, items)
        listView.choiceMode = ListView.CHOICE_MODE_SINGLE
        listView.setOnItemClickListener { _, _, position, _ ->
            selectedAddress = pairedAddresses.getOrNull(position)
        }
        if (pairedAddresses.isNotEmpty() && selectedAddress == null) {
            listView.setItemChecked(0, true)
            selectedAddress = pairedAddresses[0]
        }
    }

    private fun setupListeners() {
        btnConnect.setOnClickListener {
            val addr = selectedAddress
            if (addr == null) {
                Toast.makeText(this, "Выберите устройство", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startMonitorService(addr)
        }
        btnDisconnect.setOnClickListener {
            stopMonitorService()
        }
    }

    private fun startMonitorService(deviceAddress: String) {
        val intent = Intent(this, BluetoothMonitorService::class.java).apply {
            action = BluetoothMonitorService.ACTION_START
            putExtra(BluetoothMonitorService.EXTRA_DEVICE_ADDRESS, deviceAddress)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Подключение...", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, MonitorActivity::class.java))
        finish()
    }

    private fun stopMonitorService() {
        val intent = Intent(this, BluetoothMonitorService::class.java).apply {
            action = BluetoothMonitorService.ACTION_STOP
        }
        startService(intent)
        Toast.makeText(this, "Отключено", Toast.LENGTH_SHORT).show()
        updateUiState()
    }

    private fun updateUiState() {
        val running = isMonitorServiceRunning()
        val hasSelection = listView.checkedItemPosition in pairedAddresses.indices
        if (hasSelection && selectedAddress == null) {
            selectedAddress = pairedAddresses.getOrNull(listView.checkedItemPosition)
        }
        btnConnect.isEnabled = !running && selectedAddress != null && pairedAddresses.isNotEmpty()
        btnDisconnect.isEnabled = running
    }

    private fun isMonitorServiceRunning(): Boolean {
        return try {
            val manager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            manager.getRunningServices(Int.MAX_VALUE).any {
                it.service.className == BluetoothMonitorService::class.java.name
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun getBluetoothAdapter(): BluetoothAdapter? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        } else {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_BLUETOOTH && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadPairedDevices()
        }
    }

    companion object {
        private const val REQ_BLUETOOTH = 100
    }
}
