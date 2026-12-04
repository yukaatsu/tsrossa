package com.yuka.musicplayer.audio

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager

/**
 * Manages exclusive [UsbDeviceConnection] ownership, interface claiming, and stall recovery FDs.
 * Critical invariant: [usbDeviceConnection] remains open as long as native C++ holds the FD.
 */
internal class UsbConnectionManager(
    private val usbManager: UsbManager,
    private val onDeviceReady: (Int) -> Unit
) {

    val usbLock = Any()
    var usbDeviceConnection: UsbDeviceConnection? = null
        private set
    var openedDeviceName: String? = null
        private set

    fun isConnected(): Boolean = synchronized(usbLock) { usbDeviceConnection != null }

    fun activeDeviceIdentity(): Pair<String?, Int?> = synchronized(usbLock) {
        openedDeviceName to usbDeviceConnection?.fileDescriptor
    }

    fun isAudioDevice(device: UsbDevice): Boolean {
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_AUDIO) {
                return true
            }
        }
        return false
    }

    fun openDevice(device: UsbDevice) {
        synchronized(usbLock) {
            if (usbDeviceConnection != null && openedDeviceName == device.deviceName) {
                UsbDiagnosticLog.log(
                    "openDevice: ${device.productName} is already opened (FD=${usbDeviceConnection!!.fileDescriptor}). Skipping duplicate open."
                )
                return
            }
            if (usbDeviceConnection != null) {
                UsbDiagnosticLog.log("openDevice: Closing previous connection before opening ${device.productName}...")
                closeDevice()
            }
            UsbDiagnosticLog.log("openDevice called for: ${device.productName} (interfaces: ${device.interfaceCount})")
            try {
                val conn = usbManager.openDevice(device)
                if (conn != null) {
                    usbDeviceConnection = conn
                    openedDeviceName = device.deviceName
                    val fd = conn.fileDescriptor
                    UsbDiagnosticLog.log("usbManager.openDevice SUCCESS: FD=$fd")
                    claimAudioInterfaces(device, conn, logDetails = true)
                    UsbDiagnosticLog.log("Invoking onDeviceReady with FD $fd...")
                    onDeviceReady(fd)
                } else {
                    UsbDiagnosticLog.log("FATAL: usbManager.openDevice returned NULL for ${device.productName}!")
                }
            } catch (e: Exception) {
                UsbDiagnosticLog.log("FATAL: Exception while opening USB device: ${e.message}")
                closeDevice()
            }
        }
    }

    /**
     * Force-reconnects the active USB DAC by discarding any stale [UsbDeviceConnection]/FD
     * and obtaining a fresh FileDescriptor from [UsbManager] without prompting the user.
     */
    fun forceReconnectActiveDevice(audioDevice: UsbDevice): Boolean {
        synchronized(usbLock) {
            UsbDiagnosticLog.log(
                "forceReconnectActiveDevice: Forcing reconnect for ${audioDevice.productName} (${audioDevice.deviceName}) to recover from stall/stale FD..."
            )
            closeDevice()
            try {
                Thread.sleep(60)
            } catch (_: InterruptedException) {}

            try {
                val conn = usbManager.openDevice(audioDevice)
                if (conn != null) {
                    usbDeviceConnection = conn
                    openedDeviceName = audioDevice.deviceName
                    val fd = conn.fileDescriptor
                    UsbDiagnosticLog.log(
                        "forceReconnectActiveDevice: Opened fresh connection FD=$fd for ${audioDevice.productName}"
                    )
                    claimAudioInterfaces(audioDevice, conn, logDetails = false)
                    onDeviceReady(fd)
                    return true
                } else {
                    UsbDiagnosticLog.log("forceReconnectActiveDevice: usbManager.openDevice returned null!")
                    return false
                }
            } catch (e: Exception) {
                UsbDiagnosticLog.log("forceReconnectActiveDevice failed: ${e.message}")
                closeDevice()
                return false
            }
        }
    }

    private fun claimAudioInterfaces(
        device: UsbDevice,
        conn: UsbDeviceConnection,
        logDetails: Boolean
    ) {
        val claimedInterfaceIds = mutableSetOf<Int>()
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (!claimedInterfaceIds.add(iface.id)) continue
            val cls = iface.interfaceClass
            val sub = iface.interfaceSubclass
            if (cls == UsbConstants.USB_CLASS_AUDIO) {
                try {
                    val claimed = conn.claimInterface(iface, true)
                    if (logDetails) {
                        UsbDiagnosticLog.log("  Iface ${iface.id} (cls=$cls sub=$sub) Java claimInterface(force=true): $claimed")
                    }
                } catch (e: Exception) {
                    if (logDetails) {
                        UsbDiagnosticLog.log("  Iface ${iface.id} (cls=$cls sub=$sub) Java claimInterface threw: ${e.message}")
                    }
                }
            } else if (logDetails) {
                UsbDiagnosticLog.log("  Iface ${iface.id} (cls=$cls sub=$sub) non-audio interface skipped")
            }
        }
    }

    fun closeDeviceIfMatches(expectedDeviceName: String?, expectedFd: Int?) {
        synchronized(usbLock) {
            val currentConn = usbDeviceConnection ?: return
            if (expectedDeviceName != null && openedDeviceName != expectedDeviceName) return
            if (expectedFd != null && currentConn.fileDescriptor != expectedFd) return
            closeDevice()
        }
    }

    fun closeDevice() {
        synchronized(usbLock) {
            if (usbDeviceConnection == null && openedDeviceName == null) {
                return
            }
            UsbDiagnosticLog.log("closeDevice() called. Current connection: $usbDeviceConnection")
            try {
                usbDeviceConnection?.close()
            } catch (e: Exception) {
                UsbDiagnosticLog.log("Error closing usbDeviceConnection: ${e.message}")
            }
            usbDeviceConnection = null
            openedDeviceName = null
        }
    }
}
