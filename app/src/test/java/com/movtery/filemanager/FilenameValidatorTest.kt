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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilenameValidatorTest {

    @Test
    fun acceptsNormalName() {
        assertTrue(FilenameValidator.isValid("report.txt"))
        assertTrue(FilenameValidator.isValid("文件"))
        assertTrue(FilenameValidator.isValid("a b (1).tar.gz"))
    }

    @Test
    fun rejectsEmptyName() {
        assertFalse(FilenameValidator.isValid(""))
    }

    @Test
    fun rejectsPathSeparators() {
        assertFalse(FilenameValidator.isValid("a/b"))
        assertFalse(FilenameValidator.isValid("a\\b"))
    }

    @Test
    fun rejectsLeadingOrTrailingSpace() {
        assertFalse(FilenameValidator.isValid(" name"))
        assertFalse(FilenameValidator.isValid("name "))
    }

    @Test
    fun rejectsReservedNames() {
        assertFalse(FilenameValidator.isValid("CON"))
        assertFalse(FilenameValidator.isValid("nul.txt"))
    }

    @Test
    fun rejectsTooLongName() {
        assertFalse(FilenameValidator.isValid("a".repeat(FilenameValidator.MAX_LENGTH + 1)))
    }

    @Test
    fun rejectsDotNames() {
        assertFalse(FilenameValidator.isValid("."))
        assertFalse(FilenameValidator.isValid(".."))
    }
}

class FmFormatsTest {

    @Test
    fun formatsSizes() {
        assertEquals("512 B", formatFileSize(512))
        assertEquals("1.0 KB", formatFileSize(1024))
        assertEquals("1.0 MB", formatFileSize(1024L * 1024))
    }

    @Test
    fun formatsUnknownSize() {
        assertEquals("--", formatFileSize(-1))
    }
}
