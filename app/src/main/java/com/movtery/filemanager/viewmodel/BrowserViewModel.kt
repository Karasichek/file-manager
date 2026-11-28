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

package com.movtery.filemanager.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.movtery.filemanager.R
import com.movtery.filemanager.core.FilenameValidator
import com.movtery.filemanager.core.InvalidFilenameException
import com.movtery.filemanager.data.DocumentStore
import com.movtery.filemanager.data.FmEntry
import com.movtery.filemanager.data.FmRoot
import com.movtery.filemanager.data.RootStore
import com.movtery.filemanager.data.SearchEngine
import com.movtery.filemanager.data.SortConfig
import com.movtery.filemanager.data.SortField
import com.movtery.filemanager.data.TrashItem
import com.movtery.filemanager.data.TrashStore
import com.movtery.filemanager.data.sortedBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 界面分区 */
enum class FmScreen { ROOTS, BROWSER, SEARCH, TRASH }

/** 剪贴板模式 */
enum class ClipboardMode { COPY, CUT }

/** 剪贴板条目，保留来源目录以便执行移动 */
data class ClipboardEntry(
    val entry: FmEntry,
    val treeUri: Uri,
    val parentUri: Uri
)

/** 操作进度 */
data class ProgressState(
    val title: String,
    val current: Long = 0L,
    val total: Long = 0L,
    val indeterminate: Boolean = false
)

/** 界面状态 */
data class BrowserUiState(
    val screen: FmScreen = FmScreen.ROOTS,
    val roots: List<FmRoot> = emptyList(),
    val currentTree: Uri? = null,
    val currentDir: Uri? = null,
    val pathSegments: List<String> = emptyList(),
    val entries: List<FmEntry> = emptyList(),
    val selected: Set<Uri> = emptySet(),
    val sort: SortConfig = SortConfig(),
    val showHidden: Boolean = true,
    val gridMode: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<FmEntry> = emptyList(),
    val searching: Boolean = false,
    val clipboard: List<ClipboardEntry> = emptyList(),
    val clipboardMode: ClipboardMode = ClipboardMode.COPY,
    val progress: ProgressState? = null,
    val message: String? = null,
    val trashItems: List<TrashItem> = emptyList()
) {
    val selectionMode: Boolean get() = selected.isNotEmpty()
    val inSelectionMode: Boolean get() = selected.isNotEmpty()
}

/**
 * 文件管理器主状态机。
 */
