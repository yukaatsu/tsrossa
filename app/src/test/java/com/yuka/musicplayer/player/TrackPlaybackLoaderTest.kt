package com.yuka.musicplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackPlaybackLoaderTest {

    @Test
    fun `resolvePlaybackErrorMessage handles permission and AllFiles errors on -1`() {
        val (msgAllFiles, isLongAllFiles) = resolvePlaybackErrorMessage(
            resultCode = -1,
            lastUsbDiag = "",
            isAndroid11Plus = true,
            isAllFilesAccessMissing = true,
            hasBasicStoragePermission = true,
            isFileReadable = false
        )
        assertTrue(isLongAllFiles)
        assertTrue(msgAllFiles.contains("All Files Access"))

        val (msgPerm, isLongPerm) = resolvePlaybackErrorMessage(
            resultCode = -1,
            lastUsbDiag = "EACCES Permission denied",
            isAndroid11Plus = false,
            isAllFilesAccessMissing = false,
            hasBasicStoragePermission = false,
            isFileReadable = true
        )
        assertTrue(isLongPerm)
        assertTrue(msgPerm.contains("Permission denied"))

        val (msgCorrupt, _) = resolvePlaybackErrorMessage(
            resultCode = -1,
            lastUsbDiag = "invalid flac header",
            isAndroid11Plus = true,
            isAllFilesAccessMissing = false,
            hasBasicStoragePermission = true,
            isFileReadable = true
        )
        assertEquals("Failed to open audio file. Ensure it is a valid FLAC or WAV file.", msgCorrupt)
    }

    @Test
    fun `resolvePlaybackErrorMessage maps USB disconnect and unknown error codes`() {
        val (msg3, isLong3) = resolvePlaybackErrorMessage(
            resultCode = -3,
            lastUsbDiag = "",
            isAndroid11Plus = true,
            isAllFilesAccessMissing = false,
            hasBasicStoragePermission = true,
            isFileReadable = true
        )
        assertFalse(isLong3)
        assertTrue(msg3.contains("USB DAC"))

        val (msg4, isLong4) = resolvePlaybackErrorMessage(
            resultCode = -4,
            lastUsbDiag = "",
            isAndroid11Plus = true,
            isAllFilesAccessMissing = false,
            hasBasicStoragePermission = true,
            isFileReadable = true
        )
        assertFalse(isLong4)
        assertTrue(msg4.contains("reconnect"))

        val (msgOther, isLongOther) = resolvePlaybackErrorMessage(
            resultCode = -99,
            lastUsbDiag = "",
            isAndroid11Plus = true,
            isAllFilesAccessMissing = false,
            hasBasicStoragePermission = true,
            isFileReadable = true
        )
        assertFalse(isLongOther)
        assertEquals("Couldn't play this track (error -99)", msgOther)
    }

    @Test
    fun `shouldReconcilePlayingState protects in-flight transitions while recovering true engine mismatches`() {
        assertFalse(shouldReconcilePlayingState(uiPlaying = true, nativePlaying = true, hasTrack = true, isTransitionInFlight = false))
        assertFalse(shouldReconcilePlayingState(uiPlaying = false, nativePlaying = false, hasTrack = true, isTransitionInFlight = false))
        assertFalse(shouldReconcilePlayingState(uiPlaying = false, nativePlaying = true, hasTrack = false, isTransitionInFlight = false))

        // While playAudio/resumeAudio is starting up optimistically (ui=true, native=false), do not revert to false
        assertFalse(shouldReconcilePlayingState(uiPlaying = true, nativePlaying = false, hasTrack = true, isTransitionInFlight = true))
        assertTrue(shouldReconcilePlayingState(uiPlaying = true, nativePlaying = false, hasTrack = true, isTransitionInFlight = false))

        // If native is actively playing while UI shows paused (BUG-04), always recover uiPlaying -> true
        assertTrue(shouldReconcilePlayingState(uiPlaying = false, nativePlaying = true, hasTrack = true, isTransitionInFlight = false))
        assertTrue(shouldReconcilePlayingState(uiPlaying = false, nativePlaying = true, hasTrack = true, isTransitionInFlight = true))
    }

    @Test
    fun `shouldRetryUsbNegotiationFailure retries only for active -3 negotiation errors while DAC stays connected`() {
        assertTrue(shouldRetryUsbNegotiationFailure(resultCode = -3, isCurrentRequest = true, isDacConnected = true))
        assertFalse(shouldRetryUsbNegotiationFailure(resultCode = -3, isCurrentRequest = true, isDacConnected = false))
        assertFalse(shouldRetryUsbNegotiationFailure(resultCode = -3, isCurrentRequest = false, isDacConnected = true))
        assertFalse(shouldRetryUsbNegotiationFailure(resultCode = -1, isCurrentRequest = true, isDacConnected = true))
        assertFalse(shouldRetryUsbNegotiationFailure(resultCode = -2, isCurrentRequest = true, isDacConnected = true))
        assertFalse(shouldRetryUsbNegotiationFailure(resultCode = -4, isCurrentRequest = true, isDacConnected = true))
        assertFalse(shouldRetryUsbNegotiationFailure(resultCode = 0, isCurrentRequest = true, isDacConnected = true))
    }
}
