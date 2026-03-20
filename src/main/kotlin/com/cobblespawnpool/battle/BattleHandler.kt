package com.cobblespawnpool.battle

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.manager.SpawnPoolManager
import com.cobblespawnpool.model.SpawnEntry
import com.cobblespawnpool.util.colored
import com.cobblespawnpool.util.format
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Player
import taboolib.common.platform.function.submit
import taboolib.common.platform.function.warning
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 对战处理器 - 通过反射调用Cobblemon和NMS API
 * 在Arclight环境下，Bukkit Player 可通过 getHandle() 获取 NMS ServerPlayer
 * Cobblemon的类在运行时由Fabric加载可用
 */
object BattleHandler {

    private val cooldowns = ConcurrentHashMap<UUID, Long>()
    private val pendingTeleports = ConcurrentHashMap<UUID, Boolean>()

    // 缓存反射类引用 (懒加载)
    private val pokemonEntityClass by lazy {
        try { Class.forName("com.cobblemon.mod.common.entity.pokemon.PokemonEntity") } catch (_: Exception) { null }
    }
    private val battleBuilderClass by lazy {
        try { Class.forName("com.cobblemon.mod.common.battles.BattleBuilder") } catch (_: Exception) { null }
    }
    private val battleRegistryClass by lazy {
        try { Class.forName("com.cobblemon.mod.common.battles.BattleRegistry") } catch (_: Exception) { null }
    }
    private val successfulBattleStartClass by lazy {
        try { Class.forName("com.cobblemon.mod.common.battles.SuccessfulBattleStart") } catch (_: Exception) { null }
    }

    fun initBattle(player: Player, entry: SpawnEntry) {
        if (!player.hasPermission(Settings.permBattle)) {
            player.sendMessage("&c你没有权限发起对战!".colored())
            return
        }
        if (!checkCooldown(player)) return
        if (!checkPlayerState(player)) return

        val nmsPlayer = getNmsPlayer(player) ?: run {
            player.sendMessage("&c无法获取服务器玩家实例!".colored())
            return
        }

        val pokemonEntity = findPokemonEntity(nmsPlayer, entry) ?: run {
            player.sendMessage("&c该宝可梦已不存在!".colored())
            SpawnPoolManager.removeSpawn(entry.entityUUID, "not_found")
            return
        }

        if (!canBattle(pokemonEntity, nmsPlayer)) {
            player.sendMessage("&c无法与该宝可梦对战!".colored())
            return
        }

        val isSameWorld = entry.worldName == player.world.name
        val distance = if (isSameWorld) {
            player.location.distance(Location(player.world, entry.x, entry.y, entry.z))
        } else {
            Double.MAX_VALUE
        }

        if (!isSameWorld) {
            player.sendMessage("&c该宝可梦在其他世界!".colored())
            return
        }

        if (Settings.maxTeleportDistance > 0 && distance > Settings.maxTeleportDistance) {
            player.sendMessage("&c该宝可梦距离太远! (距离: ${distance.format()}m)".colored())
            return
        }

        if (Settings.teleportToPokemon && distance > 5.0) {
            if (!player.hasPermission(Settings.permTeleport)) {
                player.sendMessage("&c你没有权限传送到宝可梦位置!".colored())
                return
            }
            teleportAndBattle(player, nmsPlayer, pokemonEntity, entry)
        } else {
            startBattle(player, nmsPlayer, pokemonEntity, entry)
        }
    }

    private fun teleportAndBattle(player: Player, nmsPlayer: Any, pokemonEntity: Any, entry: SpawnEntry) {
        if (pendingTeleports.containsKey(player.uniqueId)) {
            player.sendMessage("&c你已有一个传送正在进行中!".colored())
            return
        }

        val delay = Settings.teleportDelay
        if (delay <= 0) {
            doTeleportAndBattle(player, nmsPlayer, pokemonEntity, entry)
            return
        }

        pendingTeleports[player.uniqueId] = true
        player.sendMessage("&e传送中... 请等待 &f${delay} &e秒".colored())

        if (Settings.showTeleportTitle) {
            player.sendTitle("&6&l传送中".colored(), "&e前往宝可梦位置...".colored(), 10, 40, 10)
        }

        submit(delay = delay * 20L) {
            pendingTeleports.remove(player.uniqueId)
            if (!player.isOnline) return@submit

            val updatedNms = getNmsPlayer(player) ?: return@submit
            val updatedEntity = findPokemonEntity(updatedNms, entry)
            if (updatedEntity == null) {
                player.sendMessage("&c该宝可梦已消失!".colored())
                SpawnPoolManager.removeSpawn(entry.entityUUID, "despawn")
                return@submit
            }
            doTeleportAndBattle(player, updatedNms, updatedEntity, entry)
        }
    }

