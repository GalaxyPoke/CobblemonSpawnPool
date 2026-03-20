package com.cobblespawnpool.gui

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.manager.SpawnPoolManager
import com.cobblespawnpool.manager.VaultManager
import com.cobblespawnpool.model.FilterMode
import com.cobblespawnpool.model.SortMode
import com.cobblespawnpool.util.colored
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 个人管理页面 GUI - 整合范围调整、排序、筛选等设置
 */
object SettingsGUI {

    const val TITLE_KEY = "个人设置"
    private val openPlayers = ConcurrentHashMap<UUID, Boolean>()

    fun open(player: Player) {
        val inventory = buildInventory(player)
        openPlayers[player.uniqueId] = true
        player.openInventory(inventory)
    }

    fun isSettingsGUI(player: Player): Boolean {
        return openPlayers.containsKey(player.uniqueId)
    }

    fun onClose(player: Player) {
        openPlayers.remove(player.uniqueId)
    }

    fun handleClick(player: Player, slot: Int) {
        when (slot) {
            // 筛选模式 (slot 11)
            11 -> {
                val newFilter = SpawnPoolManager.cyclePlayerFilter(player.uniqueId)
                player.sendMessage("&7筛选模式已切换为: ${getFilterColor(newFilter)}${newFilter.displayName}".colored())
                open(player) // 刷新
            }
            // 排序模式 (slot 15)
            15 -> {
                val newSort = SpawnPoolManager.cyclePlayerSort(player.uniqueId)
                player.sendMessage("&7排序已切换为: &e${newSort.displayName}".colored())
                open(player)
            }
            // 缩小范围 (slot 29)
            29 -> {
                val currentRange = SpawnPoolManager.getPlayerRange(player.uniqueId)
                if (currentRange <= Settings.rangeMin) {
                    player.sendMessage("&c已达最小检测范围 (${Settings.rangeMin}格)".colored())
                    return
                }
                val newRange = SpawnPoolManager.shrinkPlayerRange(player.uniqueId)
                if (Settings.rangeShrinkRefund && Settings.rangeExpandCost > 0 && VaultManager.isEnabled()) {
                    VaultManager.deposit(player, Settings.rangeExpandCost)
                    player.sendMessage("&a检测范围已缩小到 &e${newRange}格 &7(+${VaultManager.formatMoney(Settings.rangeExpandCost)})".colored())
                } else {
                    player.sendMessage("&a检测范围已缩小到 &e${newRange}格".colored())
                }
                open(player)
            }
            // 范围信息 (slot 31) - 无操作
            31 -> { }
            // 扩大范围 (slot 33)
            33 -> {
                val currentRange = SpawnPoolManager.getPlayerRange(player.uniqueId)
                if (currentRange >= Settings.rangeMax) {
                    player.sendMessage("&c已达最大检测范围 (${Settings.rangeMax}格)".colored())
                    return
                }
                val cost = Settings.rangeExpandCost
                if (cost > 0 && VaultManager.isEnabled()) {
                    if (VaultManager.getBalance(player) < cost) {
                        player.sendMessage("&c余额不足! 扩大范围需要 ${VaultManager.formatMoney(cost)}".colored())
                        return
                    }
                    if (!VaultManager.withdraw(player, cost)) {
                        player.sendMessage("&c扣费失败!".colored())
                        return
                    }
                    val newRange = SpawnPoolManager.expandPlayerRange(player.uniqueId)
                    player.sendMessage("&a检测范围已扩大到 &e${newRange}格 &7(-${VaultManager.formatMoney(cost)})".colored())
                } else {
                    val newRange = SpawnPoolManager.expandPlayerRange(player.uniqueId)
                    player.sendMessage("&a检测范围已扩大到 &e${newRange}格".colored())
                }
                open(player)
            }
            // 刷新历史 (slot 22)
            22 -> {
                openPlayers.remove(player.uniqueId)
                HistoryGUI.open(player)
            }
            // 返回按钮 (slot 49)
            49 -> {
                openPlayers.remove(player.uniqueId)
                SpawnPoolGUI.open(player)
            }
        }
    }

    private fun buildInventory(player: Player): Inventory {
        val title = "&6&l✦ $TITLE_KEY ✦".colored()
        val inventory = Bukkit.createInventory(null, 54, title)

        val border = createBorder()
        // 填充边框
        for (i in 0..8) inventory.setItem(i, border)
        for (i in 45..53) inventory.setItem(i, border)
        for (i in listOf(9, 18, 27, 36, 17, 26, 35, 44)) inventory.setItem(i, border)

        val uuid = player.uniqueId
        val filter = SpawnPoolManager.getPlayerFilter(uuid)
        val sort = SpawnPoolManager.getPlayerSort(uuid)
        val range = SpawnPoolManager.getPlayerRange(uuid)

        // === 第一行: 筛选 + 排序 ===
        // 标题
        inventory.setItem(4, createTitleItem(player))

        // 筛选 (slot 11)
        inventory.setItem(11, createFilterItem(filter))

        // 排序 (slot 15)
        inventory.setItem(15, createSortItem(sort))

        // === 第二行: 刷新历史 ===
        inventory.setItem(22, createHistoryItem())

        // === 第三行: 范围调整 ===
        // 缩小 (slot 29)
        inventory.setItem(29, createShrinkItem(range))

        // 范围显示 (slot 31)
        inventory.setItem(31, createRangeInfoItem(range))

        // 扩大 (slot 33)
        inventory.setItem(33, createExpandItem(range))

        // === 底部: 返回 ===
        inventory.setItem(49, createBackItem())

        return inventory
    }

