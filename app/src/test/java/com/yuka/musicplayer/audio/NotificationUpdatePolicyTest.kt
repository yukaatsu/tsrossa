package com.yuka.musicplayer.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationUpdatePolicyTest {

    @Test
    fun `shouldPushNotificationUpdate never throttles cover enrichment within 300ms window`() {
        assertTrue(
            "Late cover art commit (<300ms) must push notification update",
            shouldPushNotificationUpdate(
                force = false,
                trackPathChanged = false,
                titleChanged = false,
                coverChanged = true,
                playingChanged = false,
                elapsedMs = 45L
            )
        )
        assertTrue(
            "Track path change (<300ms) must push notification update",
            shouldPushNotificationUpdate(
                force = false,
                trackPathChanged = true,
                titleChanged = false,
                coverChanged = false,
                playingChanged = false,
                elapsedMs = 15L
            )
        )
    }

    @Test
    fun `shouldPushNotificationUpdate throttles identical rapid updates under 300ms`() {
        assertFalse(
            shouldPushNotificationUpdate(
                force = false,
                trackPathChanged = false,
                titleChanged = false,
                coverChanged = false,
                playingChanged = false,
                elapsedMs = 150L
            )
        )
        assertTrue(
            shouldPushNotificationUpdate(
                force = false,
                trackPathChanged = false,
                titleChanged = false,
                coverChanged = false,
                playingChanged = false,
                elapsedMs = 300L
            )
        )
    }
}
