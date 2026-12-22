package com.example.phase4c

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Language
import com.example.data.phase4c.NotificationDeliveryStatus
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.ReminderExecutionRecord
import com.example.data.repository.ReminderCenterRepository
import com.example.services.Phase4CReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4CReminderTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ReminderCenterRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun repositoryDefaultsWidgetPrivacyOffAndBoundsHistoryTo30() {
        val repo = ReminderCenterRepository(context)
        assertFalse("Widget event display must default to false for privacy", repo.state.value.showUpcomingEventOnWidget)

        repo.toggleFestivalSubscription("ugadi")
        assertTrue("ugadi" in repo.state.value.subscribedFestivalBaseIds)
        repo.toggleFestivalSubscription("ugadi")
        assertFalse("ugadi" in repo.state.value.subscribedFestivalBaseIds)
        repo.toggleFestivalSubscription("guru_purnima")
        repo.setPersonalEventReminderTime("07:15")
        repo.setShowUpcomingEventOnWidget(true)

        for (i in 1..40) {
            repo.recordExecution(
                ReminderExecutionRecord(
                    id = "rec_$i",
                    type = "PERSONAL_EVENT",
                    targetDate = "2026-12-22",
                    status = NotificationDeliveryStatus.POSTED,
                    timestampMs = i.toLong(),
                    summary = "Event $i"
                )
            )
        }
        assertEquals(ReminderCenterRepository.MAX_HISTORY, repo.state.value.executionHistory.size)
        assertEquals("rec_40", repo.state.value.executionHistory.first().id)

        val reloaded = ReminderCenterRepository(context)
        assertTrue("guru_purnima" in reloaded.state.value.subscribedFestivalBaseIds)
        assertEquals("07:15", reloaded.state.value.personalEventReminderTime)
        assertTrue(reloaded.state.value.showUpcomingEventOnWidget)
        assertEquals(ReminderCenterRepository.MAX_HISTORY, reloaded.state.value.executionHistory.size)

        reloaded.clearExecutionHistory()
        assertTrue(reloaded.state.value.executionHistory.isEmpty())
    }

    @Test
    fun schedulerEvaluatesShouldRunSignaturesAndTimezoneDelays() {
        val activeEvent = PersonalEvent(
            id = "e1",
            title = "Puja",
            eventDate = LocalDate.of(2026, 12, 25),
            enabled = true,
            reminderEnabled = true
        )
        val disabledEvent = activeEvent.copy(id = "e2", enabled = false)
        val mutedEvent = activeEvent.copy(id = "e3", reminderEnabled = false)

        assertFalse(Phase4CReminderScheduler.shouldRun(false, listOf(activeEvent), emptySet()))
        assertFalse(Phase4CReminderScheduler.shouldRun(true, listOf(disabledEvent, mutedEvent), emptySet()))
        assertTrue(Phase4CReminderScheduler.shouldRun(true, listOf(activeEvent), emptySet()))
        assertTrue(Phase4CReminderScheduler.shouldRun(false, emptyList(), setOf("ugadi")))

        val sig1 = Phase4CReminderScheduler.computeSignature("08:00", "Asia/Kolkata", "hyd", true)
        val sig2 = Phase4CReminderScheduler.computeSignature("08:00", "America/New_York", "hyd", true)
        val sig3 = Phase4CReminderScheduler.computeSignature("08:00", "Asia/Kolkata", "vja", true)
        val sig4 = Phase4CReminderScheduler.computeSignature("09:00", "Asia/Kolkata", "hyd", true)
        assertNotEquals(sig1, sig2)
        assertNotEquals(sig1, sig3)
        assertNotEquals(sig1, sig4)

        val ist = ZoneId.of("Asia/Kolkata")
        val nowIst = ZonedDateTime.of(2026, 12, 22, 7, 0, 0, 0, ist)
        assertEquals(3_600_000L, Phase4CReminderScheduler.computeInitialDelayMillis("08:00", nowIst))

        val afterIst = ZonedDateTime.of(2026, 12, 22, 9, 0, 0, 0, ist)
        assertEquals(23L * 3_600_000L, Phase4CReminderScheduler.computeInitialDelayMillis("08:00", afterIst))

        // DST spring-forward boundary in America/New_York (2026-03-08 jumps 02:00 -> 03:00)
        val ny = ZoneId.of("America/New_York")
        val beforeDst = ZonedDateTime.of(2026, 3, 7, 9, 0, 0, 0, ny)
        val dstDelay = Phase4CReminderScheduler.computeInitialDelayMillis("08:00", beforeDst)
        // 09:00 EST -> 08:00 EDT next day is 22 real hours (spring forward loses 1 hour)
        assertEquals(22L * 3_600_000L, dstDelay)
    }

    @Test
    fun deliveryStatusLabelsAndStableNotificationIdsAreValid() {
        NotificationDeliveryStatus.entries.forEach { status ->
            assertTrue(status.label(Language.TELUGU).isNotBlank())
            assertTrue(status.label(Language.ENGLISH).isNotBlank())
        }
        val event = PersonalEvent(id = "stable-event-id-123", title = "Test", eventDate = LocalDate.of(2026, 12, 25))
        val id1 = event.stableNotificationId(1100)
        val id2 = event.stableNotificationId(1100)
        assertEquals(id1, id2)
        assertTrue(id1 >= 1100)
        assertTrue(id1 < 51100)
    }
}
