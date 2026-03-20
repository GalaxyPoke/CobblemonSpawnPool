package com.cobblespawnpool.gui

import com.cobblespawnpool.database.DatabaseManager
import com.cobblespawnpool.model.SpawnRecord
import com.cobblespawnpool.util.colored
import com.cobblespawnpool.util.toTimeAgo
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object HistoryGUI {

    private val playerPages = ConcurrentHashMap<UUID, Int>()
    private const val ITEMS_PER_PAGE = 28
    private val TITLE = "&6&l📜 刷新历史".colored()

    fun open(player: Player, page: Int = 0) {
        playerPages[player.uniqueId] = page
        val inventory = buildInventory(player, page)
        player.openInventory(inventory)
    }

    fun handleClick(player: Player, slot: Int) {
        when (slot) {
            // 上一页
            47 -> {
                val currentPage = playerPages[player.uniqueId] ?: 0
                if (currentPage > 0) {
                    open(player, currentPage - 1)
                }
            }
            // 下一页
            51 -> {
                val currentPage = playerPages[player.uniqueId] ?: 0
                open(player, currentPage + 1)
            }
            // 返回主界面
            49 -> {
                SpawnPoolGUI.open(player, 0)
            }
        }
    }

    private fun buildInventory(player: Player, page: Int): Inventory {
        val inventory = Bukkit.createInventory(null, 54, TITLE)

        // 边框
        val border = createBorderItem()
        for (i in 0..8) inventory.setItem(i, border)
        for (i in 45..53) inventory.setItem(i, border)
        for (row in 1..4) {
            inventory.setItem(row * 9, border)
            inventory.setItem(row * 9 + 8, border)
        }

        // 从数据库获取历史记录
        val offset = page * ITEMS_PER_PAGE
        val records = DatabaseManager.getSpawnRecords(ITEMS_PER_PAGE + 1, offset)
        val hasNextPage = records.size > ITEMS_PER_PAGE
        val displayRecords = records.take(ITEMS_PER_PAGE)

        // 宝可梦槽位
        val slots = mutableListOf<Int>()
        for (row in 1..4) {
            for (col in 1..7) {
                slots.add(row * 9 + col)
            }
        }

        displayRecords.forEachIndexed { index, record ->
            if (index < slots.size) {
                inventory.setItem(slots[index], createRecordItem(record))
            }
        }

        // 底部导航
        inventory.setItem(47, createPrevItem(page))
        inventory.setItem(49, createBackItem())
        inventory.setItem(51, createNextItem(page, hasNextPage))

        // 标题信息
        val infoItem = ItemStack(Material.CLOCK)
        val infoMeta = infoItem.itemMeta!!
        infoMeta.setDisplayName("&e&l刷新历史".colored())
        val todayCount = DatabaseManager.getTodaySpawnCount()
        val totalCount = DatabaseManager.getTotalSpawnCount()
        infoMeta.lore = listOf(
            "".colored(),
            "&7今日刷新: &e$todayCount".colored(),
            "&7历史总数: &e$totalCount".colored(),
            "&7当前页: &e${page + 1}".colored()
        )
        infoItem.itemMeta = infoMeta
        inventory.setItem(4, infoItem)

        return inventory
    }

    private fun createRecordItem(record: SpawnRecord): ItemStack {
        val isRemoved = record.removedTime > 0
        val material = if (isRemoved) Material.GRAY_DYE else Material.LIME_DYE
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item

        val speciesName = record.species.substringAfter(":").replaceFirstChar { it.uppercase() }
        val statusColor = if (isRemoved) "&7&m" else "&a"
        val statusTag = if (isRemoved) " &8[已消失]" else " &a[存活]"
        meta.setDisplayName("$statusColor$speciesName$statusTag".colored())

        val lore = mutableListOf<String>()
        lore.add("".colored())
        lore.add("&7等级: &f${record.level}".colored())
        if (record.isShiny) lore.add("&e✦ 闪光宝可梦".colored())
        if (record.isLegendary) lore.add("&d✦ 传说宝可梦".colored())
        lore.add("".colored())

        val worldDisplay = formatWorldName(record.worldName)
        lore.add("&7世界: &f$worldDisplay".colored())
        lore.add("&7坐标: &f${record.x.toInt()}, ${record.y.toInt()}, ${record.z.toInt()}".colored())
        lore.add("".colored())
        lore.add("&7刷新时间: &f${record.spawnTime.toTimeAgo()}".colored())
        if (isRemoved) {
            lore.add("&7消失时间: &f${record.removedTime.toTimeAgo()}".colored())
            if (record.removeReason.isNotBlank()) {
                val reasonDisplay = when (record.removeReason) {
                    "timeout" -> "超时"
                    "despawn" -> "消失"
                    "overflow" -> "溢出"
                    "battle" -> "被挑战"
                    else -> record.removeReason
                }
                lore.add("&7消失原因: &f$reasonDisplay".colored())
            }
        }

        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createBorderItem(): ItemStack {
        val item = ItemStack(Material.BLACK_STAINED_GLASS_PANE)
        val meta = item.itemMeta!!
        meta.setDisplayName(" ".colored())
        item.itemMeta = meta
        return item
    }

    private fun createPrevItem(page: Int): ItemStack {
        val item = ItemStack(if (page > 0) Material.ARROW else Material.GRAY_DYE)
        val meta = item.itemMeta!!
        meta.setDisplayName(if (page > 0) "&a&l◀ 上一页".colored() else "&7&l◀ 已是第一页".colored())
        item.itemMeta = meta
        return item
    }

    private fun createNextItem(page: Int, hasNext: Boolean): ItemStack {
        val item = ItemStack(if (hasNext) Material.ARROW else Material.GRAY_DYE)
        val meta = item.itemMeta!!
        meta.setDisplayName(if (hasNext) "&a&l▶ 下一页".colored() else "&7&l▶ 已是最后一页".colored())
        item.itemMeta = meta
        return item
    }

    private fun createBackItem(): ItemStack {
        val item = ItemStack(Material.DARK_OAK_DOOR)
        val meta = item.itemMeta!!
        meta.setDisplayName("&c&l◀ 返回主界面".colored())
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
}
