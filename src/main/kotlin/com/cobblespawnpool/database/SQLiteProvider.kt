package com.cobblespawnpool.database

import com.cobblespawnpool.model.SpawnRecord
import taboolib.common.platform.function.getDataFolder
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class SQLiteProvider(private val fileName: String) : DatabaseProvider {

    private lateinit var connection: Connection
    private val lock = ReentrantLock()

    override fun initialize() {
        Class.forName("org.sqlite.JDBC")
        val dbFile = File(getDataFolder(), fileName)
        if (!dbFile.parentFile.exists()) {
            dbFile.parentFile.mkdirs()
        }
        connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        connection.autoCommit = true

        val stmt = connection.createStatement()
        stmt.execute("PRAGMA journal_mode=WAL")
        stmt.execute("PRAGMA synchronous=NORMAL")
        stmt.execute("PRAGMA cache_size=10000")
        stmt.close()

        createTables()
    }

    override fun shutdown() {
        lock.withLock {
            if (::connection.isInitialized && !connection.isClosed) {
                connection.close()
            }
        }
    }

    override fun getConnection(): Connection {
        lock.withLock {
            if (!::connection.isInitialized || connection.isClosed) {
                initialize()
            }
            return connection
        }
    }

    override fun createTables() {
        lock.withLock {
            val stmt = connection.createStatement()
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS spawn_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    species TEXT NOT NULL,
                    level INTEGER NOT NULL,
                    is_shiny INTEGER NOT NULL DEFAULT 0,
                    is_legendary INTEGER NOT NULL DEFAULT 0,
                    world_name TEXT NOT NULL,
                    x REAL NOT NULL,
                    y REAL NOT NULL,
                    z REAL NOT NULL,
                    spawn_time INTEGER NOT NULL,
                    removed_time INTEGER NOT NULL DEFAULT 0,
                    remove_reason TEXT NOT NULL DEFAULT ''
                )
            """.trimIndent())

            stmt.execute("""
                CREATE INDEX IF NOT EXISTS idx_spawn_time 
                ON spawn_records(spawn_time)
            """.trimIndent())

            stmt.execute("""
                CREATE INDEX IF NOT EXISTS idx_species 
                ON spawn_records(species)
            """.trimIndent())

            stmt.close()
        }
    }

    override fun insertSpawnRecord(record: SpawnRecord): Long {
        lock.withLock {
            val sql = """
                INSERT INTO spawn_records (species, level, is_shiny, is_legendary, world_name, x, y, z, spawn_time)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
            val pstmt = getConnection().prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)
            pstmt.setString(1, record.species)
            pstmt.setInt(2, record.level)
            pstmt.setInt(3, if (record.isShiny) 1 else 0)
            pstmt.setInt(4, if (record.isLegendary) 1 else 0)
            pstmt.setString(5, record.worldName)
            pstmt.setDouble(6, record.x)
            pstmt.setDouble(7, record.y)
            pstmt.setDouble(8, record.z)
            pstmt.setLong(9, record.spawnTime)
            pstmt.executeUpdate()

            val keys = pstmt.generatedKeys
            val id = if (keys.next()) keys.getLong(1) else -1
            pstmt.close()
            return id
        }
    }

    override fun updateSpawnRemoval(id: Long, removedTime: Long, reason: String) {
        lock.withLock {
            val sql = "UPDATE spawn_records SET removed_time = ?, remove_reason = ? WHERE id = ?"
            val pstmt = getConnection().prepareStatement(sql)
            pstmt.setLong(1, removedTime)
            pstmt.setString(2, reason)
            pstmt.setLong(3, id)
            pstmt.executeUpdate()
            pstmt.close()
        }
    }

    override fun getSpawnRecords(limit: Int, offset: Int): List<SpawnRecord> {
        lock.withLock {
            val sql = "SELECT * FROM spawn_records ORDER BY spawn_time DESC LIMIT ? OFFSET ?"
            val pstmt = getConnection().prepareStatement(sql)
            pstmt.setInt(1, limit)
            pstmt.setInt(2, offset)
            val rs = pstmt.executeQuery()
            val records = mutableListOf<SpawnRecord>()
            while (rs.next()) {
                records.add(SpawnRecord(
                    id = rs.getLong("id"),
                    species = rs.getString("species"),
                    level = rs.getInt("level"),
                    isShiny = rs.getInt("is_shiny") == 1,
                    isLegendary = rs.getInt("is_legendary") == 1,
                    worldName = rs.getString("world_name"),
                    x = rs.getDouble("x"),
                    y = rs.getDouble("y"),
                    z = rs.getDouble("z"),
                    spawnTime = rs.getLong("spawn_time"),
                    removedTime = rs.getLong("removed_time"),
                    removeReason = rs.getString("remove_reason")
                ))
            }
            pstmt.close()
            return records
        }
    }

    override fun getTodaySpawnCount(): Int {
        lock.withLock {
            val todayStart = java.time.LocalDate.now()
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            val sql = "SELECT COUNT(*) FROM spawn_records WHERE spawn_time >= ?"
            val pstmt = getConnection().prepareStatement(sql)
            pstmt.setLong(1, todayStart)
            val rs = pstmt.executeQuery()
            val count = if (rs.next()) rs.getInt(1) else 0
            pstmt.close()
            return count
        }
    }

    override fun getTotalSpawnCount(): Int {
        lock.withLock {
            val sql = "SELECT COUNT(*) FROM spawn_records"
            val stmt = getConnection().createStatement()
            val rs = stmt.executeQuery(sql)
            val count = if (rs.next()) rs.getInt(1) else 0
            stmt.close()
            return count
        }
    }

    override fun cleanOldRecords(beforeTimestamp: Long): Int {
        lock.withLock {
            val sql = "DELETE FROM spawn_records WHERE spawn_time < ? AND removed_time > 0"
            val pstmt = getConnection().prepareStatement(sql)
            pstmt.setLong(1, beforeTimestamp)
            val count = pstmt.executeUpdate()
            pstmt.close()
            return count
        }
    }
}
