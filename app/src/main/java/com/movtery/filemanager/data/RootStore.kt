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

package com.movtery.filemanager.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray
import org.json.JSONObject

/** 一个已授权访问的目录树 */
data class FmRoot(
    val treeUri: Uri,
    val displayName: String,
    val lastDirUri: Uri? = null,
    val lastPath: String = ""
)

/**
 * 管理用户授权的目录树，并持久化访问权限。
 */
class RootStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("filemanager_roots", Context.MODE_PRIVATE)
    private val resolver = appContext.contentResolver

    /** 读取全部已保存的根目录 */
    fun roots(): List<FmRoot> {
        val raw = prefs.getString(KEY_ROOTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val treeUri = Uri.parse(item.getString(FIELD_TREE))
                    val lastDir = item.optString(FIELD_LAST, "").takeIf { it.isNotBlank() }
                        ?.let { Uri.parse(it) }
                    add(
                        FmRoot(
                            treeUri = treeUri,
                            displayName = item.optString(FIELD_NAME, ""),
                            lastDirUri = lastDir,
                            lastPath = item.optString(FIELD_PATH, "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * 保存新的目录树并持久化读写权限。
     *
     * @param flags 来自 [android.app.Activity] 的授权标志
     */
    fun addRoot(treeUri: Uri, flags: Int): FmRoot? {
        val granted = takePersistablePermission(treeUri, flags)
        if (!granted) return null

        val name = queryDisplayName(treeUri) ?: treeUri.lastPathSegment.orEmpty()
        val root = FmRoot(treeUri = treeUri, displayName = name)
        val updated = roots().filterNot { it.treeUri == treeUri } + root
        persist(updated)
        return root
    }

    /** 移除根目录并释放权限 */
    fun removeRoot(treeUri: Uri) {
        runCatching {
            resolver.releasePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        persist(roots().filterNot { it.treeUri == treeUri })
    }

    /** 记录某个根目录最后浏览的位置 */
    fun updateLastDir(treeUri: Uri, dirUri: Uri?, relativePath: String = "") {
        val updated = roots().map { root ->
            if (root.treeUri == treeUri) root.copy(lastDirUri = dirUri, lastPath = relativePath) else root
        }
        persist(updated)
    }

    /** 检查是否仍然持有持久化权限 */
    fun hasPermission(treeUri: Uri): Boolean {
        return resolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isReadPermission
        }
    }

    private fun takePersistablePermission(uri: Uri, flags: Int): Boolean {
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val mask = read or write
        val persisted = resolver.persistedUriPermissions.firstOrNull { it.uri == uri }
        val takeMask = when {
            persisted != null && persisted.isWritePermission && persisted.isReadPermission -> mask
            persisted != null && persisted.isReadPermission -> read
            else -> mask and flags
        }
        if (takeMask == 0) return false
        return runCatching {
            resolver.takePersistableUriPermission(uri, takeMask)
            true
        }.getOrElse {
            // 部分提供方只允许读权限，此时退回仅读
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            }.getOrDefault(false)
        }
    }

    private fun queryDisplayName(treeUri: Uri): String? = runCatching {
        resolver.query(
            treeUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun persist(roots: List<FmRoot>) {
        val array = JSONArray()
        roots.forEach { root ->
            array.put(
                JSONObject().apply {
                    put(FIELD_TREE, root.treeUri.toString())
                    put(FIELD_NAME, root.displayName)
                    put(FIELD_LAST, root.lastDirUri?.toString().orEmpty())
                    put(FIELD_PATH, root.lastPath)
                }
            )
        }
        prefs.edit().putString(KEY_ROOTS, array.toString()).apply()
    }

    private companion object {
        const val KEY_ROOTS = "roots"
        const val FIELD_TREE = "tree"
        const val FIELD_NAME = "name"
        const val FIELD_LAST = "last"
        const val FIELD_PATH = "path"
    }
}
