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
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile

/**
 * 目录/文件条目。抽象掉具体提供方，UI 层只依赖本模型。
 */
data class FmEntry(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val mimeType: String?,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canDelete: Boolean,
    val canRename: Boolean,
    /** 父目录 URI，搜索结果定位父目录时使用 */
    val parentUri: Uri? = null
) {
    val isHidden: Boolean get() = name.startsWith(".")

    /** 用于展示的类型描述 */
    fun typeLabel(): String = when {
        isDirectory -> "Folder"
        mimeType.isNullOrBlank() -> "File"
        else -> mimeType.substringAfterLast('/').uppercase()
    }
}

/** 根据扩展名推测 MIME 类型 */
fun guessMimeType(name: String): String {
    val extension = name.substringAfterLast('.', "").lowercase()
    if (extension.isEmpty()) return "application/octet-stream"
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    return mime ?: "application/octet-stream"
}

/** 将 [DocumentFile] 转换为条目模型 */
fun DocumentFile.toFmEntry(parentUri: Uri? = null): FmEntry = FmEntry(
    uri = uri,
    name = name ?: uri.lastPathSegment.orEmpty(),
    isDirectory = isDirectory,
    size = if (isDirectory) 0L else length().coerceAtLeast(0L),
    lastModified = lastModified(),
    mimeType = type,
    canRead = canRead(),
    canWrite = canWrite(),
    // DocumentFile 1.1.0 不再暴露 canDelete/canRename，这里以可写性近似判断
    canDelete = canWrite(),
    canRename = canWrite(),
    parentUri = parentUri
)

/**
 * 基于 SAF（Storage Access Framework）的文档操作门面。
 *
 * 所有操作都通过 [android.content.ContentResolver] 与 [DocumentFile] 完成，
 * 不依赖任何运行时存储权限。
 */
class DocumentStore(context: Context) {

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    /**
     * 解析为文档对象。
     *
     * 注意：树 URI 必须用 [DocumentFile.fromTreeUri] 解析，
     * 否则跨目录树移动时可能把文件写进错误的目录树。
     */
    fun documentOf(uri: Uri, treeUri: Uri? = null): DocumentFile? {
        if (treeUri != null && uri == treeUri) {
            DocumentFile.fromTreeUri(appContext, treeUri)?.let { return it }
        }
        if (android.provider.DocumentsContract.isTreeUri(uri)) {
            return DocumentFile.fromTreeUri(appContext, uri)
        }
        DocumentFile.fromSingleUri(appContext, uri)?.let { return it }
        if (treeUri != null) {
            return DocumentFile.fromTreeUri(appContext, treeUri)
        }
        return null
    }

    /** 列出目录下的全部条目 */
    fun list(dirUri: Uri, treeUri: Uri? = null): List<FmEntry> {
        val dir = documentOf(dirUri, treeUri) ?: return emptyList()
        return dir.listFiles().map { it.toFmEntry(dirUri) }
    }

    /** 读取单个条目的元数据，失败返回 null */
    fun metadata(uri: Uri, treeUri: Uri? = null): FmEntry? {
        val doc = documentOf(uri, treeUri) ?: return null
        if (!doc.exists()) return null
        return doc.toFmEntry()
    }

    /** 在目录中按名称查找子项 */
    fun findChild(parentUri: Uri, name: String, treeUri: Uri? = null): Uri? {
        val parent = documentOf(parentUri, treeUri) ?: return null
        return parent.findFile(name)?.uri
    }

    /** 创建目录 */
    fun createDirectory(parentUri: Uri, name: String, treeUri: Uri? = null): Uri? {
        val parent = documentOf(parentUri, treeUri) ?: return null
        if (!parent.canWrite()) return null
        return parent.createDirectory(name)?.uri
    }

    /** 创建空文件 */
    fun createFile(
        parentUri: Uri,
        name: String,
        mimeType: String? = null,
        treeUri: Uri? = null
    ): Uri? {
        val parent = documentOf(parentUri, treeUri) ?: return null
        if (!parent.canWrite()) return null
        val mime = mimeType ?: guessMimeType(name)
        return parent.createFile(mime, name)?.uri
    }

    /** 重命名，失败返回 null */
    fun rename(uri: Uri, newName: String, treeUri: Uri? = null): Uri? {
        val doc = documentOf(uri, treeUri) ?: return null
        if (!doc.canWrite()) return null
        return if (doc.renameTo(newName)) doc.uri else null
    }

