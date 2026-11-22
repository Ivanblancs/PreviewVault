package com.example.previewvault.data.local

import kotlinx.coroutines.flow.Flow

/**
 * Persistence seam used by the repository so dedupe, retention and search logic can be unit-tested on
 * the JVM with an in-memory fake while production uses Room.
 */
interface CapturedMessageStore {
    suspend fun insert(entity: CapturedMessageEntity): Long
    suspend fun countBySignature(signature: String): Int
    suspend fun latestCapturedAt(signature: String): Long?
    fun observeNewest(limit: Int): Flow<List<CapturedMessageEntity>>
    suspend fun count(): Int
    suspend fun deleteById(id: Long): Int
    suspend fun deleteAll(): Int
    suspend fun deleteCapturedBefore(cutoffMs: Long): Int
    suspend fun trimToNewest(keep: Int): Int
}

class RoomCapturedMessageStore(private val dao: CapturedMessageDao) : CapturedMessageStore {
    override suspend fun insert(entity: CapturedMessageEntity): Long = dao.insert(entity)
    override suspend fun countBySignature(signature: String): Int = dao.countBySignature(signature)
    override suspend fun latestCapturedAt(signature: String): Long? = dao.latestCapturedAt(signature)
    override fun observeNewest(limit: Int): Flow<List<CapturedMessageEntity>> = dao.observeNewest(limit)
    override suspend fun count(): Int = dao.count()
    override suspend fun deleteById(id: Long): Int = dao.deleteById(id)
    override suspend fun deleteAll(): Int = dao.deleteAll()
    override suspend fun deleteCapturedBefore(cutoffMs: Long): Int = dao.deleteCapturedBefore(cutoffMs)
    override suspend fun trimToNewest(keep: Int): Int = dao.trimToNewest(keep)
}
