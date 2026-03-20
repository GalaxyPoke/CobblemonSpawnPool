package com.cobblespawnpool.listener

import com.cobblespawnpool.manager.SpawnPoolManager
import org.bukkit.event.entity.EntityRemoveEvent
import taboolib.common.platform.event.SubscribeEvent

object EntityListener {

    @SubscribeEvent
    fun onEntityRemove(event: EntityRemoveEvent) {
        val uuid = event.entity.uniqueId
        SpawnPoolManager.getSpawn(uuid) ?: return
        val reason = when (event.cause.name) {
            "DEATH" -> "death"
            "DESPAWN" -> "despawn"
            "DISCARD" -> "discard"
            else -> "unknown"
        }
        SpawnPoolManager.removeSpawn(uuid, reason)
    }
}
