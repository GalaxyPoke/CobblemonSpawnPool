package com.cobblespawnpool.model

import com.cobblespawnpool.config.Settings
import java.util.UUID

data class SpawnEntry(
    val entityUUID: UUID,
    val pokemonUUID: UUID,
    val species: String,
    val speciesTranslated: String,
    val level: Int,
    val types: List<String>,
    val ability: String,
    val nature: String,
    val isShiny: Boolean,
    val isLegendary: Boolean,
    val worldName: String,
    val x: Double,
    val y: Double,
    val z: Double,
    val spawnTime: Long = System.currentTimeMillis(),
    val gender: String = "unknown",
    val form: String = "",
    val ivs: Map<String, Int> = emptyMap(),
    val evs: Map<String, Int> = emptyMap(),
    val moves: List<String> = emptyList(),
    val biome: String = "",
    val bucket: SpawnBucket = SpawnBucket.COMMON
) {

    val isExpired: Boolean
        get() = (System.currentTimeMillis() - spawnTime) > Settings.autoRemoveAfter * 1000L

    val age: Long
        get() = System.currentTimeMillis() - spawnTime

    val ageSeconds: Int
        get() = (age / 1000).toInt()

    fun distanceTo(px: Double, py: Double, pz: Double, pWorld: String): Double {
        if (worldName != pWorld) return Double.MAX_VALUE
        val dx = x - px
        val dy = y - py
        val dz = z - pz
        return Math.sqrt(dx * dx + dy * dy + dz * dz)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SpawnEntry) return false
        return entityUUID == other.entityUUID
    }

    override fun hashCode(): Int = entityUUID.hashCode()
}

data class SpawnRecord(
    val id: Long = 0,
    val species: String,
    val level: Int,
    val isShiny: Boolean,
    val isLegendary: Boolean,
    val worldName: String,
    val x: Double,
    val y: Double,
    val z: Double,
    val spawnTime: Long,
    val removedTime: Long = 0,
    val removeReason: String = ""
)

enum class FilterMode(val displayName: String) {
    ALL("全部"),
    COMMON("普通"),
    UNCOMMON("不常见"),
    RARE("稀有"),
    ULTRA_RARE("极稀有"),
    SHINY("闪光"),
    LEGENDARY("传说");

    fun next(): FilterMode {
        val all = values()
        return all[(ordinal + 1) % all.size]
    }
}

enum class SpawnBucket(val displayName: String, val color: String) {
    COMMON("普通", "&f"),
    UNCOMMON("不常见", "&a"),
    RARE("稀有", "&9"),
    ULTRA_RARE("极稀有", "&5");

    companion object {
        fun fromString(str: String): SpawnBucket {
            return when (str.lowercase().replace("-", "_").replace(" ", "_")) {
                "common" -> COMMON
                "uncommon" -> UNCOMMON
                "rare" -> RARE
                "ultra_rare", "ultrarare" -> ULTRA_RARE
                else -> COMMON
            }
        }
    }
}

enum class SortMode(val displayName: String) {
    TIME("时间"),
    LEVEL("等级"),
    DISTANCE("距离"),
    RARITY("稀有度");

    fun next(): SortMode {
        val all = values()
        return all[(ordinal + 1) % all.size]
    }
}
