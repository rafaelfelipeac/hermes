@file:Suppress("TooManyFunctions")

package com.rafaelfelipeac.hermes.features.browse.presentation

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rafaelfelipeac.hermes.BuildConfig
import com.rafaelfelipeac.hermes.BuildConfig.VERSION_NAME
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.BrowseDestinationRowMinHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ElevationSm
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventFlagIconSize
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SmallIconSize
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXl
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXs
import com.rafaelfelipeac.hermes.features.activity.presentation.ActivityScreen
import com.rafaelfelipeac.hermes.features.backup.domain.repository.ImportBackupError
import com.rafaelfelipeac.hermes.features.backup.domain.repository.ImportBackupResult
import com.rafaelfelipeac.hermes.features.backup.presentation.AndroidBackupDocumentGateway
import com.rafaelfelipeac.hermes.features.backup.presentation.BACKUP_MIME_TYPE
import com.rafaelfelipeac.hermes.features.backup.presentation.BackupViewModel
import com.rafaelfelipeac.hermes.features.backup.presentation.backupExportResult
import com.rafaelfelipeac.hermes.features.categories.presentation.CategoriesScreen
import com.rafaelfelipeac.hermes.features.challenges.presentation.ChallengesScreen
import com.rafaelfelipeac.hermes.features.challenges.presentation.model.ChallengeEditorDraft
import com.rafaelfelipeac.hermes.features.pacecalculator.presentation.PaceCalculatorRoute
import com.rafaelfelipeac.hermes.features.personalrecords.presentation.PersonalRecordsScreen
import com.rafaelfelipeac.hermes.features.settings.presentation.DeveloperModeScreen
import com.rafaelfelipeac.hermes.features.settings.presentation.SettingsBackupScreen
import com.rafaelfelipeac.hermes.features.settings.presentation.SettingsScreen
import com.rafaelfelipeac.hermes.features.settings.presentation.SettingsState
import com.rafaelfelipeac.hermes.features.settings.presentation.SettingsViewModel
import com.rafaelfelipeac.hermes.features.trophies.presentation.TrophiesScreen
import kotlinx.coroutines.launch

private const val BROWSE_CARD_TAG_PREFIX = "browse_card_"
private const val BROWSE_CARD_KNOWLEDGE_TAG = BROWSE_CARD_TAG_PREFIX + "knowledge_base"
private const val BROWSE_CARD_CATEGORIES_TAG = BROWSE_CARD_TAG_PREFIX + "categories"
private const val BROWSE_CARD_PERSONAL_RECORDS_TAG = BROWSE_CARD_TAG_PREFIX + "personal_records"
private const val BROWSE_CARD_CHALLENGES_TAG = BROWSE_CARD_TAG_PREFIX + "challenges"
private const val BROWSE_CARD_PACE_CALCULATOR_TAG = BROWSE_CARD_TAG_PREFIX + "pace_calculator"
private const val BROWSE_CARD_TROPHIES_TAG = BROWSE_CARD_TAG_PREFIX + "trophies"
private const val BROWSE_CARD_ACTIVITIES_TAG = BROWSE_CARD_TAG_PREFIX + "activities"
private const val BROWSE_CARD_BACKUP_TAG = BROWSE_CARD_TAG_PREFIX + "backup"
private const val BROWSE_CARD_SETTINGS_TAG = BROWSE_CARD_TAG_PREFIX + "settings"
private const val BROWSE_CARD_DEVELOPER_TAG = BROWSE_CARD_TAG_PREFIX + "developer"
private const val BACKUP_EXTENSION = ".json"
private const val BACKUP_FILE_NAME_PREFIX = "hermes-backup-"
private const val ISO_TIME_SEPARATOR = ":"
private const val FILE_SAFE_TIME_SEPARATOR = "-"
private const val EXPORT_DESTINATION_SAVE_AS = "save_as"
private const val EXPORT_DESTINATION_FOLDER = "folder"

