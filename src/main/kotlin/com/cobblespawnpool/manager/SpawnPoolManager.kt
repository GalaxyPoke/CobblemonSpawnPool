package com.cobblespawnpool.manager

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.database.DatabaseManager
import com.cobblespawnpool.model.FilterMode
import com.cobblespawnpool.model.SortMode
import com.cobblespawnpool.model.SpawnBucket
import com.cobblespawnpool.model.SpawnEntry
import com.cobblespawnpool.model.SpawnRecord
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object SpawnPoolManager {

    private val activeSpawns = ConcurrentHashMap<UUID, SpawnEntry>()

    private val spawnDbIds = ConcurrentHashMap<UUID, Long>()

    private val playerFilters = ConcurrentHashMap<UUID, FilterMode>()

    private val playerRanges = ConcurrentHashMap<UUID, Int>()

    private val playerSorts = ConcurrentHashMap<UUID, SortMode>()

    private val playerSearchKeywords = ConcurrentHashMap<UUID, String>()

    fun initialize() {
        activeSpawns.clear()
        spawnDbIds.clear()
        playerFilters.clear()
        playerRanges.clear()
        playerSearchKeywords.clear()
    }

    fun shutdown() {
        activeSpawns.clear()
        spawnDbIds.clear()
        playerFilters.clear()
        playerRanges.clear()
        playerSearchKeywords.clear()
    }

    fun clear() {
        activeSpawns.clear()
        spawnDbIds.clear()
        info("刷新池已清空")
    }

    fun addSpawn(entry: SpawnEntry) {
        if (activeSpawns.size >= Settings.maxTracked) {
            removeOldest()
        }

        activeSpawns[entry.entityUUID] = entry

        if (Settings.logHistory) {
            val record = SpawnRecord(
                species = entry.species,
                level = entry.level,
                isShiny = entry.isShiny,
                isLegendary = entry.isLegendary,
                worldName = entry.worldName,
                x = entry.x,
                y = entry.y,
                z = entry.z,
                spawnTime = entry.spawnTime
            )
            DatabaseManager.insertSpawnRecordAsync(record).thenAccept { id ->
                if (id > 0) {
                    spawnDbIds[entry.entityUUID] = id
                }
            }
        }
    }

    fun removeSpawn(entityUUID: UUID, reason: String = "despawn") {
        activeSpawns.remove(entityUUID)

        val dbId = spawnDbIds.remove(entityUUID)
        if (dbId != null && Settings.logHistory) {
            DatabaseManager.updateSpawnRemovalAsync(dbId, reason)
        }
    }

    fun getSpawn(entityUUID: UUID): SpawnEntry? {
        return activeSpawns[entityUUID]
    }

    fun getAllSpawns(): List<SpawnEntry> {
        return activeSpawns.values.toList()
            .sortedByDescending { it.spawnTime }
    }

    fun getFilteredSpawns(
        filter: FilterMode,
        playerX: Double = 0.0,
        playerY: Double = 0.0,
        playerZ: Double = 0.0,
        playerWorld: String = "",
        playerUUID: UUID? = null
    ): List<SpawnEntry> {
        val range = if (playerUUID != null) getPlayerRange(playerUUID).toDouble() else Settings.rangeDefault.toDouble()
        val sortMode = if (playerUUID != null) getPlayerSort(playerUUID) else SortMode.TIME
        val all = getAllSpawns()

        val rangeFiltered = all.filter {
            it.distanceTo(playerX, playerY, playerZ, playerWorld) <= range
        }

        val typeFiltered = when (filter) {
            FilterMode.ALL -> rangeFiltered
            FilterMode.COMMON -> rangeFiltered.filter { it.bucket == SpawnBucket.COMMON }
            FilterMode.UNCOMMON -> rangeFiltered.filter { it.bucket == SpawnBucket.UNCOMMON }
            FilterMode.RARE -> rangeFiltered.filter { it.bucket == SpawnBucket.RARE }
            FilterMode.ULTRA_RARE -> rangeFiltered.filter { it.bucket == SpawnBucket.ULTRA_RARE }
            FilterMode.SHINY -> rangeFiltered.filter { it.isShiny }
            FilterMode.LEGENDARY -> rangeFiltered.filter { it.isLegendary }
        }

        // 搜索关键词过滤
        val searchKeyword = if (playerUUID != null) getPlayerSearch(playerUUID) else null
        val searchFiltered = if (!searchKeyword.isNullOrBlank()) {
            val kw = searchKeyword.lowercase()
            typeFiltered.filter {
                it.speciesTranslated.lowercase().contains(kw) ||
                it.species.lowercase().contains(kw)
            }
        } else {
            typeFiltered
        }

        return when (sortMode) {
            SortMode.TIME -> searchFiltered.sortedByDescending { it.spawnTime }
            SortMode.LEVEL -> searchFiltered.sortedByDescending { it.level }
            SortMode.DISTANCE -> searchFiltered.sortedBy {
                it.distanceTo(playerX, playerY, playerZ, playerWorld)
            }
            SortMode.RARITY -> searchFiltered.sortedWith(
                compareByDescending<SpawnEntry> { it.bucket.ordinal }
                    .thenByDescending { it.isLegendary }
                    .thenByDescending { it.isShiny }
                    .thenByDescending { it.level }
            )
        }
    }

    fun getActiveCount(): Int = activeSpawns.size

    fun getShinyCount(): Int = activeSpawns.values.count { it.isShiny }

    fun getLegendaryCount(): Int = activeSpawns.values.count { it.isLegendary }

    fun getPlayerFilter(playerUUID: UUID): FilterMode {
        return playerFilters.getOrDefault(playerUUID, FilterMode.ALL)
    }

    fun setPlayerFilter(playerUUID: UUID, filter: FilterMode) {
        playerFilters[playerUUID] = filter
    }

    fun cyclePlayerFilter(playerUUID: UUID): FilterMode {
        val current = getPlayerFilter(playerUUID)
        val next = current.next()
        playerFilters[playerUUID] = next
        return next
    }

    fun resetPlayerFilter(playerUUID: UUID) {
        playerFilters.remove(playerUUID)
    }

    fun getPlayerRange(playerUUID: UUID): Int {
        return playerRanges.getOrDefault(playerUUID, Settings.rangeDefault)
    }

    fun setPlayerRange(playerUUID: UUID, range: Int) {
        playerRanges[playerUUID] = range.coerceIn(Settings.rangeMin, Settings.rangeMax)
    }

    fun expandPlayerRange(playerUUID: UUID): Int {
        val current = getPlayerRange(playerUUID)
        val newRange = (current + Settings.rangeStep).coerceAtMost(Settings.rangeMax)
        playerRanges[playerUUID] = newRange
        return newRange
    }

    fun shrinkPlayerRange(playerUUID: UUID): Int {
        val current = getPlayerRange(playerUUID)
        val newRange = (current - Settings.rangeStep).coerceAtLeast(Settings.rangeMin)
        playerRanges[playerUUID] = newRange
        return newRange
    }

    fun getPlayerSort(playerUUID: UUID): SortMode {
        return playerSorts.getOrDefault(playerUUID, SortMode.TIME)
    }

    fun cyclePlayerSort(playerUUID: UUID): SortMode {
        val current = getPlayerSort(playerUUID)
        val next = current.next()
        playerSorts[playerUUID] = next
        return next
    }

    fun getPlayerSearch(playerUUID: UUID): String? {
        return playerSearchKeywords[playerUUID]
    }

    fun setPlayerSearch(playerUUID: UUID, keyword: String?) {
        if (keyword.isNullOrBlank()) {
            playerSearchKeywords.remove(playerUUID)
        } else {
            playerSearchKeywords[playerUUID] = keyword.trim()
        }
    }

    fun clearPlayerSearch(playerUUID: UUID) {
        playerSearchKeywords.remove(playerUUID)
    }

    fun cleanup() {
        val now = System.currentTimeMillis()
        val maxAge = Settings.autoRemoveAfter * 1000L
        val toRemove = mutableListOf<UUID>()

        activeSpawns.forEach { (uuid, entry) ->
            if (now - entry.spawnTime > maxAge) {
                toRemove.add(uuid)
            }
        }

        toRemove.forEach { uuid ->
            removeSpawn(uuid, "timeout")
        }

        if (toRemove.isNotEmpty()) {
            info("清理了 ${toRemove.size} 条超时刷新记录")
        }

        // 检查实体是否还在世界中存活
        cleanupDespawned()

        val oneWeekAgo = now - 7 * 24 * 60 * 60 * 1000L
        DatabaseManager.cleanOldRecordsAsync(oneWeekAgo)
    }

    /**
     * 检查追踪的宝可梦是否还在世界中存在，不存在则移除
     */
    private fun cleanupDespawned() {
        val pokemonEntityClass = try {
            Class.forName("com.cobblemon.mod.common.entity.pokemon.PokemonEntity")
        } catch (_: Exception) { return }

        val toRemove = mutableListOf<UUID>()

        activeSpawns.forEach { (uuid, entry) ->
            var found = false

            // 方式1: UUID 精确匹配
            for (world in org.bukkit.Bukkit.getWorlds()) {
                for (entity in world.entities) {
                    if (entity.uniqueId == uuid) {
                        found = true
                        break
                    }
                }
                if (found) break
            }

            // 方式2: pokemonUUID 匹配
            if (!found && entry.pokemonUUID != null) {
                for (world in org.bukkit.Bukkit.getWorlds()) {
                    for (entity in world.entities) {
                        try {
                            val handleMethod = entity.javaClass.getMethod("getHandle")
                            val nmsEntity = handleMethod.invoke(entity)
                            if (!pokemonEntityClass.isInstance(nmsEntity)) continue
                            val pokemon = nmsEntity.javaClass.getMethod("getPokemon").invoke(nmsEntity)
                            val pUuid = pokemon?.javaClass?.getMethod("getUuid")?.invoke(pokemon) as? UUID
                            if (pUuid == entry.pokemonUUID) {
                                found = true
                                break
                            }
                        } catch (_: Exception) { }
                    }
                    if (found) break
                }
            }

            // 方式3: 种类+位置范围搜索 (128格内)
            if (!found) {
                val speciesName = entry.species.substringAfter(":")
                val targetWorld = org.bukkit.Bukkit.getWorld(entry.worldName)
                if (targetWorld != null) {
                    val spawnLoc = org.bukkit.Location(targetWorld, entry.x, entry.y, entry.z)
                    for (entity in targetWorld.entities) {
                        try {
                            val handleMethod = entity.javaClass.getMethod("getHandle")
                            val nmsEntity = handleMethod.invoke(entity)
                            if (!pokemonEntityClass.isInstance(nmsEntity)) continue
                            val pokemon = nmsEntity.javaClass.getMethod("getPokemon").invoke(nmsEntity)
                            val species = pokemon?.javaClass?.getMethod("getSpecies")?.invoke(pokemon)
                            val name = species?.javaClass?.getMethod("getName")?.invoke(species)?.toString() ?: ""
                            if (name.equals(speciesName, ignoreCase = true)) {
                                val dist = entity.location.distance(spawnLoc)
                                if (dist < 128.0) {
                                    found = true
                                    break
                                }
                            }
                        } catch (_: Exception) { }
                    }
                }
            }

            if (!found) {
                toRemove.add(uuid)
            }
        }

        toRemove.forEach { uuid ->
            removeSpawn(uuid, "despawn")
        }

        if (toRemove.isNotEmpty()) {
            info("清理了 ${toRemove.size} 条已消失的宝可梦")
        }
    }

    private fun removeOldest() {
        val oldest = activeSpawns.values.minByOrNull { it.spawnTime }
        if (oldest != null) {
            removeSpawn(oldest.entityUUID, "overflow")
        }
    }
}
