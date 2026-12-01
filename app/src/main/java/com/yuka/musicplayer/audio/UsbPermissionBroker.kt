package com.yuka.musicplayer.audio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build

/**
 * Handles USB DAC attach/detach broadcasts and runtime permission requests.
 * Preserves [PendingIntent.FLAG_MUTABLE] on API 31+ (Android 12+) so the OS fills [UsbManager.EXTRA_DEVICE].
 */
internal class UsbPermissionBroker(
    private val appContext: Context,
    private val usbManager: UsbManager,
    private val connectionManager: UsbConnectionManager,
    private val onDeviceAttached: () -> Unit,
    private val onDeviceDetached: () -> Unit,
    private val onScanRequested: () -> Unit
) {

    private var pendingPermissionDeviceName: String? = null
    private var pendingPermissionTimestampMs: Long = 0L
    @Volatile
    private var isRegistered = false

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    synchronized(connectionManager.usbLock) {
                        pendingPermissionDeviceName = null
                        pendingPermissionTimestampMs = 0L

                        val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        }

                        val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                        UsbDiagnosticLog.log(
                            "ACTION_USB_PERMISSION intent received. Extra device: ${device?.productName ?: "null"}, granted: $granted"
                        )

                        // Fallback: On some OEM Android 13/14 ROMs, EXTRA_DEVICE can be null in broadcast.
                        val targetDevice = device ?: usbManager.deviceList.values.find { connectionManager.isAudioDevice(it) }
                        UsbDiagnosticLog.log(
                            "Target audio device resolved: ${targetDevice?.productName} (${targetDevice?.deviceName})"
                        )

                        if (granted) {
                            if (targetDevice != null) {
                                val existingConn = connectionManager.usbDeviceConnection
                                if (existingConn != null &&
                                    connectionManager.openedDeviceName == targetDevice.deviceName &&
                                    usbManager.hasPermission(targetDevice)
                                ) {
                                    UsbDiagnosticLog.log(
                                        "Permission broadcast received, but ${targetDevice.productName} is already open (FD=${existingConn.fileDescriptor}). Keeping active connection."
                                    )
                                    return
                                }
                                UsbDiagnosticLog.log("Permission granted! Opening device ${targetDevice.productName}...")
                                connectionManager.openDevice(targetDevice)
                            } else {
                                UsbDiagnosticLog.log("ERROR: Permission granted but targetDevice could not be resolved from deviceList!")
                            }
                        } else {
                            UsbDiagnosticLog.log("ERROR: Permission denied by user or OS for device $targetDevice")
                        }
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    UsbDiagnosticLog.log("ACTION_USB_DEVICE_DETACHED received for: ${device?.productName ?: "unknown"}")
                    if (device != null && connectionManager.isAudioDevice(device)) {
                        val activeName = synchronized(connectionManager.usbLock) { connectionManager.openedDeviceName }
                        if (activeName != null && device.deviceName != activeName) {
                            UsbDiagnosticLog.log(
                                "Detached USB audio device (${device.deviceName}) is not active DAC ($activeName). Ignoring."
                            )
                            return
                        }
                        UsbDiagnosticLog.log("USB Audio device detached: $device")
                        onDeviceDetached()
                        connectionManager.closeDevice()
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    UsbDiagnosticLog.log("ACTION_USB_DEVICE_ATTACHED received. Triggering scanAndRequestPermission...")
                    onDeviceAttached()
                    onScanRequested()
                }
            }
        }
    }

    @Synchronized
    fun register() {
        if (isRegistered) return
        val filter = IntentFilter(ACTION_USB_PERMISSION)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(permissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(permissionReceiver, filter)
        }
        isRegistered = true
    }

    @Synchronized
    fun unregister() {
        if (!isRegistered) return
        try {
            appContext.unregisterReceiver(permissionReceiver)
        } catch (_: Exception) {
            // Already unregistered
        } finally {
            isRegistered = false
        }
    }

    fun clearPendingPermission() {
        pendingPermissionDeviceName = null
        pendingPermissionTimestampMs = 0L
    }

    fun requestPermissionIfNeeded(audioDevice: UsbDevice) {
        val now = System.currentTimeMillis()
        if (pendingPermissionDeviceName == audioDevice.deviceName && (now - pendingPermissionTimestampMs) < 8000L) {
            UsbDiagnosticLog.log(
                "Permission request already pending for ${audioDevice.productName}. Skipping duplicate popup request."
            )
            return
        }
        if (connectionManager.usbDeviceConnection != null) {
            connectionManager.closeDevice()
        }
        pendingPermissionDeviceName = audioDevice.deviceName
        pendingPermissionTimestampMs = now
        UsbDiagnosticLog.log("Requesting USB permission popup for ${audioDevice.productName}...")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(appContext.packageName)
        }
        val permissionIntent = PendingIntent.getBroadcast(appContext, 0, intent, flags)
        usbManager.requestPermission(audioDevice, permissionIntent)
    }

    companion object {
        private const val ACTION_USB_PERMISSION = "com.yuka.musicplayer.USB_PERMISSION"
    }
}
