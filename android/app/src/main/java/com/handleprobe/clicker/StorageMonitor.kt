package com.handleprobe.clicker

import android.content.Context
import android.os.StatFs

data class StorageStatus(
    val availableBytes: Long,
    val totalBytes: Long,
    val isLowStorage: Boolean
)

object StorageMonitor {
    private const val LOW_STORAGE_THRESHOLD_BYTES = 50L * 1024L * 1024L // 50 MB

    fun checkInternalStorage(context: Context): StorageStatus {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            val available = stat.availableBytes
            val total = stat.totalBytes
            StorageStatus(
                availableBytes = available,
                totalBytes = total,
                isLowStorage = available < LOW_STORAGE_THRESHOLD_BYTES
            )
        }.getOrElse {
            StorageStatus(availableBytes = 0L, totalBytes = 0L, isLowStorage = false)
        }
    }
}
