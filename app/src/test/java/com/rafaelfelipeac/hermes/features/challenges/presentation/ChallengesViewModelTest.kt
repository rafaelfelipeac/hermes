@file:Suppress("TooManyFunctions")

package com.rafaelfelipeac.hermes.features.challenges.presentation

import androidx.lifecycle.SavedStateHandle
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.strings.LocaleProvider
import com.rafaelfelipeac.hermes.core.strings.StringProvider
import com.rafaelfelipeac.hermes.core.time.CurrentDateProvider
import com.rafaelfelipeac.hermes.core.useraction.domain.UserAction
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_FIRST_COMPLETION_AT
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_NEW_STATUS
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_OLD_STATUS
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_PROGRESS_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_PROGRESS_QUANTITY
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_RECOVERED
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_TITLE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.ARCHIVE_CHALLENGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.DELETE_CHALLENGE_PROGRESS_ENTRY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.REACTIVATE_CHALLENGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.RESTORE_CHALLENGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.RESTORE_CHALLENGE_PROGRESS_ENTRY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UPDATE_CHALLENGE_PROGRESS_ENTRY
import com.rafaelfelipeac.hermes.features.categories.domain.model.Category
import com.rafaelfelipeac.hermes.features.categories.domain.repository.CategoryRepository
import com.rafaelfelipeac.hermes.features.challenges.domain.ChallengeCalculator
import com.rafaelfelipeac.hermes.features.challenges.domain.model.Challenge
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeCalculationResult
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeDateBounds
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeProgressEntry
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeQuantity
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import com.rafaelfelipeac.hermes.features.challenges.domain.repository.ChallengeRepository
import com.rafaelfelipeac.hermes.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class ChallengesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun midnight_updatesSharedTodayAndChallengeCalculations() =
        runTest(mainDispatcherRule.testDispatcher) {
            val dates = MutableStateFlow(TODAY)
            val dateProvider =
                object : CurrentDateProvider(FIXED_CLOCK) {
                    override fun today(): LocalDate = dates.value

                    override fun observeToday(): Flow<LocalDate> = dates
                }
            val challenge = sampleChallenge(targetQuantity = 10L)
            val repository = FakeChallengeRepository(listOf(challenge))
            val viewModel = createViewModel(repository, currentDateProvider = dateProvider)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            val dateJob = backgroundScope.launch { viewModel.today.collect { } }
            viewModel.selectChallenge(challenge.id)
            runCurrent()
            val previousExpected = requireNotNull(viewModel.state.value.calculation).expectedTotal

            dates.value = TODAY.plusDays(1L)
            runCurrent()

            assertEquals(TODAY.plusDays(1L), viewModel.today.value)
            assertEquals(previousExpected + 10L, viewModel.state.value.calculation?.expectedTotal)
            stateJob.cancel()
            dateJob.cancel()
        }

    @Test
    fun recreatedViewModel_restoresSelectedChallengeAndEditorDraft() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val repository = FakeChallengeRepository(initialChallenges = listOf(challenge))
            val savedStateHandle = SavedStateHandle()
            val firstViewModel = createViewModel(repository, savedStateHandle = savedStateHandle)
            val firstStateJob = backgroundScope.launch { firstViewModel.state.collect { } }

            firstViewModel.selectChallenge(challenge.id)
            firstViewModel.beginCreateChallenge()
            firstViewModel.updateEditorTitle("September distance")
            firstViewModel.updateEditorDescription("Build consistency")
            firstViewModel.updateEditorCategory(TEST_CATEGORY_ID)
            firstViewModel.updateEditorTargetType(ChallengeTargetType.TOTAL)
            firstViewModel.updateEditorTargetQuantity(ChallengeQuantity.format(42_000L, TEST_LOCALE))
            firstViewModel.updateEditorStartDate(LocalDate.of(2026, 9, 1))
            firstViewModel.updateEditorEndDate(LocalDate.of(2026, 9, 30))
            runCurrent()
            firstStateJob.cancel()

            val recreatedViewModel = createViewModel(repository, savedStateHandle = savedStateHandle)
            val recreatedStateJob = backgroundScope.launch { recreatedViewModel.state.collect { } }
            runCurrent()

            assertEquals(challenge.id, recreatedViewModel.state.value.selectedChallengeId)
            assertEquals(challenge, recreatedViewModel.state.value.selectedChallenge)
            with(recreatedViewModel.state.value.editorState) {
                assertEquals("September distance", title)
                assertEquals("Build consistency", description)
                assertEquals(TEST_CATEGORY_ID, categoryId)
                assertEquals(ChallengeTargetType.TOTAL, targetType)
                assertEquals(ChallengeQuantity.format(42_000L, TEST_LOCALE), targetQuantityText)
                assertEquals(LocalDate.of(2026, 9, 1), startDate)
                assertEquals(LocalDate.of(2026, 9, 30), endDate)
                assertTrue(isDirty)
            }
            recreatedStateJob.cancel()
        }

    @Test
    fun recreatedViewModel_savesRestoredEditWithoutCreatingDuplicate() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge(targetQuantity = 10_000L)
            val repository = FakeChallengeRepository(initialChallenges = listOf(challenge))
            val savedStateHandle = SavedStateHandle()
            val firstViewModel = createViewModel(repository, savedStateHandle = savedStateHandle)
            val firstStateJob = backgroundScope.launch { firstViewModel.state.collect { } }

            firstViewModel.beginEditChallenge(challenge.id)
            runCurrent()
            firstViewModel.updateEditorTitle("Updated September distance")
            firstViewModel.updateEditorTargetQuantity(ChallengeQuantity.format(12_000L, TEST_LOCALE))
            firstStateJob.cancel()

            val recreatedViewModel = createViewModel(repository, savedStateHandle = savedStateHandle)
            val recreatedStateJob = backgroundScope.launch { recreatedViewModel.state.collect { } }
            runCurrent()

            assertTrue(recreatedViewModel.saveEditorChallenge())
            runCurrent()

            val savedChallenge = repository.challenges.value.single()
            assertEquals(challenge.id, savedChallenge.id)
            assertEquals("Updated September distance", savedChallenge.title)
            assertEquals(12_000L, savedChallenge.targetQuantity)
            assertFalse(recreatedViewModel.state.value.editorState.isDirty)
            recreatedStateJob.cancel()
        }

    @Test
    fun restoredSelection_keepsSelectedIdBeforeChallengeLoads() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val repository = FakeChallengeRepository()
            val savedStateHandle = SavedStateHandle(mapOf("challenges.selectedChallengeId" to challenge.id))
            val viewModel = createViewModel(repository, savedStateHandle = savedStateHandle)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            runCurrent()

            assertEquals(challenge.id, viewModel.state.value.selectedChallengeId)
            assertEquals(null, viewModel.state.value.selectedChallenge)
            assertTrue(viewModel.state.value.selectedChallengeMissing)

            repository.challenges.value = listOf(challenge)
            runCurrent()

            assertEquals(challenge.id, viewModel.state.value.selectedChallengeId)
            assertEquals(challenge, viewModel.state.value.selectedChallenge)
            assertFalse(viewModel.state.value.selectedChallengeMissing)
            stateJob.cancel()
        }

    @Test
    fun editorChangesDoNotRecalculateChallengeHistory() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val repository = FakeChallengeRepository(initialChallenges = listOf(challenge))
            val calculator = CountingChallengeCalculator()
            val viewModel = createViewModel(repository, calculator = calculator)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            runCurrent()
            val callsAfterInitialState = calculator.calls

            viewModel.beginCreateChallenge()
            viewModel.updateEditorTitle("September distance")
            viewModel.updateEditorDescription("Build consistency")
            viewModel.updateEditorTargetQuantity(ChallengeQuantity.format(42_000L, TEST_LOCALE))
            runCurrent()

            assertEquals(callsAfterInitialState, calculator.calls)
            stateJob.cancel()
        }

    @Test
    fun saveEditorChallenge_rejectsRemovedCategory() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeChallengeRepository()
            val categoryRepository = FakeCategoryRepository(initialCategories = emptyList())
            val viewModel = createViewModel(repository, categoryRepository = categoryRepository)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }

            viewModel.beginCreateChallenge()
            viewModel.updateEditorTitle("September distance")
            viewModel.updateEditorCategory(TEST_CATEGORY_ID)
            viewModel.updateEditorTargetQuantity(ChallengeQuantity.format(42_000L, TEST_LOCALE))
            viewModel.updateEditorStartDate(LocalDate.of(2026, 9, 1))
            viewModel.updateEditorEndDate(LocalDate.of(2026, 9, 30))
            runCurrent()

            assertFalse(viewModel.saveEditorChallenge())
            runCurrent()

            assertEquals(
                R.string.challenge_validation_category_missing.toString(),
                viewModel.state.value.editorState.validationMessage,
            )
            assertTrue(repository.challenges.value.isEmpty())
            stateJob.cancel()
        }

    @Test
    fun saveEditorChallenge_preservesDraftWhenRepositoryFails() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeChallengeRepository(failInsertChallenge = true)
            val viewModel = createViewModel(repository)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }

            viewModel.beginCreateChallenge()
            viewModel.updateEditorTitle("September distance")
            viewModel.updateEditorDescription("Build consistency")
            viewModel.updateEditorTargetQuantity(ChallengeQuantity.format(42_000L, TEST_LOCALE))
            viewModel.updateEditorStartDate(LocalDate.of(2026, 9, 1))
            viewModel.updateEditorEndDate(LocalDate.of(2026, 9, 30))

            var saveCallbackResult: Boolean? = null
            assertTrue(viewModel.saveEditorChallenge { saved -> saveCallbackResult = saved })
            runCurrent()

            assertEquals(false, saveCallbackResult)

            with(viewModel.state.value.editorState) {
                assertEquals("September distance", title)
                assertEquals("Build consistency", description)
                assertEquals(ChallengeQuantity.format(42_000L, TEST_LOCALE), targetQuantityText)
                assertEquals(LocalDate.of(2026, 9, 1), startDate)
                assertEquals(LocalDate.of(2026, 9, 30), endDate)
                assertEquals(R.string.challenge_validation_save_failed.toString(), validationMessage)
            }
            assertTrue(repository.challenges.value.isEmpty())
            stateJob.cancel()
        }

    @Test
    fun invalidEditorSave_returnsFalseAndDoesNotPersist() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeChallengeRepository()
            val viewModel = createViewModel(repository)

            viewModel.beginCreateChallenge()
            viewModel.updateEditorTargetQuantity(ChallengeQuantity.format(10_000L, TEST_LOCALE))

            assertFalse(viewModel.saveEditorChallenge())
            runCurrent()
            assertTrue(repository.challenges.value.isEmpty())
        }

    @Test
    fun overflowingDailyTarget_returnsFalseAndDoesNotPersist() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeChallengeRepository()
            val viewModel = createViewModel(repository)

            viewModel.beginCreateChallenge()
            viewModel.updateEditorTitle("Too large")
            viewModel.updateEditorTargetQuantity(Long.MAX_VALUE.toString())

            assertFalse(viewModel.saveEditorChallenge())
            runCurrent()
            assertTrue(repository.challenges.value.isEmpty())
        }

    @Test
    fun overflowingProgressTotal_returnsFalseAndDoesNotPersist() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge(targetType = ChallengeTargetType.TOTAL, targetQuantity = Long.MAX_VALUE)
            val existingEntry = sampleProgressEntry(quantity = Long.MAX_VALUE)
            val repository = FakeChallengeRepository(listOf(challenge), listOf(existingEntry))
            val viewModel = createViewModel(repository)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            viewModel.selectChallenge(challenge.id)
            runCurrent()

            assertFalse(
                viewModel.addProgressEntry(
                    challengeId = challenge.id,
                    quantityText = "1",
                    entryDate = TODAY,
                ),
            )
            runCurrent()
            assertEquals(listOf(existingEntry), repository.getProgressEntries(challenge.id))
            stateJob.cancel()
        }

    @Test
    fun editingArchivedChallenge_preservesLifecycleInvariant() =
        runTest(mainDispatcherRule.testDispatcher) {
            val archivedAt = Instant.parse("2026-08-02T12:00:00Z")
            val archived = sampleChallenge(lifecycle = ChallengeLifecycle.ARCHIVED, archivedAt = archivedAt)
            val repository = FakeChallengeRepository(initialChallenges = listOf(archived))
            val viewModel = createViewModel(repository)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }

            viewModel.beginEditChallenge(archived.id)
            runCurrent()
            viewModel.updateEditorTitle("Updated challenge")

            assertTrue(viewModel.saveEditorChallenge())
            runCurrent()

            assertEquals(ChallengeLifecycle.ARCHIVED, repository.challenges.value.single().lifecycle)
            assertEquals(archivedAt, repository.challenges.value.single().archivedAt)
            stateJob.cancel()
        }

    @Test
    fun updateProgressEntry_logsReplayMetadata() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val entry = sampleProgressEntry(quantity = 2_000L)
            val repository = FakeChallengeRepository(listOf(challenge), listOf(entry))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository, logger)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            viewModel.selectChallenge(challenge.id)
            runCurrent()
            val updatedQuantity = 4_000L

            assertTrue(
                viewModel.updateProgressEntry(
                    entryId = entry.id,
                    quantityText = ChallengeQuantity.format(updatedQuantity, TEST_LOCALE),
                    entryDate = TODAY,
                ),
            )
            runCurrent()

            val action = logger.actions.single()
            assertEquals(UPDATE_CHALLENGE_PROGRESS_ENTRY, action.actionType)
            assertEquals(updatedQuantity.toString(), action.metadata?.get(CHALLENGE_PROGRESS_QUANTITY))
            assertEquals(TODAY.toString(), action.metadata?.get(CHALLENGE_PROGRESS_DATE))
            stateJob.cancel()
        }

    @Test
    fun addProgressEntry_logsFreshRecoveryCalculation() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge =
                Challenge(
                    id = 1L,
                    title = "August distance",
                    targetType = ChallengeTargetType.TOTAL,
                    targetQuantity = 20L,
                    startDate = LocalDate.of(2026, 8, 1),
                    endDate = LocalDate.of(2026, 8, 2),
                    lifecycle = ChallengeLifecycle.ACTIVE,
                    archivedAt = null,
                    createdAt = Instant.parse("2026-08-01T12:00:00Z"),
                    updatedAt = Instant.parse("2026-08-01T12:00:00Z"),
                )
            val firstEntry = sampleProgressEntry(quantity = 5L, entryDate = LocalDate.of(2026, 8, 1))
            val repository = FakeChallengeRepository(listOf(challenge), listOf(firstEntry))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository, logger)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            viewModel.selectChallenge(challenge.id)
            runCurrent()

            assertTrue(
                viewModel.addProgressEntry(
                    challengeId = challenge.id,
                    quantityText = ChallengeQuantity.format(15L, TEST_LOCALE),
                    entryDate = LocalDate.of(2026, 8, 2),
                ),
            )
            runCurrent()

            val metadata = logger.actions.single().metadata
            assertEquals(true.toString(), metadata?.get(CHALLENGE_RECOVERED))
            assertNotNull(metadata?.get(CHALLENGE_FIRST_COMPLETION_AT)?.takeIf { it.isNotBlank() })
            stateJob.cancel()
        }

    @Test
    fun undoChallengeDeletion_logsDedicatedRestoreAction() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val repository = FakeChallengeRepository(listOf(challenge))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository, logger)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            runCurrent()

            viewModel.deleteChallenge(challenge.id)
            runCurrent()
            viewModel.restoreUndo()
            runCurrent()

            assertEquals(RESTORE_CHALLENGE, logger.actions.last().actionType)
            assertEquals(challenge, repository.challenges.value.single())
            stateJob.cancel()
        }

    @Test
    fun archiveChallenge_logsRealLifecycleTransition() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val repository = FakeChallengeRepository(listOf(challenge))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository, logger)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            runCurrent()

            viewModel.archiveChallenge(challenge.id)
            runCurrent()

            val action = logger.actions.single()
            assertEquals(ARCHIVE_CHALLENGE, action.actionType)
            assertEquals(ChallengeLifecycle.ACTIVE.name, action.metadata?.get(CHALLENGE_OLD_STATUS))
            assertEquals(ChallengeLifecycle.ARCHIVED.name, action.metadata?.get(CHALLENGE_NEW_STATUS))
            stateJob.cancel()
        }

    @Test
    fun reactivateChallenge_logsRealLifecycleTransition() =
        runTest(mainDispatcherRule.testDispatcher) {
            val archived =
                sampleChallenge(
                    lifecycle = ChallengeLifecycle.ARCHIVED,
                    archivedAt = Instant.parse("2026-08-02T12:00:00Z"),
                )
            val repository = FakeChallengeRepository(listOf(archived))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository, logger)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            runCurrent()

            viewModel.reactivateChallenge(archived.id)
            runCurrent()

            val action = logger.actions.single()
            assertEquals(REACTIVATE_CHALLENGE, action.actionType)
            assertEquals(ChallengeLifecycle.ARCHIVED.name, action.metadata?.get(CHALLENGE_OLD_STATUS))
            assertEquals(ChallengeLifecycle.ACTIVE.name, action.metadata?.get(CHALLENGE_NEW_STATUS))
            stateJob.cancel()
        }

    @Test
    fun deleteAndRestoreProgressEntry_logChallengeTitleMetadata() =
        runTest(mainDispatcherRule.testDispatcher) {
            val challenge = sampleChallenge()
            val entry = sampleProgressEntry(quantity = 2_000L)
            val repository = FakeChallengeRepository(listOf(challenge), listOf(entry))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository, logger)
            val stateJob = backgroundScope.launch { viewModel.state.collect { } }
            viewModel.selectChallenge(challenge.id)
            runCurrent()

            viewModel.deleteProgressEntry(entry.id)
            runCurrent()
            viewModel.restoreUndo()
            runCurrent()

            val deleteAction = logger.actions.first { it.actionType == DELETE_CHALLENGE_PROGRESS_ENTRY }
            val restoreAction = logger.actions.first { it.actionType == RESTORE_CHALLENGE_PROGRESS_ENTRY }
            assertEquals(challenge.title, deleteAction.metadata?.get(CHALLENGE_TITLE))
            assertEquals(challenge.title, restoreAction.metadata?.get(CHALLENGE_TITLE))
            stateJob.cancel()
        }

    private fun createViewModel(
        repository: FakeChallengeRepository,
        logger: RecordingUserActionLogger = RecordingUserActionLogger(),
        categoryRepository: FakeCategoryRepository = FakeCategoryRepository(),
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        currentDateProvider: CurrentDateProvider = CurrentDateProvider(FIXED_CLOCK),
        calculator: ChallengeCalculator = ChallengeCalculator(),
    ): ChallengesViewModel {
        return ChallengesViewModel(
            repository = repository,
            categoryRepository = categoryRepository,
            userActionLogger = logger,
            stringProvider = FakeStringProvider,
            localeProvider = FakeLocaleProvider,
            clock = FIXED_CLOCK,
            currentDateProvider = currentDateProvider,
            calculator = calculator,
            savedStateHandle = savedStateHandle,
        )
    }

    private object FakeLocaleProvider : LocaleProvider {
        override fun current(): Locale = TEST_LOCALE
    }

    private fun sampleChallenge(
        lifecycle: ChallengeLifecycle = ChallengeLifecycle.ACTIVE,
        archivedAt: Instant? = null,
        targetType: ChallengeTargetType = ChallengeTargetType.DAILY,
        targetQuantity: Long = 10_000L,
    ): Challenge {
        return Challenge(
            id = 1L,
            title = "August distance",
            targetType = targetType,
            targetQuantity = targetQuantity,
            startDate = LocalDate.of(2026, 8, 1),
            endDate = LocalDate.of(2026, 8, 10),
            lifecycle = lifecycle,
            archivedAt = archivedAt,
            createdAt = Instant.parse("2026-08-01T12:00:00Z"),
            updatedAt = Instant.parse("2026-08-01T12:00:00Z"),
        )
    }

    private fun sampleProgressEntry(
        quantity: Long,
        entryDate: LocalDate = TODAY,
    ): ChallengeProgressEntry {
        return ChallengeProgressEntry(
            id = 10L,
            challengeId = 1L,
            quantity = quantity,
            entryDate = entryDate,
            occurredAt = Instant.parse("2026-08-01T13:00:00Z"),
            createdAt = Instant.parse("2026-08-01T13:00:00Z"),
            updatedAt = Instant.parse("2026-08-01T13:00:00Z"),
        )
    }

    private class CountingChallengeCalculator : ChallengeCalculator() {
        var calls = 0
            private set

        override fun calculate(
            challenge: Challenge,
            progressEntries: List<ChallengeProgressEntry>,
            today: LocalDate,
        ): ChallengeCalculationResult {
            calls += 1
            return super.calculate(challenge, progressEntries, today)
        }
    }

    private class RecordingUserActionLogger : UserActionLogger {
        val actions = CopyOnWriteArrayList<UserAction>()

        override suspend fun log(action: UserAction) {
            actions += action
        }
    }

    private object FakeStringProvider : StringProvider {
        override fun get(
            id: Int,
            vararg args: Any,
        ): String = id.toString()

        override fun getForLanguage(
            languageTag: String?,
            id: Int,
            vararg args: Any,
        ): String = id.toString()
    }

    private class FakeChallengeRepository(
        initialChallenges: List<Challenge> = emptyList(),
        initialEntries: List<ChallengeProgressEntry> = emptyList(),
        private val failInsertChallenge: Boolean = false,
    ) : ChallengeRepository {
        val challenges = MutableStateFlow(initialChallenges)
        private val entries = MutableStateFlow(initialEntries)

        override fun observeActiveChallenges(): Flow<List<Challenge>> =
            challenges.map { items -> items.filter { it.lifecycle == ChallengeLifecycle.ACTIVE } }

        override fun observeArchivedChallenges(): Flow<List<Challenge>> =
            challenges.map { items -> items.filter { it.lifecycle == ChallengeLifecycle.ARCHIVED } }

        override fun observeChallenge(id: Long): Flow<Challenge?> =
            challenges.map { items ->
                items.firstOrNull { it.id == id }
            }

        override fun observeProgressEntries(challengeId: Long): Flow<List<ChallengeProgressEntry>> =
            entries.map { items -> items.filter { it.challengeId == challengeId } }

        override fun observeAllProgressEntries(): Flow<List<ChallengeProgressEntry>> = entries

        override suspend fun getActiveChallenges(): List<Challenge> =
            challenges.value.filter { challenge ->
                challenge.lifecycle == ChallengeLifecycle.ACTIVE
            }

        override suspend fun getArchivedChallenges(): List<Challenge> =
            challenges.value.filter { it.lifecycle == ChallengeLifecycle.ARCHIVED }

        override suspend fun getChallenge(id: Long): Challenge? = challenges.value.firstOrNull { it.id == id }

        override suspend fun getChallengeDateBounds(id: Long): ChallengeDateBounds? =
            getChallenge(id)?.let { ChallengeDateBounds(it.startDate, it.endDate) }

        override suspend fun getProgressEntries(challengeId: Long): List<ChallengeProgressEntry> =
            entries.value.filter { it.challengeId == challengeId }

        override suspend fun getAllChallenges(): List<Challenge> = challenges.value

        override suspend fun getAllProgressEntries(): List<ChallengeProgressEntry> = entries.value

        override suspend fun insertChallenge(challenge: Challenge): Long {
            if (failInsertChallenge) error("Insert failed")
            val id = challenge.id.takeIf { it != 0L } ?: ((challenges.value.maxOfOrNull { it.id } ?: 0L) + 1L)
            challenges.value = challenges.value.filterNot { it.id == id } + challenge.copy(id = id)
            return id
        }

        override suspend fun updateChallenge(challenge: Challenge) {
            challenges.value = challenges.value.map { if (it.id == challenge.id) challenge else it }
        }

        override suspend fun archiveChallenge(
            id: Long,
            archivedAt: Instant,
        ) {
            challenges.value =
                challenges.value.map {
                    if (it.id == id) it.copy(lifecycle = ChallengeLifecycle.ARCHIVED, archivedAt = archivedAt) else it
                }
        }

        override suspend fun reactivateChallenge(id: Long) {
            challenges.value =
                challenges.value.map {
                    if (it.id == id) it.copy(lifecycle = ChallengeLifecycle.ACTIVE, archivedAt = null) else it
                }
        }

        override suspend fun deleteChallenge(id: Long) {
            challenges.value = challenges.value.filterNot { it.id == id }
            entries.value = entries.value.filterNot { it.challengeId == id }
        }

        override suspend fun insertProgressEntry(entry: ChallengeProgressEntry): Long {
            val id = entry.id.takeIf { it != 0L } ?: ((entries.value.maxOfOrNull { it.id } ?: 0L) + 1L)
            entries.value = entries.value.filterNot { it.id == id } + entry.copy(id = id)
            return id
        }

        override suspend fun restoreProgressEntry(entry: ChallengeProgressEntry): Long = insertProgressEntry(entry)

        override suspend fun updateProgressEntry(entry: ChallengeProgressEntry) {
            entries.value = entries.value.map { if (it.id == entry.id) entry else it }
        }

        override suspend fun deleteProgressEntry(id: Long) {
            entries.value = entries.value.filterNot { it.id == id }
        }

        override suspend fun replaceChallenges(challenges: List<Challenge>) {
            this.challenges.value = challenges
        }

        override suspend fun replaceProgressEntries(entries: List<ChallengeProgressEntry>) {
            this.entries.value = entries
        }

        override suspend fun deleteAllChallenges() {
            challenges.value = emptyList()
        }

        override suspend fun deleteAllProgressEntries() {
            entries.value = emptyList()
        }
    }

    private class FakeCategoryRepository(
        initialCategories: List<Category> = emptyList(),
    ) : CategoryRepository {
        private val categories = MutableStateFlow(initialCategories)

        override fun observeCategories(): Flow<List<Category>> = categories

        override suspend fun getCategories(): List<Category> = categories.value

        override suspend fun getCategory(id: Long): Category? = categories.value.firstOrNull { it.id == id }

        override suspend fun getCount(): Int = categories.value.size

        override suspend fun insertCategory(category: Category): Long = error("Not used")

        override suspend fun insertCategories(categories: List<Category>): List<Long> = error("Not used")

        override suspend fun updateCategory(category: Category) = Unit

        override suspend fun updateCategoryName(
            id: Long,
            name: String,
        ) = Unit

        override suspend fun updateCategoryColor(
            id: Long,
            colorId: String,
        ) = Unit

        override suspend fun updateCategoryVisibility(
            id: Long,
            isHidden: Boolean,
        ) = Unit

        override suspend fun updateCategorySortOrder(
            id: Long,
            sortOrder: Int,
        ) = Unit

        override suspend fun deleteCategory(id: Long) = Unit
    }

    private companion object {
        const val TEST_CATEGORY_ID = 1L
        val TEST_LOCALE: Locale = Locale.getDefault()
        val TODAY: LocalDate = LocalDate.of(2026, 8, 3)
        val FIXED_CLOCK: Clock = Clock.fixed(Instant.parse("2026-08-03T12:00:00Z"), ZoneOffset.UTC)
    }
}