    private fun doTeleportAndBattle(player: Player, nmsPlayer: Any, pokemonEntity: Any, entry: SpawnEntry) {
        val targetLoc = Location(player.world, entry.x, entry.y + 1.0, entry.z, player.location.yaw, player.location.pitch)
        val safeLoc = findSafeLocation(targetLoc) ?: targetLoc
        player.teleport(safeLoc)

        submit(delay = 5L) {
            startBattle(player, nmsPlayer, pokemonEntity, entry)
        }
    }

    private fun startBattle(player: Player, nmsPlayer: Any, pokemonEntity: Any, entry: SpawnEntry) {
        println("[CobbleSpawnPool][Battle] 尝试发起对战... pokemonEntity=${pokemonEntity.javaClass.name}")

        // 方式1: offerBattle(ServerPlayer) - 模拟R键对战
        if (tryMethod(pokemonEntity, "offerBattle", nmsPlayer)) {
            player.sendMessage("&a成功发起对战!".colored())
            setCooldown(player.uniqueId)
            SpawnPoolManager.removeSpawn(entry.entityUUID, "battle")
            return
        }

        // 方式2: forceBattle(ServerPlayer)
        if (tryMethod(pokemonEntity, "forceBattle", nmsPlayer)) {
            player.sendMessage("&a成功发起对战!".colored())
            setCooldown(player.uniqueId)
            SpawnPoolManager.removeSpawn(entry.entityUUID, "battle")
            return
        }

        // 方式3: BattleBuilder.pve
        if (tryBattleBuilder(nmsPlayer, pokemonEntity)) {
            player.sendMessage("&a成功发起对战!".colored())
            setCooldown(player.uniqueId)
            SpawnPoolManager.removeSpawn(entry.entityUUID, "battle")
            return
        }

        // 方式4: 模拟玩家交互 (interact)
        if (tryInteract(pokemonEntity, nmsPlayer)) {
            player.sendMessage("&a成功发起对战!".colored())
            setCooldown(player.uniqueId)
            SpawnPoolManager.removeSpawn(entry.entityUUID, "battle")
            return
        }

        player.sendMessage("&c对战发起失败! 请尝试走到宝可梦身边手动按R键对战".colored())
    }

