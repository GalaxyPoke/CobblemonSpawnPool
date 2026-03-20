package com.cobblespawnpool.manager

import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning

object VaultManager {

    private var economy: Economy? = null
    private var initialized = false

    fun initialize() {
        if (initialized) return
        try {
            if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
                info("[VaultManager] Vault 未安装, 经济功能禁用")
                return
            }
            val rsp = Bukkit.getServicesManager().getRegistration(Economy::class.java)
            if (rsp != null) {
                economy = rsp.provider
                info("[VaultManager] Vault 经济系统已连接: ${economy?.name}")
            } else {
                warning("[VaultManager] Vault 已安装但未找到经济提供者")
            }
        } catch (e: Exception) {
            warning("[VaultManager] Vault 初始化失败: ${e.message}")
        }
        initialized = true
    }

    fun isEnabled(): Boolean = economy != null

    fun getBalance(player: Player): Double {
        return economy?.getBalance(player) ?: 0.0
    }

    fun withdraw(player: Player, amount: Double): Boolean {
        val eco = economy ?: return false
        if (amount <= 0) return true
        val result = eco.withdrawPlayer(player, amount)
        return result.transactionSuccess()
    }

    fun deposit(player: Player, amount: Double): Boolean {
        val eco = economy ?: return false
        if (amount <= 0) return true
        val result = eco.depositPlayer(player, amount)
        return result.transactionSuccess()
    }

    fun formatMoney(amount: Double): String {
        return economy?.format(amount) ?: "%.2f".format(amount)
    }
}
