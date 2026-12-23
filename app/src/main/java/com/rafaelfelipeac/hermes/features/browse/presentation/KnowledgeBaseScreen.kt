package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.components.EmptyStateCard
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ElevationSm
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.FloatingActionContentBottomPadding
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SmallIconSize
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingLg
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXl
import com.rafaelfelipeac.hermes.features.activity.presentation.BrowseDetailHeader
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeBaseViewModel
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeLibrary
import com.rafaelfelipeac.hermes.features.personalrecords.presentation.AddActionPill
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.WeeklyPlannerCategoryFilters

internal const val KNOWLEDGE_ADD_TAG = "knowledge_add"
internal const val KNOWLEDGE_MENU_TAG = "knowledge_menu"
internal const val KNOWLEDGE_SEARCH_TAG = "knowledge_search"
private const val MENU_SCRIM_ALPHA = 0.30f
private const val EXCERPT_LINES = 3

@Composable
internal fun KnowledgeBaseScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: KnowledgeBaseViewModel = hiltViewModel(),
) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    KnowledgeBaseContent(library, onBack, viewModel::save, viewModel::delete, modifier)
}

@Composable
internal fun KnowledgeBaseContent(
    library: KnowledgeLibrary,
    onBack: () -> Unit,
    onSave: (KnowledgeEntry?, String, String) -> Unit,
    onDelete: (KnowledgeEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var editingKey by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingKey by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val back = {
        when {
            menu -> menu = false
            picking -> picking = false
            else -> onBack()
        }
    }
    BackHandler(onBack = back)

    Box(modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            floatingActionButton = {
                if (!picking) {
                    FloatingActionButton(
                        onClick = {
                            focus.clearFocus()
                            menu = true
                        },
                        modifier = Modifier.padding(bottom = SpacingXl).testTag(KNOWLEDGE_ADD_TAG),
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                    ) {
                        Icon(Icons.Default.Add, stringResource(R.string.knowledge_add))
                    }
                }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(SpacingMd)) {
                BrowseDetailHeader(
                    stringResource(if (picking) R.string.knowledge_choose else R.string.knowledge_title),
                    back,
                )
                KnowledgeList(
                    library = library,
                    picking = picking,
                    onDelete = {
                        focus.clearFocus()
                        deletingKey = it.key
                    },
                    onSelect = {
                        focus.clearFocus()
                        editingKey = it.key
                    },
                )
            }
        }
        if (menu) {
            Box(
                Modifier.fillMaxSize()
                    .background(colorScheme.scrim.copy(alpha = MENU_SCRIM_ALPHA))
                    .clickable { menu = false },
            )
            Column(
                Modifier.align(Alignment.BottomEnd).testTag(KNOWLEDGE_MENU_TAG).width(IntrinsicSize.Max)
                    .padding(end = SpacingXl, bottom = FloatingActionContentBottomPadding),
                verticalArrangement = Arrangement.spacedBy(SpacingLg),
            ) {
                AddActionPill(Icons.Outlined.FitnessCenter, stringResource(R.string.knowledge_session), {
                    menu = false
                    picking = true
                })
                AddActionPill(Icons.AutoMirrored.Outlined.StickyNote2, stringResource(R.string.knowledge_regular), {
                    menu = false
                    creating = true
                })
            }
        }
    }

    val entry =
        editingKey?.let { key ->
            library.sessions.firstOrNull { it.key == key } ?: library.entries.firstOrNull { it.key == key }
        }
    val deleting = library.entries.firstOrNull { it.key == deletingKey && it.session == null }
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deletingKey = null },
            title = { Text(stringResource(R.string.knowledge_delete_title)) },
            text = { Text(stringResource(R.string.knowledge_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(deleting)
                        deletingKey = null
                    },
                ) {
                    Text(stringResource(R.string.knowledge_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingKey = null }) {
                    Text(stringResource(R.string.add_workout_cancel))
                }
            },
        )
    }
    if (entry != null || creating) {
        KnowledgeEditor(
            entry = entry,
            onDismiss = {
                editingKey = null
                creating = false
            },
            onSave = { title, body ->
                onSave(entry, title, body)
                editingKey = null
                creating = false
                picking = false
            },
        )
    }
}

