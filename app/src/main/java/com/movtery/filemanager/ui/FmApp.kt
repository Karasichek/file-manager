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

package com.movtery.filemanager.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.filemanager.data.FmEntry
import com.movtery.filemanager.ui.dialogs.DeleteConfirmDialog
import com.movtery.filemanager.ui.dialogs.MoveToDialog
import com.movtery.filemanager.ui.dialogs.NewFolderDialog
import com.movtery.filemanager.ui.dialogs.PropertiesDialog
import com.movtery.filemanager.ui.dialogs.RenameDialog
import com.movtery.filemanager.ui.dialogs.SearchDialog
import com.movtery.filemanager.ui.dialogs.SortSheet
import com.movtery.filemanager.ui.screens.BrowserScreen
import com.movtery.filemanager.ui.screens.RootsScreen
import com.movtery.filemanager.ui.screens.SearchScreen
import com.movtery.filemanager.ui.screens.TrashScreen
import com.movtery.filemanager.viewmodel.BrowserViewModel
import com.movtery.filemanager.viewmodel.FmScreen

/** 待弹出的对话框 */
sealed interface FmDialog {
    data object NewFolder : FmDialog
    data class Rename(val entry: FmEntry) : FmDialog
    data class Delete(val count: Int) : FmDialog
    data class Properties(val entry: FmEntry) : FmDialog
    data object Search : FmDialog
    data object Sort : FmDialog
    data class MoveTo(val entry: FmEntry) : FmDialog
}

/** 目录树选择器的用途 */
private enum class TreePurpose { ADD_ROOT, MOVE }

/**
 * 应用根组件：负责页面路由、对话框与全局提示。
 */
@Composable
fun FmApp(vm: BrowserViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var dialog by remember { mutableStateOf<FmDialog?>(null) }
    var treePurpose by remember { mutableStateOf<TreePurpose?>(null) }
    var movingEntry by remember { mutableStateOf<FmEntry?>(null) }

    val treePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        val flags = result.data?.flags ?: 0
        when (treePurpose) {
            TreePurpose.ADD_ROOT -> if (uri != null) vm.addRoot(uri, flags)
            TreePurpose.MOVE -> {
                val entry = movingEntry
                if (uri != null && entry != null) vm.moveTo(entry, uri)
            }
            null -> Unit
        }
        treePurpose = null
        movingEntry = null
    }

    fun launchTreePicker(purpose: TreePurpose, entry: FmEntry? = null) {
        treePurpose = purpose
        movingEntry = entry
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        treePicker.launch(intent)
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        vm.consumeMessage()
    }

    BackHandler {
        val activity = context as? Activity
        if (!vm.handleBack()) activity?.finish()
    }

    when (state.screen) {
        FmScreen.ROOTS -> RootsScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            onOpenRoot = vm::openRoot,
            onRemoveRoot = vm::removeRoot,
            onAddRoot = { launchTreePicker(TreePurpose.ADD_ROOT) }
        )

        FmScreen.BROWSER -> BrowserScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            onNavigateUp = { vm.navigateUp() },
            onOpenSegment = { vm.openSegment(it) },
            onOpenDirectory = vm::openDirectory,
            onToggleSelection = vm::toggleSelection,
            onSelectAll = vm::selectAll,
            onClearSelection = vm::clearSelection,
            onCopy = vm::copySelected,
            onCut = vm::cutSelected,
            onPaste = vm::paste,
            onDelete = { dialog = FmDialog.Delete(state.selected.size) },
            onRename = { entry -> dialog = FmDialog.Rename(entry) },
            onProperties = { entry -> dialog = FmDialog.Properties(entry) },
            onMoveTo = { entry -> dialog = FmDialog.MoveTo(entry) },
            onNewFolder = { dialog = FmDialog.NewFolder },
            onSearch = { dialog = FmDialog.Search },
            onSort = { dialog = FmDialog.Sort },
            onRefresh = vm::refresh,
            onToggleHidden = vm::toggleHidden,
            onToggleGrid = vm::toggleGridMode,
            onSetSortField = vm::setSortField,
            onToggleSortDirection = vm::toggleSortDirection,
            onToggleFoldersFirst = vm::toggleFoldersFirst,
            onOpenTrash = vm::openTrash,
            onShowRoots = vm::showRoots,
            onShare = { entry -> shareEntry(context, entry) }
        )

        FmScreen.SEARCH -> SearchScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            onBack = vm::closeSearch,
            onOpenEntry = { entry -> vm.openParentOf(entry) },
            onToggleSelection = vm::toggleSelection
        )

        FmScreen.TRASH -> TrashScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            onBack = { vm.handleBack() },
            onRestore = vm::restoreTrashItem,
            onPurge = vm::purgeTrashItem,
            onClear = vm::clearTrash
        )
    }

    when (val current = dialog) {
        FmDialog.NewFolder -> NewFolderDialog(
            onDismiss = { dialog = null },
            onConfirm = { name ->
                vm.createFolder(name)
                dialog = null
            }
        )

        is FmDialog.Rename -> RenameDialog(
            entry = current.entry,
            onDismiss = { dialog = null },
            onConfirm = { name ->
                vm.rename(current.entry, name)
                dialog = null
            }
        )

        is FmDialog.Delete -> DeleteConfirmDialog(
            count = current.count,
            onDismiss = { dialog = null },
            onConfirm = {
                vm.deleteSelected()
                dialog = null
            }
        )

        is FmDialog.Properties -> PropertiesDialog(
            entry = current.entry,
            onDismiss = { dialog = null }
        )

        FmDialog.Search -> SearchDialog(
            onDismiss = { dialog = null },
            onConfirm = { query ->
                vm.startSearch(query)
                dialog = null
            }
        )

        FmDialog.Sort -> SortSheet(
            state = state,
            onDismiss = { dialog = null },
            onSetSortField = vm::setSortField,
            onToggleDirection = vm::toggleSortDirection,
            onToggleFoldersFirst = vm::toggleFoldersFirst,
            onToggleHidden = vm::toggleHidden,
            onToggleGrid = vm::toggleGridMode
        )

        is FmDialog.MoveTo -> MoveToDialog(
            entry = current.entry,
            onDismiss = { dialog = null },
            onPickTree = {
                dialog = null
                launchTreePicker(TreePurpose.MOVE, current.entry)
            }
        )

        null -> Unit
    }
}

/** 通过系统分享菜单发送文件 */
private fun shareEntry(context: android.content.Context, entry: FmEntry) {
    if (entry.isDirectory) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = entry.mimeType ?: "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, entry.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = android.content.ClipData.newUri(context.contentResolver, entry.name, entry.uri)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, entry.name))
    }
}
