package com.cobblespawnpool.listener

import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.manager.SpawnPoolManager
import com.cobblespawnpool.model.SpawnEntry
import com.cobblespawnpool.util.PokemonTranslator
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.Consumer

/**
 * Cobblemon刷新事件监听器 - 通过反射订阅Cobblemon事件
 *
 * 基于Cobblemon源码:
 * - CobblemonEvents 是 Kotlin object, 属性有 @JvmField (静态字段)
 * - ENTITY_SPAWN 是 CancelableObservable<SpawnEvent<*>>
 * - Observable.subscribe(Consumer<T>) 接受 java.util.function.Consumer
 * - SpawnEvent 有 val entity: T
 */
object SpawnEventListener {

    private val registered = AtomicBoolean(false)
    @Volatile var subscribeSuccess = false
        private set
    @Volatile var eventCount = 0
        private set
    private val pokemonEntityClass by lazy {
        try { Class.forName("com.cobblemon.mod.common.entity.pokemon.PokemonEntity") } catch (_: Exception) { null }
    }

    private fun log(msg: String) {
        val text = "[CobbleSpawnPool][SpawnEvent] $msg"
        println(text)
        try { info(text) } catch (_: Exception) { }
    }

    fun register() {
        if (registered.getAndSet(true)) return

        try {
            // Step 1: 加载 CobblemonEvents 类
            log("Step 1: 加载 CobblemonEvents 类...")
            val eventsClass = Class.forName("com.cobblemon.mod.common.api.events.CobblemonEvents")
            log("Step 1 OK: ${eventsClass.name}")

            // Step 2: 列出所有字段 (前15个)
            log("Step 2: CobblemonEvents 字段:")
            eventsClass.fields.take(15).forEach { f ->
                log("  field: ${f.name} | ${f.type.simpleName} | static=${java.lang.reflect.Modifier.isStatic(f.modifiers)}")
            }

            // Step 3: 获取 ENTITY_SPAWN
            log("Step 3: 获取 ENTITY_SPAWN...")
            var observable: Any? = null

            // 方法A: 静态字段直接获取
            try {
                val field = eventsClass.getField("ENTITY_SPAWN")
                val isStatic = java.lang.reflect.Modifier.isStatic(field.modifiers)
                log("  getField OK, static=$isStatic")
                observable = if (isStatic) {
                    field.get(null)
                } else {
                    val instance = eventsClass.getField("INSTANCE").get(null)
                    log("  INSTANCE=${instance?.javaClass?.name}")
                    field.get(instance)
                }
                log("  方法A: ${observable?.javaClass?.name ?: "null"}")
            } catch (e: Exception) {
                log("  方法A failed: ${e.javaClass.simpleName}: ${e.message}")
            }

            // 方法B: getDeclaredField + setAccessible
            if (observable == null) {
                try {
                    log("  方法B: getDeclaredField...")
                    val instance = eventsClass.getField("INSTANCE").get(null)
                    val field = eventsClass.getDeclaredField("ENTITY_SPAWN")
                    field.isAccessible = true
                    observable = field.get(instance)
                    log("  方法B: ${observable?.javaClass?.name ?: "null"}")
                } catch (e: Exception) {
                    log("  方法B failed: ${e.javaClass.simpleName}: ${e.message}")
                }
            }

            if (observable == null) {
                throw RuntimeException("无法获取 ENTITY_SPAWN, 所有方法失败")
            }

            // Step 4: 列出 subscribe 方法
            log("Step 4: Observable = ${observable.javaClass.name}")
            observable.javaClass.methods.filter { it.name == "subscribe" }.forEach { m ->
                log("  subscribe(${m.parameterTypes.joinToString { it.name }}) -> ${m.returnType.simpleName}")
            }

            // Step 5: 尝试订阅
            log("Step 5: 开始订阅...")
            var subscribed = false

            // 方式1: subscribe(Consumer)
            if (!subscribed) {
                try {
                    val cm = observable.javaClass.methods.firstOrNull { m ->
                        m.name == "subscribe" && m.parameterCount == 1 &&
                            m.parameterTypes[0] == Consumer::class.java
                    }
                    if (cm != null) {
                        log("  方式1: subscribe(Consumer) found, invoking...")
                        cm.invoke(observable, Consumer<Any> { event -> handleSpawnEvent(event) })
                        subscribed = true
                        log("  方式1: OK!")
                    } else {
                        log("  方式1: subscribe(Consumer) not found")
                    }
                } catch (e: Exception) {
                    log("  方式1 failed: ${e.javaClass.simpleName}: ${e.message}")
                    e.printStackTrace()
                }
            }

            // 方式2: subscribe(Priority, Function1)
            if (!subscribed) {
                try {
                    log("  方式2: subscribe(Priority, Function1)...")
                    val priorityClass = Class.forName("com.cobblemon.mod.common.api.Priority")
                    val normalPriority = priorityClass.enumConstants?.firstOrNull { it.toString() == "NORMAL" }
                        ?: priorityClass.enumConstants?.first()

                    val function1Class = Class.forName("kotlin.jvm.functions.Function1")
                    val proxy = java.lang.reflect.Proxy.newProxyInstance(
                        observable.javaClass.classLoader,
                        arrayOf(function1Class)
                    ) { _, method, args ->
                        if (method.name == "invoke" && args != null && args.isNotEmpty()) {
                            handleSpawnEvent(args[0])
                        }
                        kotlin.Unit
                    }

                    val subMethod = observable.javaClass.methods.firstOrNull {
                        it.name == "subscribe" && it.parameterCount == 2
                    }
                    if (subMethod != null && normalPriority != null) {
                        log("  方式2: found ${subMethod.parameterTypes.joinToString { it.name }}, invoking...")
                        subMethod.invoke(observable, normalPriority, proxy)
                        subscribed = true
                        log("  方式2: OK!")
                    }
                } catch (e: Exception) {
                    log("  方式2 failed: ${e.javaClass.simpleName}: ${e.message}")
                    e.printStackTrace()
                }
            }

            // 方式3: subscribe(任何1参数方法)
            if (!subscribed) {
                try {
                    log("  方式3: subscribe(1 param)...")
                    val function1Class = Class.forName("kotlin.jvm.functions.Function1")
                    val proxy = java.lang.reflect.Proxy.newProxyInstance(
                        observable.javaClass.classLoader,
                        arrayOf(function1Class)
                    ) { _, method, args ->
                        if (method.name == "invoke" && args != null && args.isNotEmpty()) {
                            handleSpawnEvent(args[0])
                        }
                        kotlin.Unit
                    }

                    val subMethod = observable.javaClass.methods.firstOrNull {
                        it.name == "subscribe" && it.parameterCount == 1
                    }
                    if (subMethod != null) {
                        log("  方式3: found ${subMethod.parameterTypes.joinToString { it.name }}, invoking...")
                        subMethod.invoke(observable, proxy)
                        subscribed = true
                        log("  方式3: OK!")
                    }
                } catch (e: Exception) {
                    log("  方式3 failed: ${e.javaClass.simpleName}: ${e.message}")
                    e.printStackTrace()
                }
            }

            if (!subscribed) {
                throw RuntimeException("所有订阅方式均失败")
            }

            subscribeSuccess = true
            log("=== Cobblemon 宝可梦刷新事件监听器已注册成功! ===")
        } catch (e: Exception) {
            log("!!! 注册失败: ${e.javaClass.simpleName}: ${e.message}")
            e.printStackTrace()
        }
    }

