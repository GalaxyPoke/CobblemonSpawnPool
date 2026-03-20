package com.cobblespawnpool.gui

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.battle.BattleHandler
import com.cobblespawnpool.model.SpawnEntry
import com.cobblespawnpool.util.PokemonTranslator
import com.cobblespawnpool.util.colored
import com.cobblespawnpool.util.format
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 宝可梦详情页 GUI - 显示 IV/EV/招式等完整信息
 */
object DetailGUI {

    private val openDetails = ConcurrentHashMap<UUID, SpawnEntry>()

    fun open(player: Player, entry: SpawnEntry) {
        val inventory = buildInventory(player, entry)
        openDetails[player.uniqueId] = entry
        player.openInventory(inventory)
    }

    fun isDetailGUI(player: Player): Boolean {
        return openDetails.containsKey(player.uniqueId)
    }

    fun handleClick(player: Player, slot: Int) {
        val entry = openDetails[player.uniqueId] ?: return

        when (slot) {
            // 返回按钮 (左下角)
            45 -> {
                openDetails.remove(player.uniqueId)
                SpawnPoolGUI.open(player)
            }
            // 对战按钮 (右下角)
            53 -> {
                openDetails.remove(player.uniqueId)
                player.closeInventory()
                BattleHandler.initBattle(player, entry)
            }
        }
    }

    fun onClose(player: Player) {
        openDetails.remove(player.uniqueId)
    }

    private fun buildInventory(player: Player, entry: SpawnEntry): Inventory {
        val title = "&6&l✦ ${entry.speciesTranslated} &7详情".colored()
        val inventory = Bukkit.createInventory(null, 54, title)

        // 填充边框
        val border = createBorderItem()
        for (i in 0..8) inventory.setItem(i, border)
        for (i in 45..53) inventory.setItem(i, border)
        for (i in listOf(9, 18, 27, 36, 17, 26, 35, 44)) inventory.setItem(i, border)

        // 宝可梦模型 (中上) - 仅显示名字、等级、位置、距离
        val pokemonItem = SpawnPoolGUI.createCobblemonItemPublic(entry)
            ?: ItemStack(Material.PLAYER_HEAD)
        val pokemonMeta = pokemonItem.itemMeta
        if (pokemonMeta != null) {
            pokemonMeta.setDisplayName("&f&l${entry.speciesTranslated}".colored())
            val basicLore = mutableListOf<String>()
            basicLore.add("&7等级: &e${entry.level}".colored())
            basicLore.add("".colored())
            basicLore.add("&7世界: &f${formatWorldName(entry.worldName)}".colored())
            basicLore.add("&7坐标: &f${entry.x.toInt()}, ${entry.y.toInt()}, ${entry.z.toInt()}".colored())
            val distance = entry.distanceTo(
                player.location.x, player.location.y, player.location.z, player.world.name
            )
            val distStr = if (distance == Double.MAX_VALUE) "其他世界" else "${distance.format()}格"
            basicLore.add("&7距离: &f$distStr".colored())
            basicLore.add("&7刷新时间: &f${formatTimeAgo(entry.spawnTime)}".colored())
            if (entry.isShiny) basicLore.add("&6✦ 闪光宝可梦!".colored())
            if (entry.isLegendary) basicLore.add("&5✦ 传说宝可梦!".colored())
            pokemonMeta.lore = basicLore
            pokemonItem.itemMeta = pokemonMeta
        }
        inventory.setItem(4, pokemonItem)

        // IV 面板 (左侧)
        inventory.setItem(19, createStatItem(
            "&b&lIV 个体值", entry.ivs, 31, "&b"
        ))

        // 基本信息面板 (右侧 - 替代EV)
        inventory.setItem(25, createBasicInfoItem(entry))

        // 招式面板 (中间)
        inventory.setItem(22, createMovesItem(entry.moves))

        // 返回按钮
        inventory.setItem(45, createBackItem())

        // 对战按钮
        inventory.setItem(53, createBattleItem())

        return inventory
    }

    // 每个能力值使用不同颜色
    private data class StatInfo(val key: String, val label: String, val color: String)
    private val statOrder = listOf(
        StatInfo("hp", "HP", "&c"),           // 红色
        StatInfo("attack", "攻击", "&6"),      // 橙色
        StatInfo("defence", "防御", "&e"),      // 黄色
        StatInfo("special_attack", "特攻", "&9"), // 蓝色
        StatInfo("special_defence", "特防", "&2"), // 绿色
        StatInfo("speed", "速度", "&d")         // 粉色
    )