    /** 删除条目 */
    fun delete(uri: Uri, treeUri: Uri? = null): Boolean {
        val doc = documentOf(uri, treeUri) ?: return false
        return doc.delete()
    }

    /**
     * 复制到目标目录。
     *
     * @param sourceUri 源条目
     * @param targetParentUri 目标目录
     * @param newName 目标名称，目录递归时使用子项原名
     * @param onProgress 已复制字节数与总字节数
     */
    fun copy(
        sourceUri: Uri,
        targetParentUri: Uri,
        newName: String,
        treeUri: Uri? = null,
        onProgress: (copied: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<Uri> = runCatching {
        val source = documentOf(sourceUri, treeUri) ?: error("Source is not accessible")
        val targetParent = documentOf(targetParentUri, treeUri) ?: error("Target is not accessible")
        if (!targetParent.canWrite()) error("Target is not writable")
        if (source.isDirectory && isSameOrInside(targetParentUri, sourceUri)) {
            error("Cannot copy a folder into itself")
        }

        if (source.isDirectory) {
            val newDir = targetParent.createDirectory(newName) ?: error("Cannot create directory")
            var copied = 0L
            source.listFiles().forEach { child ->
                val result = copy(
                    child.uri,
                    newDir.uri,
                    child.name ?: return@forEach,
                    treeUri,
                ) { c, t ->
                    copied += c
                    onProgress(copied, t)
                }
                result.getOrThrow()
            }
            onProgress(copied, copied)
            newDir.uri
        } else {
            val mime = source.type ?: guessMimeType(newName)
            val target = targetParent.createFile(mime, newName) ?: error("Cannot create file")
            val total = source.length().coerceAtLeast(0L)
            var copied = 0L
            resolver.openInputStream(sourceUri).use { input ->
                requireNotNull(input) { "Cannot open source stream" }
                resolver.openOutputStream(target.uri).use { output ->
                    requireNotNull(output) { "Cannot open target stream" }
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress(copied, total)
                    }
                    output.flush()
                }
            }
            target.uri
        }
    }

    /**
     * 移动条目。
     *
     * 优先使用提供方的原生移动（[android.provider.DocumentsContract.moveDocument]），
     * 不可用时退化为“复制 + 删除”。
     */
    fun move(
        sourceUri: Uri,
        sourceParentUri: Uri,
        targetParentUri: Uri,
        newName: String,
        treeUri: Uri? = null
    ): Result<Uri> {
        if (isSameOrInside(targetParentUri, sourceUri)) {
            return Result.failure(IllegalStateException("Cannot move a folder into itself"))
        }
        if (sourceParentUri == targetParentUri) {
            return rename(sourceUri, newName, treeUri)?.let { Result.success(it) }
                ?: Result.failure(IllegalStateException("Cannot rename"))
        }

        moveDocument(sourceUri, sourceParentUri, targetParentUri, newName)?.let {
            return Result.success(it)
        }

        val copyResult = copy(sourceUri, targetParentUri, newName, treeUri)
        if (copyResult.isFailure) return copyResult
        if (!delete(sourceUri, treeUri)) {
            // 复制成功但删除失败：保留源文件，避免数据丢失
            return Result.failure(IllegalStateException("Copied but cannot remove the source"))
        }
        return copyResult
    }

    /** 尝试提供方原生移动 */
    private fun moveDocument(
        sourceUri: Uri,
        sourceParentUri: Uri,
        targetParentUri: Uri,
        newName: String
    ): Uri? = try {
        if (sourceUri.authority != targetParentUri.authority) return null
        android.provider.DocumentsContract.moveDocument(
            resolver,
            sourceUri,
            sourceParentUri,
            targetParentUri
        )
    } catch (_: Throwable) {
        null
    }

    /** 判断 [child] 是否为 [parent] 本身或其子目录（同一提供方下 URI 具备层级关系） */
    private fun isSameOrInside(child: Uri, parent: Uri): Boolean {
        if (child == parent) return true
        val childText = child.toString()
        val parentText = parent.toString()
        return childText.startsWith("$parentText/")
    }

    /** 统计目录下的文件数量与总大小（用于复制预估） */
    fun measure(uri: Uri, treeUri: Uri? = null): Pair<Int, Long> {
        val doc = documentOf(uri, treeUri) ?: return 0 to 0L
        if (!doc.isDirectory) return 1 to doc.length().coerceAtLeast(0L)
        var count = 0
        var size = 0L
        for (child in doc.listFiles()) {
            val (childCount, childSize) = measure(child.uri, treeUri)
            count += childCount
            size += childSize
        }
        return count to size
    }
}
