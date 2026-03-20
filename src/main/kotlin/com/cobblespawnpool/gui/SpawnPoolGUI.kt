package com.cobblespawnpool.gui

import com.cobblespawnpool.battle.BattleHandler
import com.cobblespawnpool.config.Settings
import com.cobblespawnpool.manager.SpawnPoolManager
import com.cobblespawnpool.manager.VaultManager
import com.cobblespawnpool.model.FilterMode
import com.cobblespawnpool.model.SpawnEntry
import com.cobblespawnpool.util.PokemonTranslator
import com.cobblespawnpool.util.colored
import com.cobblespawnpool.util.format
import com.cobblespawnpool.util.toTimeAgo
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import taboolib.common.platform.function.submit
import taboolib.common.platform.service.PlatformExecutor
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object SpawnPoolGUI {

    private val playerPages = ConcurrentHashMap<UUID, Int>()
    private val playerInventories = ConcurrentHashMap<UUID, Inventory>()
    private val slotToEntry = ConcurrentHashMap<UUID, MutableMap<Int, SpawnEntry>>()
    private val refreshTasks = ConcurrentHashMap<UUID, PlatformExecutor.PlatformTask>()
    val searchPendingPlayers = java.util.Collections.newSetFromMap(ConcurrentHashMap<UUID, Boolean>())

    private const val PREV_PAGE_SLOT = 47
    private const val INFO_SLOT = 49
    private const val NEXT_PAGE_SLOT = 51
    private const val CLOSE_SLOT = 53
    private const val FILTER_SLOT = 45
    private const val REFRESH_SLOT = 50

    fun open(player: Player, page: Int = 0) {
        playerPages[player.uniqueId] = page
        val inventory = buildInventory(player, page)
        playerInventories[player.uniqueId] = inventory
        player.openInventory(inventory)

        if (Settings.autoRefresh) {
            startAutoRefresh(player)
        }
    }

    fun close(player: Player) {
        stopAutoRefresh(player)
        playerPages.remove(player.uniqueId)
        playerInventories.remove(player.uniqueId)
        slotToEntry.remove(player.uniqueId)
    }

    private fun buildInventory(player: Player, page: Int): Inventory {
        val title = Settings.guiTitle.colored()
        val rows = Settings.guiRows
        val inventory = Bukkit.createInventory(null, rows * 9, title)

        val layout = Settings.guiLayout
        val pokemonSlots = mutableListOf<Int>()

        for (row in layout.indices) {
            if (row >= rows) break
            val line = layout[row]
            for (col in line.indices) {
                if (col >= 9) break
                val slot = row * 9 + col
                when (line[col]) {
                    'B' -> inventory.setItem(slot, createBorderItem())
                    'P' -> pokemonSlots.add(slot)
                    '<' -> { /* Set later */ }
                    '>' -> { /* Set later */ }
                    'I' -> { /* Set later */ }
                    'R' -> { /* Set later */ }
                    'C' -> { /* Set later */ }
                    'F' -> { /* Set later */ }
                    '-' -> { /* Set later */ }
                    '+' -> { /* Set later */ }
                    'S' -> { /* Set later */ }
                    'M' -> { /* Set later */ }
                    'Q' -> { /* Search - Set later */ }
                    'H' -> { /* History - Set later */ }
                }
            }
        }

        val filter = SpawnPoolManager.getPlayerFilter(player.uniqueId)
        val playerRange = SpawnPoolManager.getPlayerRange(player.uniqueId)
        val allSpawns = SpawnPoolManager.getAllSpawns()
        println("[CobbleSpawnPool][GUI] player=${player.name} world='${player.world.name}' pos=(${player.location.x.toInt()}, ${player.location.y.toInt()}, ${player.location.z.toInt()}) range=$playerRange filter=$filter total=${allSpawns.size}")
        // 打印前3个spawn的距离信息用于调试
        allSpawns.take(3).forEach { e ->
            val dist = e.distanceTo(player.location.x, player.location.y, player.location.z, player.world.name)
            println("[CobbleSpawnPool][GUI]   spawn: ${e.species} world='${e.worldName}' pos=(${e.x.toInt()}, ${e.y.toInt()}, ${e.z.toInt()}) dist=${"%.1f".format(dist)}")
        }
        val spawns = SpawnPoolManager.getFilteredSpawns(
            filter = filter,
            playerX = player.location.x,
            playerY = player.location.y,
            playerZ = player.location.z,
            playerWorld = player.world.name,
            playerUUID = player.uniqueId
        )
        println("[CobbleSpawnPool][GUI] filtered=${spawns.size}")

        val itemsPerPage = pokemonSlots.size.coerceAtMost(Settings.itemsPerPage)
        val totalPages = if (spawns.isEmpty()) 1 else ((spawns.size - 1) / itemsPerPage) + 1
        val currentPage = page.coerceIn(0, totalPages - 1)
        playerPages[player.uniqueId] = currentPage

        val startIndex = currentPage * itemsPerPage
        val endIndex = (startIndex + itemsPerPage).coerceAtMost(spawns.size)

        val entryMap = mutableMapOf<Int, SpawnEntry>()

        for (i in startIndex until endIndex) {
            val slotIndex = i - startIndex
            if (slotIndex >= pokemonSlots.size) break
            val slot = pokemonSlots[slotIndex]
            val entry = spawns[i]

            inventory.setItem(slot, createPokemonItem(player, entry))
            entryMap[slot] = entry
        }

        slotToEntry[player.uniqueId] = entryMap

        setPaginationItems(inventory, currentPage, totalPages, spawns.size, filter, layout, player)

        return inventory
    }

    private fun setPaginationItems(
        inventory: Inventory,
        currentPage: Int,
        totalPages: Int,
        totalCount: Int,
        filter: FilterMode,
        layout: List<String>,
        player: Player
    ) {
        val range = SpawnPoolManager.getPlayerRange(player.uniqueId)
        for (row in layout.indices) {
            val line = layout[row]
            for (col in line.indices) {
                if (col >= 9) break
                val slot = row * 9 + col
                when (line[col]) {
                    '<' -> inventory.setItem(slot, createPrevPageItem(currentPage, totalPages))
                    '>' -> inventory.setItem(slot, createNextPageItem(currentPage, totalPages))
                    'I' -> inventory.setItem(slot, createInfoItem(totalCount, totalPages, range))
                    'R' -> inventory.setItem(slot, createRefreshItem())
                    'C' -> inventory.setItem(slot, createCloseItem())
                    'F' -> inventory.setItem(slot, createFilterItem(filter))
                    '-' -> inventory.setItem(slot, createShrinkRangeItem(range))
                    '+' -> inventory.setItem(slot, createExpandRangeItem(range))
                    'S' -> inventory.setItem(slot, createSortItem(SpawnPoolManager.getPlayerSort(player.uniqueId)))
                    'M' -> inventory.setItem(slot, createManagementItem(player))
                    'Q' -> inventory.setItem(slot, createSearchItem(player))
                    'H' -> inventory.setItem(slot, createHistoryItem())
                }
            }
        }
    }

    fun handleClick(player: Player, slot: Int, isRightClick: Boolean = false) {
        val layout = Settings.guiLayout
        val charAtSlot = getCharAtSlot(layout, slot)

        when (charAtSlot) {
            '<' -> {
                val currentPage = playerPages[player.uniqueId] ?: 0
                if (currentPage > 0) {
                    open(player, currentPage - 1)
                }
            }
            '>' -> {
                val currentPage = playerPages[player.uniqueId] ?: 0
                open(player, currentPage + 1)
            }
            'R' -> {
                open(player, playerPages[player.uniqueId] ?: 0)
            }
            'C' -> {
                player.closeInventory()
            }
            'F' -> {
                if (isRightClick) {
                    SpawnPoolManager.resetPlayerFilter(player.uniqueId)
                    player.sendMessage("&7筛选已重置".colored())
                } else {
                    val newFilter = SpawnPoolManager.cyclePlayerFilter(player.uniqueId)
                    player.sendMessage("&7筛选模式已切换为: ${getFilterColor(newFilter)}${newFilter.displayName}".colored())
                }
                open(player, 0)
            }
            'S' -> {
                val newSort = SpawnPoolManager.cyclePlayerSort(player.uniqueId)
                player.sendMessage("&7排序已切换为: &e${newSort.displayName}".colored())
                open(player, 0)
            }
            'M' -> {
                SettingsGUI.open(player)
            }
            'Q' -> {
                if (isRightClick) {
                    SpawnPoolManager.clearPlayerSearch(player.uniqueId)
                    player.sendMessage("&7搜索已清除".colored())
                    open(player, 0)
                } else {
                    player.closeInventory()
                    searchPendingPlayers.add(player.uniqueId)
                    player.sendMessage("&e&l[搜索] &7请在聊天中输入宝可梦名称进行搜索".colored())
                    player.sendMessage("&7输入 &e取消 &7取消搜索".colored())
                }
            }
            'H' -> {
                HistoryGUI.open(player)
            }
            '+' -> {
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
                open(player, playerPages[player.uniqueId] ?: 0)
            }
            '-' -> {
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
                open(player, playerPages[player.uniqueId] ?: 0)
            }
            'P' -> {
                val entryMap = slotToEntry[player.uniqueId] ?: return
                val entry = entryMap[slot] ?: return

                if (isRightClick) {
                    // 右键 -> 打开详情页
                    DetailGUI.open(player, entry)
                } else {
                    // 左键 -> 发起对战
                    player.closeInventory()
                    BattleHandler.initBattle(player, entry)
                }
            }
        }
    }

    private fun getCharAtSlot(layout: List<String>, slot: Int): Char {
        val row = slot / 9
        val col = slot % 9
        if (row >= layout.size) return ' '
        val line = layout[row]
        if (col >= line.length) return ' '
        return line[col]
    }

    private fun createBorderItem(): ItemStack {
        val materialName = Settings.getGuiString("border.material", "BLACK_STAINED_GLASS_PANE")
        val material = Material.matchMaterial(materialName) ?: Material.BLACK_STAINED_GLASS_PANE
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(Settings.getGuiString("border.name", " ").colored())
        item.itemMeta = meta
        return item
    }

    private fun createPokemonItem(player: Player, entry: SpawnEntry): ItemStack {
        // 尝试创建 Cobblemon 宝可梦模型物品
        val item = createCobblemonItem(entry) ?: ItemStack(getPokemonMaterial(entry))
        val meta = item.itemMeta ?: return item

        val bucketColor = if (entry.isShiny) "&e" else if (entry.isLegendary) "&6" else entry.bucket.color
        val nameTemplate = Settings.getGuiString("pokemon.name", "{color}&l{species_name}")
        meta.setDisplayName(nameTemplate
            .replace("{species_name}", entry.speciesTranslated)
            .replace("{color}", bucketColor)
            .colored()
        )

        val distance = entry.distanceTo(
            player.location.x, player.location.y, player.location.z, player.world.name
        )
        val distanceStr = if (distance == Double.MAX_VALUE) "其他世界" else "${distance.format()}m"

        val loreTemplate = Settings.getGuiStringList("pokemon.lore")
        val lore = loreTemplate.map { line ->
            line.replace("{pokemon_id}", entry.entityUUID.toString().substring(0, 8))
                .replace("{level}", entry.level.toString())
                .replace("{types}", PokemonTranslator.translateTypes(entry.types))
                .replace("{ability}", PokemonTranslator.translateAbilityFromLang(entry.ability))
                .replace("{nature}", PokemonTranslator.translateNature(entry.nature))
                .replace("{world}", formatWorldName(entry.worldName))
                .replace("{x}", entry.x.toInt().toString())
                .replace("{y}", entry.y.toInt().toString())
                .replace("{z}", entry.z.toInt().toString())
                .replace("{distance}", distanceStr)
                .replace("{gender}", PokemonTranslator.translateGender(entry.gender))
                .replace("{form}", entry.form)
                .replace("{biome}", entry.biome.ifBlank { "未知" })
                .replace("{time_ago}", entry.spawnTime.toTimeAgo())
                .replace("{shiny_line}", if (entry.isShiny)
                    Settings.getGuiString("shiny-tag", "&6✦ &e闪光宝可梦!") else "")
                .replace("{legendary_line}", if (entry.isLegendary)
                    Settings.getGuiString("legendary-tag", "&5✦ &d传说宝可梦!") else "")
                .colored()
        }.filter { it.isNotBlank() }

        meta.lore = lore

        if (entry.isShiny) {
            meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true)
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS)
        }

        item.itemMeta = meta
        return item
    }

    fun createCobblemonItemPublic(entry: SpawnEntry): ItemStack? {
        return createCobblemonItem(entry)
    }

    /**
     * 通过反射创建 Cobblemon 宝可梦模型物品
     * 参考 CobblemonWiki 的 getPokemonItemStack 实现
     */
    private fun createCobblemonItem(entry: SpawnEntry): ItemStack? {
        try {
            // 1. 获取 Species 对象
            val speciesName = entry.species.substringAfter(":") // "cobblemon:ditto" -> "ditto"
            val pokemonSpeciesClass = Class.forName("com.cobblemon.mod.common.api.pokemon.PokemonSpecies")
            val pokemonSpeciesInstance = pokemonSpeciesClass.getField("INSTANCE").get(null)
            val getByName = pokemonSpeciesInstance.javaClass.getMethod("getByName", String::class.java)
            val species = getByName.invoke(pokemonSpeciesInstance, speciesName) ?: return null

            // 2. 准备 aspects
            val aspects: Set<String> = if (entry.isShiny) setOf("shiny") else emptySet()

            // 3. 获取 PokemonItem.Companion 并找 from 方法
            val pokemonItemClass = Class.forName("com.cobblemon.mod.common.item.PokemonItem")
            val companion = pokemonItemClass.getField("Companion").get(null)

            // 找 from(Species, Set, int, Vector4f) 方法
            var fromMethod: java.lang.reflect.Method? = null
            for (m in companion.javaClass.declaredMethods) {
                if (m.name == "from" && m.parameterCount == 4) {
                    val params = m.parameterTypes
                    if (params[0].name.contains("Species") && params[1] == Set::class.java) {
                        fromMethod = m
                        break
                    }
                }
            }

            // 备选: 在 pokemonItemClass 上找静态方法
            if (fromMethod == null) {
                for (m in pokemonItemClass.declaredMethods) {
                    if (m.name == "from" && m.parameterCount == 4) {
                        val params = m.parameterTypes
                        if (params[0].name.contains("Species") && params[1] == Set::class.java) {
                            fromMethod = m
                            break
                        }
                    }
                }
            }

            if (fromMethod == null) {
                println("[CobbleSpawnPool] PokemonItem.from(Species,Set,int,Vector4f) not found")
                return null
            }

            // 4. 调用 from(species, aspects, 1, null) -> NMS ItemStack
            val nmsStack = fromMethod.invoke(companion, species, aspects, 1, null)

            // 5. NMS ItemStack -> Bukkit ItemStack
            // 尝试多种 CraftBukkit 包路径
            val nmsItemStackClass = Class.forName("net.minecraft.world.item.ItemStack")
            val craftClass = tryLoadCraftItemStack()
            if (craftClass != null) {
                val asBukkitCopy = craftClass.getMethod("asBukkitCopy", nmsItemStackClass)
                return asBukkitCopy.invoke(null, nmsStack) as? ItemStack
            }
        } catch (e: Exception) {
            println("[CobbleSpawnPool] createCobblemonItem failed: ${e.javaClass.simpleName}: ${e.message}")
            e.printStackTrace()
        }
        return null
    }

    /**
     * 尝试加载 CraftItemStack 类 (兼容不同服务端版本)
     */
    private fun tryLoadCraftItemStack(): Class<*>? {
        val paths = listOf(
            "org.bukkit.craftbukkit.v1_21_R1.inventory.CraftItemStack",
            "org.bukkit.craftbukkit.v1_21_R2.inventory.CraftItemStack",
            "org.bukkit.craftbukkit.v1_21_R3.inventory.CraftItemStack",
            "org.bukkit.craftbukkit.inventory.CraftItemStack"
        )
        for (path in paths) {
            try {
                return Class.forName(path)
            } catch (_: Exception) { }
        }
        // 最后尝试: 从 Bukkit.getServer() 获取 CraftServer 包名
        try {
            val server = org.bukkit.Bukkit.getServer()
            val serverClass = server.javaClass
            val pkg = serverClass.`package`.name // e.g. "org.bukkit.craftbukkit.v1_21_R1"
            val craftPkg = pkg.substringBefore(".CraftServer").let {
                if (it.contains("craftbukkit")) it else "org.bukkit.craftbukkit"
            }
            return Class.forName("$craftPkg.inventory.CraftItemStack")
        } catch (_: Exception) { }
        return null
    }

    private fun getPokemonMaterial(entry: SpawnEntry): Material {
        return when {
            entry.isLegendary && entry.isShiny -> Material.NETHER_STAR
            entry.isLegendary -> Material.DRAGON_EGG
            entry.isShiny -> Material.GOLD_INGOT
            else -> {
                val typeStr = entry.types.firstOrNull()?.uppercase() ?: "NORMAL"
                getTypeMaterial(typeStr)
            }
        }
    }

    private fun getTypeMaterial(type: String): Material {
        return when (type.uppercase()) {
            "FIRE" -> Material.BLAZE_POWDER
            "WATER" -> Material.PRISMARINE_SHARD
            "GRASS" -> Material.OAK_LEAVES
            "ELECTRIC" -> Material.GLOWSTONE_DUST
            "ICE" -> Material.PACKED_ICE
            "FIGHTING" -> Material.IRON_SWORD
            "POISON" -> Material.SPIDER_EYE
            "GROUND" -> Material.SAND
            "FLYING" -> Material.FEATHER
            "PSYCHIC" -> Material.ENDER_PEARL
            "BUG" -> Material.SLIME_BALL
            "ROCK" -> Material.COBBLESTONE
            "GHOST" -> Material.PHANTOM_MEMBRANE
            "DRAGON" -> Material.DRAGON_BREATH
            "DARK" -> Material.COAL
            "STEEL" -> Material.IRON_INGOT
            "FAIRY" -> Material.PINK_DYE
            "NORMAL" -> Material.PAPER
            else -> Material.PAPER
        }
    }

    private fun createPrevPageItem(currentPage: Int, totalPages: Int): ItemStack {
        val material = Material.matchMaterial(
            Settings.getGuiString("prev-page.material", "ARROW")
        ) ?: Material.ARROW
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(Settings.getGuiString("prev-page.name", "&a◀ 上一页").colored())
        meta.lore = Settings.getGuiStringList("prev-page.lore").map {
            it.replace("{current_page}", "${currentPage + 1}")
                .replace("{total_pages}", "$totalPages")
                .colored()
        }
        if (currentPage <= 0) {
            meta.setDisplayName("&7◀ 上一页 (无)".colored())
        }
        item.itemMeta = meta
        return item
    }

    private fun createNextPageItem(currentPage: Int, totalPages: Int): ItemStack {
        val material = Material.matchMaterial(
            Settings.getGuiString("next-page.material", "ARROW")
        ) ?: Material.ARROW
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(Settings.getGuiString("next-page.name", "&a下一页 ▶").colored())
        meta.lore = Settings.getGuiStringList("next-page.lore").map {
            it.replace("{current_page}", "${currentPage + 1}")
                .replace("{total_pages}", "$totalPages")
                .colored()
        }
        if (currentPage >= totalPages - 1) {
            meta.setDisplayName("&7下一页 ▶ (无)".colored())
        }
        item.itemMeta = meta
        return item
    }

    private fun createManagementItem(player: Player): ItemStack {
        val item = ItemStack(Material.NETHER_STAR)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&b&l⚙ 个人管理".colored())
        val range = SpawnPoolManager.getPlayerRange(player.uniqueId)
        val filter = SpawnPoolManager.getPlayerFilter(player.uniqueId)
        val sort = SpawnPoolManager.getPlayerSort(player.uniqueId)
        val filterName = filter.displayName
        meta.lore = listOf(
            "".colored(),
            "&7检测范围: &e${range}格".colored(),
            "&7筛选: &e$filterName".colored(),
            "&7排序: &e${sort.displayName}".colored(),
            "".colored(),
            "&e点击打开个人管理页面".colored()
        )
        item.itemMeta = meta
        return item
    }

    private fun createSortItem(sortMode: com.cobblespawnpool.model.SortMode): ItemStack {
        val item = ItemStack(Material.COMPARATOR)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&6&l⇅ 排序".colored())
        val lore = mutableListOf<String>()
        lore.add("&7当前排序: &e${sortMode.displayName}".colored())
        lore.add("".colored())
        com.cobblespawnpool.model.SortMode.values().forEach { mode ->
            val prefix = if (mode == sortMode) "&a▶ " else "&7  "
            lore.add("$prefix${mode.displayName}".colored())
        }
        lore.add("".colored())
        lore.add("&e点击切换排序方式".colored())
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createShrinkRangeItem(currentRange: Int): ItemStack {
        val item = ItemStack(Material.RED_STAINED_GLASS_PANE)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&c&l- 缩小检测范围".colored())
        val lore = mutableListOf<String>()
        lore.add("&7当前范围: &e${currentRange}格".colored())
        lore.add("&7每次减少: &e${Settings.rangeStep}格".colored())
        lore.add("&7最小范围: &e${Settings.rangeMin}格".colored())
        if (Settings.rangeShrinkRefund && Settings.rangeExpandCost > 0 && VaultManager.isEnabled()) {
            lore.add("&7退还: &a${VaultManager.formatMoney(Settings.rangeExpandCost)}".colored())
        }
        lore.add("".colored())
        if (currentRange <= Settings.rangeMin) {
            lore.add("&c已达最小范围!".colored())
        } else {
            lore.add("&e点击缩小范围".colored())
        }
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createExpandRangeItem(currentRange: Int): ItemStack {
        val item = ItemStack(Material.LIME_STAINED_GLASS_PANE)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&a&l+ 扩大检测范围".colored())
        val lore = mutableListOf<String>()
        lore.add("&7当前范围: &e${currentRange}格".colored())
        lore.add("&7每次增加: &e${Settings.rangeStep}格".colored())
        lore.add("&7最大范围: &e${Settings.rangeMax}格".colored())
        if (Settings.rangeExpandCost > 0 && VaultManager.isEnabled()) {
            lore.add("&7花费: &6${VaultManager.formatMoney(Settings.rangeExpandCost)}".colored())
        }
        lore.add("".colored())
        if (currentRange >= Settings.rangeMax) {
            lore.add("&c已达最大范围!".colored())
        } else {
            lore.add("&e点击扩大范围".colored())
        }
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createInfoItem(totalCount: Int, totalPages: Int, range: Int = Settings.rangeDefault): ItemStack {
        val material = Material.matchMaterial(
            Settings.getGuiString("info.material", "BOOK")
        ) ?: Material.BOOK
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(Settings.getGuiString("info.name", "&e&l✦ 刷新池信息").colored())
        meta.lore = Settings.getGuiStringList("info.lore").map {
            it.replace("{count}", "$totalCount")
                .replace("{total_pages}", "$totalPages")
                .replace("{shiny_count}", "${SpawnPoolManager.getShinyCount()}")
                .replace("{legendary_count}", "${SpawnPoolManager.getLegendaryCount()}")
                .replace("{range}", "$range")
                .colored()
        }
        item.itemMeta = meta
        return item
    }

    private fun createRefreshItem(): ItemStack {
        val material = Material.matchMaterial(
            Settings.getGuiString("refresh.material", "SUNFLOWER")
        ) ?: Material.SUNFLOWER
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(Settings.getGuiString("refresh.name", "&b&l⟳ 手动刷新").colored())
        meta.lore = Settings.getGuiStringList("refresh.lore").map { it.colored() }
        item.itemMeta = meta
        return item
    }

    private fun createCloseItem(): ItemStack {
        val material = Material.matchMaterial(
            Settings.getGuiString("close.material", "BARRIER")
        ) ?: Material.BARRIER
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName(Settings.getGuiString("close.name", "&c&l✖ 关闭").colored())
        meta.lore = Settings.getGuiStringList("close.lore").map { it.colored() }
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
        val material = Material.matchMaterial(
            Settings.getGuiString("filter.material", "HOPPER")
        ) ?: Material.HOPPER
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.setDisplayName("&d&l⚙ 筛选".colored())
        val lore = mutableListOf<String>()
        lore.add("".colored())
        lore.add("&7点击切换筛选模式".colored())
        lore.add("".colored())
        FilterMode.values().forEach { mode ->
            val color = getFilterColor(mode)
            val prefix = if (mode == filter) "&a▶ " else "&7  "
            lore.add("$prefix$color${mode.displayName}".colored())
        }
        lore.add("".colored())
        lore.add("&e左键 &7- 切换筛选".colored())
        lore.add("&e右键 &7- 重置筛选".colored())
        meta.lore = lore
        item.itemMeta = meta
        return item
    }

    private fun createSearchItem(player: Player): ItemStack {
        val item = ItemStack(Material.NAME_TAG)
        val meta = item.itemMeta ?: return item
        val currentSearch = SpawnPoolManager.getPlayerSearch(player.uniqueId)
        meta.setDisplayName("&b&l🔍 搜索".colored())
        val lore = mutableListOf<String>()
        lore.add("".colored())
        if (!currentSearch.isNullOrBlank()) {
            lore.add("&7当前搜索: &e$currentSearch".colored())
            lore.add("".colored())
        }
        lore.add("&e左键 &7- 输入搜索关键词".colored())
        lore.add("&e右键 &7- 清除搜索".colored())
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

    fun handleSearchInput(player: Player, message: String) {
        searchPendingPlayers.remove(player.uniqueId)
        if (message == "取消" || message.equals("cancel", ignoreCase = true)) {
            player.sendMessage("&7搜索已取消".colored())
            open(player, 0)
            return
        }
        SpawnPoolManager.setPlayerSearch(player.uniqueId, message)
        player.sendMessage("&7正在搜索: &e$message".colored())
        open(player, 0)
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

    private fun startAutoRefresh(player: Player) {
        stopAutoRefresh(player)
        val task = submit(delay = Settings.refreshInterval.toLong(), period = Settings.refreshInterval.toLong()) {
            if (!player.isOnline || playerInventories[player.uniqueId] == null) {
                stopAutoRefresh(player)
                cancel()
                return@submit
            }
            val currentPage = playerPages[player.uniqueId] ?: 0
            val newInventory = buildInventory(player, currentPage)
            playerInventories[player.uniqueId] = newInventory

            submit {
                if (player.isOnline && player.openInventory.title == Settings.guiTitle.colored()) {
                    val topInv = player.openInventory.topInventory
                    for (i in 0 until topInv.size) {
                        topInv.setItem(i, newInventory.getItem(i))
                    }
                } else {
                    stopAutoRefresh(player)
                }
            }
        }
        refreshTasks[player.uniqueId] = task
    }

    private fun stopAutoRefresh(player: Player) {
        val task = refreshTasks.remove(player.uniqueId) ?: return
        try {
            task.cancel()
        } catch (_: Exception) { }
    }
}
