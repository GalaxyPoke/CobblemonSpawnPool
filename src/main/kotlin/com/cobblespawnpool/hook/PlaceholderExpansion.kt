package com.cobblespawnpool.hook

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.manager.SpawnPoolManager
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import taboolib.common.platform.function.info

object PlaceholderHook {

    private var registered = false

    fun initialize() {
        if (registered) return
        try {
            if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
                info("[PlaceholderHook] PlaceholderAPI 未安装, 占位符功能禁用")
                return
            }
            val expansion = CobbleSpawnPoolExpansion()
            expansion.register()
            registered = true
            info("[PlaceholderHook] PlaceholderAPI 占位符已注册")
        } catch (e: Exception) {
            info("[PlaceholderHook] PlaceholderAPI 初始化失败: ${e.message}")
        }
    }
}

class CobbleSpawnPoolExpansion : me.clip.placeholderapi.expansion.PlaceholderExpansion() {

    override fun getIdentifier(): String = "csp"
    override fun getAuthor(): String = "CobbleSpawnPool"
    override fun getVersion(): String = "1.0.0"
    override fun persist(): Boolean = true

    override fun onPlaceholderRequest(player: Player?, params: String): String? {
        val totalSpawns = SpawnPoolManager.getAllSpawns()

        return when (params.lowercase()) {
            "total_count" -> totalSpawns.size.toString()
            "shiny_count" -> SpawnPoolManager.getShinyCount().toString()
            "legendary_count" -> SpawnPoolManager.getLegendaryCount().toString()
            "nearby_count" -> {
                if (player == null) return "0"
                val range = SpawnPoolManager.getPlayerRange(player.uniqueId).toDouble()
                totalSpawns.count {
                    it.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name) <= range
                }.toString()
            }
            "player_range" -> {
                if (player == null) return Settings.rangeDefault.toString()
                SpawnPoolManager.getPlayerRange(player.uniqueId).toString()
            }
            "nearest_species" -> {
                if (player == null) return ""
                totalSpawns.minByOrNull {
                    it.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
                }?.speciesTranslated ?: ""
            }
            "nearest_level" -> {
                if (player == null) return ""
                totalSpawns.minByOrNull {
                    it.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
                }?.level?.toString() ?: ""
            }
            "nearest_distance" -> {
                if (player == null) return ""
                val nearest = totalSpawns.minByOrNull {
                    it.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
                }
                if (nearest == null) return ""
                val dist = nearest.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
                if (dist == Double.MAX_VALUE) "∞" else "%.0f".format(dist)
            }
            "nearest_shiny" -> {
                if (player == null) return ""
                totalSpawns.filter { it.isShiny }.minByOrNull {
                    it.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
                }?.speciesTranslated ?: "无"
            }
            "nearest_legendary" -> {
                if (player == null) return ""
                totalSpawns.filter { it.isLegendary }.minByOrNull {
                    it.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
                }?.speciesTranslated ?: "无"
            }
            else -> null
        }
    }
}
