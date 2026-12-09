package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING', 'PAUSED') ORDER BY createdAt DESC")
    fun observeActiveDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<DownloadEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    @Query(
        "UPDATE downloads SET status = :status, bytesDownloaded = :bytesDownloaded, " +
            "totalBytes = :totalBytes, speedBytesPerSec = :speed WHERE id = :id"
    )
    suspend fun updateProgress(
        id: String,
        status: DownloadStatus,
        bytesDownloaded: Long,
        totalBytes: Long,
        speed: Long,
    )

    @Query(
        "UPDATE downloads SET status = :status, localUri = :localUri, bytesDownloaded = :bytesDownloaded, " +
            "totalBytes = :totalBytes, speedBytesPerSec = 0, errorMessage = NULL, completedAt = :completedAt WHERE id = :id"
    )
    suspend fun markCompleted(
        id: String,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        localUri: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        completedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE downloads SET status = :status, speedBytesPerSec = 0, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: DownloadStatus,
        errorMessage: String? = null,
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status = 'COMPLETED'")
    suspend fun clearCompletedHistory()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteBookmark(url: String)
}
