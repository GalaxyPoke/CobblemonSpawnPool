package com.cobblespawnpool.config

import taboolib.common.platform.function.getDataFolder
import taboolib.module.configuration.Configuration
import java.io.File

object Settings {

    private lateinit var config: Configuration
    private lateinit var guiConfig: Configuration

    // === 数据库配置 ===
    var databaseType: String = "sqlite"
        private set
    var sqliteFile: String = "data.db"
        private set
    var mysqlHost: String = "localhost"
        private set
    var mysqlPort: Int = 3306
        private set
    var mysqlDatabase: String = "cobblespawnpool"
        private set
    var mysqlUsername: String = "root"
        private set
    var mysqlPassword: String = ""
        private set
    var mysqlPoolSize: Int = 10
        private set
    var mysqlMinIdle: Int = 2
        private set
    var mysqlMaxLifetime: Long = 1800000
        private set

    // === 刷新追踪配置 ===
    var maxTracked: Int = 200
        private set
    var cleanupInterval: Int = 30
        private set
    var autoRemoveAfter: Int = 600
        private set
    var logHistory: Boolean = true
        private set
    var trackShiny: Boolean = true
        private set
    var trackLegendary: Boolean = true
        private set

    // === 对战配置 ===
    var teleportToPokemon: Boolean = true
        private set
    var maxTeleportDistance: Int = 500
        private set
    var battleCooldown: Int = 10
        private set
    var teleportDelay: Int = 3
        private set
    var showTeleportTitle: Boolean = true
        private set

    // === 检测范围配置 ===
    var rangeDefault: Int = 200
        private set
    var rangeMin: Int = 50
        private set
    var rangeMax: Int = 5000
        private set
    var rangeStep: Int = 50
        private set
    var rangeExpandCost: Double = 100.0
        private set
    var rangeShrinkRefund: Boolean = false
        private set

    // === GUI配置 ===
    var guiTitle: String = "&6&l✦ 宝可梦刷新池 ✦"
        private set
    var guiRows: Int = 6
        private set
    var autoRefresh: Boolean = true
        private set
    var refreshInterval: Int = 40
        private set
    var itemsPerPage: Int = 28
        private set

    // === 黑名单/白名单 ===
    var blacklistEnabled: Boolean = false
        private set
    var blacklist: Set<String> = emptySet()
        private set
    var whitelistEnabled: Boolean = false
        private set
    var whitelist: Set<String> = emptySet()
        private set

    // === 权限配置 ===
    var permUse: String = "cobblespawnpool.use"
        private set
    var permAdmin: String = "cobblespawnpool.admin"
        private set
    var permBattle: String = "cobblespawnpool.battle"
        private set
    var permTeleport: String = "cobblespawnpool.teleport"
        private set

    // === GUI布局 ===
    var guiLayout: List<String> = emptyList()
        private set
    var guiItems: Configuration? = null
        private set

    fun load() {
        val dataFolder = getDataFolder()

        val configFile = File(dataFolder, "config.yml")
        if (!configFile.exists()) {
            configFile.parentFile.mkdirs()
            Settings::class.java.getResourceAsStream("/config.yml")?.use { input ->
                configFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        config = Configuration.loadFromFile(configFile)

        val guiFile = File(dataFolder, "gui.yml")
        if (!guiFile.exists()) {
            guiFile.parentFile.mkdirs()
            Settings::class.java.getResourceAsStream("/gui.yml")?.use { input ->
                guiFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        guiConfig = Configuration.loadFromFile(guiFile)

        loadConfig()
        loadGuiConfig()
    }

    private fun loadConfig() {
        databaseType = config.getString("database.type", "sqlite")!!.lowercase()
        sqliteFile = config.getString("database.sqlite.file", "data.db")!!
        mysqlHost = config.getString("database.mysql.host", "localhost")!!
        mysqlPort = config.getInt("database.mysql.port", 3306)
        mysqlDatabase = config.getString("database.mysql.database", "cobblespawnpool")!!
        mysqlUsername = config.getString("database.mysql.username", "root")!!
        mysqlPassword = config.getString("database.mysql.password", "")!!
        mysqlPoolSize = config.getInt("database.mysql.pool-size", 10)
        mysqlMinIdle = config.getInt("database.mysql.min-idle", 2)
        mysqlMaxLifetime = config.getLong("database.mysql.max-lifetime", 1800000)

        maxTracked = config.getInt("spawn.max-tracked", 200)
        cleanupInterval = config.getInt("spawn.cleanup-interval", 30)
        autoRemoveAfter = config.getInt("spawn.auto-remove-after", 600)
        logHistory = config.getBoolean("spawn.log-history", true)
        trackShiny = config.getBoolean("spawn.track-shiny", true)
        trackLegendary = config.getBoolean("spawn.track-legendary", true)

        teleportToPokemon = config.getBoolean("battle.teleport-to-pokemon", true)
        maxTeleportDistance = config.getInt("battle.max-teleport-distance", 500)
        battleCooldown = config.getInt("battle.cooldown", 10)
        teleportDelay = config.getInt("battle.teleport-delay", 3)
        showTeleportTitle = config.getBoolean("battle.show-teleport-title", true)

        rangeDefault = config.getInt("range.default", 200)
        rangeMin = config.getInt("range.min", 50)
        rangeMax = config.getInt("range.max", 5000)
        rangeStep = config.getInt("range.step", 50)
        rangeExpandCost = config.getDouble("range.expand-cost", 100.0)
        rangeShrinkRefund = config.getBoolean("range.shrink-refund", false)

        guiTitle = config.getString("gui.title", "&6&l✦ 宝可梦刷新池 ✦")!!
        guiRows = config.getInt("gui.rows", 6).coerceIn(1, 6)
        autoRefresh = config.getBoolean("gui.auto-refresh", true)
        refreshInterval = config.getInt("gui.refresh-interval", 40)
        itemsPerPage = config.getInt("gui.items-per-page", 28)

        blacklistEnabled = config.getBoolean("filter.blacklist.enabled", false)
        blacklist = config.getStringList("filter.blacklist.species").map { it.lowercase() }.toSet()
        whitelistEnabled = config.getBoolean("filter.whitelist.enabled", false)
        whitelist = config.getStringList("filter.whitelist.species").map { it.lowercase() }.toSet()

        permUse = config.getString("permission.use", "cobblespawnpool.use")!!
        permAdmin = config.getString("permission.admin", "cobblespawnpool.admin")!!
        permBattle = config.getString("permission.battle", "cobblespawnpool.battle")!!
        permTeleport = config.getString("permission.teleport", "cobblespawnpool.teleport")!!
    }

    private fun loadGuiConfig() {
        guiLayout = guiConfig.getStringList("layout")
        if (guiLayout.isEmpty()) {
            guiLayout = listOf(
                "BBBBBBBBB",
                "BPPPPPPPB",
                "BPPPPPPPB",
                "BPPPPPPPB",
                "BPPPPPPPB",
                "FS<IM>BCB"
            )
        }
        guiItems = guiConfig
    }

    fun getGuiString(path: String, default: String = ""): String {
        return guiConfig.getString("items.$path", default) ?: default
    }

    fun getGuiStringList(path: String): List<String> {
        return guiConfig.getStringList("items.$path")
    }
}