    private fun createStatItem(title: String, stats: Map<String, Int>, maxVal: Int, titleColor: String): ItemStack {
        val item = ItemStack(Material.PAPER)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(title.colored())

        val lore = mutableListOf<String>()
        lore.add("".colored())

        if (stats.isEmpty()) {
            lore.add("&7暂无数据".colored())
        } else {
            for (info in statOrder) {
                val value = stats[info.key] ?: stats.entries.firstOrNull {
                    it.key.replace("_", "").equals(info.key.replace("_", ""), ignoreCase = true)
                }?.value
                if (value != null) {
                    val bar = createStatBar(value, maxVal)
                    lore.add("${info.color}${info.label}: &f$value  $bar".colored())
                }
            }
            // 显示未匹配到的
            val knownKeys = statOrder.map { it.key.replace("_", "").lowercase() }
            for ((key, value) in stats) {
                val normalizedKey = key.replace("_", "").lowercase()
                if (!knownKeys.contains(normalizedKey)) {
                    lore.add("&7$key: &f$value".colored())
                }
            }

            lore.add("".colored())
            val total = stats.values.sum()
            lore.add("&7合计: &f$total".colored())
        }

        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createStatBar(value: Int, maxVal: Int): String {
        val filled = ((value.toDouble() / maxVal) * 20).toInt().coerceIn(0, 20)
        val empty = 20 - filled
        // 四阶段颜色: 绿(>=75%) > 蓝(>=50%) > 橙(>=25%) > 红(<25%)
        val ratio = value.toDouble() / maxVal
        val color = when {
            ratio >= 0.75 -> "&a"  // 绿色
            ratio >= 0.50 -> "&b"  // 蓝色
            ratio >= 0.25 -> "&6"  // 橙色
            else -> "&c"           // 红色
        }
        return "$color${"■".repeat(filled)}&8${"□".repeat(empty)}"
    }

    private fun createMovesItem(moves: List<String>): ItemStack {
        val item = ItemStack(Material.ENCHANTED_BOOK)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&d&l招式".colored())

        val lore = mutableListOf<String>()
        lore.add("".colored())
        if (moves.isEmpty()) {
            lore.add("&7暂无招式数据".colored())
        } else {
            moves.forEachIndexed { i, move ->
                val translated = PokemonTranslator.translateMoveFromLang(move)
                lore.add("&f${i + 1}. &e$translated".colored())
            }
        }

        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createBasicInfoItem(entry: SpawnEntry): ItemStack {
        val item = ItemStack(Material.BOOK)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&e&l基本信息".colored())

        val lore = mutableListOf<String>()
        lore.add("".colored())
        lore.add("&7属性: &f${PokemonTranslator.translateTypes(entry.types)}".colored())
        lore.add("&7性格: &f${PokemonTranslator.translateNature(entry.nature)}".colored())
        lore.add("&7特性: &f${PokemonTranslator.translateAbilityFromLang(entry.ability)}".colored())
        lore.add("&7性别: &f${PokemonTranslator.translateGender(entry.gender)}".colored())
        if (entry.form.isNotBlank()) {
            lore.add("&7形态: &f${PokemonTranslator.translateForm(entry.form)}".colored())
        }
        if (entry.biome.isNotBlank() && !entry.biome.contains("Registry")) {
            lore.add("&7群系: &f${entry.biome}".colored())
        }

        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createBackItem(): ItemStack {
        val item = ItemStack(Material.ARROW)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&a&l◀ 返回列表".colored())
        meta.lore = listOf("&7点击返回宝可梦列表".colored())
        item.itemMeta = meta
        return item
    }

    private fun createBattleItem(): ItemStack {
        val item = ItemStack(Material.DIAMOND_SWORD)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&c&l⚔ 发起对战".colored())
        meta.lore = listOf("&7点击传送并发起对战".colored())
        item.itemMeta = meta
        return item
    }

    private fun createBorderItem(): ItemStack {
        val item = ItemStack(Material.GRAY_STAINED_GLASS_PANE)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(" ".colored())
        item.itemMeta = meta
        return item
    }

    private fun formatWorldName(worldName: String): String {
        val lower = worldName.lowercase().removePrefix("minecraft:")
        return when {
            lower == "world" || lower.contains("overworld") -> "主世界"
            lower == "world_nether" || lower.contains("the_nether") -> "下界"
            lower == "world_the_end" || lower.contains("the_end") -> "末地"
            else -> worldName.replace("_", " ").replaceFirstChar { it.uppercase() }
        }
    }

    private fun formatTimeAgo(time: Long): String {
        val seconds = (System.currentTimeMillis() - time) / 1000
        return when {
            seconds < 60 -> "${seconds}秒前"
            seconds < 3600 -> "${seconds / 60}分钟前"
            else -> "${seconds / 3600}小时前"
        }
    }
}
