package com.professorflask.client.ui

import com.professorflask.client.data.CampaignProgress
import com.professorflask.client.data.ProgressRepository
import com.professorflask.client.data.Settings
import com.professorflask.client.data.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory progress with the same rules as the DataStore implementation. */
class FakeProgressRepository(initial: CampaignProgress = CampaignProgress()) : ProgressRepository {
    private val flow = MutableStateFlow(initial)
    val wonLevels = ArrayList<Int>()
    val current: CampaignProgress get() = flow.value
    override val progress: Flow<CampaignProgress> get() = flow

    override suspend fun onLevelWon(level: Int) {
        wonLevels += level
        val p = flow.value
        if (level !in 0..CampaignProgress.MAX_LEVEL) return
        var max = p.maxUnlockedLevel
        var done = p.campaignCompleted
        if (level == max && max < CampaignProgress.MAX_LEVEL) max++
        if (level == CampaignProgress.MAX_LEVEL && p.maxUnlockedLevel == CampaignProgress.MAX_LEVEL) done = true
        flow.value = CampaignProgress(max, done)
    }
}

class FakeSettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    private val flow = MutableStateFlow(initial)
    override val settings: Flow<Settings> get() = flow

    override suspend fun setSensitivityDp(value: Int) {
        flow.value = flow.value.copy(
            sensitivityDp = value.coerceIn(Settings.MIN_SENSITIVITY_DP, Settings.MAX_SENSITIVITY_DP),
        )
    }

    override suspend fun setSplitRotate(enabled: Boolean) {
        flow.value = flow.value.copy(splitRotate = enabled)
    }

    override suspend fun setColorblindShapes(enabled: Boolean) {
        flow.value = flow.value.copy(colorblindShapes = enabled)
    }
}
