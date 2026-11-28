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

import android.net.Uri

/**
 * 按名称递归搜索。
 */
class SearchEngine(private val store: DocumentStore) {

    /**
     * 在 [rootUri] 下递归查找名称包含 [query] 的条目。
     *
     * @param maxDepth 递归深度上限，防止循环引用导致无限递归
     * @param limit 结果数量上限
     */
    fun search(
        rootUri: Uri,
        treeUri: Uri?,
        query: String,
        maxDepth: Int = DEFAULT_MAX_DEPTH,
        limit: Int = DEFAULT_LIMIT
    ): List<FmEntry> {
        val keyword = query.trim().lowercase()
        if (keyword.isEmpty()) return emptyList()

        val results = mutableListOf<FmEntry>()
        val visited = mutableSetOf<String>()

        fun walk(dirUri: Uri, depth: Int) {
            if (depth > maxDepth || results.size >= limit) return
            if (!visited.add(dirUri.toString())) return

            val children = store.list(dirUri, treeUri)
            for (child in children) {
                if (results.size >= limit) return
                if (child.name.lowercase().contains(keyword)) {
                    results += child.copy(parentUri = dirUri)
                }
                if (child.isDirectory) {
                    walk(child.uri, depth + 1)
                }
            }
        }

        walk(rootUri, 0)
        return results
    }

    private companion object {
        const val DEFAULT_MAX_DEPTH = 8
        const val DEFAULT_LIMIT = 500
    }
}