    fun unregister() {
        registered.set(false)
    }

    fun isRegistered(): Boolean = registered.get()

    /**
     * 处理 SpawnEvent<*> - 我们自己过滤 PokemonEntity
     */
    private fun handleSpawnEvent(event: Any) {
        if (!registered.get()) return
        eventCount++
        try {
            log(">>> 收到事件 #$eventCount: ${event.javaClass.name}")

            // SpawnEvent.entity
            val entity = event.javaClass.getMethod("getEntity").invoke(event)
            if (entity == null) {
                log("  entity is null, skipping")
                return
            }
            log("  entity class: ${entity.javaClass.name}")

            // 过滤: 只处理 PokemonEntity
            val peClass = pokemonEntityClass
            if (peClass == null) {
                log("  PokemonEntity class not found, skipping")
                return
            }
            if (!peClass.isInstance(entity)) {
                log("  entity is NOT PokemonEntity, skipping (${entity.javaClass.simpleName})")
                return
            }

            log("  entity IS PokemonEntity, processing...")
            handlePokemonSpawn(entity, event)
        } catch (e: Exception) {
            log("!!! handleSpawnEvent error: ${e.javaClass.simpleName}: ${e.message}")
            e.printStackTrace()
        }
    }

    private fun handlePokemonSpawn(pokemonEntity: Any, spawnEvent: Any) {
        try {
            log("  [spawn] 开始处理 PokemonEntity...")

            // pokemonEntity.pokemon -> Pokemon
            val pokemon = pokemonEntity.javaClass.getMethod("getPokemon").invoke(pokemonEntity)
            if (pokemon == null) { log("  [spawn] getPokemon() returned null!"); return }
            log("  [spawn] pokemon class: ${pokemon.javaClass.name}")

            // 检查是否为野生宝可梦 (ownerUUID == null)
            try {
                val ownerMethod = pokemonEntity.javaClass.methods.firstOrNull { it.name == "getOwnerUUID" }
                if (ownerMethod != null) {
                    val owner = ownerMethod.invoke(pokemonEntity)
                    if (owner != null) {
                        log("  [spawn] 非野生宝可梦 (ownerUUID=$owner), 跳过")
                        return
                    }
                }
            } catch (e: Exception) {
                log("  [spawn] ownerUUID check failed: ${e.message} (继续处理)")
            }

            // pokemon.species
            val species = pokemon.javaClass.getMethod("getSpecies").invoke(pokemon)
            log("  [spawn] species class: ${species?.javaClass?.name}")

            val speciesId = safeCall { species.javaClass.getMethod("getResourceIdentifier").invoke(species).toString() } ?: "unknown"
            val speciesNameEn = safeCall { species.javaClass.getMethod("getName").invoke(species).toString() } ?: speciesId
            val speciesName = PokemonTranslator.getTranslatedSpeciesName(species) ?: speciesNameEn
            log("  [spawn] species: $speciesId / $speciesNameEn / translated=$speciesName")

            // 黑名单/白名单检查
            val nameLower = speciesNameEn.lowercase()
            if (Settings.blacklistEnabled && Settings.blacklist.contains(nameLower)) {
                log("  [spawn] $speciesNameEn 在黑名单中, 跳过")
                return
            }
            if (Settings.whitelistEnabled && Settings.whitelist.isNotEmpty() && !Settings.whitelist.contains(nameLower)) {
                log("  [spawn] $speciesNameEn 不在白名单中, 跳过")
                return
            }

            val level = safeCall { pokemon.javaClass.getMethod("getLevel").invoke(pokemon) as? Int } ?: 1
            val isShiny = safeCall { pokemon.javaClass.getMethod("getShiny").invoke(pokemon) as? Boolean } ?: false
            log("  [spawn] level=$level, shiny=$isShiny")

            val types = safeCall {
                val typeSet = species.javaClass.getMethod("getTypes").invoke(species) as? Iterable<*> ?: return@safeCall null
                typeSet.mapNotNull { t -> safeCall { t?.javaClass?.getMethod("getName")?.invoke(t)?.toString() } }
            } ?: listOf("Normal")

            val ability = safeCall {
                val a = pokemon.javaClass.getMethod("getAbility").invoke(pokemon)
                a?.javaClass?.getMethod("getName")?.invoke(a)?.toString()
            } ?: "unknown"

            val nature = safeCall {
                val n = pokemon.javaClass.getMethod("getNature").invoke(pokemon)
                n?.javaClass?.getMethod("getName")?.invoke(n)?.toString()
            } ?: "unknown"

            val gender = safeCall { pokemon.javaClass.getMethod("getGender").invoke(pokemon)?.toString() } ?: "unknown"

            val isLegendary = safeCall {
                pokemon.javaClass.methods.firstOrNull { it.name == "isLegendary" }?.invoke(pokemon) as? Boolean
            } ?: safeCall {
                val labels = species.javaClass.getMethod("getLabels").invoke(species) as? Set<*>
                labels?.contains("legendary")
            } ?: false

            val form = safeCall {
                val f = pokemon.javaClass.getMethod("getForm").invoke(pokemon)
                f?.javaClass?.getMethod("getName")?.invoke(f)?.toString()
            } ?: ""

            // 实体 UUID - SpawnEvent 触发时实体可能还未完全初始化，尝试多种方式
            log("  [spawn] 获取UUID...")
            var entityUUID: UUID? = null

            // 方式1: getUUID()
            entityUUID = safeCall {
                val result = pokemonEntity.javaClass.getMethod("getUUID").invoke(pokemonEntity)
                log("  [spawn] getUUID() raw: $result (${result?.javaClass?.name})")
                result as? UUID
            }

            // 方式2: uuid 字段
            if (entityUUID == null) {
                entityUUID = safeCall {
                    val field = pokemonEntity.javaClass.superclass?.getDeclaredField("uuid")
                        ?: pokemonEntity.javaClass.getDeclaredField("uuid")
                    field.isAccessible = true
                    val result = field.get(pokemonEntity)
                    log("  [spawn] uuid field: $result (${result?.javaClass?.name})")
                    result as? UUID
                }
            }

            // 方式3: 从 Pokemon 对象获取 UUID
            val pokemonUUID = safeCall { pokemon.javaClass.getMethod("getUuid").invoke(pokemon) as? UUID }
            log("  [spawn] pokemonUUID=$pokemonUUID")

            // 方式4: 用 Pokemon UUID 或生成随机 UUID
            if (entityUUID == null) {
                entityUUID = pokemonUUID ?: UUID.randomUUID()
                log("  [spawn] 使用备选UUID: $entityUUID")
            }

            val finalPokemonUUID = pokemonUUID ?: entityUUID
            log("  [spawn] entityUUID=$entityUUID, pokemonUUID=$finalPokemonUUID")

            // 位置获取 - 多种方式尝试
            log("  [spawn] 获取位置...")
            var x = 0.0
            var y = 0.0
            var z = 0.0
            var worldName = "world"

            // 方式1: SpawnEvent.spawnablePosition -> position (BlockPos)
            val posOk = safeCall {
                val spawnPos = spawnEvent.javaClass.getMethod("getSpawnablePosition").invoke(spawnEvent) ?: return@safeCall false
                log("  [spawn] spawnablePosition: ${spawnPos.javaClass.simpleName}")

                val blockPos = spawnPos.javaClass.getMethod("getPosition").invoke(spawnPos) ?: return@safeCall false
                log("  [spawn] blockPos: ${blockPos.javaClass.name}")

                // BlockPos 继承 Vec3i, 在 intermediary 中方法名可能被映射
                // 尝试多种方式获取 x, y, z
                val coords = getBlockPosCoords(blockPos)
                if (coords != null) {
                    x = coords[0] + 0.5
                    y = coords[1]
                    z = coords[2] + 0.5
                    log("  [spawn] coords from blockPos: ($x, $y, $z)")
                }

                // 世界名
                worldName = safeCall {
                    val world = spawnPos.javaClass.getMethod("getWorld").invoke(spawnPos)
                    // 尝试多种方式获取维度名
                    getDimensionName(world)
                } ?: "world"

                coords != null
            } ?: false

            // 方式2: 从实体获取 (尝试多种方法名)
            if (!posOk || (x == 0.5 && y == 0.0 && z == 0.5)) {
                log("  [spawn] 尝试从实体获取位置...")
                val entityCoords = getEntityCoords(pokemonEntity)
                if (entityCoords != null) {
                    x = entityCoords[0]
                    y = entityCoords[1]
                    z = entityCoords[2]
                    log("  [spawn] coords from entity: ($x, $y, $z)")
                }
            }

            log("  [spawn] final pos=($x, $y, $z), world=$worldName")

            // 获取 IV
            val ivs = safeCall {
                val ivsObj = pokemon.javaClass.getMethod("getIvs").invoke(pokemon) ?: return@safeCall null
                extractStats(ivsObj)
            } ?: emptyMap()

            // 获取 EV
            val evs = safeCall {
                val evsObj = pokemon.javaClass.getMethod("getEvs").invoke(pokemon) ?: return@safeCall null
                extractStats(evsObj)
            } ?: emptyMap()

            // 获取招式
            val moves = safeCall {
                val moveSet = pokemon.javaClass.getMethod("getMoveSet").invoke(pokemon) ?: return@safeCall null
                val moveList = mutableListOf<String>()
                val iterMethod = moveSet.javaClass.methods.firstOrNull { it.name == "iterator" && it.parameterCount == 0 }
                if (iterMethod != null) {
                    val iter = iterMethod.invoke(moveSet) as? Iterator<*>
                    iter?.forEach { move ->
                        if (move != null) {
                            val moveName = safeCall { move.javaClass.getMethod("getName").invoke(move)?.toString() }
                                ?: safeCall { move.javaClass.getMethod("getDisplayName").invoke(move)?.let { c -> c.javaClass.getMethod("getString").invoke(c)?.toString() } }
                                ?: move.toString()
                            moveList.add(moveName)
                        }
                    }
                }
                // 备选: getMoves()
                if (moveList.isEmpty()) {
                    val getMoves = moveSet.javaClass.methods.firstOrNull { it.name == "getMoves" && it.parameterCount == 0 }
                    if (getMoves != null) {
                        val list = getMoves.invoke(moveSet) as? Iterable<*>
                        list?.forEach { move ->
                            if (move != null) {
                                val moveName = safeCall { move.javaClass.getMethod("getName").invoke(move)?.toString() }
                                    ?: move.toString()
                                moveList.add(moveName)
                            }
                        }
                    }
                }
                moveList
            } ?: emptyList()

            // 获取生态域/群系 - 优先用Bukkit API
            val biome = safeCall {
                getBiomeFromBukkit(worldName, x, y, z)
            } ?: safeCall {
                getBiomeName(spawnEvent)
            } ?: ""

            // 获取稀有度 bucket
            val bucket = com.cobblespawnpool.util.BucketLoader.getBucket(speciesNameEn)

            val entry = SpawnEntry(
                entityUUID = entityUUID!!,
                pokemonUUID = finalPokemonUUID,
                species = speciesId,
                speciesTranslated = speciesName,
                level = level,
                types = types,
                ability = ability,
                nature = nature,
                isShiny = isShiny,
                isLegendary = isLegendary,
                worldName = worldName,
                x = x, y = y, z = z,
                spawnTime = System.currentTimeMillis(),
                gender = gender,
                form = form,
                ivs = ivs,
                evs = evs,
                moves = moves,
                biome = biome,
                bucket = bucket
            )

            log("  [spawn] 添加到SpawnPoolManager...")
            SpawnPoolManager.addSpawn(entry)
            log("  [spawn] OK! 追踪: $speciesName Lv.$level ${if (isShiny) "✦" else ""} | 当前总数: ${SpawnPoolManager.getActiveCount()}")
        } catch (e: Exception) {
            log("!!! handlePokemonSpawn failed: ${e.javaClass.simpleName}: ${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 从 BlockPos/Vec3i 获取坐标 - 兼容 intermediary 映射
     */
    private fun getBlockPosCoords(blockPos: Any): DoubleArray? {
        // 方式1: getX/getY/getZ
        try {
            val bx = blockPos.javaClass.getMethod("getX").invoke(blockPos) as Int
            val by = blockPos.javaClass.getMethod("getY").invoke(blockPos) as Int
            val bz = blockPos.javaClass.getMethod("getZ").invoke(blockPos) as Int
            return doubleArrayOf(bx.toDouble(), by.toDouble(), bz.toDouble())
        } catch (_: Exception) { }

        // 方式2: 尝试 intermediary 映射名 u/v/w (对应 x/y/z)
        try {
            val bx = blockPos.javaClass.getMethod("u").invoke(blockPos) as Int
            val by = blockPos.javaClass.getMethod("v").invoke(blockPos) as Int
            val bz = blockPos.javaClass.getMethod("w").invoke(blockPos) as Int
            log("  [spawn] BlockPos via u/v/w: ($bx, $by, $bz)")
            return doubleArrayOf(bx.toDouble(), by.toDouble(), bz.toDouble())
        } catch (_: Exception) { }

        // 方式3: 遍历所有返回 int 的无参方法 (排除 hashCode 等)
        try {
            val excludeNames = setOf("hashCode", "compareTo", "ordinal", "length", "size")
            val intMethods = blockPos.javaClass.methods
                .filter { it.parameterCount == 0 && it.returnType == Int::class.javaPrimitiveType && it.name !in excludeNames }
                .sortedBy { it.name }
            log("  [spawn] BlockPos int methods (filtered): ${intMethods.map { it.name }}")
            if (intMethods.size >= 3) {
                val vals = intMethods.take(3).map { it.invoke(blockPos) as Int }
                return doubleArrayOf(vals[0].toDouble(), vals[1].toDouble(), vals[2].toDouble())
            }
        } catch (_: Exception) { }

        // 方式3: 访问字段 (Vec3i 内部有 x, y, z 字段)
        try {
            var clazz: Class<*>? = blockPos.javaClass
            while (clazz != null) {
                val intFields = clazz.declaredFields.filter { it.type == Int::class.javaPrimitiveType }
                if (intFields.size >= 3) {
                    intFields.forEach { it.isAccessible = true }
                    val vals = intFields.take(3).map { it.getInt(blockPos) }
                    log("  [spawn] BlockPos fields (${clazz.simpleName}): ${intFields.map { it.name }} = $vals")
                    return doubleArrayOf(vals[0].toDouble(), vals[1].toDouble(), vals[2].toDouble())
                }
                clazz = clazz.superclass
            }
        } catch (_: Exception) { }

        // 方式4: toString() 解析
        try {
            val str = blockPos.toString()
            log("  [spawn] BlockPos.toString(): $str")
            val regex = Regex("(-?\\d+)[,\\s]+(-?\\d+)[,\\s]+(-?\\d+)")
            val match = regex.find(str)
            if (match != null) {
                return doubleArrayOf(
                    match.groupValues[1].toDouble(),
                    match.groupValues[2].toDouble(),
                    match.groupValues[3].toDouble()
                )
            }
        } catch (_: Exception) { }

        return null
    }

    /**
     * 从实体获取坐标 - 兼容 intermediary 映射
     */
    private fun getEntityCoords(entity: Any): DoubleArray? {
        // 方式1: getX/getY/getZ 方法
        for (names in listOf(
            Triple("getX", "getY", "getZ"),
            Triple("posX", "posY", "posZ")
        )) {
            try {
                val ex = entity.javaClass.getMethod(names.first).invoke(entity) as Double
                val ey = entity.javaClass.getMethod(names.second).invoke(entity) as Double
                val ez = entity.javaClass.getMethod(names.third).invoke(entity) as Double
                return doubleArrayOf(ex, ey, ez)
            } catch (_: Exception) { }
        }

        // 方式2: 查找所有返回 double 的无参方法 (包含 x/y/z 相关名称)
        try {
            val doubleMethods = entity.javaClass.methods
                .filter { it.parameterCount == 0 && it.returnType == Double::class.javaPrimitiveType }
            log("  [spawn] entity double methods: ${doubleMethods.map { it.name }.take(15)}")

            // 尝试找到连续的3个坐标方法
            for (method in doubleMethods) {
                if (method.name.lowercase().endsWith("x") || method.name == "getX") {
                    val xVal = method.invoke(entity) as Double
                    // 找对应的 Y 和 Z
                    val yName = method.name.replace("X", "Y").replace("x", "y")
                    val zName = method.name.replace("X", "Z").replace("x", "z")
                    val yMethod = doubleMethods.firstOrNull { it.name == yName }
                    val zMethod = doubleMethods.firstOrNull { it.name == zName }
                    if (yMethod != null && zMethod != null) {
                        return doubleArrayOf(xVal, yMethod.invoke(entity) as Double, zMethod.invoke(entity) as Double)
                    }
                }
            }
        } catch (_: Exception) { }

        return null
    }

    /**
     * 从 ServerLevel 获取维度名 - 兼容 intermediary 映射
     */
    private fun getDimensionName(world: Any?): String? {
        if (world == null) return null

        // 方式1: dimension().location().toString()
        try {
            val dim = world.javaClass.getMethod("dimension").invoke(world)
            val loc = dim.javaClass.getMethod("location").invoke(dim)
            return mapDimensionToBukkitWorld(loc.toString())
        } catch (_: Exception) { }

        // 方式2: 遍历方法找 ResourceKey 返回类型
        try {
            val methods = world.javaClass.methods.filter {
                it.parameterCount == 0 && it.returnType.name.contains("ResourceKey")
            }
            for (m in methods) {
                try {
                    val key = m.invoke(world)
                    val loc = key?.javaClass?.getMethod("location")?.invoke(key)
                    if (loc != null) return mapDimensionToBukkitWorld(loc.toString())
                } catch (_: Exception) { }
            }
        } catch (_: Exception) { }

        // 方式3: toString() 解析
        try {
            val str = world.toString()
            if (str.contains("overworld")) return "world"
            if (str.contains("nether")) return "world_nether"
            if (str.contains("end")) return "world_the_end"
        } catch (_: Exception) { }

        return null
    }

    private inline fun <T> safeCall(block: () -> T?): T? {
        return try { block() } catch (_: Exception) { null }
    }

    private fun mapDimensionToBukkitWorld(dimensionKey: String): String {
        return when {
            dimensionKey.contains("overworld") -> "world"
            dimensionKey.contains("the_nether") -> "world_nether"
            dimensionKey.contains("the_end") -> "world_the_end"
            else -> dimensionKey
        }
    }

    /**
     * 从 Pokemon 的 IVs/EVs 对象提取六项能力值
     */
    private fun extractStats(statsObj: Any): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val statNames = listOf("hp", "attack", "defence", "special_attack", "special_defence", "speed")
        val altNames = listOf("hp", "attack", "defense", "specialAttack", "specialDefence", "speed")

        // 方式1: get(Stat) 或 getOrDefault(Stat)
        try {
            val statsClass = Class.forName("com.cobblemon.mod.common.api.pokemon.stats.Stats")
            val statEnums = statsClass.enumConstants
            if (statEnums != null) {
                for (stat in statEnums) {
                    val statName = stat.toString().lowercase()
                    try {
                        // 尝试 get 方法
                        val getMethod = statsObj.javaClass.methods.firstOrNull {
                            (it.name == "get" || it.name == "getOrDefault") && it.parameterCount == 1
                        }
                        if (getMethod != null) {
                            val value = getMethod.invoke(statsObj, stat)
                            if (value is Int) {
                                result[statName] = value
                            }
                        }
                    } catch (_: Exception) { }
                }
                if (result.isNotEmpty()) return result
            }
        } catch (_: Exception) { }

        // 方式2: 直接调用 getHP/getAttack 等
        val methodPairs = listOf(
            "hp" to listOf("getHp", "getHP"),
            "attack" to listOf("getAttack"),
            "defence" to listOf("getDefence", "getDefense"),
            "special_attack" to listOf("getSpecialAttack", "getSpAtk"),
            "special_defence" to listOf("getSpecialDefence", "getSpecialDefense", "getSpDef"),
            "speed" to listOf("getSpeed")
        )
        for ((key, names) in methodPairs) {
            for (name in names) {
                try {
                    val m = statsObj.javaClass.getMethod(name)
                    val v = m.invoke(statsObj)
                    if (v is Int) {
                        result[key] = v
                        break
                    }
                } catch (_: Exception) { }
            }
        }

        // 方式3: 遍历所有返回 int 的方法
        if (result.isEmpty()) {
            try {
                val map = statsObj.javaClass.methods
                    .filter { it.parameterCount == 0 && it.returnType == Int::class.javaPrimitiveType }
                    .filter { it.name !in setOf("hashCode", "ordinal", "size") }
                for (m in map) {
                    try {
                        result[m.name.removePrefix("get").lowercase()] = m.invoke(statsObj) as Int
                    } catch (_: Exception) { }
                }
            } catch (_: Exception) { }
        }

        return result
    }

    /**
     * 通过 Bukkit API 获取群系名称 (最可靠)
     */
    private fun getBiomeFromBukkit(worldName: String, x: Double, y: Double, z: Double): String? {
        val world = org.bukkit.Bukkit.getWorlds().firstOrNull {
            it.name.equals(worldName, ignoreCase = true)
        } ?: return null
        val biome = world.getBiome(x.toInt(), y.toInt(), z.toInt())
        val biomeKey = biome.name.lowercase() // e.g. "PLAINS" -> "plains"
        return translateBiome(biomeKey)
    }

    /**
     * 从 SpawnEvent 获取生态域/群系名称 (反射备选)
     */
    private fun getBiomeName(spawnEvent: Any): String {
        // 方式1: spawnablePosition.world -> getBiome(blockPos)
        try {
            val spawnPos = spawnEvent.javaClass.getMethod("getSpawnablePosition").invoke(spawnEvent) ?: return ""
            val world = spawnPos.javaClass.getMethod("getWorld").invoke(spawnPos) ?: return ""
            val blockPos = spawnPos.javaClass.getMethod("getPosition").invoke(spawnPos) ?: return ""

            // world.getBiome(blockPos)
            val getBiome = world.javaClass.methods.firstOrNull {
                it.name == "getBiome" && it.parameterCount == 1
            }
            if (getBiome != null) {
                val biomeHolder = getBiome.invoke(world, blockPos)
                if (biomeHolder != null) {
                    // Holder<Biome> -> unwrapKey() -> ResourceKey -> location()
                    val unwrapKey = biomeHolder.javaClass.methods.firstOrNull { it.name == "unwrapKey" }
                    if (unwrapKey != null) {
                        val optional = unwrapKey.invoke(biomeHolder)
                        val isPresent = optional.javaClass.getMethod("isPresent").invoke(optional) as Boolean
                        if (isPresent) {
                            val key = optional.javaClass.getMethod("get").invoke(optional)
                            val location = key.javaClass.getMethod("location").invoke(key)
                            val biomeId = location.toString() // e.g. "minecraft:plains"
                            return translateBiome(biomeId)
                        }
                    }
                    // 备选: value() -> toString
                    val valueMethod = biomeHolder.javaClass.methods.firstOrNull { it.name == "value" }
                    if (valueMethod != null) {
                        return biomeHolder.toString()
                    }
                }
            }
        } catch (_: Exception) { }

        // 方式2: spawnablePosition.biome
        try {
            val spawnPos = spawnEvent.javaClass.getMethod("getSpawnablePosition").invoke(spawnEvent) ?: return ""
            val biomeMethod = spawnPos.javaClass.methods.firstOrNull {
                it.name.lowercase().contains("biome") && it.parameterCount == 0
            }
            if (biomeMethod != null) {
                val result = biomeMethod.invoke(spawnPos)
                if (result != null) return result.toString()
            }
        } catch (_: Exception) { }

        return ""
    }

    private fun translateBiome(biomeId: String): String {
        val name = biomeId.removePrefix("minecraft:").removePrefix("cobblemon:")
        val biomeMap = mapOf(
            "plains" to "平原", "sunflower_plains" to "向日葵平原",
            "forest" to "森林", "flower_forest" to "繁花森林",
            "birch_forest" to "白桦森林", "old_growth_birch_forest" to "原始白桦森林",
            "dark_forest" to "黑森林", "grove" to "雪林",
            "taiga" to "针叶林", "snowy_taiga" to "积雪针叶林",
            "old_growth_pine_taiga" to "原始松木针叶林",
            "old_growth_spruce_taiga" to "原始云杉针叶林",
            "jungle" to "丛林", "sparse_jungle" to "稀疏丛林",
            "bamboo_jungle" to "竹林",
            "desert" to "沙漠", "badlands" to "恶地",
            "eroded_badlands" to "风蚀恶地", "wooded_badlands" to "疏林恶地",
            "savanna" to "热带草原", "savanna_plateau" to "热带高原",
            "windswept_savanna" to "风袭热带草原",
            "swamp" to "沼泽", "mangrove_swamp" to "红树林沼泽",
            "beach" to "沙滩", "stony_shore" to "石岸",
            "snowy_beach" to "积雪沙滩",
            "ocean" to "海洋", "deep_ocean" to "深海",
            "warm_ocean" to "暖水海洋", "lukewarm_ocean" to "温水海洋",
            "cold_ocean" to "冷水海洋", "frozen_ocean" to "冻洋",
            "deep_lukewarm_ocean" to "温水深海", "deep_cold_ocean" to "冷水深海",
            "deep_frozen_ocean" to "冰冻深海",
            "river" to "河流", "frozen_river" to "冻河",
            "mushroom_fields" to "蘑菇岛",
            "meadow" to "草甸", "cherry_grove" to "樱花树林",
            "snowy_plains" to "积雪平原", "ice_spikes" to "冰刺平原",
            "frozen_peaks" to "冰封山峰", "jagged_peaks" to "尖峭山峰",
            "stony_peaks" to "裸岩山峰", "windswept_hills" to "风袭丘陵",
            "windswept_gravelly_hills" to "风袭沙砾丘陵",
            "windswept_forest" to "风袭森林",
            "snowy_slopes" to "积雪山坡",
            "the_void" to "虚空",
            "dripstone_caves" to "溶洞", "lush_caves" to "繁茂洞穴",
            "deep_dark" to "深暗之域",
            "nether_wastes" to "下界荒地", "soul_sand_valley" to "灵魂沙峡谷",
            "crimson_forest" to "绯红森林", "warped_forest" to "诡异森林",
            "basalt_deltas" to "玄武岩三角洲",
            "the_end" to "末地", "end_highlands" to "末地高地",
            "end_midlands" to "末地内陆", "small_end_islands" to "末地小型岛屿",
            "end_barrens" to "末地荒地"
        )
        return biomeMap[name] ?: name.replace("_", " ").replaceFirstChar { it.uppercase() }
    }
}
