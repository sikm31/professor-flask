@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.professorflask.client.ui

import com.professorflask.client.data.CampaignProgress
import com.professorflask.client.data.Settings
import com.professorflask.client.ui.campaign.LevelSelectViewModel
import com.professorflask.client.ui.freeplay.FreePlayViewModel
import com.professorflask.client.ui.menu.MenuViewModel
import com.professorflask.client.ui.nav.Routes
import com.professorflask.client.ui.settings.SettingsViewModel
import com.professorflask.engine.LevelTable
import com.professorflask.engine.Speed
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

class ScreensViewModelsTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `levels open strictly in sequence as levels are won`() {
        val progress = FakeProgressRepository()
        val vm = LevelSelectViewModel(progress)
        assertTrue(vm.state.value.isUnlocked(0))
        assertFalse(vm.state.value.isUnlocked(1))
        kotlinx.coroutines.runBlocking { progress.onLevelWon(0) }
        assertTrue(vm.state.value.isUnlocked(1))
        assertFalse(vm.state.value.isUnlocked(2))
        kotlinx.coroutines.runBlocking { progress.onLevelWon(5) } // skipping ahead changes nothing
        assertFalse(vm.state.value.isUnlocked(2))
        assertEquals(21, vm.state.value.levels.size)
    }

    @Test
    fun `free play appears only after level 20 is passed`() {
        val progress = FakeProgressRepository(CampaignProgress(maxUnlockedLevel = 19))
        val vm = MenuViewModel(progress)
        assertFalse(vm.state.value.freePlayAvailable)
        kotlinx.coroutines.runBlocking {
            progress.onLevelWon(19)
            assertFalse(vm.state.value.freePlayAvailable)
            progress.onLevelWon(20)
        }
        assertTrue(vm.state.value.freePlayAvailable)
    }

    @Test
    fun `free play selection is clamped`() {
        val vm = FreePlayViewModel()
        vm.selectLevel(99)
        vm.selectSpeed(Speed.HI)
        assertEquals(LevelTable.MAX_LEVEL, vm.state.value.level)
        assertEquals(Speed.HI, vm.state.value.speed)
        vm.selectLevel(-3)
        assertEquals(LevelTable.MIN_LEVEL, vm.state.value.level)
    }

    @Test
    fun `settings are written through and clamped`() {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo)
        assertEquals(Settings(), vm.state.value)
        vm.setSensitivity(5)
        vm.setSplitRotate(true)
        vm.setColorblindShapes(true)
        assertEquals(Settings(sensitivityDp = 16, splitRotate = true, colorblindShapes = true), vm.state.value)
    }

    @Test
    fun `routes encode and decode arguments`() {
        assertEquals("game/campaign/7", Routes.campaignGame(7))
        assertEquals("game/free/12/MED", Routes.freeGame(12, Speed.MED))
        assertEquals(20, Routes.parseLevel(99))
        assertEquals(0, Routes.parseLevel(null))
        assertEquals(Speed.HI, Routes.parseSpeed("HI"))
        assertEquals(Speed.LOW, Routes.parseSpeed("bogus"))
    }

    @Test
    fun `campaign speed follows the level table`() {
        assertEquals(Speed.LOW, LevelTable.speed(0))
        assertEquals(Speed.MED, LevelTable.speed(7))
        assertEquals(Speed.HI, LevelTable.speed(14))
    }
}
