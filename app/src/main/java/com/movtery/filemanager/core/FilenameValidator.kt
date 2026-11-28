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

package com.movtery.filemanager.core

/** 文件名非法时抛出 */
class InvalidFilenameException(message: String) : IllegalArgumentException(message)

/**
 * 文件名校验：禁止空名、路径分隔符、控制字符、保留名，以及首尾空格。
 */
object FilenameValidator {

    /** Android 与多数桌面系统上被保留的设备名 */
    private val RESERVED_NAMES = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    )

    const val MAX_LENGTH = 255

    /** 校验文件名，非法时抛出 [InvalidFilenameException] */
    fun validate(name: String) {
        if (name.isEmpty()) {
            throw InvalidFilenameException("Empty filename")
        }
        if (name.length > MAX_LENGTH) {
            throw InvalidFilenameException("Filename is too long")
        }
        if (name != name.trim()) {
            throw InvalidFilenameException("Leading or trailing whitespace")
        }
        if (name == "." || name == "..") {
            throw InvalidFilenameException("Reserved filename")
        }
        if (name.contains('/') || name.contains('\\')) {
            throw InvalidFilenameException("Path separators are not allowed")
        }
        if (name.any { it.isISOControl() }) {
            throw InvalidFilenameException("Control characters are not allowed")
        }
        val base = name.substringBefore('.')
        if (base.uppercase() in RESERVED_NAMES) {
            throw InvalidFilenameException("Reserved filename")
        }
    }

    /** 校验通过返回 true，否则抛出异常 */
    fun isValid(name: String): Boolean = try {
        validate(name)
        true
    } catch (_: InvalidFilenameException) {
        false
    }
}
