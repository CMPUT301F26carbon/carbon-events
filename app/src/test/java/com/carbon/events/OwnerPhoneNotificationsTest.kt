/*
 * OwnerPhoneNotificationsTest.kt (Rayner)
 *
 * Purpose: Unit tests for phone notifications reaching owners (US 01.03.01, US 02.04.08): an owner
 * is asked once for permission to post notifications when they first open the app, not on every
 * launch and not when it is already allowed; and notifications use a high-priority channel, so
 * they drop down over the screen instead of only landing in the status bar.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests that owners are asked for notification permission and that notifications drop down."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Parks Lodge opening the app on an Android 15 phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OwnerPhoneNotificationsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager get() = app.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        app.getSharedPreferences("notification_ask", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("local_notifier", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test fun anOwner_isAskedOnce_onTheirFirstLaunch() {
        assertTrue(OwnerNotificationAsk.due(app))
        OwnerNotificationAsk.markAsked(app)
        assertFalse("not again on the next launch", OwnerNotificationAsk.due(app))
    }

    @Test fun anOwnerWhoAlreadyAllowedIt_isntAsked() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(OwnerNotificationAsk.due(app))
    }

    @Test fun notifications_dropDownOverTheScreen() {
        LocalNotifier.createChannel(app)
        val channel: NotificationChannel = manager.notificationChannels.single()
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test fun theOldQuietChannel_isRemoved() {
        manager.createNotificationChannel(NotificationChannel("lottery_results", "Lottery results", NotificationManager.IMPORTANCE_DEFAULT))
        LocalNotifier.createChannel(app)
        assertNull(manager.getNotificationChannel("lottery_results"))
        assertEquals(1, manager.notificationChannels.size)
    }

    @Test fun aNewNotification_isPostedOnTheHighPriorityChannel() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        LocalNotifier.createChannel(app)
        val note = AppNotification("n1", "parks-lodge", NotificationType.MESSAGE, "Tunnel Mountain joined", "Your shared lottery has a new campsite", "lot-1", "gym", TestData.NOW)
        LocalNotifier.showNew(app, listOf(note), TestData.NOW)
        val posted = shadowOf(manager).allNotifications.single()
        assertEquals(NotificationManager.IMPORTANCE_HIGH, manager.getNotificationChannel(posted.channelId).importance)
    }
}
