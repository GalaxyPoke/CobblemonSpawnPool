package com.cobblespawnpool.database

import com.cobblespawnpool.model.SpawnRecord
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.sql.Connection
import java.sql.Statement

class MySQLProvider(
    private val host: String,
    private val port: Int,
    private val database: String,
    private val username: String,
    private val password: String,
    private val poolSize: Int = 10,
    private val minIdle: Int = 2,
    private val maxLifetime: Long = 1800000
) : DatabaseProvider {

    private lateinit var dataSource: HikariDataSource

    override fun initialize() {
        val config = HikariConfig().apply {
            jdbcUrl = "jdbc:mysql://$host:$port/$database?useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8&autoReconnect=true"
            this.username = this@MySQLProvider.username
            this.password = this@MySQLProvider.password
            maximumPoolSize = poolSize
            minimumIdle = minIdle
            this.maxLifetime = this@MySQLProvider.maxLifetime
            connectionTimeout = 10000
            poolName = "CobbleSpawnPool-MySQL"

            addDataSourceProperty("cachePrepStmts", "true")
            addDataSourceProperty("prepStmtCacheSize", "250")
            addDataSourceProperty("prepStmtCacheSqlLimit", "2048")
            addDataSourceProperty("useServerPrepStmts", "true")
        }
        dataSource = HikariDataSource(config)
        createTables()
    }

    override fun shutdown() {
        if (::dataSource.isInitialized && !dataSource.isClosed) {
            dataSource.close()
        }
    }

    override fun getConnection(): Connection {
        return dataSource.connection
    }

    override fun createTables() {
        getConnection().use { conn ->
            val stmt = conn.createStatement()
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS spawn_records (
                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                    species VARCHAR(64) NOT NULL,
                    level INT NOT NULL,
                    is_shiny TINYINT NOT NULL DEFAULT 0,
                    is_legendary TINYINT NOT NULL DEFAULT 0,
                    world_name VARCHAR(128) NOT NULL,
                    x DOUBLE NOT NULL,
                    y DOUBLE NOT NULL,
                    z DOUBLE NOT NULL,
                    spawn_time BIGINT NOT NULL,
                    removed_time BIGINT NOT NULL DEFAULT 0,
                    remove_reason VARCHAR(64) NOT NULL DEFAULT '',
                    INDEX idx_spawn_time (spawn_time),
                    INDEX idx_species (species)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """.trimIndent())
            stmt.close()
        }
    }

    override fun insertSpawnRecord(record: SpawnRecord): Long {
        getConnection().use { conn ->
            val sql = """
                INSERT INTO spawn_records (species, level, is_shiny, is_legendary, world_name, x, y, z, spawn_time)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
            val pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)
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
        getConnection().use { conn ->
            val sql = "UPDATE spawn_records SET removed_time = ?, remove_reason = ? WHERE id = ?"
            val pstmt = conn.prepareStatement(sql)
            pstmt.setLong(1, removedTime)
            pstmt.setString(2, reason)
            pstmt.setLong(3, id)
            pstmt.executeUpdate()
            pstmt.close()
        }
    }

    override fun getSpawnRecords(limit: Int, offset: Int): List<SpawnRecord> {
        getConnection().use { conn ->
            val sql = "SELECT * FROM spawn_records ORDER BY spawn_time DESC LIMIT ? OFFSET ?"
            val pstmt = conn.prepareStatement(sql)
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
        getConnection().use { conn ->
            val todayStart = java.time.LocalDate.now()
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            val sql = "SELECT COUNT(*) FROM spawn_records WHERE spawn_time >= ?"
            val pstmt = conn.prepareStatement(sql)
            pstmt.setLong(1, todayStart)
            val rs = pstmt.executeQuery()
            val count = if (rs.next()) rs.getInt(1) else 0
            pstmt.close()
            return count
        }
    }

    override fun getTotalSpawnCount(): Int {
        getConnection().use { conn ->
            val sql = "SELECT COUNT(*) FROM spawn_records"
            val stmt = conn.createStatement()
            val rs = stmt.executeQuery(sql)
            val count = if (rs.next()) rs.getInt(1) else 0
            stmt.close()
            return count
        }
    }

    override fun cleanOldRecords(beforeTimestamp: Long): Int {
        getConnection().use { conn ->
            val sql = "DELETE FROM spawn_records WHERE spawn_time < ? AND removed_time > 0"
            val pstmt = conn.prepareStatement(sql)
            pstmt.setLong(1, beforeTimestamp)
            val count = pstmt.executeUpdate()
            pstmt.close()
            return count
        }
    }
}
