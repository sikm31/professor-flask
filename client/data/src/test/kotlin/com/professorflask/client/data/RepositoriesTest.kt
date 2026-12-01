package com.professorflask.client.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RepositoriesTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = Files.createTempFile("pf-prefs", ".preferences_pb").toFile().also { it.delete() }
    private val store = PreferenceDataStoreFactory.create(scope = scope) { file }
    private val progress = DataStoreProgressRepository(store)
    private val settings = DataStoreSettingsRepository(store)

    @AfterTest
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    private suspend fun p() = progress.progress.first()
    private suspend fun s() = settings.settings.first()

    @Test
    fun defaultsAreLevelZeroNotCompleted() = runTest {
        assertEquals(CampaignProgress(0, false), p())
    }

    @Test
    fun winningCurrentLevelUnlocksNext() = runTest {
        progress.onLevelWon(0)
        assertEquals(1, p().maxUnlockedLevel)
        progress.onLevelWon(1)
        assertEquals(2, p().maxUnlockedLevel)
    }

    @Test
    fun noSkippingAhead() = runTest {
        progress.onLevelWon(5)
        assertEquals(0, p().maxUnlockedLevel)
    }

    @Test
    fun replayingOldLevelDoesNotDowngradeOrAdvance() = runTest {
        progress.onLevelWon(0)
        progress.onLevelWon(1)
        progress.onLevelWon(0)
        assertEquals(2, p().maxUnlockedLevel)
    }

    @Test
    fun outOfRangeLevelsIgnored() = runTest {
        progress.onLevelWon(-1)
        progress.onLevelWon(21)
        assertEquals(CampaignProgress(0, false), p())
    }

    @Test
    fun boundaryAtTwentyCompletesCampaignAndStaysCapped() = runTest {
        for (l in 0..19) progress.onLevelWon(l)
        assertEquals(20, p().maxUnlockedLevel)
        assertFalse(p().campaignCompleted)
        progress.onLevelWon(20)
        assertEquals(CampaignProgress(20, true), p())
        progress.onLevelWon(20)
        assertEquals(CampaignProgress(20, true), p())
    }

    @Test
    fun settingsDefaults() = runTest {
        assertEquals(Settings(24, false, false), s())
    }

    @Test
    fun sensitivityIsClamped() = runTest {
        settings.setSensitivityDp(5)
        assertEquals(16, s().sensitivityDp)
        settings.setSensitivityDp(100)
        assertEquals(40, s().sensitivityDp)
        settings.setSensitivityDp(30)
        assertEquals(30, s().sensitivityDp)
    }

    @Test
    fun togglesPersist() = runTest {
        settings.setSplitRotate(true)
        settings.setColorblindShapes(true)
        assertTrue(s().splitRotate)
        assertTrue(s().colorblindShapes)
    }
}
