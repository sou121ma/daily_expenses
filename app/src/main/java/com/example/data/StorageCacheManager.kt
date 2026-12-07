package com.example.data

import android.content.Context
import java.io.File

data class StorageInfo(
    val tempFilesBytes: Long = 0L,
    val cacheFilesBytes: Long = 0L,
    val tempFileCount: Int = 0,
    val cacheFileCount: Int = 0
) {
    val totalClearableBytes: Long
        get() = tempFilesBytes + cacheFilesBytes
}

data class ClearStorageResult(
    val clearedBytes: Long,
    val deletedFiles: Int,
    val failedFiles: Int,
    val remaining: StorageInfo
)

object StorageCacheManager {

    private const val EXPORTS_TEMP_DIR = "exports"
    private const val GENERIC_TEMP_DIR = "temp"

    /**
     * Measures actual temporary files and application cache directories.
     * Never inspects or counts permanent Room SQLite database files or permanent
     * YourExpenses monthly CSV files stored in context.filesDir.
     */
    fun calculateStorage(context: Context): StorageInfo {
        val tempRoots = tempDirectories(context)
        val tempCanonicalPaths = tempRoots.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }.toSet()

        var tempBytes = 0L
        var tempCount = 0
        for (dir in tempRoots) {
            val stats = measureDirectory(dir, excludedCanonicalDirs = emptySet())
            tempBytes += stats.bytes
            tempCount += stats.fileCount
        }

        // Also count loose *.tmp files inside cache directories
        val cacheRoots = cacheDirectories(context)
        var cacheBytes = 0L
        var cacheCount = 0
        for (root in cacheRoots) {
            val stats = measureCacheRoot(root, tempCanonicalPaths)
            tempBytes += stats.tempBytes
            tempCount += stats.tempCount
            cacheBytes += stats.cacheBytes
            cacheCount += stats.cacheCount
        }

        return StorageInfo(
            tempFilesBytes = tempBytes,
            cacheFilesBytes = cacheBytes,
            tempFileCount = tempCount,
            cacheFileCount = cacheCount
        )
    }

    /**
     * Deletes only safe-to-remove temporary files and application cache files.
     * Never touches databases, shared preferences, filesDir/YourExpenses CSVs, or SAF user backups.
     */
    fun clearTempAndCache(context: Context): ClearStorageResult {
        var clearedBytes = 0L
        var deletedFiles = 0
        var failedFiles = 0

        val roots = buildList {
            addAll(tempDirectories(context))
            addAll(cacheDirectories(context))
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        for (root in roots) {
            if (!root.exists()) continue
            val children = root.listFiles() ?: continue
            for (child in children) {
                val res = deleteRecursively(child)
                clearedBytes += res.deletedBytes
                deletedFiles += res.deletedFiles
                failedFiles += res.failedFiles
            }
        }

        val remaining = calculateStorage(context)
        return ClearStorageResult(
            clearedBytes = clearedBytes,
            deletedFiles = deletedFiles,
            failedFiles = failedFiles,
            remaining = remaining
        )
    }

    private fun tempDirectories(context: Context): List<File> = buildList {
        add(File(context.cacheDir, EXPORTS_TEMP_DIR))
        add(File(context.cacheDir, GENERIC_TEMP_DIR))
        context.externalCacheDir?.let { ext ->
            add(File(ext, EXPORTS_TEMP_DIR))
            add(File(ext, GENERIC_TEMP_DIR))
        }
    }

    private fun cacheDirectories(context: Context): List<File> = buildList {
        add(context.cacheDir)
        add(context.codeCacheDir)
        context.externalCacheDir?.let { add(it) }
    }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

    private data class DirStats(val bytes: Long, val fileCount: Int)
    private data class CacheSplitStats(
        val tempBytes: Long,
        val tempCount: Int,
        val cacheBytes: Long,
        val cacheCount: Int
    )
    private data class DeleteStats(val deletedBytes: Long, val deletedFiles: Int, val failedFiles: Int)

    private fun measureDirectory(dir: File, excludedCanonicalDirs: Set<String>): DirStats {
        if (!dir.exists()) return DirStats(0L, 0)
        val canonical = runCatching { dir.canonicalPath }.getOrNull()
        if (canonical != null && canonical in excludedCanonicalDirs) {
            return DirStats(0L, 0)
        }
        if (dir.isFile) return DirStats(dir.length().coerceAtLeast(0L), 1)
        val children = dir.listFiles() ?: return DirStats(0L, 0)
        var bytes = 0L
        var count = 0
        for (child in children) {
            val childStats = measureDirectory(child, excludedCanonicalDirs)
            bytes += childStats.bytes
            count += childStats.fileCount
        }
        return DirStats(bytes, count)
    }

    private fun measureCacheRoot(root: File, tempCanonicalDirs: Set<String>): CacheSplitStats {
        if (!root.exists()) return CacheSplitStats(0L, 0, 0L, 0)
        val children = root.listFiles() ?: return CacheSplitStats(0L, 0, 0L, 0)
        var tempBytes = 0L
        var tempCount = 0
        var cacheBytes = 0L
        var cacheCount = 0

        for (child in children) {
            val canonical = runCatching { child.canonicalPath }.getOrNull()
            if (canonical != null && canonical in tempCanonicalDirs) {
                continue // Already counted in tempDirectories
            }
            if (child.isFile) {
                val len = child.length().coerceAtLeast(0L)
                if (child.name.endsWith(".tmp", ignoreCase = true) || child.name.endsWith(".temp", ignoreCase = true)) {
                    tempBytes += len
                    tempCount++
                } else {
                    cacheBytes += len
                    cacheCount++
                }
            } else if (child.isDirectory) {
                val sub = measureCacheRoot(child, tempCanonicalDirs)
                tempBytes += sub.tempBytes
                tempCount += sub.tempCount
                cacheBytes += sub.cacheBytes
                cacheCount += sub.cacheCount
            }
        }
        return CacheSplitStats(tempBytes, tempCount, cacheBytes, cacheCount)
    }

    private fun deleteRecursively(file: File): DeleteStats {
        if (!file.exists()) return DeleteStats(0L, 0, 0)
        if (file.isDirectory) {
            var bytes = 0L
            var deleted = 0
            var failed = 0
            val children = file.listFiles()
            if (children != null) {
                for (child in children) {
                    val res = deleteRecursively(child)
                    bytes += res.deletedBytes
                    deleted += res.deletedFiles
                    failed += res.failedFiles
                }
            }
            // Attempt to remove now-empty subdirectory (ignore if system recreated something inside)
            runCatching { file.delete() }
            return DeleteStats(bytes, deleted, failed)
        } else {
            val len = file.length().coerceAtLeast(0L)
            val ok = runCatching { file.delete() }.getOrDefault(false)
            return if (ok) {
                DeleteStats(len, 1, 0)
            } else {
                DeleteStats(0L, 0, 1)
            }
        }
    }
}
