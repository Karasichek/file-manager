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

/** 排序字段 */
enum class SortField { NAME, SIZE, MODIFIED }

/** 排序配置 */
data class SortConfig(
    val field: SortField = SortField.NAME,
    val ascending: Boolean = true,
    val foldersFirst: Boolean = true
)

/**
 * 按文件名排序规则整理条目。
 */
fun List<FmEntry>.sortedBy(config: SortConfig, showHidden: Boolean): List<FmEntry> {
    val visible = if (showHidden) this else filterNot { it.isHidden }
    val comparator = when (config.field) {
        SortField.NAME -> compareBy<FmEntry> { it.name.lowercase() }
        SortField.SIZE -> compareBy<FmEntry> { it.size }
        SortField.MODIFIED -> compareBy<FmEntry> { it.lastModified }
    }
    val directed = if (config.ascending) comparator else comparator.reversed()
    return visible.sortedWith(
        compareBy<FmEntry> { if (config.foldersFirst) 0 else 1 }
            .thenBy { if (config.foldersFirst && it.isDirectory) 0 else 1 }
            .then(directed)
    )
}
