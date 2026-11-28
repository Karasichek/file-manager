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
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 回收站条目 */
data class TrashItem(
    val id: String,
    val name: String,
    val originalPath: String,
    val deletedAt: Long,
    val isDirectory: Boolean,
    val size: Long,
    val mimeType: String?
)

/**
 * 应用私有回收站：删除的文件先复制到应用私有目录，保留原始位置以便还原。
 */
class TrashStore(context: Context) {

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val trashDir: File by lazy {
        File(appContext.filesDir, "trash").apply { if (!exists()) mkdirs() }
    }

    /** 列出回收站中的条目，按删除时间倒序 */
    fun list(): List<TrashItem> {
        val items = trashDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        return items.mapNotNull { dir ->
            val meta = readMeta(dir) ?: return@mapNotNull null
            TrashItem(
                id = dir.name,
                name = meta.optString(FIELD_NAME),
                originalPath = meta.optString(FIELD_PATH),
                deletedAt = meta.optLong(FIELD_DELETED_AT),
                isDirectory = meta.optBoolean(FIELD_IS_DIR),
                size = meta.optLong(FIELD_SIZE),
                mimeType = meta.optString(FIELD_MIME).takeIf { it.isNotBlank() }
            )
        }.sortedByDescending { it.deletedAt }
    }

    /**
     * 把条目放入回收站。
     *
     * @param entry 待删除条目
     * @param treeUri 条目所属的目录树
     * @param relativePath 条目父目录相对目录树根的路径，如 `Documents/sub`
     */
    fun put(
        entry: FmEntry,
        treeUri: Uri,
        relativePath: String,
        store: DocumentStore
    ): Result<TrashItem> = runCatching {
        val id = UUID.randomUUID().toString()
        val itemDir = File(trashDir, id).apply { mkdirs() }
        val payload = File(itemDir, PAYLOAD_NAME)

        if (entry.isDirectory) {
            payload.mkdirs()
            val sourceDir = store.documentOf(entry.uri, treeUri) ?: error("Not accessible")
            sourceDir.listFiles().forEach { child ->
                val childName = child.name ?: return@forEach
                copyToLocal(child.uri, treeUri, File(payload, childName), store)
            }
        } else {
            copyToLocal(entry.uri, treeUri, payload, store)
        }

        val meta = JSONObject().apply {
            put(FIELD_NAME, entry.name)
            put(FIELD_PATH, relativePath)
            put(FIELD_TREE, treeUri.toString())
            put(FIELD_DELETED_AT, System.currentTimeMillis())
            put(FIELD_IS_DIR, entry.isDirectory)
            put(FIELD_SIZE, entry.size)
            put(FIELD_MIME, entry.mimeType.orEmpty())
        }
        File(itemDir, META_NAME).writeText(meta.toString())

        if (!store.delete(entry.uri, treeUri)) {
            itemDir.deleteRecursively()
            error("Cannot delete the original file")
        }

        TrashItem(
            id = id,
            name = entry.name,
            originalPath = relativePath,
            deletedAt = meta.optLong(FIELD_DELETED_AT),
            isDirectory = entry.isDirectory,
            size = entry.size,
            mimeType = entry.mimeType
        )
    }

    /** 还原条目到原始位置 */
    fun restore(item: TrashItem, store: DocumentStore): Result<Unit> = runCatching {
        val itemDir = File(trashDir, item.id)
        val meta = readMeta(itemDir) ?: error("Trash item is broken")
        val treeUri = Uri.parse(meta.optString(FIELD_TREE))
        val relativePath = meta.optString(FIELD_PATH)

        val parentUri = resolveDirectory(treeUri, relativePath, store) ?: error("Original folder is gone")
        val payload = File(itemDir, PAYLOAD_NAME)

        if (item.isDirectory) {
            val target = store.createDirectory(parentUri, item.name, treeUri) ?: error("Cannot create folder")
            payload.listFiles().orEmpty().forEach { child ->
                copyFromLocal(child, treeUri, target, child.name, store)
            }
        } else {
            val mime = item.mimeType ?: guessMimeType(item.name)
            val target = store.createFile(parentUri, item.name, mime, treeUri) ?: error("Cannot create file")
            payload.inputStream().use { input ->
                resolver.openOutputStream(target).use { output ->
                    requireNotNull(output) { "Cannot open target stream" }
                    input.copyTo(output)
                }
            }
        }
        itemDir.deleteRecursively()
    }

    /** 彻底删除回收站条目 */
    fun purge(item: TrashItem) {
        File(trashDir, item.id).deleteRecursively()
    }

    /** 清空回收站 */
    fun clear() {
        trashDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    /** 在目录树中按相对路径逐级定位目录 */
    fun resolveDirectory(treeUri: Uri, relativePath: String, store: DocumentStore): Uri? {
        var current = treeUri
        if (relativePath.isBlank()) return current
        relativePath.split('/').filter { it.isNotBlank() }.forEach { segment ->
            current = store.findChild(current, segment, treeUri) ?: return null
        }
        return current
    }

    /** SAF → 本地文件 */
    private fun copyToLocal(
        sourceUri: Uri,
        treeUri: Uri,
        target: File,
        store: DocumentStore
    ) {
        val source = store.documentOf(sourceUri, treeUri) ?: error("Not accessible")
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles().forEach { child ->
                val childName = child.name ?: return@forEach
                copyToLocal(child.uri, treeUri, File(target, childName), store)
            }
        } else {
            target.parentFile?.mkdirs()
            resolver.openInputStream(sourceUri).use { input ->
                requireNotNull(input) { "Cannot open source stream" }
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    /** 本地文件 → SAF */
    private fun copyFromLocal(
        source: File,
        treeUri: Uri,
        targetParentUri: Uri,
        name: String,
        store: DocumentStore
    ) {
        if (source.isDirectory) {
            val target = store.createDirectory(targetParentUri, name, treeUri) ?: error("Cannot create folder")
            source.listFiles().orEmpty().forEach { child ->
                copyFromLocal(child, treeUri, target, child.name, store)
            }
        } else {
            val mime = guessMimeType(name)
            val target = store.createFile(targetParentUri, name, mime, treeUri) ?: error("Cannot create file")
            source.inputStream().use { input ->
                resolver.openOutputStream(target).use { output ->
                    requireNotNull(output) { "Cannot open target stream" }
                    input.copyTo(output)
                }
            }
        }
    }

    private fun readMeta(dir: File): JSONObject? = runCatching {
        val file = File(dir, META_NAME)
        if (!file.exists()) return null
        JSONObject(file.readText())
    }.getOrNull()

    private companion object {
        const val PAYLOAD_NAME = "payload"
        const val META_NAME = "meta.json"
        const val FIELD_NAME = "name"
        const val FIELD_PATH = "path"
        const val FIELD_TREE = "tree"
        const val FIELD_DELETED_AT = "deletedAt"
        const val FIELD_IS_DIR = "isDirectory"
        const val FIELD_SIZE = "size"
        const val FIELD_MIME = "mime"
    }
}