@Composable
private fun KnowledgeList(
    library: KnowledgeLibrary,
    picking: Boolean,
    onSelect: (KnowledgeEntry) -> Unit,
    onDelete: (KnowledgeEntry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf(EMPTY) }
    var sessionQuery by rememberSaveable(picking) { mutableStateOf(EMPTY) }
    var filter by rememberSaveable { mutableStateOf<KnowledgeNoteKind?>(null) }
    var pickerCategoryId by rememberSaveable(picking) { mutableStateOf<Long?>(null) }
    var noteCategoryId by rememberSaveable(filter) { mutableStateOf<Long?>(null) }
    val categoryId = if (picking) pickerCategoryId else noteCategoryId
    val showCategories = picking || filter == KnowledgeNoteKind.SESSION
    val selectedCategory =
        categoryId?.takeIf { id -> showCategories && library.sessionCategories.any { it.id == id } }
    val selectCategory: (Long?) -> Unit = { if (picking) pickerCategoryId = it else noteCategoryId = it }
    val search = if (picking) sessionQuery else query
    val notesState = key(query, filter, selectedCategory) { rememberLazyListState() }
    val pickerState = key(sessionQuery, selectedCategory) { rememberLazyListState() }
    val rows =
        remember(library, picking, search, filter, selectedCategory) {
            if (picking) {
                library.searchSessions(search, selectedCategory)
            } else {
                library.search(search, filter).filter {
                    selectedCategory == null || it.session?.categoryId == selectedCategory
                }
            }
        }
    Column(
        Modifier.fillMaxSize().padding(horizontal = SpacingXl),
        verticalArrangement = Arrangement.spacedBy(SpacingMd),
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { if (picking) sessionQuery = it else query = it },
            modifier = Modifier.fillMaxWidth().testTag(KNOWLEDGE_SEARCH_TAG),
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            label = {
                Text(stringResource(if (picking) R.string.knowledge_find_session else R.string.knowledge_search))
            },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { if (picking) sessionQuery = EMPTY else query = EMPTY }) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.knowledge_clear))
                    }
                }
            },
            singleLine = true,
        )
        if (!picking) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(SpacingSm)) {
                items(listOf(null, KnowledgeNoteKind.SESSION, KnowledgeNoteKind.NOTE)) { type ->
                    FilterChip(
                        selected = filter == type,
                        onClick = { filter = type },
                        label = { Text(stringResource(type.filterLabel()), maxLines = 1) },
                    )
                }
            }
        }
        if (showCategories && library.sessionCategories.isNotEmpty()) {
            WeeklyPlannerCategoryFilters(
                categories = library.sessionCategories,
                focusedCategoryId = selectedCategory,
                onCategorySelected = selectCategory,
                onClearFilters = { selectCategory(null) },
            )
        }
        if (rows.isEmpty()) {
            val filtered = if (picking) selectedCategory != null else filter != null
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                EmptyLibrary(picking, search.isNotBlank() || filtered)
            }
        } else {
            LazyColumn(
                state = if (picking) pickerState else notesState,
                contentPadding = PaddingValues(bottom = FloatingActionContentBottomPadding),
                verticalArrangement = Arrangement.spacedBy(SpacingMd),
            ) {
                items(rows, key = { it.key }) { entry ->
                    Surface(
                        onClick = { onSelect(entry) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.medium,
                        tonalElevation = ElevationSm,
                    ) {
                        Box {
                            Column(Modifier.padding(SpacingLg), verticalArrangement = Arrangement.spacedBy(SpacingSm)) {
                                if (entry.session != null) {
                                    SessionEntryHeading(entry)
                                } else {
                                    Column(Modifier.padding(end = SmallIconSize + SpacingMd)) {
                                        EntryHeading(entry)
                                    }
                                }
                                if (entry.body.isNotBlank()) {
                                    Text(
                                        entry.body,
                                        style = typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = EXCERPT_LINES,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (entry.session == null) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.knowledge_delete),
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier =
                                        Modifier.align(Alignment.TopEnd)
                                            .padding(top = SpacingMd, end = SpacingMd)
                                            .size(SmallIconSize)
                                            .clickable { onDelete(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    picking: Boolean,
    filtered: Boolean,
) {
    val title =
        when {
            filtered -> R.string.knowledge_no_matches
            picking -> R.string.knowledge_no_sessions
            else -> R.string.knowledge_empty
        }
    val body =
        when {
            filtered -> R.string.knowledge_no_matches_body
            picking -> R.string.knowledge_no_sessions_body
            else -> R.string.knowledge_empty_body
        }
    EmptyStateCard(Icons.Outlined.MenuBook, stringResource(title), stringResource(body))
}

private fun KnowledgeNoteKind?.filterLabel(): Int =
    when (this) {
        KnowledgeNoteKind.SESSION -> R.string.knowledge_filter_sessions
        null -> R.string.activity_filter_all
        else -> R.string.knowledge_filter_general
    }
