package com.example.phase4e

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.PilgrimagePlannerRepository
import com.example.data.repository.TempleUserRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4EDataMigrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TempleUserRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(PilgrimagePlannerRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun legacyTemplePrefsV1MigratesCleanlyToV2PreservingAllUserData() {
        context.getSharedPreferences(TempleUserRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("schema_version", 1)
            .putStringSet("favorite_temple_ids", setOf("ap_tirumala_venkateswara", "removed_temple_id"))
            .putString("visited_temples_json", """{"ap_tirumala_venkateswara":"2026-10-05"}""")
            .putString("temple_notes_json", """{"ap_tirumala_venkateswara":"Morning darshan"}""")
            .commit()

        val migrated = TempleUserRepository(context)
        assertEquals(TempleUserRepository.SCHEMA_VERSION, migrated.state.value.schemaVersion)
        assertEquals(setOf("ap_tirumala_venkateswara"), migrated.state.value.favoriteIds)
        assertEquals("2026-10-05", migrated.state.value.visitedDatesByTempleId["ap_tirumala_venkateswara"])
        assertEquals("Morning darshan", migrated.state.value.notesByTempleId["ap_tirumala_venkateswara"])
        assertTrue(migrated.state.value.recentlyViewedIds.isEmpty())
    }

    @Test
    fun pilgrimagePlannerStrictlyRejectsInvalidDatesWhilePreservingValidPlans() {
        val repo = PilgrimagePlannerRepository(context)
        assertNull(PilgrimagePlannerRepository.validateOptionalDateIso("2027-02-30"))
        assertNull(PilgrimagePlannerRepository.validateOptionalDateIso("2027-13-01"))
        assertNull(PilgrimagePlannerRepository.validateOptionalDateIso("not-a-date"))
        assertEquals("2027-02-28", PilgrimagePlannerRepository.validateOptionalDateIso("2027-02-28"))

        assertNull(repo.createPlan("Bad Date Plan", "2027-02-30"))
        assertNull(repo.createPlan("Bad Text Date", "tomorrow"))
        val valid = repo.createPlan("Valid Plan", "2027-02-28")
        assertNotNull(valid)

        // Inject persisted legacy plan containing an invalid target date alongside valid fields.
        context.getSharedPreferences(PilgrimagePlannerRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(
                "pilgrimage_plans_json",
                """[{"id":"legacy1","title":"Recovered Plan","targetDateIso":"2027-02-30","stops":[{"templeId":"ts_yadadri_narasimha"}]}]"""
            )
            .commit()
        val recovered = PilgrimagePlannerRepository(context)
        assertEquals(1, recovered.state.value.plans.size)
        assertEquals("Recovered Plan", recovered.state.value.plans.first().title)
        assertNull("Corrupt date must be cleared without losing plan", recovered.state.value.plans.first().targetDateIso)
        assertEquals(listOf("ts_yadadri_narasimha"), recovered.state.value.plans.first().stops.map { it.templeId })
    }
}
