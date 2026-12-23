package com.example.phase4d

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.repository.PilgrimagePlannerRepository
import com.example.data.repository.TempleUserRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4DTempleAndPlannerRepoTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TempleUserRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(PilgrimagePlannerRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun templeUserRepositoryPersistsFavoritesVisitedNotesAndRecoversFromCorruption() {
        val repo = TempleUserRepository(context)
        assertFalse(repo.toggleFavorite("non_existent_temple"))
        assertTrue(repo.toggleFavorite("ap_tirumala_venkateswara"))
        assertTrue(repo.toggleVisited("ap_tirumala_venkateswara", "2026-12-20"))
        assertTrue(repo.saveNote("ap_tirumala_venkateswara", "x".repeat(600)))

        val reloaded = TempleUserRepository(context)
        assertTrue(reloaded.state.value.isFavorite("ap_tirumala_venkateswara"))
        assertEquals("2026-12-20", reloaded.state.value.visitedDatesByTempleId["ap_tirumala_venkateswara"])
        assertEquals(TempleUserRepository.MAX_NOTE_LENGTH, reloaded.state.value.notesByTempleId["ap_tirumala_venkateswara"]?.length)

        // Corrupt JSON & stale IDs
        context.getSharedPreferences(TempleUserRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet("favorite_temple_ids", setOf("stale_id", "ts_yadadri_narasimha"))
            .putString("visited_temples_json", "{not-json")
            .putString("temple_notes_json", "{\"stale_id\":\"bad\",\"ts_yadadri_narasimha\":\"Peaceful\"}")
            .commit()

        val recovered = TempleUserRepository(context)
        assertEquals(setOf("ts_yadadri_narasimha"), recovered.state.value.favoriteIds)
        assertTrue(recovered.state.value.visitedDatesByTempleId.isEmpty())
        assertEquals(mapOf("ts_yadadri_narasimha" to "Peaceful"), recovered.state.value.notesByTempleId)

        recovered.clearAllLocalData()
        assertTrue(recovered.state.value.favoriteIds.isEmpty())
        assertTrue(recovered.state.value.notesByTempleId.isEmpty())
    }

    @Test
    fun pilgrimagePlannerRepositoryHandlesCrudReorderOptimizeShareAndCorruption() {
        val repo = PilgrimagePlannerRepository(context)
        assertEquals(null, repo.createPlan("   "))

        val plan = repo.createPlan("Telangana Yatra", "2027-01-15", "Family trip")
        assertNotNull(plan)
        val pid = plan!!.id

        assertFalse(repo.addStop(pid, "invalid_temple_id"))
        assertTrue(repo.addStop(pid, "ts_bhadrachalam_rama"))
        assertFalse("Duplicate stop must be rejected", repo.addStop(pid, "ts_bhadrachalam_rama"))
        assertTrue(repo.addStop(pid, "ts_yadadri_narasimha"))
        assertTrue(repo.addStop(pid, "ts_hyderabad_birla_mandir"))

        // Reorder & boundary no-op
        repo.moveStopUp(pid, "ts_yadadri_narasimha")
        assertEquals("ts_yadadri_narasimha", repo.state.value.activePlan?.stops?.first()?.templeId)
        repo.moveStopUp(pid, "ts_yadadri_narasimha")
        assertEquals("ts_yadadri_narasimha", repo.state.value.activePlan?.stops?.first()?.templeId)
        repo.moveStopDown(pid, "ts_yadadri_narasimha")
        assertEquals("ts_bhadrachalam_rama", repo.state.value.activePlan?.stops?.first()?.templeId)

        // Optimize from Hyderabad -> Birla Mandir first
        val hyd = CityData.defaultCity
        repo.optimizeRouteByDistance(pid, hyd.latitude, hyd.longitude)
        assertEquals("ts_hyderabad_birla_mandir", repo.state.value.activePlan?.stops?.first()?.templeId)

        // Mark visited
        repo.toggleStopVisited(pid, "ts_hyderabad_birla_mandir")
        assertEquals(1, repo.state.value.activePlan?.visitedCount)

        // Share text
        val shareEn = repo.formatShareItinerary(repo.state.value.activePlan!!, Language.ENGLISH, hyd.nameEn, hyd.latitude, hyd.longitude)
        assertTrue(shareEn.contains("Telangana Yatra"))
        assertTrue(shareEn.contains("[x]"))
        assertTrue(shareEn.contains("straight-line"))

        val shareTe = repo.formatShareItinerary(repo.state.value.activePlan!!, Language.TELUGU, hyd.nameTe, hyd.latitude, hyd.longitude)
        assertTrue(shareTe.contains("సరళ రేఖ"))

        // Remove stop & reload
        repo.removeStop(pid, "ts_bhadrachalam_rama")
        val reloaded = PilgrimagePlannerRepository(context)
        assertEquals(2, reloaded.state.value.activePlan?.stops?.size)

        // Corrupt JSON recovery & stale stop stripping
        context.getSharedPreferences(PilgrimagePlannerRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(
                "pilgrimage_plans_json",
                """[{"id":"p1","title":"Valid","stops":[{"templeId":"stale"},{"templeId":"ap_srisailam_mallikarjuna"}]},{"id":"p1","title":"Dup"}]"""
            )
            .commit()
        val recovered = PilgrimagePlannerRepository(context)
        assertEquals(1, recovered.state.value.plans.size)
        assertEquals(listOf("ap_srisailam_mallikarjuna"), recovered.state.value.plans.first().stops.map { it.templeId })

        recovered.deletePlan("p1")
        assertTrue(recovered.state.value.plans.isEmpty())
    }
}
