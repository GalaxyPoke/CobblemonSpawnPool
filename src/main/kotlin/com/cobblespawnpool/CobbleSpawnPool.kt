package com.cobblespawnpool

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.database.DatabaseManager
import com.cobblespawnpool.listener.SpawnEventListener
import com.cobblespawnpool.manager.SpawnPoolManager
import com.cobblespawnpool.manager.VaultManager
import com.cobblespawnpool.hook.PlaceholderHook
import taboolib.common.platform.Plugin
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning
import taboolib.common.platform.function.submit

object CobbleSpawnPool : Plugin() {

    var isReady = false
        private set

    override fun onEnable() {
        try {
            println("[CobbleSpawnPool] onEnable 开始执行...")
            Settings.load()
            info("配置文件加载完成")

            DatabaseManager.initialize()
            info("数据库初始化完成 (${Settings.databaseType})")

            SpawnPoolManager.initialize()
            info("刷新池管理器初始化完成")

            VaultManager.initialize()
            PlaceholderHook.initialize()

            startCleanupTask()

            isReady = true
            info("CobbleSpawnPool v1.0.0 已成功启用!")
            println("[CobbleSpawnPool] 插件已启用, 将延迟注册Cobblemon事件...")

            // 延迟注册 - 等待Cobblemon完全初始化
            submit(delay = 100L) {
                println("[CobbleSpawnPool] 延迟任务触发, 开始注册Cobblemon事件监听器...")
                SpawnEventListener.register()
                println("[CobbleSpawnPool] 事件监听器注册流程完成")
            }

            // 定期状态报告
            submit(delay = 200L, period = 600L) {
                val count = SpawnPoolManager.getActiveCount()
                println("[CobbleSpawnPool][STATUS] 当前追踪宝可梦数量: $count | registered=${SpawnEventListener.isRegistered()}")
            }
        } catch (e: Exception) {
            warning("CobbleSpawnPool 启用失败: ${e.message}")
            println("[CobbleSpawnPool] 启用失败: ${e.message}")
            e.printStackTrace()
        }
    }

    override fun onDisable() {
        isReady = false
        SpawnEventListener.unregister()
        SpawnPoolManager.shutdown()
        DatabaseManager.shutdown()
        info("CobbleSpawnPool 已禁用")
    }

    fun reload() {
        Settings.load()
        DatabaseManager.shutdown()
        DatabaseManager.initialize()
        SpawnPoolManager.clear()
        info("CobbleSpawnPool 配置已重载")
    }

    private fun startCleanupTask() {
        val interval = Settings.cleanupInterval * 20L
        submit(delay = interval, period = interval, async = true) {
            if (isReady) {
                SpawnPoolManager.cleanup()
            }
        }
    }
}