@Composable
internal fun BrowseScreen(
    modifier: Modifier = Modifier,
    route: BrowseDestination = BrowseDestination.ROOT,
    settingsState: SettingsState,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    requestedActivityId: Long? = null,
    onRequestedActivityConsumed: () -> Unit = {},
    requestedTrophyStableId: String? = null,
    onRequestedTrophyConsumed: () -> Unit = {},
    pendingChallengeDraft: ChallengeEditorDraft? = null,
    onChallengeDraftConsumed: () -> Unit = {},
    onNavigateTo: (BrowseDestination) -> Unit,
    onBack: () -> Unit,
    onManageChallengeCategories: (ChallengeEditorDraft) -> Unit = {},
) {
    when (route) {
        BrowseDestination.ROOT ->
            BrowseHome(
                modifier = modifier,
                onNavigateTo = onNavigateTo,
            )

        BrowseDestination.KNOWLEDGE_BASE ->
            KnowledgeBaseScreen(modifier = modifier, onBack = onBack)

        BrowseDestination.CATEGORIES ->
            CategoriesScreen(
                onBack = onBack,
                modifier = modifier,
            )

        BrowseDestination.PERSONAL_RECORDS ->
            PersonalRecordsScreen(
                modifier = modifier,
                settingsDistanceUnit = settingsState.distanceUnit,
                settingsWeightUnit = settingsState.weightUnit,
                onBack = onBack,
            )

        BrowseDestination.CHALLENGES ->
            ChallengesScreen(
                modifier = modifier,
                onBack = onBack,
                pendingChallengeDraft = pendingChallengeDraft,
                onChallengeDraftConsumed = onChallengeDraftConsumed,
                onManageCategories = onManageChallengeCategories,
            )

        BrowseDestination.PACE_CALCULATOR ->
            PaceCalculatorRoute(
                modifier = modifier,
                settingsDistanceUnit = settingsState.distanceUnit,
                settingsPaceUnit = settingsState.paceUnit,
                onBack = onBack,
            )

        BrowseDestination.TROPHIES ->
            TrophiesScreen(
                modifier = modifier,
                onBack = onBack,
                requestedTrophyStableId = requestedTrophyStableId,
                onRequestedTrophyConsumed = onRequestedTrophyConsumed,
                onOpenActivities = { onNavigateTo(BrowseDestination.ACTIVITIES) },
            )

        BrowseDestination.ACTIVITIES ->
            ActivityScreen(
                modifier = modifier,
                onBack = onBack,
                requestedActivityId = requestedActivityId,
                onRequestedActivityConsumed = onRequestedActivityConsumed,
            )

        BrowseDestination.BACKUP ->
            BrowseBackupScreen(
                modifier = modifier,
                state = settingsState,
                onBack = onBack,
            )

        BrowseDestination.SETTINGS ->
            SettingsScreen(
                modifier = modifier,
                onBack = onBack,
            )

        BrowseDestination.DEVELOPER ->
            if (BuildConfig.DEBUG) {
                DeveloperModeScreen(
                    modifier = modifier,
                    onBack = onBack,
                    viewModel = settingsViewModel,
                )
            } else {
                BrowseHome(
                    modifier = modifier,
                    onNavigateTo = onNavigateTo,
                )
            }
    }
}

