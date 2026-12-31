package com.rafaelfelipeac.hermes.features.settings.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelfelipeac.hermes.features.backup.data.BackupSettingsDataSource
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage
import com.rafaelfelipeac.hermes.features.settings.domain.model.DistanceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.SettingsSnapshot
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsRepositoryImplTest {
    private lateinit var context: Context
    private lateinit var repository: SettingsRepositoryImpl

    @Before
    fun setUp() =
        runTest {
            context = ApplicationProvider.getApplicationContext()
            repository = SettingsRepositoryImpl(context)
            context.settingsDataStore.edit { it.clear() }
        }

    @Test
    fun themeMode_defaultsToSystem_whenPreferenceIsMissing() =
        runTest {
            assertEquals(ThemeMode.SYSTEM, repository.themeMode.first())
            assertEquals(ThemeMode.SYSTEM, repository.initialThemeMode())
        }

    @Test
    fun themeMode_defaultsToSystem_whenStoredValueIsInvalid() =
        runTest {
            context.settingsDataStore.edit { prefs ->
                prefs[THEME_MODE_KEY] = "BROKEN_VALUE"
            }

            assertEquals(ThemeMode.SYSTEM, repository.themeMode.first())
        }

    @Test
    fun missingPreferencesMatchStartupDefaults() =
        runTest {
            assertEquals(AppLanguage.SYSTEM, repository.initialLanguage())
            assertEquals(SlotModePolicy.AUTO_WHEN_MULTIPLE, repository.initialSlotModePolicy())
            assertEquals(WeekStartDay.MONDAY, repository.initialWeekStartDay())
            assertEquals(DistanceUnit.KILOMETERS, repository.initialDistanceUnit())
            assertEquals(PaceUnit.MIN_PER_KM, repository.initialPaceUnit())
            assertEquals(WeightUnit.KILOGRAMS, repository.initialWeightUnit())
            assertEquals(false, repository.useDynamicColor.first())
            assertEquals(repository.initialLanguage(), repository.language.first())
            assertDefaultScheduleAndUnits()
            assertEquals(null, repository.lastBackupExportedAt.first())
            assertEquals(null, repository.lastBackupImportedAt.first())
            assertEquals(null, repository.backupFolderUri.first())
            assertEquals(null, repository.lastSeenTrophyCelebrationToken.first())
        }

    @Test
    fun invalidTagsUseEnglishAndDefaultScheduleAndUnitsWithoutChangingValidPreferences() =
        runTest {
            context.settingsDataStore.edit { prefs ->
                prefs[LANGUAGE_KEY] = "unknown"
                prefs[SLOT_MODE_POLICY_KEY] = "unknown"
                prefs[WEEK_START_DAY_KEY] = "unknown"
                prefs[DISTANCE_UNIT_KEY] = "unknown"
                prefs[PACE_UNIT_KEY] = "unknown"
                prefs[WEIGHT_UNIT_KEY] = "unknown"
                prefs[USE_DYNAMIC_COLOR_KEY] = true
            }

            assertEquals(AppLanguage.ENGLISH, repository.language.first())
            assertDefaultScheduleAndUnits()
            assertEquals(true, repository.useDynamicColor.first())
        }

    private suspend fun assertDefaultScheduleAndUnits() {
        assertEquals(SlotModePolicy.AUTO_WHEN_MULTIPLE, repository.slotModePolicy.first())
        assertEquals(WeekStartDay.MONDAY, repository.weekStartDay.first())
        assertEquals(DistanceUnit.KILOMETERS, repository.distanceUnit.first())
        assertEquals(PaceUnit.MIN_PER_KM, repository.paceUnit.first())
        assertEquals(WeightUnit.KILOGRAMS, repository.weightUnit.first())
    }

    @Test
    fun scheduleAndColorChangesPreserveEachOtherAndLanguage() =
        runTest {
            val colors = repository.useDynamicColor.produceIn(backgroundScope)
            val policies = repository.slotModePolicy.produceIn(backgroundScope)
            val days = repository.weekStartDay.produceIn(backgroundScope)
            assertEquals(false, colors.receive())
            assertEquals(SlotModePolicy.AUTO_WHEN_MULTIPLE, policies.receive())
            assertEquals(WeekStartDay.MONDAY, days.receive())

            repository.setLanguage(AppLanguage.JAPANESE)
            repository.setUseDynamicColor(true)
            assertEquals(true, colors.receive())
            repository.setSlotModePolicy(SlotModePolicy.ALWAYS_SHOW)
            assertEquals(SlotModePolicy.ALWAYS_SHOW, policies.receive())
            repository.setWeekStartDay(WeekStartDay.FRIDAY)
            assertEquals(WeekStartDay.FRIDAY, days.receive())

            val prefs = context.settingsDataStore.data.first()
            assertEquals(true, prefs[USE_DYNAMIC_COLOR_KEY])
            assertEquals("ALWAYS_SHOW", prefs[SLOT_MODE_POLICY_KEY])
            assertEquals("FRIDAY", prefs[WEEK_START_DAY_KEY])
            assertEquals("ja", prefs[LANGUAGE_KEY])
        }

    @Test
    fun clearingFolderAndCelebrationTokenPreservesBackupTimestamps() =
        runTest {
            repository.setLastBackupExportedAt("2026-12-01")
            repository.setLastBackupImportedAt("2026-12-02")
            repository.setBackupFolderUri("content://backup")
            repository.setLastSeenTrophyCelebrationToken("earned")

            val reader = SettingsRepositoryImpl(context)
            assertEquals("content://backup", reader.backupFolderUri.first())
            assertEquals("earned", reader.lastSeenTrophyCelebrationToken.first())
            repository.setBackupFolderUri(null)
            assertEquals(null, reader.backupFolderUri.first())
            assertEquals("earned", reader.lastSeenTrophyCelebrationToken.first())
            repository.setLastSeenTrophyCelebrationToken(null)
            assertEquals(null, reader.lastSeenTrophyCelebrationToken.first())
            assertEquals("2026-12-01", reader.lastBackupExportedAt.first())
            assertEquals("2026-12-02", reader.lastBackupImportedAt.first())
        }

    @Test
    fun themeChangesEmitAndPersistAcrossRepositoryInstances() =
        runTest {
            repository.setThemeMode(ThemeMode.entries.last())
            val themeModes = repository.themeMode.produceIn(backgroundScope)
            assertEquals(ThemeMode.entries.last(), themeModes.receive())
            ThemeMode.entries.forEach { value ->
                repository.setThemeMode(value)
                assertEquals(value, themeModes.receive())
                assertEquals(value, SettingsRepositoryImpl(context).themeMode.first())
                assertEquals(value.name, context.settingsDataStore.data.first()[THEME_MODE_KEY])
            }
        }

    @Test
    fun languageChangesEmitAndPersistTheirExistingTags() =
        runTest {
            val tags =
                mapOf(
                    AppLanguage.ENGLISH to "en",
                    AppLanguage.PORTUGUESE_BRAZIL to "pt-BR",
                    AppLanguage.GERMAN to "de",
                    AppLanguage.FRENCH to "fr",
                    AppLanguage.SPANISH to "es",
                    AppLanguage.ITALIAN to "it",
                    AppLanguage.ARABIC to "ar",
                    AppLanguage.HINDI to "hi",
                    AppLanguage.JAPANESE to "ja",
                    AppLanguage.SYSTEM to "system",
                )
            assertEquals(AppLanguage.entries.toSet(), tags.keys)
            val languages = repository.language.produceIn(backgroundScope)
            assertEquals(AppLanguage.SYSTEM, languages.receive())

            tags.forEach { (value, tag) ->
                repository.setLanguage(value)
                assertEquals(tag, context.settingsDataStore.data.first()[LANGUAGE_KEY])
                assertEquals(value, SettingsRepositoryImpl(context).language.first())
                assertEquals(value, languages.receive())
            }
        }

    @Test
    fun unitChangesEmitAndPersistIndependently() =
        runTest {
            repository.setDistanceUnit(DistanceUnit.entries.last())
            val distanceUnits = repository.distanceUnit.produceIn(backgroundScope)
            assertEquals(DistanceUnit.entries.last(), distanceUnits.receive())
            DistanceUnit.entries.forEach { value ->
                repository.setDistanceUnit(value)
                assertEquals(value, distanceUnits.receive())
                assertEquals(value, SettingsRepositoryImpl(context).distanceUnit.first())
                assertEquals(value.name, context.settingsDataStore.data.first()[DISTANCE_UNIT_KEY])
                assertEquals(PaceUnit.MIN_PER_KM, repository.paceUnit.first())
                assertEquals(WeightUnit.KILOGRAMS, repository.weightUnit.first())
            }
            repository.setPaceUnit(PaceUnit.entries.last())
            val paceUnits = repository.paceUnit.produceIn(backgroundScope)
            assertEquals(PaceUnit.entries.last(), paceUnits.receive())
            PaceUnit.entries.forEach { value ->
                repository.setPaceUnit(value)
                assertEquals(value, paceUnits.receive())
                assertEquals(value, SettingsRepositoryImpl(context).paceUnit.first())
                assertEquals(value.name, context.settingsDataStore.data.first()[PACE_UNIT_KEY])
                assertEquals(DistanceUnit.entries.last(), repository.distanceUnit.first())
            }
            repository.setWeightUnit(WeightUnit.entries.last())
            val weightUnits = repository.weightUnit.produceIn(backgroundScope)
            assertEquals(WeightUnit.entries.last(), weightUnits.receive())
            WeightUnit.entries.forEach { value ->
                repository.setWeightUnit(value)
                assertEquals(value, weightUnits.receive())
                assertEquals(value, SettingsRepositoryImpl(context).weightUnit.first())
                assertEquals(value.name, context.settingsDataStore.data.first()[WEIGHT_UNIT_KEY])
                assertEquals(PaceUnit.entries.last(), repository.paceUnit.first())
                assertEquals(DistanceUnit.entries.last(), repository.distanceUnit.first())
            }
        }

    @Test
    fun replaceSettings_persistsAllBackupPreferencesTogether() =
        runTest {
            BackupSettingsDataSource(context).replace(
                SettingsSnapshot(
                    themeMode = ThemeMode.DARK,
                    useDynamicColor = true,
                    language = AppLanguage.ENGLISH,
                    slotModePolicy = SlotModePolicy.ALWAYS_SHOW,
                    weekStartDay = WeekStartDay.FRIDAY,
                    distanceUnit = DistanceUnit.MILES,
                    paceUnit = PaceUnit.MIN_PER_MI,
                    weightUnit = WeightUnit.POUNDS,
                ),
            )

            val snapshot = BackupSettingsDataSource(context).snapshot()

            assertEquals(ThemeMode.DARK, snapshot.themeMode)
            assertEquals(true, snapshot.useDynamicColor)
            assertEquals(AppLanguage.ENGLISH, snapshot.language)
            assertEquals(SlotModePolicy.ALWAYS_SHOW, snapshot.slotModePolicy)
            assertEquals(WeekStartDay.FRIDAY, snapshot.weekStartDay)
            assertEquals(DistanceUnit.MILES, snapshot.distanceUnit)
            assertEquals(PaceUnit.MIN_PER_MI, snapshot.paceUnit)
            assertEquals(WeightUnit.POUNDS, snapshot.weightUnit)
        }
}