class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val store = DocumentStore(application)
    private val rootStore = RootStore(application)
    private val trashStore = TrashStore(application)
    private val searchEngine = SearchEngine(store)

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState = _uiState.asStateFlow()

    private val backStack = ArrayDeque<Triple<Uri, Uri, List<String>>>()

    init {
        val roots = rootStore.roots()
        _uiState.update { it.copy(roots = roots) }
        if (roots.isNotEmpty()) {
            openRoot(roots.first())
        }
    }

    // region 根目录

    /** 添加一个授权目录树 */
    fun addRoot(treeUri: Uri, flags: Int) {
        val root = rootStore.addRoot(treeUri, flags)
        if (root == null) {
            postMessage(str(R.string.fm_error_permission))
            return
        }
        _uiState.update { it.copy(roots = rootStore.roots()) }
        openTree(treeUri, treeUri, emptyList())
    }

    /** 移除根目录 */
    fun removeRoot(treeUri: Uri) {
        rootStore.removeRoot(treeUri)
        _uiState.update { it.copy(roots = rootStore.roots()) }
        if (_uiState.value.currentTree == treeUri) {
            backStack.clear()
            _uiState.update {
                it.copy(screen = FmScreen.ROOTS, currentTree = null, currentDir = null, pathSegments = emptyList(), entries = emptyList())
            }
        }
    }

    /** 打开某个根目录（恢复到上次浏览位置） */
    fun openRoot(root: FmRoot) {
        val segments = root.lastPath.split('/').filter { it.isNotBlank() }
        val dir = root.lastDirUri ?: root.treeUri
        openTree(root.treeUri, dir, segments)
    }

    /** 返回根目录列表 */
    fun showRoots() {
        backStack.clear()
        _uiState.update {
            it.copy(screen = FmScreen.ROOTS, currentTree = null, currentDir = null, pathSegments = emptyList(), entries = emptyList(), selected = emptySet())
        }
    }

    // endregion

    // region 导航

    /** 打开子目录 */
    fun openDirectory(entry: FmEntry) {
        val tree = _uiState.value.currentTree ?: return
        openTree(tree, entry.uri, _uiState.value.pathSegments + entry.name)
    }

    /** 返回上一级 */
    fun navigateUp(): Boolean {
        val state = _uiState.value
        if (state.screen != FmScreen.BROWSER) return false
        if (state.pathSegments.isNotEmpty()) {
            val segments = state.pathSegments.dropLast(1)
            val tree = state.currentTree ?: return false
            // 逐级回到父目录
            var dir = tree
            for (segment in segments) {
                dir = store.findChild(dir, segment, tree) ?: break
            }
            openTree(tree, dir, segments)
            return true
        }
        showRoots()
        return true
    }

    /** 系统返回键处理 */
    fun handleBack(): Boolean {
        val state = _uiState.value
        return when {
            state.screen == FmScreen.TRASH -> {
                _uiState.update { it.copy(screen = FmScreen.BROWSER) }
                true
            }
            state.screen == FmScreen.SEARCH -> {
                _uiState.update { it.copy(screen = FmScreen.BROWSER, searchResults = emptyList()) }
                true
            }
            state.inSelectionMode -> {
                _uiState.update { it.copy(selected = emptySet()) }
                true
            }
            else -> navigateUp()
        }
    }

    private fun openTree(treeUri: Uri, dirUri: Uri, segments: List<String>) {
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) {
                runCatching { store.list(dirUri, treeUri) }.getOrDefault(emptyList())
            }
            rootStore.updateLastDir(treeUri, dirUri, segments.joinToString("/"))
            _uiState.update { state ->
                state.copy(
                    screen = FmScreen.BROWSER,
                    currentTree = treeUri,
                    currentDir = dirUri,
                    pathSegments = segments,
                    entries = entries.sortedBy(state.sort, state.showHidden),
                    selected = emptySet()
                )
            }
        }
    }

    /** 跳转到路径中的某一级 */
    fun openSegment(index: Int) {
        val state = _uiState.value
        val tree = state.currentTree ?: return
        val segments = state.pathSegments.take(index + 1)
        var dir = tree
        for (segment in segments) {
            dir = store.findChild(dir, segment, tree) ?: break
        }
        openTree(tree, dir, segments)
    }

    /** 打开某条目的父目录（搜索结果定位） */
    fun openParentOf(entry: FmEntry) {
        val parent = entry.parentUri ?: return
        val tree = _uiState.value.currentTree ?: return
        val segments = locatePath(tree, parent)
        openTree(tree, parent, segments)
    }

    /** 从目录树根逐级定位目标目录的路径名列表 */
    private fun locatePath(tree: Uri, target: Uri): List<String> {
        fun walk(current: Uri, acc: List<String>): List<String>? {
            val children = store.list(current, tree)
            for (child in children) {
                if (child.uri == target) return acc + child.name
                if (child.isDirectory) {
                    val found = walk(child.uri, acc + child.name)
                    if (found != null) return found
                }
            }
            return null
        }
        return walk(tree, emptyList()) ?: emptyList()
    }

    /** 刷新当前目录 */
    fun refresh() {
        val state = _uiState.value
        val tree = state.currentTree ?: return
        val dir = state.currentDir ?: return
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) {
                runCatching { store.list(dir, tree) }.getOrDefault(emptyList())
            }
            _uiState.update { it.copy(entries = entries.sortedBy(it.sort, it.showHidden)) }
        }
    }

    // endregion

    // region 选择

    fun toggleSelection(uri: Uri) {
        _uiState.update { state ->
            val selected = state.selected.toMutableSet()
            if (!selected.remove(uri)) selected.add(uri)
            state.copy(selected = selected)
        }
    }

    fun selectAll() {
        _uiState.update { state -> state.copy(selected = state.entries.map { it.uri }.toSet()) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selected = emptySet()) }
    }

    // endregion

    // region 文件操作

    /** 新建目录 */
    fun createFolder(name: String) {
        val state = _uiState.value
        val dir = state.currentDir ?: return
        val tree = state.currentTree ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    FilenameValidator.validate(name)
                    store.createDirectory(dir, name, tree)
                }
            }
            val created = result.getOrNull()
            if (created == null) {
                postMessage(result.exceptionOrNull()?.let { describeError(it) } ?: str(R.string.fm_error_create_folder))
            } else {
                refresh()
            }
        }
    }

    /** 重命名 */
    fun rename(entry: FmEntry, newName: String) {
        val tree = _uiState.value.currentTree ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    FilenameValidator.validate(newName)
                    store.rename(entry.uri, newName, tree)
                }
            }
            if (result.getOrNull() == null) {
                postMessage(result.exceptionOrNull()?.let { describeError(it) } ?: str(R.string.fm_error_rename))
            } else {
                refresh()
            }
        }
    }

    /** 删除选中项（移入回收站） */
    fun deleteSelected() {
        val state = _uiState.value
        val tree = state.currentTree ?: return
        val dir = state.currentDir ?: return
        val targets = state.entries.filter { it.uri in state.selected }
        if (targets.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(progress = ProgressState(str(R.string.fm_progress_deleting), indeterminate = true)) }
            var failed = 0
            withContext(Dispatchers.IO) {
                val relativePath = state.pathSegments.joinToString("/")
                targets.forEach { entry ->
                    val result = trashStore.put(entry, tree, relativePath, store)
                    if (result.isFailure) failed++
                }
            }
            _uiState.update { it.copy(progress = null, selected = emptySet()) }
            postMessage(
                if (failed == 0) str(R.string.fm_message_deleted, targets.size)
                else str(R.string.fm_message_deleted_partial, targets.size - failed, failed)
            )
            refresh()
        }
    }

    /** 复制选中项 */
    fun copySelected() {
        val state = _uiState.value
        val tree = state.currentTree ?: return
        val dir = state.currentDir ?: return
        val targets = state.entries.filter { it.uri in state.selected }
        if (targets.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = targets.map { entry -> ClipboardEntry(entry, tree, dir) },
                clipboardMode = ClipboardMode.COPY,
                selected = emptySet()
            )
        }
        postMessage(str(R.string.fm_message_copied, targets.size))
    }

    /** 剪切选中项 */
    fun cutSelected() {
        val state = _uiState.value
        val tree = state.currentTree ?: return
        val dir = state.currentDir ?: return
        val targets = state.entries.filter { it.uri in state.selected }
        if (targets.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = targets.map { entry -> ClipboardEntry(entry, tree, dir) },
                clipboardMode = ClipboardMode.CUT,
                selected = emptySet()
            )
        }
        postMessage(str(R.string.fm_message_cut, targets.size))
    }

    /** 粘贴到当前目录 */
    fun paste() {
        val state = _uiState.value
        val clipboard = state.clipboard
        if (clipboard.isEmpty()) return
        val targetDir = state.currentDir ?: return
        val tree = state.currentTree ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(progress = ProgressState(str(R.string.fm_progress_pasting), indeterminate = true)) }
            var succeeded = 0
            withContext(Dispatchers.IO) {
                clipboard.forEach { item ->
                    val name = uniqueName(targetDir, tree, item.entry.name)
                    val result = if (state.clipboardMode == ClipboardMode.COPY) {
                        store.copy(item.entry.uri, targetDir, name, tree) { _, _ -> }
                    } else {
                        store.move(item.entry.uri, item.parentUri, targetDir, name, tree)
                    }
                    if (result.isSuccess) succeeded++
                }
            }
            val cut = state.clipboardMode == ClipboardMode.CUT
            _uiState.update {
                it.copy(progress = null, clipboard = if (cut) emptyList() else it.clipboard)
            }
            postMessage(str(R.string.fm_message_pasted, succeeded, clipboard.size))
            refresh()
        }
    }

    /** 移动单个条目到指定目录树 */
    fun moveTo(entry: FmEntry, targetTreeUri: Uri) {
        val state = _uiState.value
        val sourceParent = state.currentDir ?: return
        val tree = state.currentTree ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(progress = ProgressState(str(R.string.fm_progress_moving), indeterminate = true)) }
            val result = withContext(Dispatchers.IO) {
                val name = uniqueName(targetTreeUri, targetTreeUri, entry.name)
                store.move(entry.uri, sourceParent, targetTreeUri, name, tree)
            }
            _uiState.update { it.copy(progress = null, selected = emptySet()) }
            postMessage(
                if (result.isSuccess) str(R.string.fm_message_moved)
                else str(R.string.fm_error_move)
            )
            refresh()
        }
    }

    /** 在目标目录中生成不冲突的文件名 */
    private fun uniqueName(targetDir: Uri, tree: Uri, name: String): String {
        val existing = store.documentOf(targetDir, tree)?.listFiles()?.mapNotNull { it.name }?.toSet().orEmpty()
        if (name !in existing) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$base ($index)$extension"
            if (candidate !in existing) return candidate
            index++
        }
    }

    // endregion

    // region 排序与显示

    fun setSortField(field: SortField) {
        _uiState.update { state ->
            val sort = state.sort.copy(field = field)
            state.copy(sort = sort, entries = state.entries.sortedBy(sort, state.showHidden))
        }
    }

    fun toggleSortDirection() {
        _uiState.update { state ->
            val sort = state.sort.copy(ascending = !state.sort.ascending)
            state.copy(sort = sort, entries = state.entries.sortedBy(sort, state.showHidden))
        }
    }

    fun toggleFoldersFirst() {
        _uiState.update { state ->
            val sort = state.sort.copy(foldersFirst = !state.sort.foldersFirst)
            state.copy(sort = sort, entries = state.entries.sortedBy(sort, state.showHidden))
        }
    }

    fun toggleHidden() {
        _uiState.update { state ->
            val showHidden = !state.showHidden
            state.copy(showHidden = showHidden, entries = state.entries.sortedBy(state.sort, showHidden))
        }
    }

    fun toggleGridMode() {
        _uiState.update { it.copy(gridMode = !it.gridMode) }
    }

    // endregion

    // region 搜索

    /** 执行按名称搜索 */
    fun startSearch(query: String) {
        val state = _uiState.value
        val dir = state.currentDir ?: return
        val tree = state.currentTree ?: return
        _uiState.update { it.copy(screen = FmScreen.SEARCH, searchQuery = query, searching = true, searchResults = emptyList()) }
        viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                runCatching { searchEngine.search(dir, tree, query) }.getOrDefault(emptyList())
            }
            _uiState.update { it.copy(searching = false, searchResults = results) }
        }
    }

    /** 清空搜索结果 */
    fun closeSearch() {
        _uiState.update { it.copy(screen = FmScreen.BROWSER, searchResults = emptyList(), searchQuery = "") }
    }

    // endregion

    // region 回收站

    fun openTrash() {
        _uiState.update { it.copy(screen = FmScreen.TRASH) }
        refreshTrash()
    }

    fun refreshTrash() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { trashStore.list() }
            _uiState.update { it.copy(trashItems = items) }
        }
    }

    fun restoreTrashItem(item: TrashItem) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { trashStore.restore(item, store) }
            postMessage(
                if (result.isSuccess) str(R.string.fm_message_restored)
                else str(R.string.fm_error_restore)
            )
            refreshTrash()
        }
    }

    fun purgeTrashItem(item: TrashItem) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { trashStore.purge(item) }
            refreshTrash()
        }
    }

    fun clearTrash() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { trashStore.clear() }
            refreshTrash()
            postMessage(str(R.string.fm_message_trash_cleared))
        }
    }

    // endregion

    // region 工具

    fun postMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun str(resId: Int, vararg args: Any): String =
        getApplication<Application>().getString(resId, *args)

    private fun describeError(error: Throwable): String = when (error) {
        is InvalidFilenameException -> str(R.string.fm_error_invalid_name)
        else -> error.message ?: str(R.string.fm_error_unknown)
    }

    // endregion
}