@Composable
private fun BrowseHome(
    modifier: Modifier = Modifier,
    onNavigateTo: (BrowseDestination) -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SpacingXl),
        verticalArrangement = Arrangement.spacedBy(SpacingMd),
    ) {
        BrowseSectionTitle(text = stringResource(R.string.browse_section_training))

        BrowseDestinationCard(
            title = stringResource(R.string.categories_title),
            subtitle = stringResource(R.string.browse_categories_subtitle),
            icon = Icons.Outlined.Category,
            onClick = { onNavigateTo(BrowseDestination.CATEGORIES) },
            modifier = Modifier.testTag(BROWSE_CARD_CATEGORIES_TAG),
        )

        BrowseDestinationCard(
            title = stringResource(R.string.personal_records_title),
            subtitle = stringResource(R.string.browse_personal_records_subtitle),
            icon = Icons.Outlined.Leaderboard,
            onClick = { onNavigateTo(BrowseDestination.PERSONAL_RECORDS) },
            modifier = Modifier.testTag(BROWSE_CARD_PERSONAL_RECORDS_TAG),
        )

        BrowseDestinationCard(
            title = stringResource(R.string.knowledge_title),
            subtitle = stringResource(R.string.knowledge_subtitle),
            icon = Icons.Outlined.MenuBook,
            onClick = { onNavigateTo(BrowseDestination.KNOWLEDGE_BASE) },
            modifier = Modifier.testTag(BROWSE_CARD_KNOWLEDGE_TAG),
        )

        BrowseDestinationCard(
            title = stringResource(R.string.challenges_title),
            subtitle = stringResource(R.string.browse_challenges_subtitle),
            icon = Icons.Outlined.TrackChanges,
            onClick = { onNavigateTo(BrowseDestination.CHALLENGES) },
            modifier = Modifier.testTag(BROWSE_CARD_CHALLENGES_TAG),
        )

        BrowseDestinationCard(
            title = stringResource(R.string.pace_calculator_title),
            subtitle = stringResource(R.string.browse_pace_calculator_subtitle),
            icon = Icons.Outlined.Calculate,
            onClick = { onNavigateTo(BrowseDestination.PACE_CALCULATOR) },
            modifier = Modifier.testTag(BROWSE_CARD_PACE_CALCULATOR_TAG),
        )

        HorizontalDivider()
        BrowseSectionTitle(text = stringResource(R.string.browse_section_progress))

        BrowseDestinationCard(
            title = stringResource(R.string.trophies_title),
            subtitle = stringResource(R.string.browse_trophies_subtitle),
            icon = Icons.Outlined.EmojiEvents,
            onClick = { onNavigateTo(BrowseDestination.TROPHIES) },
            modifier = Modifier.testTag(BROWSE_CARD_TROPHIES_TAG),
        )

        BrowseDestinationCard(
            title = stringResource(R.string.trophies_activities_action),
            subtitle = stringResource(R.string.browse_activities_subtitle),
            icon = Icons.Outlined.History,
            onClick = { onNavigateTo(BrowseDestination.ACTIVITIES) },
            modifier = Modifier.testTag(BROWSE_CARD_ACTIVITIES_TAG),
        )

        HorizontalDivider()
        BrowseSectionTitle(text = stringResource(R.string.browse_section_app_data))

        BrowseDestinationCard(
            title = stringResource(R.string.browse_backup_import_title),
            subtitle = stringResource(R.string.browse_backup_import_subtitle),
            icon = Icons.Outlined.Inventory2,
            onClick = { onNavigateTo(BrowseDestination.BACKUP) },
            modifier = Modifier.testTag(BROWSE_CARD_BACKUP_TAG),
        )

        BrowseDestinationCard(
            title = stringResource(R.string.settings_title),
            subtitle = stringResource(R.string.browse_settings_subtitle),
            icon = Icons.Outlined.Settings,
            onClick = { onNavigateTo(BrowseDestination.SETTINGS) },
            modifier = Modifier.testTag(BROWSE_CARD_SETTINGS_TAG),
        )

        if (BuildConfig.DEBUG) {
            BrowseDestinationCard(
                title = stringResource(R.string.settings_developer_title),
                subtitle = stringResource(R.string.browse_developer_subtitle),
                icon = Icons.Outlined.Construction,
                onClick = { onNavigateTo(BrowseDestination.DEVELOPER) },
                modifier = Modifier.testTag(BROWSE_CARD_DEVELOPER_TAG),
            )
        }
    }
}

@Composable
private fun BrowseSectionTitle(text: String) {
    Text(
        text = text,
        style = typography.labelLarge,
        color = colorScheme.primary,
    )
}

