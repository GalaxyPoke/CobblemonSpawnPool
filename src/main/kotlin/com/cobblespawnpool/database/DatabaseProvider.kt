package com.cobblespawnpool.database

import com.cobblespawnpool.model.SpawnRecord
import java.sql.Connection

interface DatabaseProvider {

    fun initialize()

    fun shutdown()

    fun getConnection(): Connection

    fun createTables()

    fun insertSpawnRecord(record: SpawnRecord): Long

    fun updateSpawnRemoval(id: Long, removedTime: Long, reason: String)

    fun getSpawnRecords(limit: Int = 100, offset: Int = 0): List<SpawnRecord>

    fun getTodaySpawnCount(): Int

    fun getTotalSpawnCount(): Int

    fun cleanOldRecords(beforeTimestamp: Long): Int
}
