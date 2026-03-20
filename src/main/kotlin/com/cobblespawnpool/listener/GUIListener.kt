package com.cobblespawnpool.listener

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.gui.DetailGUI
import com.cobblespawnpool.gui.SettingsGUI
import com.cobblespawnpool.gui.SpawnPoolGUI
import com.cobblespawnpool.util.colored
import com.cobblespawnpool.gui.HistoryGUI
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.player.AsyncPlayerChatEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.entity.Player
import taboolib.common.platform.event.SubscribeEvent

object GUIListener {

    @SubscribeEvent
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val title = event.view.title

        // 个人设置 GUI - 仅用标题判断，避免状态追踪问题
        if (title.contains(SettingsGUI.TITLE_KEY)) {
            event.isCancelled = true
            val slot = event.rawSlot
            if (slot < 0 || slot >= event.inventory.size) return
            SettingsGUI.handleClick(player, slot)
            return
        }

        // 详情页 GUI - 仅用标题判断
        if (title.contains("详情") && title.contains("✦")) {
            event.isCancelled = true
            val slot = event.rawSlot
            if (slot < 0 || slot >= event.inventory.size) return
            DetailGUI.handleClick(player, slot)
            return
        }

        // 刷新历史 GUI
        if (title.contains("刷新历史")) {
            event.isCancelled = true
            val slot = event.rawSlot
            if (slot < 0 || slot >= event.inventory.size) return
            HistoryGUI.handleClick(player, slot)
            return
        }

        // 主 GUI
        if (title != Settings.guiTitle.colored()) return

        event.isCancelled = true

        val slot = event.rawSlot
        if (slot < 0 || slot >= event.inventory.size) return

        SpawnPoolGUI.handleClick(player, slot, event.isRightClick)
    }

    @SubscribeEvent
    fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        val title = event.view.title

        // 只有关闭的是对应GUI的标题时才清理状态
        // 避免打开新GUI时旧GUI的close事件误清理新GUI的状态
        if (title.contains(SettingsGUI.TITLE_KEY)) {
            SettingsGUI.onClose(player)
        }
        if (title.contains("详情")) {
            DetailGUI.onClose(player)
        }
        if (title == Settings.guiTitle.colored()) {
            // 延迟1tick清理，避免翻页时状态被清除
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                org.bukkit.Bukkit.getPluginManager().getPlugins().firstOrNull { it.name == "CobbleSpawnPool" } 
                    ?: return,
                Runnable {
                    // 如果玩家已经不再查看主GUI了才清理
                    if (!player.isOnline) {
                        SpawnPoolGUI.close(player)
                        return@Runnable
                    }
                    val currentTitle = player.openInventory.title
                    if (currentTitle != Settings.guiTitle.colored()) {
                        SpawnPoolGUI.close(player)
                    }
                },
                1L
            )
        }
    }

    @SubscribeEvent
    fun onPlayerChat(event: AsyncPlayerChatEvent) {
        val player = event.player
        if (SpawnPoolGUI.searchPendingPlayers.contains(player.uniqueId)) {
            event.isCancelled = true
            val message = event.message.trim()
            org.bukkit.Bukkit.getScheduler().runTask(
                org.bukkit.Bukkit.getPluginManager().getPlugins().firstOrNull { it.name == "CobbleSpawnPool" }
                    ?: return,
                Runnable {
                    SpawnPoolGUI.handleSearchInput(player, message)
                }
            )
        }
    }

    @SubscribeEvent
    fun onPlayerQuit(event: PlayerQuitEvent) {
        SpawnPoolGUI.close(event.player)
        SpawnPoolGUI.searchPendingPlayers.remove(event.player.uniqueId)
        DetailGUI.onClose(event.player)
        SettingsGUI.onClose(event.player)
    }
}
