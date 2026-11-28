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

package com.movtery.filemanager.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.filemanager.R
import com.movtery.filemanager.core.formatDate
import com.movtery.filemanager.core.formatFileSize
import com.movtery.filemanager.data.FmEntry
import com.movtery.filemanager.data.SortField
import com.movtery.filemanager.viewmodel.BrowserUiState

/**
 * 新建目录对话框。
 */
@Composable
fun NewFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fm_dialog_new_folder)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.fm_hint_folder_name)) }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.fm_action_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fm_action_cancel)) }
        }
    )
}

/**
 * 重命名对话框。
 */
@Composable
fun RenameDialog(
    entry: FmEntry,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(entry.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fm_dialog_rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.fm_hint_file_name)) }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.fm_action_rename)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fm_action_cancel)) }
        }
    )
}

/**
 * 删除确认对话框。
 */
@Composable
fun DeleteConfirmDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fm_dialog_delete_title)) },
        text = { Text(stringResource(R.string.fm_dialog_delete_message, count)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.fm_action_delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fm_action_cancel)) }
        }
    )
}

/**
 * 属性（元数据）对话框。
 */
@Composable
fun PropertiesDialog(
    entry: FmEntry,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fm_dialog_properties)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                PropertyRow(stringResource(R.string.fm_props_name), entry.name)
                PropertyRow(stringResource(R.string.fm_props_type), entry.typeLabel())
                PropertyRow(
                    stringResource(R.string.fm_props_size),
                    if (entry.isDirectory) stringResource(R.string.fm_props_folder_size) else formatFileSize(entry.size)
                )
                PropertyRow(stringResource(R.string.fm_props_modified), formatDate(entry.lastModified))
                PropertyRow(
                    stringResource(R.string.fm_props_mime),
                    entry.mimeType ?: stringResource(R.string.fm_props_unknown)
                )
                PropertyRow(
                    stringResource(R.string.fm_props_path),
                    entry.parentUri?.lastPathSegment ?: stringResource(R.string.fm_props_unknown)
                )
                PropertyRow(
                    stringResource(R.string.fm_props_flags),
                    buildString {
                        append(stringResource(R.string.fm_props_readable))
                        append(" · ")
                        append(stringResource(R.string.fm_props_writable))
                        append(" · ")
                        append(
                            if (entry.canDelete) {
                                stringResource(R.string.fm_props_deletable)
                            } else {
                                stringResource(R.string.fm_props_not_deletable)
                            }
                        )
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fm_action_close)) }
        }
    )
}

/** 属性对话框中的一行 */
@Composable
private fun PropertyRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * 搜索对话框。
 */
@Composable
fun SearchDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fm_dialog_search)) },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text(stringResource(R.string.fm_hint_search)) }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(query.trim()) },
                enabled = query.isNotBlank()
            ) { Text(stringResource(R.string.fm_action_search)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fm_action_cancel)) }
        }
    )
}

/**
 * 移动到其他目录对话框。
 */
@Composable
fun MoveToDialog(
    entry: FmEntry,
    onDismiss: () -> Unit,
    onPickTree: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fm_dialog_move_to)) },
        text = { Text(stringResource(R.string.fm_dialog_move_to_message, entry.name)) },
        confirmButton = {
            TextButton(onClick = onPickTree) { Text(stringResource(R.string.fm_action_choose_folder)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fm_action_cancel)) }
        }
    )
}

/**
 * 排序与显示选项。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortSheet(
    state: BrowserUiState,
    onDismiss: () -> Unit,
    onSetSortField: (SortField) -> Unit,
    onToggleDirection: () -> Unit,
    onToggleFoldersFirst: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleGrid: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.fm_sort_title),
                style = MaterialTheme.typography.titleMedium
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.sort.field == SortField.NAME,
                    onClick = { onSetSortField(SortField.NAME) },
                    label = { Text(stringResource(R.string.fm_sort_by_name)) }
                )
                FilterChip(
                    selected = state.sort.field == SortField.SIZE,
                    onClick = { onSetSortField(SortField.SIZE) },
                    label = { Text(stringResource(R.string.fm_sort_by_size)) }
                )
                FilterChip(
                    selected = state.sort.field == SortField.MODIFIED,
                    onClick = { onSetSortField(SortField.MODIFIED) },
                    label = { Text(stringResource(R.string.fm_sort_by_modified)) }
                )
            }

            SwitchRow(
                label = stringResource(R.string.fm_sort_ascending),
                checked = state.sort.ascending,
                onCheckedChange = { onToggleDirection() }
            )
            SwitchRow(
                label = stringResource(R.string.fm_sort_folders_first),
                checked = state.sort.foldersFirst,
                onCheckedChange = { onToggleFoldersFirst() }
            )
            SwitchRow(
                label = stringResource(R.string.fm_show_hidden),
                checked = state.showHidden,
                onCheckedChange = { onToggleHidden() }
            )
            SwitchRow(
                label = stringResource(R.string.fm_grid_mode),
                checked = state.gridMode,
                onCheckedChange = { onToggleGrid() }
            )
        }
    }
}

/** 带开关的一行 */
@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