    /**
     * 尝试调用 pokemonEntity 上的指定方法, 自动匹配参数类型
     */
    private fun tryMethod(pokemonEntity: Any, methodName: String, nmsPlayer: Any): Boolean {
        val methods = pokemonEntity.javaClass.methods.filter { it.name == methodName }
        println("[CobbleSpawnPool][Battle] 查找方法 $methodName: ${methods.size}个")
        for (m in methods) {
            try {
                println("[CobbleSpawnPool][Battle]   $methodName(${m.parameterTypes.joinToString { it.name }})")
                if (m.parameterCount == 1) {
                    val paramType = m.parameterTypes[0]
                    if (paramType.isInstance(nmsPlayer)) {
                        val result = m.invoke(pokemonEntity, nmsPlayer)
                        println("[CobbleSpawnPool][Battle]   $methodName 调用成功, result=$result")
                        return result as? Boolean ?: true
                    }
                }
            } catch (e: Exception) {
                println("[CobbleSpawnPool][Battle]   $methodName 调用失败: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        return false
    }

    /**
     * 通过 BattleBuilder.pve 发起对战
     */
    private fun tryBattleBuilder(nmsPlayer: Any, pokemonEntity: Any): Boolean {
        try {
            val bbClass = battleBuilderClass ?: return false

            // 查找 Companion 或 INSTANCE
            val companion = try {
                bbClass.getField("Companion").get(null)
            } catch (_: Exception) {
                try { bbClass.getField("INSTANCE").get(null) } catch (_: Exception) { null }
            }

            // 查找 pve 方法 - 在 Companion 和类本身上
            val targets = listOfNotNull(companion, null) // null 代表在 bbClass 上查找静态方法
            for (target in targets) {
                val searchClass = target?.javaClass ?: bbClass
                val pveMethods = searchClass.methods.filter { it.name == "pve" }
                println("[CobbleSpawnPool][Battle] BattleBuilder.pve methods on ${searchClass.simpleName}: ${pveMethods.size}")
                for (m in pveMethods) {
                    try {
                        println("[CobbleSpawnPool][Battle]   pve(${m.parameterTypes.joinToString { it.simpleName }})")
                        when (m.parameterCount) {
                            2 -> {
                                val result = m.invoke(target, nmsPlayer, pokemonEntity)
                                val isSuccess = successfulBattleStartClass?.isInstance(result) ?: (result != null)
                                println("[CobbleSpawnPool][Battle]   pve(2) result=$result success=$isSuccess")
                                if (isSuccess) return true
                            }
                            3 -> {
                                val result = m.invoke(target, nmsPlayer, pokemonEntity, null)
                                val isSuccess = successfulBattleStartClass?.isInstance(result) ?: (result != null)
                                println("[CobbleSpawnPool][Battle]   pve(3) result=$result success=$isSuccess")
                                if (isSuccess) return true
                            }
                        }
                    } catch (e: Exception) {
                        println("[CobbleSpawnPool][Battle]   pve failed: ${e.javaClass.simpleName}: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            println("[CobbleSpawnPool][Battle] BattleBuilder failed: ${e.message}")
        }
        return false
    }

    /**
     * 模拟玩家交互
     */
    private fun tryInteract(pokemonEntity: Any, nmsPlayer: Any): Boolean {
        val interactMethods = pokemonEntity.javaClass.methods.filter {
            it.name in listOf("interact", "mobInteract", "interactAt") && it.parameterCount >= 1
        }
        println("[CobbleSpawnPool][Battle] interact methods: ${interactMethods.map { "${it.name}(${it.parameterTypes.joinToString { p -> p.simpleName }})" }}")
        for (m in interactMethods) {
            try {
                if (m.parameterCount == 1 && m.parameterTypes[0].isInstance(nmsPlayer)) {
                    val result = m.invoke(pokemonEntity, nmsPlayer)
                    println("[CobbleSpawnPool][Battle]   ${m.name} result=$result")
                    return true
                }
            } catch (e: Exception) {
                println("[CobbleSpawnPool][Battle]   ${m.name} failed: ${e.message}")
            }
        }
        return false
    }

    private fun checkCooldown(player: Player): Boolean {
        val lastBattle = cooldowns[player.uniqueId] ?: return true
        val remaining = Settings.battleCooldown - ((System.currentTimeMillis() - lastBattle) / 1000).toInt()
        if (remaining > 0) {
            player.sendMessage("&c对战冷却中! 剩余 &f${remaining} &c秒".colored())
            return false
        }
        return true
    }

    private fun setCooldown(playerUUID: UUID) {
        cooldowns[playerUUID] = System.currentTimeMillis()
    }

    private fun checkPlayerState(player: Player): Boolean {
        if (player.isDead) {
            player.sendMessage("&c你已死亡，无法对战!".colored())
            return false
        }

        val nmsPlayer = getNmsPlayer(player) ?: return false

        // 反射检查: BattleRegistry.getBattleByParticipatingPlayer(serverPlayer)
        try {
            val brClass = battleRegistryClass
            if (brClass != null) {
                val companionField = brClass.getDeclaredField("INSTANCE")
                val companion = companionField.get(null)
                val checkMethod = brClass.methods.firstOrNull { it.name == "getBattleByParticipatingPlayer" }
                if (checkMethod != null) {
                    val battle = checkMethod.invoke(companion, nmsPlayer)
                    if (battle != null) {
                        player.sendMessage("&c你已经在对战中了!".colored())
                        return false
                    }
                }
            }
        } catch (_: Exception) { }

        // 反射检查: serverPlayer.party() 是否有可用宝可梦
        try {
            val partyUtilClass = Class.forName("com.cobblemon.mod.common.util.PlayerExtensionsKt")
            val partyMethod = partyUtilClass.methods.firstOrNull { it.name == "party" }
            if (partyMethod != null) {
                val party = partyMethod.invoke(null, nmsPlayer)
                if (party != null) {
                    val iterMethod = party.javaClass.getMethod("iterator")
                    val iter = iterMethod.invoke(party) as Iterator<*>
                    var hasUsable = false
                    for (pokemon in iter) {
                        if (pokemon != null) {
                            val hpMethod = pokemon.javaClass.getMethod("getCurrentHealth")
                            val hp = hpMethod.invoke(pokemon) as? Int ?: 0
                            if (hp > 0) {
                                hasUsable = true
                                break
                            }
                        }
                    }
                    if (!hasUsable) {
                        player.sendMessage("&c你没有可用的宝可梦!".colored())
                        return false
                    }
                }
            }
        } catch (_: Exception) { }

        return true
    }

    /**
     * 通过反射获取 NMS ServerPlayer (CraftPlayer.getHandle())
     */
    private fun getNmsPlayer(player: Player): Any? {
        return try {
            val handleMethod = player.javaClass.getMethod("getHandle")
            handleMethod.invoke(player)
        } catch (e: Exception) {
            warning("获取NMS Player失败: ${e.message}")
            null
        }
    }

    /**
     * 反射调用 PokemonEntity.canBattle(ServerPlayer)
     */
    private fun canBattle(pokemonEntity: Any, nmsPlayer: Any): Boolean {
        return try {
            val method = pokemonEntity.javaClass.getMethod("canBattle", nmsPlayer.javaClass.interfaces.firstOrNull()
                ?: nmsPlayer.javaClass)
            method.invoke(pokemonEntity, nmsPlayer) as? Boolean ?: false
        } catch (_: Exception) {
            // fallback: 尝试不同的方法签名
            try {
                val methods = pokemonEntity.javaClass.methods.filter { it.name == "canBattle" }
                for (m in methods) {
                    if (m.parameterCount == 1) {
                        return m.invoke(pokemonEntity, nmsPlayer) as? Boolean ?: false
                    }
                }
                true
            } catch (_: Exception) { true }
        }
    }

    /**
     * 查找PokemonEntity - 优先UUID匹配, 备选位置+种类匹配
     */
    private fun findPokemonEntity(nmsPlayer: Any, entry: SpawnEntry): Any? {
        return try {
            val peClass = pokemonEntityClass ?: return null
            val speciesName = entry.species.substringAfter(":") // "cobblemon:ditto" -> "ditto"
            val spawnLoc = Location(
                Bukkit.getWorld(entry.worldName) ?: Bukkit.getWorlds().firstOrNull() ?: return null,
                entry.x, entry.y, entry.z
            )

            // 方式1: 精确UUID匹配
            for (world in Bukkit.getWorlds()) {
                for (entity in world.entities) {
                    if (entity.uniqueId == entry.entityUUID) {
                        val handleMethod = entity.javaClass.getMethod("getHandle")
                        val nmsEntity = handleMethod.invoke(entity)
                        if (peClass.isInstance(nmsEntity)) {
                            println("[CobbleSpawnPool][Battle] 通过UUID找到实体: ${entry.entityUUID}")
                            return nmsEntity
                        }
                    }
                }
            }

            // 方式2: pokemonUUID 匹配
            if (entry.pokemonUUID != null) {
                for (world in Bukkit.getWorlds()) {
                    for (entity in world.entities) {
                        try {
                            val handleMethod = entity.javaClass.getMethod("getHandle")
                            val nmsEntity = handleMethod.invoke(entity)
                            if (peClass.isInstance(nmsEntity)) {
                                val pokemon = nmsEntity.javaClass.getMethod("getPokemon").invoke(nmsEntity)
                                val uuid = pokemon?.javaClass?.getMethod("getUuid")?.invoke(pokemon) as? UUID
                                if (uuid == entry.pokemonUUID) {
                                    println("[CobbleSpawnPool][Battle] 通过pokemonUUID找到实体: ${entry.pokemonUUID}")
                                    return nmsEntity
                                }
                            }
                        } catch (_: Exception) { }
                    }
                }
            }

            // 方式3: 位置+种类匹配 (在刷新坐标附近搜索同种类的宝可梦)
            val world = spawnLoc.world ?: return null
            var bestEntity: Any? = null
            var bestDist = Double.MAX_VALUE

            for (entity in world.entities) {
                try {
                    val handleMethod = entity.javaClass.getMethod("getHandle")
                    val nmsEntity = handleMethod.invoke(entity)
                    if (!peClass.isInstance(nmsEntity)) continue

                    val pokemon = nmsEntity.javaClass.getMethod("getPokemon").invoke(nmsEntity) ?: continue
                    val species = pokemon.javaClass.getMethod("getSpecies").invoke(pokemon) ?: continue
                    val entitySpeciesName = try {
                        species.javaClass.getMethod("getName").invoke(species)?.toString() ?: ""
                    } catch (_: Exception) { "" }

                    if (!entitySpeciesName.equals(speciesName, ignoreCase = true)) continue

                    // 检查是否为野生宝可梦 (非玩家拥有)
                    val isWild = try {
                        val ownerMethod = nmsEntity.javaClass.methods.firstOrNull { it.name == "getOwnerUUID" }
                        ownerMethod?.invoke(nmsEntity) == null
                    } catch (_: Exception) { true }
                    if (!isWild) continue

                    val dist = entity.location.distance(spawnLoc)
                    if (dist < bestDist && dist < 128.0) {
                        bestDist = dist
                        bestEntity = nmsEntity
                    }
                } catch (_: Exception) { }
            }

            if (bestEntity != null) {
                println("[CobbleSpawnPool][Battle] 通过位置+种类匹配找到实体: $speciesName (距刷新点 ${"%.1f".format(bestDist)}格)")
                return bestEntity
            }

            // 方式4: 全世界搜索同种类的最近野生宝可梦(兜底)
            println("[CobbleSpawnPool][Battle] 方式3未找到, 尝试全世界搜索 $speciesName...")
            for (w in Bukkit.getWorlds()) {
                for (entity in w.entities) {
                    try {
                        val handleMethod = entity.javaClass.getMethod("getHandle")
                        val nmsEntity = handleMethod.invoke(entity)
                        if (!peClass.isInstance(nmsEntity)) continue

                        val pokemon = nmsEntity.javaClass.getMethod("getPokemon").invoke(nmsEntity) ?: continue
                        val species = pokemon.javaClass.getMethod("getSpecies").invoke(pokemon) ?: continue
                        val entitySpeciesName = try {
                            species.javaClass.getMethod("getName").invoke(species)?.toString() ?: ""
                        } catch (_: Exception) { "" }

                        if (!entitySpeciesName.equals(speciesName, ignoreCase = true)) continue

                        val isWild = try {
                            val ownerMethod = nmsEntity.javaClass.methods.firstOrNull { it.name == "getOwnerUUID" }
                            ownerMethod?.invoke(nmsEntity) == null
                        } catch (_: Exception) { true }
                        if (!isWild) continue

                        // 用与刷新点的距离排序
                        val dist = try { entity.location.distance(spawnLoc) } catch (_: Exception) { Double.MAX_VALUE }
                        if (dist < bestDist) {
                            bestDist = dist
                            bestEntity = nmsEntity
                        }
                    } catch (_: Exception) { }
                }
            }

            if (bestEntity != null) {
                println("[CobbleSpawnPool][Battle] 全世界搜索找到实体: $speciesName (距离 ${"%.1f".format(bestDist)}格)")
            }
            bestEntity
        } catch (e: Exception) {
            warning("查找宝可梦实体失败: ${e.message}")
            null
        }
    }

    private fun findSafeLocation(location: Location): Location? {
        val world = location.world ?: return null

        for (yOffset in 0..5) {
            val checkLoc = location.clone().add(0.0, yOffset.toDouble(), 0.0)
            val block = world.getBlockAt(checkLoc)
            val blockAbove = world.getBlockAt(checkLoc.clone().add(0.0, 1.0, 0.0))

            if (block.isPassable && blockAbove.isPassable) {
                val blockBelow = world.getBlockAt(checkLoc.clone().add(0.0, -1.0, 0.0))
                if (!blockBelow.isPassable || yOffset == 0) {
                    return checkLoc
                }
            }
        }
        return location
    }

    fun cancelPendingTeleport(playerUUID: UUID) {
        pendingTeleports.remove(playerUUID)
    }

    fun clearCooldowns() {
        cooldowns.clear()
    }
}
