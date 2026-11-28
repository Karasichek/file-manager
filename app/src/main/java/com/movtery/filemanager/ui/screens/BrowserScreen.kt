/*
 * Zalith File Manager
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.filemanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.filemanager.R
import com.movtery.filemanager.core.formatDate
import com.movtery.filemanager.core.formatFileSize
import com.movtery.filemanager.data.FmEntry
import com.movtery.filemanager.viewmodel.BrowserUiState

/**
 * 文件浏览界面。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    state: BrowserUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onOpenSegment: (Int) -> Unit,
    onOpenDirectory: (FmEntry) -> Unit,
    onToggleSelection: (android.net.Uri) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
    onRename: (FmEntry) -> Unit,
    onProperties: (FmEntry) -> Unit,
    onMoveTo: (FmEntry) -> Unit,
    onNewFolder: () -> Unit,
    onSearch: () -> Unit,
    onSort: () -> Unit,
    onRefresh: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleGrid: () -> Unit,
    onSetSortField: (com.movtery.filemanager.data.SortField) -> Unit,
    onToggleSortDirection: () -> Unit,
    onToggleFoldersFirst: () -> Unit,
    onOpenTrash: () -> Unit,
    onShowRoots: () -> Unit,
    onShare: (FmEntry) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.pathSegments.lastOrNull()
                            ?: state.roots.firstOrNull { it.treeUri == state.currentTree }?.displayName
                            ?: stringResource(R.string.app_name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.fm_action_back))
                    }
                },
                actions = {
                    IconButton(onClick = onSearch) {
                        Icon(Icons.Default.Search, stringResource(R.string.fm_action_search))
                    }
                    IconButton(onClick = onSort) {
                        Icon(Icons.Default.Sort, stringResource(R.string.fm_action_sort))
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, stringResource(R.string.fm_action_more))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_action_refresh)) },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = {
                                    menuExpanded = false
                                    onRefresh()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_action_toggle_hidden)) },
                                onClick = {
                                    menuExpanded = false
                                    onToggleHidden()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_action_toggle_grid)) },
                                leadingIcon = {
                                    Icon(
                                        if (state.gridMode) Icons.Default.ViewList else Icons.Default.GridView,
                                        null
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleGrid()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_action_trash)) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenTrash()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_action_roots)) },
                                onClick = {
                                    menuExpanded = false
                                    onShowRoots()
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (state.inSelectionMode) {
                SelectionBar(
                    count = state.selected.size,
                    canPaste = state.clipboard.isNotEmpty(),
                    onCopy = onCopy,
                    onCut = onCut,
                    onPaste = onPaste,
                    onDelete = onDelete,
                    onSelectAll = onSelectAll,
                    onClear = onClearSelection
                )
            }
        },
        floatingActionButton = {
            if (!state.inSelectionMode) {
                FloatingActionButton(onClick = onNewFolder) {
                    Icon(Icons.Default.Add, stringResource(R.string.fm_action_new_folder))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Breadcrumbs(
                segments = state.pathSegments,
                onSegmentClick = onOpenSegment
            )

            if (state.entries.isEmpty()) {
                EmptyHint(stringResource(R.string.fm_empty_folder))
            } else if (state.gridMode) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        count = state.entries.size,
                        key = { index -> state.entries[index].uri.toString() }
                    ) { index ->
                        val entry = state.entries[index]
                        EntryGridItem(
                            entry = entry,
                            selected = entry.uri in state.selected,
                            selectionMode = state.inSelectionMode,
                            onClick = { onOpenDirectory(entry) },
                            onLongClick = { onToggleSelection(entry.uri) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(
                        count = state.entries.size,
                        key = { index -> state.entries[index].uri.toString() }
                    ) { index ->
                        val entry = state.entries[index]
                        EntryRow(
                            entry = entry,
                            selected = entry.uri in state.selected,
                            selectionMode = state.inSelectionMode,
                            onClick = { onOpenDirectory(entry) },
                            onLongClick = { onToggleSelection(entry.uri) },
                            onCopy = { onToggleSelection(entry.uri); onCopy() },
                            onCut = { onToggleSelection(entry.uri); onCut() },
                            onRename = { onRename(entry) },
                            onDelete = { onToggleSelection(entry.uri); onDelete() },
                            onMoveTo = { onMoveTo(entry) },
                            onProperties = { onProperties(entry) },
                            onShare = { onShare(entry) }
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 68.dp))
                    }
                }
            }
        }
    }
}

/** 顶部路径栏 */
@Composable
private fun Breadcrumbs(
    segments: List<String>,
    onSegmentClick: (Int) -> Unit
) {
    if (segments.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        segments.forEachIndexed { index, segment ->
            if (index > 0) {
                Text(
                    text = "/",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            Text(
                text = segment,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (index == segments.lastIndex) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSegmentClick(index) }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

/** 列表模式的文件条目 */
@Composable
private fun EntryRow(
    entry: FmEntry,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMoveTo: () -> Unit,
    onProperties: () -> Unit,
    onShare: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = { onLongClick() })
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = iconFor(entry),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = if (entry.isDirectory) {
                    stringResource(R.string.fm_entry_folder)
                } else {
                    "${formatFileSize(entry.size)} · ${formatDate(entry.lastModified)}"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Default.MoreVert, stringResource(R.string.fm_action_more))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                if (!entry.isDirectory) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fm_action_share)) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.fm_action_copy)) },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                    onClick = {
                        menuExpanded = false
                        onCopy()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.fm_action_cut)) },
                    leadingIcon = { Icon(Icons.Default.ContentCut, null) },
                    onClick = {
                        menuExpanded = false
                        onCut()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.fm_action_move_to)) },
                    leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                    onClick = {
                        menuExpanded = false
                        onMoveTo()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.fm_action_rename)) },
                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.fm_action_delete)) },
                    leadingIcon = { Icon(Icons.Default.Delete, null) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.fm_action_properties)) },
                    leadingIcon = { Icon(Icons.Default.Info, null) },
                    onClick = {
                        menuExpanded = false
                        onProperties()
                    }
                )
            }
        }
    }
}

