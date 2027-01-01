package com.rafaelfelipeac.hermes.features.settings.presentation

import app.cash.turbine.test
import com.rafaelfelipeac.hermes.core.debug.DemoDataSeeder
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_VALUE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_VALUE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.RESULT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.APP
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.SETTINGS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CHANGE_DISTANCE_UNIT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CHANGE_LANGUAGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CHANGE_PACE_UNIT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CHANGE_WEIGHT_UNIT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.SEED_DEMO_DATA
import com.rafaelfelipeac.hermes.features.categories.domain.CategorySeeder
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage.ENGLISH
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage.PORTUGUESE_BRAZIL
import com.rafaelfelipeac.hermes.features.settings.domain.model.DistanceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.DistanceUnit.KILOMETERS
import com.rafaelfelipeac.hermes.features.settings.domain.model.DistanceUnit.MILES
import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit.MIN_PER_KM
import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit.MIN_PER_MI
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy.ALWAYS_SHOW
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode.DARK
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode.LIGHT
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeightUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeightUnit.KILOGRAMS
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeightUnit.POUNDS
import com.rafaelfelipeac.hermes.features.settings.domain.repository.SettingsRepository
import com.rafaelfelipeac.hermes.test.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LargeClass")
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun state_initialValueExposesDefaultUnits() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                createSettingsRepository(
                    initialDistanceUnit = KILOMETERS,
                    initialPaceUnit = MIN_PER_KM,
                    initialWeightUnit = KILOGRAMS,
                    distanceUnit = KILOMETERS,
                    paceUnit = MIN_PER_KM,
                    weightUnit = KILOGRAMS,
                )
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            assertEquals(KILOMETERS, viewModel.state.value.distanceUnit)
            assertEquals(MIN_PER_KM, viewModel.state.value.paceUnit)
            assertEquals(KILOGRAMS, viewModel.state.value.weightUnit)
        }

    @Test
    @Suppress("LongMethod")
    fun state_emitsRepositoryValues() =
        runTest(mainDispatcherRule.testDispatcher) {
            val themeFlow = MutableStateFlow(DARK)
            val useDynamicColorFlow = MutableStateFlow(true)
            val languageFlow = MutableStateFlow(PORTUGUESE_BRAZIL)
            val slotModePolicyFlow = MutableStateFlow(ALWAYS_SHOW)
            val weekStartDayFlow = MutableStateFlow(WeekStartDay.WEDNESDAY)
            val distanceUnitFlow = MutableStateFlow(MILES)
            val paceUnitFlow = MutableStateFlow(MIN_PER_MI)
            val weightUnitFlow = MutableStateFlow(POUNDS)
            val lastBackupExportedAtFlow = MutableStateFlow<String?>(null)
            val lastBackupImportedAtFlow = MutableStateFlow<String?>(null)
            val repository = mockk<SettingsRepository>()
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            every { repository.themeMode } returns themeFlow
            every { repository.useDynamicColor } returns useDynamicColorFlow
            every { repository.language } returns languageFlow
            every { repository.slotModePolicy } returns slotModePolicyFlow
            every { repository.weekStartDay } returns weekStartDayFlow
            every { repository.distanceUnit } returns distanceUnitFlow
            every { repository.paceUnit } returns paceUnitFlow
            every { repository.weightUnit } returns weightUnitFlow
            every { repository.lastBackupExportedAt } returns lastBackupExportedAtFlow
            every { repository.lastBackupImportedAt } returns lastBackupImportedAtFlow
            every { repository.backupFolderUri } returns MutableStateFlow(null)
            every { repository.initialThemeMode() } returns ThemeMode.SYSTEM
            every { repository.initialLanguage() } returns AppLanguage.SYSTEM
            every { repository.initialSlotModePolicy() } returns SlotModePolicy.AUTO_WHEN_MULTIPLE
            every { repository.initialWeekStartDay() } returns WeekStartDay.MONDAY
            every { repository.initialDistanceUnit() } returns KILOMETERS
            every { repository.initialPaceUnit() } returns MIN_PER_KM
            every { repository.initialWeightUnit() } returns KILOGRAMS

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.state.test {
                assertEquals(
                    SettingsState(
                        themeMode = ThemeMode.SYSTEM,
                        language = AppLanguage.SYSTEM,
                        slotModePolicy = SlotModePolicy.AUTO_WHEN_MULTIPLE,
                        weekStartDay = WeekStartDay.MONDAY,
                        distanceUnit = KILOMETERS,
                        paceUnit = MIN_PER_KM,
                        weightUnit = KILOGRAMS,
                        lastBackupExportedAt = null,
                        lastBackupImportedAt = null,
                        backupFolderUri = null,
                    ),
                    awaitItem(),
                )

                assertEquals(
                    SettingsState(
                        themeMode = DARK,
                        useDynamicColor = true,
                        language = PORTUGUESE_BRAZIL,
                        slotModePolicy = ALWAYS_SHOW,
                        weekStartDay = WeekStartDay.WEDNESDAY,
                        distanceUnit = MILES,
                        paceUnit = MIN_PER_MI,
                        weightUnit = POUNDS,
                        lastBackupExportedAt = null,
                        lastBackupImportedAt = null,
                        backupFolderUri = null,
                        isLoaded = true,
                    ),
                    awaitItem(),
                )

                weightUnitFlow.value = KILOGRAMS
                assertEquals(
                    SettingsState(
                        themeMode = DARK,
                        useDynamicColor = true,
                        language = PORTUGUESE_BRAZIL,
                        slotModePolicy = ALWAYS_SHOW,
                        weekStartDay = WeekStartDay.WEDNESDAY,
                        distanceUnit = MILES,
                        paceUnit = MIN_PER_MI,
                        weightUnit = KILOGRAMS,
                        lastBackupExportedAt = null,
                        lastBackupImportedAt = null,
                        backupFolderUri = null,
                        isLoaded = true,
                    ),
                    awaitItem(),
                )

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun setThemeMode_delegatesToRepository() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository()
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setThemeMode(DARK)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.setThemeMode(DARK) }
        }

    @Test
    fun setLanguage_delegatesToRepository() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository()
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setLanguage(ENGLISH)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.setLanguage(ENGLISH) }
        }

    @Test
    fun setWeekStartDay_delegatesToRepository() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository()
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setWeekStartDay(WeekStartDay.WEDNESDAY)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.setWeekStartDay(WeekStartDay.WEDNESDAY) }
        }

    @Test
    fun setDistanceUnit_updatesRepositoryAndLogsChange() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository(initialDistanceUnit = KILOMETERS, distanceUnit = KILOMETERS)
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setDistanceUnit(MILES)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.setDistanceUnit(MILES) }
            coVerify(exactly = 1) {
                userActionLogger.log(
                    actionType = CHANGE_DISTANCE_UNIT,
                    entityType = SETTINGS,
                    entityId = null,
                    metadata =
                        mapOf(
                            OLD_VALUE to KILOMETERS.name,
                            NEW_VALUE to MILES.name,
                        ),
                    timestamp = any(),
                )
            }
        }

    @Test
    fun setPaceUnit_updatesRepositoryAndLogsChange() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository(initialPaceUnit = MIN_PER_KM, paceUnit = MIN_PER_KM)
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setPaceUnit(MIN_PER_MI)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.setPaceUnit(MIN_PER_MI) }
            coVerify(exactly = 1) {
                userActionLogger.log(
                    actionType = CHANGE_PACE_UNIT,
                    entityType = SETTINGS,
                    entityId = null,
                    metadata =
                        mapOf(
                            OLD_VALUE to MIN_PER_KM.name,
                            NEW_VALUE to MIN_PER_MI.name,
                        ),
                    timestamp = any(),
                )
            }
        }

    @Test
    fun setWeightUnit_updatesRepositoryAndLogsChange() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository(initialWeightUnit = KILOGRAMS, weightUnit = KILOGRAMS)
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setWeightUnit(POUNDS)
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.setWeightUnit(POUNDS) }
            coVerify(exactly = 1) {
                userActionLogger.log(
                    actionType = CHANGE_WEIGHT_UNIT,
                    entityType = SETTINGS,
                    entityId = null,
                    metadata =
                        mapOf(
                            OLD_VALUE to KILOGRAMS.name,
                            NEW_VALUE to POUNDS.name,
                        ),
                    timestamp = any(),
                )
            }
        }

    @Test
    fun setUnitMethods_sameCurrentValue_doNotLogChange() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                createSettingsRepository(
                    initialDistanceUnit = MILES,
                    initialPaceUnit = MIN_PER_MI,
                    initialWeightUnit = POUNDS,
                    distanceUnit = MILES,
                    paceUnit = MIN_PER_MI,
                    weightUnit = POUNDS,
                )
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setDistanceUnit(MILES)
            viewModel.setPaceUnit(MIN_PER_MI)
            viewModel.setWeightUnit(POUNDS)
            advanceUntilIdle()

            coVerify(exactly = 0) {
                userActionLogger.log(
                    actionType = CHANGE_DISTANCE_UNIT,
                    entityType = SETTINGS,
                    entityId = any(),
                    metadata = any(),
                    timestamp = any(),
                )
            }
            coVerify(exactly = 0) {
                userActionLogger.log(
                    actionType = CHANGE_PACE_UNIT,
                    entityType = SETTINGS,
                    entityId = any(),
                    metadata = any(),
                    timestamp = any(),
                )
            }
            coVerify(exactly = 0) {
                userActionLogger.log(
                    actionType = CHANGE_WEIGHT_UNIT,
                    entityType = SETTINGS,
                    entityId = any(),
                    metadata = any(),
                    timestamp = any(),
                )
            }
        }

    @Test
    fun repeatedLanguageSelectionUpdatesLoadedStateAndLocalizesAndLogsOnlyOnce() =
        runTest(mainDispatcherRule.testDispatcher) {
            val stored = MutableStateFlow(ENGLISH)
            val repository = createSettingsRepository()
            every { repository.language } returns stored
            coEvery { repository.setLanguage(any()) } answers { stored.value = firstArg() }
            val seeder = mockk<CategorySeeder>(relaxed = true)
            val logger = mockk<UserActionLogger>(relaxed = true)
            val viewModel = SettingsViewModel(repository, seeder, logger, mockk(relaxed = true))

            viewModel.state.test {
                assertEquals(false, awaitItem().isLoaded)
                val loaded = awaitItem()
                assertEquals(true, loaded.isLoaded)
                assertEquals(ENGLISH, loaded.language)
                viewModel.setLanguage(PORTUGUESE_BRAZIL).join()
                assertEquals(loaded.copy(language = PORTUGUESE_BRAZIL), awaitItem())
                viewModel.setLanguage(PORTUGUESE_BRAZIL).join()
                advanceUntilIdle()
                expectNoEvents()
            }

            coVerify(exactly = 1) { seeder.syncLocalizedNames(ENGLISH, PORTUGUESE_BRAZIL, false) }
            coVerify(exactly = 1) {
                logger.log(CHANGE_LANGUAGE, SETTINGS, null, mapOf(OLD_VALUE to "en", NEW_VALUE to "pt-BR"), any())
            }
            confirmVerified(logger, seeder)
        }

    @Test
    fun failedLanguageWriteDoesNotLogOrRelocalize() {
        val repository = createSettingsRepository()
        val failure = IOException("write failed")
        coEvery { repository.setLanguage(PORTUGUESE_BRAZIL) } throws failure
        val seeder = mockk<CategorySeeder>(relaxed = true)
        val logger = mockk<UserActionLogger>(relaxed = true)

        val thrown =
            assertThrows(IOException::class.java) {
                runTest(mainDispatcherRule.testDispatcher) {
                    val viewModel = SettingsViewModel(repository, seeder, logger, mockk(relaxed = true))
                    viewModel.setLanguage(PORTUGUESE_BRAZIL).join()
                }
            }

        assertSame(failure, thrown)
        confirmVerified(logger, seeder)
    }

    @Test
    fun setLanguage_triggersCategoryLocalizationSync() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                createSettingsRepository(
                    initialLanguage = PORTUGUESE_BRAZIL,
                    language = PORTUGUESE_BRAZIL,
                )
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.setLanguage(ENGLISH)
            advanceUntilIdle()

            coVerify(exactly = 1) {
                categorySeeder.syncLocalizedNames(
                    previousLanguage = PORTUGUESE_BRAZIL,
                    newLanguage = ENGLISH,
                    force = false,
                )
            }
        }

    @Test
    fun syncLanguageFromPlatform_triggersCategoryLocalizationSync() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                createSettingsRepository(
                    initialLanguage = PORTUGUESE_BRAZIL,
                    language = PORTUGUESE_BRAZIL,
                )
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.syncLanguageFromPlatform(ENGLISH)
            advanceUntilIdle()

            coVerify(exactly = 1) {
                categorySeeder.syncLocalizedNames(
                    previousLanguage = PORTUGUESE_BRAZIL,
                    newLanguage = ENGLISH,
                    force = false,
                )
            }
        }

    @Test
    fun syncLanguageFromPlatform_reconcilesWhenStoredLanguageAlreadyMatches() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = createSettingsRepository(initialLanguage = ENGLISH, language = ENGLISH)
            val categorySeeder = mockk<CategorySeeder>(relaxed = true)
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)

            val viewModel =
                SettingsViewModel(
                    repository,
                    categorySeeder,
                    userActionLogger,
                    demoDataSeeder,
                )

            viewModel.syncLanguageFromPlatform(ENGLISH)
            advanceUntilIdle()

            coVerify(exactly = 1) {
                categorySeeder.syncLocalizedNames(
                    previousLanguage = ENGLISH,
                    newLanguage = ENGLISH,
                    force = false,
                )
            }
        }

    @Test
    fun seedActions_whenSeederMutates_emitEventsAndLogAction() =
        runTest(mainDispatcherRule.testDispatcher) {
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            coEvery { demoDataSeeder.seedCompletedTrophies() } returns true
            coEvery { demoDataSeeder.seedLockedTrophies() } returns true
            coEvery { demoDataSeeder.seed() } returns true
            val viewModel =
                createViewModel(
                    userActionLogger = userActionLogger,
                    demoDataSeeder = demoDataSeeder,
                )

            viewModel.demoSeedCompletedEvents.test {
                viewModel.seedDemoData()
                assertEquals(Unit, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.completedTrophiesSeedCompletedEvents.test {
                viewModel.seedCompletedTrophies()
                assertEquals(Unit, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.lockedTrophiesSeedCompletedEvents.test {
                viewModel.seedLockedTrophies()
                assertEquals(Unit, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.mixedTrophiesSeedCompletedEvents.test {
                viewModel.seedMixedTrophies()
                assertEquals(Unit, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }

            coVerify(exactly = 4) {
                userActionLogger.log(
                    actionType = SEED_DEMO_DATA,
                    entityType = APP,
                    entityId = null,
                    metadata = mapOf(RESULT to "success"),
                    timestamp = any(),
                )
            }
        }

    @Test
    fun seedActions_whenSeederNoOps_doNotEmitEventsOrLogAction() =
        runTest(mainDispatcherRule.testDispatcher) {
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            coEvery { demoDataSeeder.seedCompletedTrophies() } returns false
            coEvery { demoDataSeeder.seedLockedTrophies() } returns false
            coEvery { demoDataSeeder.seed() } returns false
            val viewModel =
                createViewModel(
                    userActionLogger = userActionLogger,
                    demoDataSeeder = demoDataSeeder,
                )

            viewModel.demoSeedCompletedEvents.test {
                viewModel.seedDemoData()
                advanceUntilIdle()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.completedTrophiesSeedCompletedEvents.test {
                viewModel.seedCompletedTrophies()
                advanceUntilIdle()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.lockedTrophiesSeedCompletedEvents.test {
                viewModel.seedLockedTrophies()
                advanceUntilIdle()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.mixedTrophiesSeedCompletedEvents.test {
                viewModel.seedMixedTrophies()
                advanceUntilIdle()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }

            coVerify(exactly = 0) {
                userActionLogger.log(
                    actionType = SEED_DEMO_DATA,
                    entityType = any(),
                    entityId = any(),
                    metadata = any(),
                    timestamp = any(),
                )
            }
        }

    @Test
    fun clearDatabase_whenSeederMutates_emitsEventWithoutLoggingAction() =
        runTest(mainDispatcherRule.testDispatcher) {
            val userActionLogger = mockk<UserActionLogger>(relaxed = true)
            val demoDataSeeder = mockk<DemoDataSeeder>(relaxed = true)
            coEvery { demoDataSeeder.clearDatabase() } returns true
            val viewModel =
                createViewModel(
                    userActionLogger = userActionLogger,
                    demoDataSeeder = demoDataSeeder,
                )

            viewModel.databaseClearCompletedEvents.test {
                viewModel.clearDatabase()
                assertEquals(Unit, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }

            coVerify(exactly = 1) { demoDataSeeder.clearDatabase() }
            coVerify(exactly = 0) {
                userActionLogger.log(
                    actionType = any(),
                    entityType = any(),
                    entityId = any(),
                    metadata = any(),
                    timestamp = any(),
                )
            }
        }

    private fun createViewModel(
        userActionLogger: UserActionLogger,
        demoDataSeeder: DemoDataSeeder,
    ): SettingsViewModel {
        val repository = createSettingsRepository()
        val categorySeeder = mockk<CategorySeeder>(relaxed = true)

        return SettingsViewModel(
            repository,
            categorySeeder,
            userActionLogger,
            demoDataSeeder,
        )
    }

    private fun createSettingsRepository(
        initialThemeMode: ThemeMode = LIGHT,
        initialLanguage: AppLanguage = ENGLISH,
        initialSlotModePolicy: SlotModePolicy = SlotModePolicy.AUTO_WHEN_MULTIPLE,
        initialWeekStartDay: WeekStartDay = WeekStartDay.MONDAY,
        initialDistanceUnit: DistanceUnit = KILOMETERS,
        initialPaceUnit: PaceUnit = MIN_PER_KM,
        initialWeightUnit: WeightUnit = KILOGRAMS,
        themeMode: ThemeMode = initialThemeMode,
        useDynamicColor: Boolean = false,
        language: AppLanguage = initialLanguage,
        slotModePolicy: SlotModePolicy = initialSlotModePolicy,
        weekStartDay: WeekStartDay = initialWeekStartDay,
        distanceUnit: DistanceUnit = initialDistanceUnit,
        paceUnit: PaceUnit = initialPaceUnit,
        weightUnit: WeightUnit = initialWeightUnit,
        lastBackupExportedAt: String? = null,
        lastBackupImportedAt: String? = null,
        backupFolderUri: String? = null,
    ): SettingsRepository {
        val repository = mockk<SettingsRepository>(relaxed = true)

        every { repository.initialThemeMode() } returns initialThemeMode
        every { repository.initialLanguage() } returns initialLanguage
        every { repository.initialSlotModePolicy() } returns initialSlotModePolicy
        every { repository.initialWeekStartDay() } returns initialWeekStartDay
        every { repository.initialDistanceUnit() } returns initialDistanceUnit
        every { repository.initialPaceUnit() } returns initialPaceUnit
        every { repository.initialWeightUnit() } returns initialWeightUnit
        every { repository.themeMode } returns MutableStateFlow(themeMode)
        every { repository.useDynamicColor } returns MutableStateFlow(useDynamicColor)
        every { repository.language } returns MutableStateFlow(language)
        every { repository.slotModePolicy } returns MutableStateFlow(slotModePolicy)
        every { repository.weekStartDay } returns MutableStateFlow(weekStartDay)
        every { repository.distanceUnit } returns MutableStateFlow(distanceUnit)
        every { repository.paceUnit } returns MutableStateFlow(paceUnit)
        every { repository.weightUnit } returns MutableStateFlow(weightUnit)
        every { repository.lastBackupExportedAt } returns MutableStateFlow(lastBackupExportedAt)
        every { repository.lastBackupImportedAt } returns MutableStateFlow(lastBackupImportedAt)
        every { repository.backupFolderUri } returns MutableStateFlow(backupFolderUri)
        every { repository.lastSeenTrophyCelebrationToken } returns MutableStateFlow(null)

        return repository
    }
}
