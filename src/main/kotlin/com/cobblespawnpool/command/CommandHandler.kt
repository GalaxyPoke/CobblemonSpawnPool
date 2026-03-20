package com.cobblespawnpool.command

import com.cobblespawnpool.CobbleSpawnPool
import com.cobblespawnpool.database.DatabaseManager
import com.cobblespawnpool.gui.SpawnPoolGUI
import com.cobblespawnpool.manager.SpawnPoolManager
import com.cobblespawnpool.util.colored
import com.cobblespawnpool.util.format
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import taboolib.common.platform.command.CommandBody
import taboolib.common.platform.command.CommandHeader
import taboolib.common.platform.command.mainCommand
import taboolib.common.platform.command.subCommand

@CommandHeader(
    name = "spawnpool",
    aliases = ["sp", "cobblespawnpool"],
    permission = "cobblespawnpool.use",
    description = "宝可梦刷新池主命令"
)
object CommandHandler {

    @CommandBody
    val main = mainCommand {
        execute<CommandSender> { sender, _, _ ->
            if (sender is Player) {
                SpawnPoolGUI.open(sender)
            } else {
                sendHelp(sender)
            }
        }
    }

    @CommandBody(permission = "cobblespawnpool.use")
    val help = subCommand {
        execute<CommandSender> { sender, _, _ ->
            sendHelp(sender)
        }
    }

    @CommandBody(permission = "cobblespawnpool.use")
    val list = subCommand {
        execute<Player> { sender, _, _ ->
            val spawns = SpawnPoolManager.getAllSpawns()
            if (spawns.isEmpty()) {
                sender.sendMessage("&7当前没有可用的野生宝可梦".colored())
                return@execute
            }

            sender.sendMessage("&6&l===== 宝可梦刷新池 =====".colored())
            sender.sendMessage("&7共 &f${spawns.size} &7只野生宝可梦".colored())
            sender.sendMessage("".colored())

            val display = spawns.take(20)
            for ((index, entry) in display.withIndex()) {
                val shinyTag = if (entry.isShiny) " &6✦闪光" else ""
                val legendaryTag = if (entry.isLegendary) " &5✦传说" else ""
                val distance = entry.distanceTo(
                    sender.location.x, sender.location.y, sender.location.z, sender.world.name
                )
                val distanceStr = if (distance == Double.MAX_VALUE) "其他世界" else "${distance.format()}m"

                sender.sendMessage(
                    "&e${index + 1}. &f${entry.speciesTranslated} &7Lv.${entry.level}$shinyTag$legendaryTag &8- &7${distanceStr}".colored()
                )
            }

            if (spawns.size > 20) {
                sender.sendMessage("&7... 还有 ${spawns.size - 20} 只, 使用 &e/sp &7打开GUI查看全部".colored())
            }
            sender.sendMessage("&6&l========================".colored())
        }
    }

    @CommandBody(permission = "cobblespawnpool.admin")
    val reload = subCommand {
        execute<CommandSender> { sender, _, _ ->
            try {
                CobbleSpawnPool.reload()
                sender.sendMessage("&a配置文件已成功重载!".colored())
            } catch (e: Exception) {
                sender.sendMessage("&c配置文件重载失败: ${e.message}".colored())
            }
        }
    }

    @CommandBody(permission = "cobblespawnpool.admin")
    val clear = subCommand {
        execute<CommandSender> { sender, _, _ ->
            SpawnPoolManager.clear()
            sender.sendMessage("&a已清空所有刷新追踪记录!".colored())
        }
    }

    @CommandBody(permission = "cobblespawnpool.use")
    val stats = subCommand {
        execute<CommandSender> { sender, _, _ ->
            val count = SpawnPoolManager.getActiveCount()
            val shiny = SpawnPoolManager.getShinyCount()
            val legendary = SpawnPoolManager.getLegendaryCount()
            val todayTotal = DatabaseManager.getTodaySpawnCount()

            sender.sendMessage("&6&l===== 刷新池统计 =====".colored())
            sender.sendMessage("&7当前追踪: &f$count".colored())
            sender.sendMessage("&7闪光数量: &e$shiny".colored())
            sender.sendMessage("&7传说数量: &d$legendary".colored())
            sender.sendMessage("&7今日总刷新: &f$todayTotal".colored())
            sender.sendMessage("&6&l======================".colored())
        }
    }

    private fun sendHelp(sender: CommandSender) {
        sender.sendMessage("&6&l======= 宝可梦刷新池 =======".colored())
        sender.sendMessage("&e/spawnpool &7- 打开刷新池界面".colored())
        sender.sendMessage("&e/spawnpool list &7- 在聊天栏查看刷新列表".colored())
        sender.sendMessage("&e/spawnpool stats &7- 查看统计信息".colored())
        sender.sendMessage("&e/spawnpool reload &7- 重载配置文件".colored())
        sender.sendMessage("&e/spawnpool clear &7- 清空刷新池追踪".colored())
        sender.sendMessage("&e/spawnpool help &7- 显示此帮助".colored())
        sender.sendMessage("&6&l============================".colored())
    }
}
