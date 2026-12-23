package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.PairedBluetoothDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

/**
 * Classic Bluetooth SPP (RFCOMM) client for Arduino Uno + HC-05 / HC-06 modules.
 * Reads newline-delimited JSON packets and auto-reconnects if the link drops.
 */
class BluetoothSerialClient(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLine: (String) -> Unit,
    private val onStateChange: (connected: Boolean, reconnecting: Boolean, detail: String) -> Unit
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        manager?.adapter
    }

    private var connectionJob: Job? = null
    private var activeSocket: BluetoothSocket? = null
    private var manuallyClosed = true

    fun isAvailable(): Boolean = bluetoothAdapter != null

    fun isEnabled(): Boolean = try {
        bluetoothAdapter?.isEnabled == true
    } catch (_: SecurityException) {
        false
    }

    fun hasPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<PairedBluetoothDevice> {
        if (!hasPermissions() || bluetoothAdapter == null) return emptyList()
        return try {
            bluetoothAdapter?.bondedDevices
                ?.map { device ->
                    PairedBluetoothDevice(
                        name = device.name ?: "Unknown BT Device",
                        address = device.address
                    )
                }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        disconnect(silent = true)
        if (bluetoothAdapter == null) {
            onStateChange(false, false, "Bluetooth hardware unavailable")
            return
        }
        if (!hasPermissions()) {
            onStateChange(false, false, "Bluetooth permission required")
            return
        }
        if (!isEnabled()) {
            onStateChange(false, false, "Please enable Bluetooth on device")
            return
        }

        manuallyClosed = false
        connectionJob = scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (isActive && !manuallyClosed) {
                try {
                    val device = bluetoothAdapter?.getRemoteDevice(address)
                    if (device == null) {
                        onStateChange(false, false, "Device $address not found")
                        return@launch
                    }
                    onStateChange(false, true, "Opening SPP link to ${device.name ?: address}...")
                    try {
                        bluetoothAdapter?.cancelDiscovery()
                    } catch (_: SecurityException) {
                    }

                    val socket = device.createRfcommSocketToServiceRecord(sppUuid)
                    activeSocket = socket
                    socket.connect()

                    attempt = 0
                    onStateChange(true, false, "Bluetooth live: ${device.name ?: address}")

                    BufferedReader(InputStreamReader(socket.inputStream)).use { reader ->
                        while (isActive && !manuallyClosed && socket.isConnected) {
                            val line = reader.readLine() ?: break
                            if (line.isNotBlank()) {
                                onLine(line)
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (!manuallyClosed) {
                        attempt++
                        val waitMs = (2000L * minOf(attempt, 5))
                        onStateChange(false, true, "BT lost (${e.message ?: "error"}) • Retry in ${waitMs / 1000}s")
                        closeSocket()
                        delay(waitMs)
                    }
                } finally {
                    closeSocket()
                }
            }
        }
    }

    fun disconnect(silent: Boolean = false) {
        manuallyClosed = true
        connectionJob?.cancel()
        connectionJob = null
        closeSocket()
        if (!silent) {
            onStateChange(false, false, "Bluetooth disconnected")
        }
    }

    private fun closeSocket() {
        try {
            activeSocket?.close()
        } catch (_: Exception) {
        }
        activeSocket = null
    }
}
