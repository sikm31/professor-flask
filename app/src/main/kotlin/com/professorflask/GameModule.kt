package com.professorflask

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.professorflask.client.data.DataStoreProgressRepository
import com.professorflask.client.data.DataStoreSettingsRepository
import com.professorflask.client.data.ProgressRepository
import com.professorflask.client.data.SettingsRepository
import com.professorflask.client.ui.game.EngineFactory
import com.professorflask.client.ui.game.SeedSource
import com.professorflask.engine.Engine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.security.SecureRandom
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GameModule {
    @Provides
    fun engineFactory(): EngineFactory = EngineFactory { seed, level, speed -> Engine.create(seed, level, speed) }

    @Provides
    fun seedSource(): SeedSource {
        val random = SecureRandom()
        return SeedSource { random.nextLong() }
    }
}

/** Local persistence: one DataStore file shared by progress and settings (keys do not overlap). */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(DATASTORE_NAME) }

    @Provides
    @Singleton
    fun progressRepository(store: DataStore<Preferences>): ProgressRepository = DataStoreProgressRepository(store)

    @Provides
    @Singleton
    fun settingsRepository(store: DataStore<Preferences>): SettingsRepository = DataStoreSettingsRepository(store)

    private const val DATASTORE_NAME = "professor_flask"
}
