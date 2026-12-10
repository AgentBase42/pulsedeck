package com.pulsedeck.app.health

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A strap found while scanning. */
data class StrapDevice(val address: String, val name: String)

enum class StrapStatus { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Talks to any Bluetooth heart rate strap or watch that speaks the standard Heart Rate Service
 * (Polar, Garmin, Wahoo, Coospo and most others). No pairing needed; we subscribe to notifications.
 */
@Singleton
class HeartRateMonitor @Inject constructor(@ApplicationContext private val context: Context) {

    private val _bpm = MutableStateFlow<Int?>(null)
    val bpm: StateFlow<Int?> = _bpm.asStateFlow()

    private val _status = MutableStateFlow(StrapStatus.DISCONNECTED)
    val status: StateFlow<StrapStatus> = _status.asStateFlow()

    private val _found = MutableStateFlow<List<StrapDevice>>(emptyList())
    val found: StateFlow<List<StrapDevice>> = _found.asStateFlow()

    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var gatt: BluetoothGatt? = null
    private var wantedAddress: String? = null

    val hasPermission: Boolean
        get() = requiredPermissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    val isBluetoothOn: Boolean get() = adapter?.isEnabled == true

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = StrapDevice(result.device.address, result.scanRecord?.deviceName ?: result.device.name ?: "Heart rate monitor")
            _found.update { list -> if (list.any { it.address == device.address }) list else list + device }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!hasPermission) return
        _found.value = emptyList()
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(HR_SERVICE)).build()
        val scanSettings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching { adapter?.bluetoothLeScanner?.startScan(listOf(filter), scanSettings, scanCallback) }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!hasPermission) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    /** Connects (or reconnects) to a strap by address. The system retries in the background with autoConnect. */
    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        if (!hasPermission || address.isBlank()) return
        if (wantedAddress == address && _status.value != StrapStatus.DISCONNECTED) return
        disconnect()
        val device: BluetoothDevice = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        wantedAddress = address
        _status.value = StrapStatus.CONNECTING
        gatt = device.connectGatt(context, true, callback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        wantedAddress = null
        if (hasPermission) runCatching { gatt?.close() }
        gatt = null
        _status.value = StrapStatus.DISCONNECTED
        _bpm.value = null
    }

    private val callback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    _bpm.value = null
                    _status.value = if (wantedAddress != null) StrapStatus.CONNECTING else StrapStatus.DISCONNECTED
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val characteristic = g.getService(HR_SERVICE)?.getCharacteristic(HR_MEASUREMENT) ?: return
            g.setCharacteristicNotification(characteristic, true)
            val cccd = characteristic.getDescriptor(CCCD) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(cccd)
            }
            _status.value = StrapStatus.CONNECTED
        }

        // Android 13+ delivers the value directly.
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            if (characteristic.uuid == HR_MEASUREMENT) _bpm.value = parseHeartRate(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            if (characteristic.uuid == HR_MEASUREMENT) _bpm.value = parseHeartRate(characteristic.value ?: return)
        }
    }

    companion object {
        val HR_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HR_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        val requiredPermissions: Array<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }

        /**
         * Heart Rate Measurement (0x2A37): bit 0 of the flags byte says whether the value is a uint8 at
         * byte 1 or a little-endian uint16 at bytes 1–2. Returns null for empty or implausible readings.
         */
        fun parseHeartRate(value: ByteArray): Int? {
            if (value.size < 2) return null
            val sixteenBit = (value[0].toInt() and 0x01) != 0
            val bpm = if (sixteenBit) {
                if (value.size < 3) return null
                (value[1].toInt() and 0xFF) or ((value[2].toInt() and 0xFF) shl 8)
            } else {
                value[1].toInt() and 0xFF
            }
            return bpm.takeIf { it in 25..250 }
        }
    }
}
