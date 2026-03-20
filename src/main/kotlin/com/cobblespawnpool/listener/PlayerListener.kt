package com.cobblespawnpool.listener

import com.cobblespawnpool.battle.BattleHandler
import org.bukkit.event.player.PlayerQuitEvent
import taboolib.common.platform.event.SubscribeEvent

object PlayerListener {

    @SubscribeEvent
    fun onPlayerQuit(event: PlayerQuitEvent) {
        BattleHandler.cancelPendingTeleport(event.player.uniqueId)
    }
}
