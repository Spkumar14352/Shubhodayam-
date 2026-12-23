package com.example.phase5a

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.services.FestivalReminderWorker
import com.example.services.Phase4BReminderWorker
import com.example.services.Phase4CReminderScheduler
import com.example.services.ReminderScheduleCoordinator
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5AFestivalDeduplicationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ReminderScheduleCoordinator.FESTIVAL_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        ReminderScheduleCoordinator.clearInFlightForTest()
    }

    @Test
    fun advanceDayNotificationNeverSuppressesSameDayNotification() {
        val date = LocalDate.of(2026, 10, 20)
        val prepKey = ReminderScheduleCoordinator.festivalDeliveryKey("dasara", date, 2)
        val eveKey = ReminderScheduleCoordinator.festivalDeliveryKey("dasara", date, FestivalReminderWorker.ADVANCE_OFFSET_EVE)
        val dayKey = ReminderScheduleCoordinator.festivalDeliveryKey("dasara", date, Phase4BReminderWorker.ADVANCE_OFFSET_DAY)

        assertNotEquals(prepKey, eveKey)
        assertNotEquals(eveKey, dayKey)
        assertNotEquals(prepKey, dayKey)

        // Phase 4C subscription key must match shared ledger key exactly.
        assertEquals(dayKey, Phase4CReminderScheduler.buildFestivalSubscriptionDedupKey("dasara", date, 0))
        assertEquals(eveKey, Phase4CReminderScheduler.buildFestivalSubscriptionDedupKey("dasara", date, 1))

        assertTrue(ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "dasara", date, 1, date.minusDays(1)))
        ReminderScheduleCoordinator.markFestivalDelivered(context, "dasara", date, 1, date.minusDays(1))
        assertFalse("Repeat eve claim must be blocked", ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "dasara", date, 1, date.minusDays(1)))

        // Same-day reminder for the exact same occurrence must STILL succeed.
        assertTrue("Eve delivery must NOT suppress same-day delivery (REL-002)", ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "dasara", date, 0, date))
        ReminderScheduleCoordinator.markFestivalDelivered(context, "dasara", date, 0, date)
        assertFalse("Repeat same-day claim must be blocked", ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "dasara", date, 0, date))
    }

    @Test
    fun crossWorkerFestivalLedgerBlocksDuplicateClaimsInAnyOrderAndAllowsMultipleFestivalsOnSameDate() {
        val date = LocalDate.of(2026, 11, 8)
        // Multiple festivals on the same date do not suppress each other.
        assertTrue(ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "naraka_chaturdashi", date, 0, date))
        assertTrue(ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "deepavali", date, 0, date))
        ReminderScheduleCoordinator.markFestivalDelivered(context, "naraka_chaturdashi", date, 0, date)
        ReminderScheduleCoordinator.markFestivalDelivered(context, "deepavali", date, 0, date)

        assertTrue(ReminderScheduleCoordinator.isFestivalDelivered(context, "naraka_chaturdashi", date, 0))
        assertTrue(ReminderScheduleCoordinator.isFestivalDelivered(context, "deepavali", date, 0))
        assertFalse(ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "deepavali", date, 0, date))

        // Failed notification post releases in-flight claim so retry can deliver.
        val futureDate = LocalDate.of(2026, 11, 24)
        assertTrue(ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "karthika_pournami", futureDate, 0, futureDate))
        assertFalse("In-flight claim prevents concurrent duplicate", ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "karthika_pournami", futureDate, 0, futureDate))
        ReminderScheduleCoordinator.releaseFestivalClaim("karthika_pournami", futureDate, 0)
        assertTrue("Released claim allows clean retry", ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "karthika_pournami", futureDate, 0, futureDate))
    }

    @Test
    fun concurrentWorkerClaimsAllowExactlyOneWinner() {
        val date = LocalDate.of(2027, 4, 7)
        val threads = 8
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(threads)
        val winners = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(threads)

        repeat(threads) {
            pool.submit {
                startLatch.await()
                if (ReminderScheduleCoordinator.tryClaimFestivalDelivery(context, "ugadi", date, 0, date)) {
                    winners.incrementAndGet()
                    ReminderScheduleCoordinator.markFestivalDelivered(context, "ugadi", date, 0, date)
                }
                doneLatch.countDown()
            }
        }
        startLatch.countDown()
        doneLatch.await()
        pool.shutdown()

        assertEquals("Exactly one concurrent worker may claim a festival delivery slot (REL-003)", 1, winners.get())
    }
}