@Composable
private fun BrowseDestinationCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shapes.medium,
        tonalElevation = ElevationSm,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = BrowseDestinationRowMinHeight)
                    .padding(SpacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(EventFlagIconSize),
                tint = colorScheme.primary,
            )

            Spacer(modifier = Modifier.width(SpacingMd))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpacingXs),
            ) {
                Text(
                    text = title,
                    style = typography.titleSmall,
                    color = colorScheme.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(SpacingSm))

            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(SmallIconSize),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BrowseBackupScreen(
    modifier: Modifier = Modifier,
    state: SettingsState,
    viewModel: BackupViewModel = hiltViewModel(),
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val documentGateway = remember(context) { AndroidBackupDocumentGateway(context) }
    val scope = rememberCoroutineScope()
    val isOperationInProgress by viewModel.isOperationInProgress.collectAsState()
    val pendingImportToken by viewModel.pendingImportToken.collectAsState()
    var isBackupHelpVisible by rememberSaveable { mutableStateOf(false) }
    var pendingSaveAsDestinationConfigured by rememberSaveable { mutableStateOf(false) }
    val exportFailedMessage = stringResource(R.string.settings_export_backup_error)
    val exportSuccessMessage = stringResource(R.string.settings_export_backup_success)
    val exportFallbackMessage = stringResource(R.string.settings_export_backup_fallback_save_as)
    val importFailedMessage = stringResource(R.string.settings_import_backup_error)
    val importSuccessMessage = stringResource(R.string.settings_import_backup_success)
    val importPartialSuccessMessage = stringResource(R.string.settings_import_backup_partial_success)
    val importTemporaryUnavailableMessage = stringResource(R.string.settings_import_backup_temporary_unavailable)
    val backupFolderUnavailableMessage = stringResource(R.string.settings_backup_folder_unavailable)

    fun showImportResult(result: ImportBackupResult) {
        when (result) {
            is ImportBackupResult.Success -> {
                val message =
                    if (result.settingsImported) {
                        importSuccessMessage
                    } else {
                        importPartialSuccessMessage
                    }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }

            is ImportBackupResult.Failure -> {
                val message =
                    when (result.error) {
                        ImportBackupError.INVALID_JSON,
                        ImportBackupError.UNSUPPORTED_SCHEMA_VERSION,
                        ImportBackupError.MISSING_REQUIRED_SECTION,
                        ImportBackupError.INVALID_FIELD_VALUE,
                        ImportBackupError.INVALID_REFERENCE,
                        ImportBackupError.WRITE_FAILED,
                        -> importFailedMessage
                    }

                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportDocumentLauncher =
        rememberLauncherForActivityResult(CreateDocument(BACKUP_MIME_TYPE)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult

            scope.launch {
                viewModel.runExclusiveOperation {
                    val jsonResult = viewModel.exportBackupJson(VERSION_NAME)
                    val writeSucceeded =
                        jsonResult.getOrNull()?.let { payload -> documentGateway.writeText(uri, payload) } ?: false
                    val message = if (writeSucceeded) exportSuccessMessage else exportFailedMessage
                    val exportResult = backupExportResult(jsonResult, writeSucceeded)

                    viewModel.logExportBackupResult(
                        exportResult = exportResult,
                        destinationType = EXPORT_DESTINATION_SAVE_AS,
                        destinationConfigured = pendingSaveAsDestinationConfigured,
                    )
                    pendingSaveAsDestinationConfigured = false

                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }

    val backupFolderLauncher =
        rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult

            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }

            scope.launch {
                viewModel.runExclusiveOperation {
                    viewModel.setBackupFolderUri(uri.toString())
                }
            }
        }

    fun importPendingPayload(token: String) {
        scope.launch {
            viewModel.runExclusiveOperation {
                val payload = documentGateway.readTemporaryImportPayload(token)
                if (payload == null) {
                    viewModel.clearPendingImportToken()
                    documentGateway.deleteTemporaryImportPayload(token)
                    Toast.makeText(context, importTemporaryUnavailableMessage, Toast.LENGTH_SHORT).show()
                    return@runExclusiveOperation
                }

                showImportResult(viewModel.importBackupJson(payload))
                viewModel.clearPendingImportToken()
                documentGateway.deleteTemporaryImportPayload(token)
            }
        }
    }

    val importDocumentLauncher =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                viewModel.runExclusiveOperation {
                    val payload = documentGateway.readText(uri)
                    if (payload == null) {
                        Toast.makeText(context, importFailedMessage, Toast.LENGTH_SHORT).show()
                        return@runExclusiveOperation
                    }

                    if (viewModel.hasBackupData()) {
                        val token = documentGateway.saveTemporaryImportPayload(payload)
                        if (token == null) {
                            Toast.makeText(context, importTemporaryUnavailableMessage, Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.setPendingImportToken(token)
                        }
                    } else {
                        showImportResult(viewModel.importBackupJson(payload))
                    }
                }
            }
        }

    LaunchedEffect(state.backupFolderUri) {
        val rawUri = state.backupFolderUri ?: return@LaunchedEffect
        val folderUri = rawUri.toUri()
        val isAccessible = documentGateway.canWriteTree(folderUri)

        if (!isAccessible) {
            viewModel.clearBackupFolderUri(logUserAction = false)

            Toast.makeText(context, backupFolderUnavailableMessage, Toast.LENGTH_SHORT).show()
        }
    }

    BrowseBackupContent(
        modifier = modifier,
        state = state,
        onBack = onBack,
        onHelpClick = { isBackupHelpVisible = true },
        onExportClick = {
            scope.launch {
                viewModel.runExclusiveOperation {
                    val configuredUri = state.backupFolderUri

                    if (configuredUri == null) {
                        pendingSaveAsDestinationConfigured = false
                        exportDocumentLauncher.launch(backupFileName())
                    } else {
                        val jsonResult = viewModel.exportBackupJson(VERSION_NAME)

                        if (jsonResult.isFailure) {
                            Toast.makeText(
                                context,
                                exportFallbackMessage,
                                Toast.LENGTH_SHORT,
                            ).show()

                            viewModel.logExportBackupResult(
                                exportResult = jsonResult,
                                destinationType = EXPORT_DESTINATION_FOLDER,
                                destinationConfigured = false,
                            )
                        } else {
                            val writeSucceeded =
                                jsonResult.getOrNull()?.let { payload ->
                                    documentGateway.writeTextToTree(
                                        treeUri = configuredUri.toUri(),
                                        fileName = backupFileName(),
                                        content = payload,
                                    )
                                } ?: false

                            if (writeSucceeded) {
                                Toast.makeText(
                                    context,
                                    exportSuccessMessage,
                                    Toast.LENGTH_SHORT,
                                ).show()

                                viewModel.logExportBackupResult(
                                    exportResult = jsonResult,
                                    destinationType = EXPORT_DESTINATION_FOLDER,
                                    destinationConfigured = true,
                                )
                            } else {
                                val exportResult = backupExportResult(jsonResult, writeSucceeded = false)

                                Toast.makeText(
                                    context,
                                    exportFallbackMessage,
                                    Toast.LENGTH_SHORT,
                                ).show()

                                pendingSaveAsDestinationConfigured = true
                                exportDocumentLauncher.launch(backupFileName())

                                viewModel.logExportBackupResult(
                                    exportResult = exportResult,
                                    destinationType = EXPORT_DESTINATION_FOLDER,
                                    destinationConfigured = false,
                                )
                            }
                        }
                    }
                }
            }
        },
        onImportClick = {
            if (!isOperationInProgress) {
                importDocumentLauncher.launch(arrayOf(BACKUP_MIME_TYPE))
            }
        },
        onSelectFolderClick = {
            if (!isOperationInProgress) {
                backupFolderLauncher.launch(null)
            }
        },
        onClearFolderClick = {
            scope.launch {
                viewModel.runExclusiveOperation {
                    viewModel.clearBackupFolderUri()
                }
            }
        },
        isOperationInProgress = isOperationInProgress,
    )

    if (isBackupHelpVisible) {
        AlertDialog(
            onDismissRequest = { isBackupHelpVisible = false },
            title = { Text(text = stringResource(R.string.settings_backup_help_title)) },
            text = { Text(text = stringResource(R.string.settings_backup_help_message)) },
            confirmButton = {
                Button(onClick = { isBackupHelpVisible = false }) {
                    Text(text = stringResource(R.string.weekly_training_tbd_help_confirm))
                }
            },
        )
    }

    if (pendingImportToken != null) {
        AlertDialog(
            onDismissRequest = {
                val token = pendingImportToken
                viewModel.clearPendingImportToken()
                if (token != null) {
                    scope.launch { documentGateway.deleteTemporaryImportPayload(token) }
                }
            },
            title = { Text(text = stringResource(R.string.settings_import_backup_replace_title)) },
            text = { Text(text = stringResource(R.string.settings_import_backup_replace_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        val token = pendingImportToken
                        if (token != null) {
                            importPendingPayload(token)
                        }
                    },
                    enabled = !isOperationInProgress,
                ) {
                    Text(text = stringResource(R.string.settings_import_backup_replace_confirm))
                }
            },
            dismissButton = {
                Button(
                    onClick = {
                        val token = pendingImportToken
                        viewModel.clearPendingImportToken()
                        if (token != null) {
                            scope.launch { documentGateway.deleteTemporaryImportPayload(token) }
                        }
                    },
                    enabled = !isOperationInProgress,
                ) {
                    Text(text = stringResource(R.string.settings_import_backup_replace_cancel))
                }
            },
        )
    }
}

@Composable
private fun BrowseBackupContent(
    modifier: Modifier = Modifier,
    state: SettingsState,
    onBack: () -> Unit,
    onHelpClick: () -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onSelectFolderClick: () -> Unit,
    onClearFolderClick: () -> Unit,
    isOperationInProgress: Boolean,
) {
    SettingsBackupScreen(
        state = state,
        onBack = onBack,
        onHelpClick = onHelpClick,
        modifier = modifier,
        onExportClick = onExportClick,
        onImportClick = onImportClick,
        onSelectFolderClick = onSelectFolderClick,
        onClearFolderClick = onClearFolderClick,
        isOperationInProgress = isOperationInProgress,
    )
}

private fun backupFileName(): String {
    val timestamp = java.time.LocalDateTime.now().toString().replace(ISO_TIME_SEPARATOR, FILE_SAFE_TIME_SEPARATOR)
    return "$BACKUP_FILE_NAME_PREFIX$timestamp$BACKUP_EXTENSION"
}
