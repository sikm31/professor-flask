package com.professorflask.client.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ProgressRepository {
    val progress: Flow<CampaignProgress>

    /**
     * Records a win on [level]. Unlocks level + 1 only if [level] is the current
     * max unlocked level (no skipping, no downgrade). Winning level 20 sets the
     * completed flag. Levels outside 0..20 are ignored.
     */
    suspend fun onLevelWon(level: Int)
}

interface SettingsRepository {
    val settings: Flow<Settings>

    /** Clamped to 16..40. */
    suspend fun setSensitivityDp(value: Int)
    suspend fun setSplitRotate(enabled: Boolean)
    suspend fun setColorblindShapes(enabled: Boolean)
}

private val KEY_MAX_LEVEL = intPreferencesKey("max_unlocked_level")
private val KEY_COMPLETED = booleanPreferencesKey("campaign_completed")
private val KEY_SENSITIVITY = intPreferencesKey("sensitivity_dp")
private val KEY_SPLIT_ROTATE = booleanPreferencesKey("split_rotate")
private val KEY_COLORBLIND = booleanPreferencesKey("colorblind_shapes")

class DataStoreProgressRepository(
    private val store: DataStore<Preferences>,
) : ProgressRepository {

    override val progress: Flow<CampaignProgress> = store.data.map { p ->
        CampaignProgress(
            maxUnlockedLevel = (p[KEY_MAX_LEVEL] ?: 0).coerceIn(0, CampaignProgress.MAX_LEVEL),
            campaignCompleted = p[KEY_COMPLETED] ?: false,
        )
    }

    override suspend fun onLevelWon(level: Int) {
        if (level !in 0..CampaignProgress.MAX_LEVEL) return
        store.edit { p ->
            val current = (p[KEY_MAX_LEVEL] ?: 0).coerceIn(0, CampaignProgress.MAX_LEVEL)
            if (level == current && current < CampaignProgress.MAX_LEVEL) {
                p[KEY_MAX_LEVEL] = current + 1
            }
            if (level == CampaignProgress.MAX_LEVEL && current == CampaignProgress.MAX_LEVEL) {
                p[KEY_COMPLETED] = true
            }
        }
    }
}

class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            sensitivityDp = (p[KEY_SENSITIVITY] ?: Settings.DEFAULT_SENSITIVITY_DP)
                .coerceIn(Settings.MIN_SENSITIVITY_DP, Settings.MAX_SENSITIVITY_DP),
            splitRotate = p[KEY_SPLIT_ROTATE] ?: false,
            colorblindShapes = p[KEY_COLORBLIND] ?: false,
        )
    }

    override suspend fun setSensitivityDp(value: Int) {
        store.edit {
            it[KEY_SENSITIVITY] = value.coerceIn(Settings.MIN_SENSITIVITY_DP, Settings.MAX_SENSITIVITY_DP)
        }
    }

    override suspend fun setSplitRotate(enabled: Boolean) {
        store.edit { it[KEY_SPLIT_ROTATE] = enabled }
    }

    override suspend fun setColorblindShapes(enabled: Boolean) {
        store.edit { it[KEY_COLORBLIND] = enabled }
    }
}
