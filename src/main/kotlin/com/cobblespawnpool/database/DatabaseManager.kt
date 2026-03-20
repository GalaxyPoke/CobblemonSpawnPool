package com.cobblespawnpool.database

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.model.SpawnRecord
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning
import taboolib.common.platform.function.submit
import java.util.concurrent.CompletableFuture

object DatabaseManager {

    private lateinit var provider: DatabaseProvider

    fun initialize() {
        provider = when (Settings.databaseType) {
            "mysql" -> MySQLProvider(
                host = Settings.mysqlHost,
                port = Settings.mysqlPort,
                database = Settings.mysqlDatabase,
                username = Settings.mysqlUsername,
                password = Settings.mysqlPassword,
                poolSize = Settings.mysqlPoolSize,
                minIdle = Settings.mysqlMinIdle,
                maxLifetime = Settings.mysqlMaxLifetime
            )
            else -> SQLiteProvider(Settings.sqliteFile)
        }

        try {
            provider.initialize()
            info("数据库已连接 (${Settings.databaseType})")
        } catch (e: Exception) {
            warning("数据库连接失败: ${e.message}")
            throw e
        }
    }

    fun shutdown() {
        if (::provider.isInitialized) {
            provider.shutdown()
        }
    }

    fun insertSpawnRecordAsync(record: SpawnRecord): CompletableFuture<Long> {
        return CompletableFuture.supplyAsync {
            try {
                provider.insertSpawnRecord(record)
            } catch (e: Exception) {
                warning("插入刷新记录失败: ${e.message}")
                -1L
            }
        }
    }

    fun updateSpawnRemovalAsync(id: Long, reason: String) {
        submit(async = true) {
            try {
                provider.updateSpawnRemoval(id, System.currentTimeMillis(), reason)
            } catch (e: Exception) {
                warning("更新刷新移除记录失败: ${e.message}")
            }
        }
    }

    fun getSpawnRecords(limit: Int = 100, offset: Int = 0): List<SpawnRecord> {
        return try {
            provider.getSpawnRecords(limit, offset)
        } catch (e: Exception) {
            warning("获取刷新记录失败: ${e.message}")
            emptyList()
        }
    }

    fun getTodaySpawnCount(): Int {
        return try {
            provider.getTodaySpawnCount()
        } catch (e: Exception) {
            warning("获取今日刷新数量失败: ${e.message}")
            0
        }
    }

    fun getTotalSpawnCount(): Int {
        return try {
            provider.getTotalSpawnCount()
        } catch (e: Exception) {
            warning("获取总刷新数量失败: ${e.message}")
            0
        }
    }

    fun cleanOldRecordsAsync(beforeTimestamp: Long) {
        submit(async = true) {
            try {
                val count = provider.cleanOldRecords(beforeTimestamp)
                if (count > 0) {
                    info("已清理 $count 条过期刷新记录")
                }
            } catch (e: Exception) {
                warning("清理过期记录失败: ${e.message}")
            }
        }
    }
}