/** 网格模式的文件条目 */
@Composable
private fun EntryGridItem(
    entry: FmEntry,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = iconFor(entry),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = entry.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selectionMode && selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

/** 底部选择工具栏 */
@Composable
private fun SelectionBar(
    count: Int,
    canPaste: Boolean,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClear) {
                Icon(Icons.Default.MoreVert, stringResource(R.string.fm_action_clear_selection))
            }
            Text(
                text = stringResource(R.string.fm_selection_count, count),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onCopy, enabled = count > 0) {
                Icon(Icons.Default.ContentCopy, stringResource(R.string.fm_action_copy))
            }
            IconButton(onClick = onCut, enabled = count > 0) {
                Icon(Icons.Default.ContentCut, stringResource(R.string.fm_action_cut))
            }
            IconButton(onClick = onPaste, enabled = canPaste) {
                Icon(Icons.Default.ContentPaste, stringResource(R.string.fm_action_paste))
            }
            IconButton(onClick = onDelete, enabled = count > 0) {
                Icon(Icons.Default.Delete, stringResource(R.string.fm_action_delete))
            }
        }
    }
}

/** 空目录提示 */
@Composable
private fun EmptyHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 根据条目类型选择图标 */
internal fun iconFor(entry: FmEntry): ImageVector = when {
    entry.isDirectory -> Icons.Default.Folder
    else -> {
        val mime = entry.mimeType.orEmpty()
        when {
            mime.startsWith("image/") -> Icons.Default.Image
            mime.startsWith("video/") -> Icons.Default.Movie
            mime.startsWith("audio/") -> Icons.Default.MusicNote
            mime.contains("zip") || mime.contains("tar") || mime.contains("7z") || mime.contains("rar") ->
                Icons.Default.Archive
            mime.contains("javascript") || mime.contains("json") || mime.contains("xml") || mime.contains("text") ->
                Icons.Default.Code
            else -> Icons.Default.InsertDriveFile
        }
    }
}
