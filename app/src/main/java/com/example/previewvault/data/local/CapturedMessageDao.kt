package com.example.previewvault.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CapturedMessageDao {

    @Insert
    suspend fun insert(entity: CapturedMessageEntity): Long

    @Query("SELECT COUNT(*) FROM captured_messages WHERE dedupe_signature = :signature")
    suspend fun countBySignature(signature: String): Int

    @Query("SELECT MAX(captured_at_ms) FROM captured_messages WHERE dedupe_signature = :signature")
    suspend fun latestCapturedAt(signature: String): Long?

    @Query("SELECT * FROM captured_messages ORDER BY captured_at_ms DESC, id DESC LIMIT :limit")
    fun observeNewest(limit: Int): Flow<List<CapturedMessageEntity>>

    @Query("SELECT COUNT(*) FROM captured_messages")
    suspend fun count(): Int

    @Query("DELETE FROM captured_messages WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM captured_messages")
    suspend fun deleteAll(): Int

    @Query("DELETE FROM captured_messages WHERE captured_at_ms < :cutoffMs")
    suspend fun deleteCapturedBefore(cutoffMs: Long): Int

    @Query(
        "DELETE FROM captured_messages WHERE id NOT IN (" +
            "SELECT id FROM captured_messages ORDER BY captured_at_ms DESC, id DESC LIMIT :keep)",
    )
    suspend fun trimToNewest(keep: Int): Int
}
