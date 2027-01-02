package net.gionn.runnercues

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.util.Log

/** Receives heart rates that Xiaomi/Huami bands broadcast without a connection. */
@SuppressLint("MissingPermission") // A missing permission is caught in start().
class BandScanner(
    context: Context,
    private val onProblem: (String) -> Unit = {},
    private val onReading: (address: String, bpm: Int?) -> Unit,
) {
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var scanner: BluetoothLeScanner? = null

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val data = result.scanRecord?.getManufacturerSpecificData(HUAMI) ?: return
            onReading(result.device.address, heartRate(data))
        }

        override fun onScanFailed(errorCode: Int) {
            report("Bluetooth scan failed with code $errorCode")
        }
    }

    fun start() {
        // Null while Bluetooth is off.
        val available = adapter?.bluetoothLeScanner ?: return onProblem("Bluetooth is off")
        // Android pauses scans without a filter when the screen is off.
        val anyHuamiData = ScanFilter.Builder().setManufacturerData(HUAMI, byteArrayOf(0), byteArrayOf(0)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            available.startScan(listOf(anyHuamiData), settings, callback)
            scanner = available
        } catch (e: SecurityException) {
            report("No permission to scan for the band", e)
        }
    }

    private fun report(problem: String, cause: Exception? = null) {
        Log.w(TAG, problem, cause)
        onProblem(problem)
    }

    fun stop() {
        try {
            scanner?.stopScan(callback)
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission to scan was revoked", e)
        }
        scanner = null
    }

    private companion object {
        const val TAG = "BandScanner"
        const val HUAMI = 0x0157
        const val HEART_RATE_INDEX = 3
        val PLAUSIBLE = 30..240

        fun heartRate(data: ByteArray): Int? =
            data.getOrNull(HEART_RATE_INDEX)?.let { it.toInt() and 0xff }?.takeIf { it in PLAUSIBLE }
    }
}
