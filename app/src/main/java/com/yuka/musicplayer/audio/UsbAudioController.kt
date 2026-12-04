package com.yuka.musicplayer.audio

import android.content.Context
import android.hardware.usb.UsbManager

class UsbAudioController(context: Context) {

    private val appContext = context.applicationContext
    private val usbManager = appContext.getSystemService(Context.USB_SERVICE) as UsbManager
    private var lastEmptyScanTimestampMs: Long = 0L

    // Callback when a valid USB Audio device is ready (permission granted and opened)
    var onDeviceReady: ((Int) -> Unit)? = null
    var onDeviceDetached: ((deviceName: String?, fd: Int?) -> Unit)? = null
    var onDeviceAttached: (() -> Unit)? = null

    private val connectionManager = UsbConnectionManager(
        usbManager = usbManager,
        onDeviceReady = { fd -> onDeviceReady?.invoke(fd) }
    )

    private val permissionBroker = UsbPermissionBroker(
        appContext = appContext,
        usbManager = usbManager,
        connectionManager = connectionManager,
        onDeviceAttached = { onDeviceAttached?.invoke() },
        onDeviceDetached = { deviceName, fd -> onDeviceDetached?.invoke(deviceName, fd) },
        onScanRequested = ::scanAndRequestPermission
    )

    init {
        permissionBroker.register()
        log("UsbAudioController initialized and receivers registered.")
    }

    fun isConnected(): Boolean = connectionManager.isConnected()

    fun scanAndRequestPermission() {
        synchronized(connectionManager.usbLock) {
            val deviceList = usbManager.deviceList
            val nowMs = System.currentTimeMillis()
            if (deviceList.isEmpty() && connectionManager.usbDeviceConnection == null &&
                (nowMs - lastEmptyScanTimestampMs) in 0 until 400L
            ) {
                return
            }
            lastEmptyScanTimestampMs = if (deviceList.isEmpty()) nowMs else 0L
            log("scanAndRequestPermission: Found ${deviceList.size} USB devices.")
            for ((name, dev) in deviceList) {
                val isAudio = connectionManager.isAudioDevice(dev)
                val vidHex = Integer.toHexString(dev.vendorId).uppercase()
                val pidHex = Integer.toHexString(dev.productId).uppercase()
                log("  Device: '$name' (${dev.productName}) VID=0x$vidHex PID=0x$pidHex isAudio=$isAudio")
            }

            val audioDevice = deviceList.values.find { connectionManager.isAudioDevice(it) }
            if (audioDevice != null) {
                val hasPerm = usbManager.hasPermission(audioDevice)
                log("Audio Device Selected: ${audioDevice.productName} (${audioDevice.deviceName}), hasPermission=$hasPerm")

                val existingConn = connectionManager.usbDeviceConnection
                if (existingConn != null && hasPerm && connectionManager.openedDeviceName == audioDevice.deviceName) {
                    log("USB Device already opened (FD=${existingConn.fileDescriptor}). Keeping connection active.")
                    return
                }

                if (hasPerm) {
                    permissionBroker.clearPendingPermission()
                    if (existingConn != null) {
                        connectionManager.closeDevice()
                    }
                    log("Permission is already granted. Proceeding to openDevice...")
                    connectionManager.openDevice(audioDevice)
                } else {
                    permissionBroker.requestPermissionIfNeeded(audioDevice)
                }
            } else {
                permissionBroker.clearPendingPermission()
                log("scanAndRequestPermission: No USB Audio Class device found among ${deviceList.size} devices.")
                connectionManager.closeDevice()
            }
        }
    }

    fun forceReconnectActiveDevice(): Boolean {
        synchronized(connectionManager.usbLock) {
            val deviceList = usbManager.deviceList
            val audioDevice = deviceList.values.find { connectionManager.isAudioDevice(it) } ?: run {
                log("forceReconnectActiveDevice: No audio device found in deviceList (${deviceList.size} devices).")
                return false
            }
            if (!usbManager.hasPermission(audioDevice)) {
                log("forceReconnectActiveDevice: Permission not granted for ${audioDevice.productName}. Falling back to scanAndRequestPermission.")
                scanAndRequestPermission()
                return false
            }
            return connectionManager.forceReconnectActiveDevice(audioDevice)
        }
    }

    fun ensureRegistered() {
        permissionBroker.register()
    }

    fun closeDevice() {
        connectionManager.closeDevice()
    }

    fun closeDeviceIfMatches(expectedDeviceName: String?, expectedFd: Int?) {
        connectionManager.closeDeviceIfMatches(expectedDeviceName, expectedFd)
    }

    fun release() {
        closeDevice()
        permissionBroker.unregister()
    }

    companion object {
        fun log(msg: String) = UsbDiagnosticLog.log(msg)
        fun getTrace(): String = UsbDiagnosticLog.getTrace()
    }
}