    private fun createTitleItem(player: Player): ItemStack {
        val item = ItemStack(Material.PLAYER_HEAD)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&e&l${player.name} &7的设置".colored())
        val range = SpawnPoolManager.getPlayerRange(player.uniqueId)
        val filter = SpawnPoolManager.getPlayerFilter(player.uniqueId)
        val sort = SpawnPoolManager.getPlayerSort(player.uniqueId)
        val filterName = filter.displayName
        meta.lore = listOf(
            "".colored(),
            "&7检测范围: &e${range}格".colored(),
            "&7筛选模式: &e$filterName".colored(),
            "&7排序方式: &e${sort.displayName}".colored(),
            "".colored(),
            "&7在下方调整你的个人设置".colored()
        )
        item.itemMeta = meta
        return item
    }

    private fun getFilterColor(filter: FilterMode): String {
        return when (filter) {
            FilterMode.ALL -> "&f"
            FilterMode.COMMON -> "&f"
            FilterMode.UNCOMMON -> "&a"
            FilterMode.RARE -> "&9"
            FilterMode.ULTRA_RARE -> "&5"
            FilterMode.SHINY -> "&e"
            FilterMode.LEGENDARY -> "&d"
        }
    }

    private fun createFilterItem(filter: FilterMode): ItemStack {
        val item = ItemStack(Material.HOPPER)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&d&l⚙ 筛选模式".colored())
        val lore = mutableListOf<String>()
        lore.add("".colored())
        FilterMode.values().forEach { mode ->
            val color = getFilterColor(mode)
            val prefix = if (mode == filter) "&a▶ " else "&7  "
            lore.add("$prefix$color${mode.displayName}".colored())
        }
        lore.add("".colored())
        lore.add("&e点击切换筛选模式".colored())
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createSortItem(sort: SortMode): ItemStack {
        val item = ItemStack(Material.COMPARATOR)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&6&l⇅ 排序方式".colored())
        val lore = mutableListOf<String>()
        lore.add("".colored())
        SortMode.values().forEach { mode ->
            val prefix = if (mode == sort) "&a▶ " else "&7  "
            lore.add("$prefix${mode.displayName}".colored())
        }
        lore.add("".colored())
        lore.add("&e点击切换排序方式".colored())
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createShrinkItem(currentRange: Int): ItemStack {
        val item = ItemStack(Material.RED_STAINED_GLASS_PANE)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&c&l◀ 缩小范围".colored())
        val lore = mutableListOf<String>()
        lore.add("&7当前: &e${currentRange}格".colored())
        lore.add("&7每次 -${Settings.rangeStep}格".colored())
        if (Settings.rangeShrinkRefund && Settings.rangeExpandCost > 0 && VaultManager.isEnabled()) {
            lore.add("&7退还: &a${VaultManager.formatMoney(Settings.rangeExpandCost)}".colored())
        }
        lore.add("".colored())
        if (currentRange <= Settings.rangeMin) {
            lore.add("&c已达最小范围!".colored())
        } else {
            lore.add("&e点击缩小".colored())
        }
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createRangeInfoItem(range: Int): ItemStack {
        val item = ItemStack(Material.SPYGLASS)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&e&l🔭 检测范围".colored())
        meta.lore = listOf(
            "".colored(),
            "&7当前范围: &f${range}格".colored(),
            "&7最小: &f${Settings.rangeMin}格".colored(),
            "&7最大: &f${Settings.rangeMax}格".colored(),
            "".colored(),
            "&7使用左右按钮调整范围".colored()
        )
        item.itemMeta = meta
        return item
    }

    private fun createExpandItem(currentRange: Int): ItemStack {
        val item = ItemStack(Material.LIME_STAINED_GLASS_PANE)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&a&l扩大范围 ▶".colored())
        val lore = mutableListOf<String>()
        lore.add("&7当前: &e${currentRange}格".colored())
        lore.add("&7每次 +${Settings.rangeStep}格".colored())
        if (Settings.rangeExpandCost > 0 && VaultManager.isEnabled()) {
            lore.add("&7花费: &6${VaultManager.formatMoney(Settings.rangeExpandCost)}".colored())
        }
        lore.add("".colored())
        if (currentRange >= Settings.rangeMax) {
            lore.add("&c已达最大范围!".colored())
        } else {
            lore.add("&e点击扩大".colored())
        }
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createHistoryItem(): ItemStack {
        val item = ItemStack(Material.BOOK)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&6&l📜 刷新历史".colored())
        meta.lore = listOf(
            "".colored(),
            "&7查看最近的刷新记录".colored(),
            "&7包括已消失的宝可梦".colored(),
            "".colored(),
            "&e点击查看".colored()
        )
        item.itemMeta = meta
        return item
    }

    private fun createBackItem(): ItemStack {
        val item = ItemStack(Material.ARROW)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&a&l◀ 返回刷新池".colored())
        meta.lore = listOf("&7点击返回宝可梦列表".colored())
        item.itemMeta = meta
        return item
    }

    private fun createBorder(): ItemStack {
        val item = ItemStack(Material.GRAY_STAINED_GLASS_PANE)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(" ".colored())
        item.itemMeta = meta
        return item
    }
}
