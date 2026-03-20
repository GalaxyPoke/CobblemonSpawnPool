package com.cobblespawnpool.util

import com.cobblespawnpool.model.SpawnBucket
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning

/**
 * 从 Cobblemon 的 spawn_pool_world 数据加载每个宝可梦的稀有度 bucket
 * 一个宝可梦可能有多个 spawn entry，取最稀有的 bucket
 */
object BucketLoader {

    // species name -> 最稀有的 bucket
    private var bucketCache: Map<String, SpawnBucket>? = null
    private var loadAttempted = false

    fun getBucket(speciesName: String): SpawnBucket {
        loadBuckets()
        val clean = speciesName.removePrefix("cobblemon:").lowercase().trim()
        return bucketCache?.get(clean) ?: SpawnBucket.COMMON
    }

    fun getLoadedCount(): Int = bucketCache?.size ?: 0

    private fun loadBuckets() {
        if (bucketCache != null || loadAttempted) return
        loadAttempted = true

        val map = mutableMapOf<String, SpawnBucket>()
        info("[CobbleSpawnPool] BucketLoader: 开始加载稀有度数据...")

        try {
            // 方式1: 从 Cobblemon 类加载器获取资源
            try {
                val cobblemonClass = Class.forName("com.cobblemon.mod.common.Cobblemon")
                val cl = cobblemonClass.classLoader
                info("[CobbleSpawnPool] BucketLoader: 找到 Cobblemon 类加载器: ${cl.javaClass.name}")

                val urls = cl.getResources("data/cobblemon/spawn_pool_world")
                while (urls.hasMoreElements()) {
                    val url = urls.nextElement()
                    info("[CobbleSpawnPool] BucketLoader: 资源URL: $url (protocol=${url.protocol})")
                    if (url.protocol == "jar") {
                        loadFromJarUrl(url.toString(), map)
                    } else if (url.protocol == "file") {
                        loadFromDir(java.io.File(url.toURI()), map)
                    }
                }
            } catch (e: Exception) {
                info("[CobbleSpawnPool] BucketLoader: Cobblemon类加载器方式失败: ${e.message}")
            }

            // 方式2: 直接扫描 mods 目录
            if (map.isEmpty()) {
                info("[CobbleSpawnPool] BucketLoader: 尝试直接扫描 mods 目录...")
                loadFromModsDir(map)
            }

            // 方式3: 扫描所有类加载器
            if (map.isEmpty()) {
                info("[CobbleSpawnPool] BucketLoader: 尝试所有类加载器...")
                val classLoaders = listOf(
                    Thread.currentThread().contextClassLoader,
                    BucketLoader::class.java.classLoader
                )
                for (cl in classLoaders) {
                    try {
                        val urls = cl.getResources("data/cobblemon/spawn_pool_world")
                        while (urls.hasMoreElements()) {
                            val url = urls.nextElement()
                            info("[CobbleSpawnPool] BucketLoader: CL资源: $url")
                            if (url.protocol == "jar") {
                                loadFromJarUrl(url.toString(), map)
                            }
                        }
                    } catch (_: Exception) { }
                    if (map.isNotEmpty()) break
                }
            }
        } catch (e: Exception) {
            warning("[CobbleSpawnPool] BucketLoader: 加载失败: ${e.message}")
        }

        bucketCache = map

        // 统计
        val bucketCounts = map.values.groupBy { it }.mapValues { it.value.size }
        info("[CobbleSpawnPool] BucketLoader: 加载完成! 共 ${map.size} 个宝可梦")
        bucketCounts.forEach { (bucket, count) ->
            info("[CobbleSpawnPool]   ${bucket.displayName}: $count")
        }
    }

    private fun loadFromJarUrl(jarUrl: String, map: MutableMap<String, SpawnBucket>) {
        try {
            val jarPath = jarUrl.substringAfter("jar:file:").substringBefore("!")
            info("[CobbleSpawnPool] BucketLoader: 读取JAR: $jarPath")
            // 处理 Windows 路径中可能的编码
            val decodedPath = java.net.URLDecoder.decode(jarPath, "UTF-8")
            val file = java.io.File(decodedPath)
            if (!file.exists()) {
                info("[CobbleSpawnPool] BucketLoader: JAR文件不存在: $decodedPath")
                return
            }
            loadFromJarFile(file, map)
        } catch (e: Exception) {
            warning("[CobbleSpawnPool] BucketLoader: 从JAR URL加载失败: ${e.message}")
        }
    }

    private fun loadFromJarFile(jarFile: java.io.File, map: MutableMap<String, SpawnBucket>) {
        try {
            val jar = java.util.jar.JarFile(jarFile)
            var fileCount = 0
            jar.use {
                val entries = jar.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.name.startsWith("data/cobblemon/spawn_pool_world/") && entry.name.endsWith(".json")) {
                        try {
                            val json = jar.getInputStream(entry).bufferedReader().use { it.readText() }
                            parseSpawnPoolJson(json, map)
                            fileCount++
                        } catch (_: Exception) { }
                    }
                }
            }
            info("[CobbleSpawnPool] BucketLoader: 从 ${jarFile.name} 读取了 $fileCount 个spawn文件")
        } catch (e: Exception) {
            warning("[CobbleSpawnPool] BucketLoader: 读取JAR失败: ${jarFile.name} - ${e.message}")
        }
    }

    private fun loadFromDir(dir: java.io.File, map: MutableMap<String, SpawnBucket>) {
        if (!dir.exists() || !dir.isDirectory) return
        var fileCount = 0
        dir.listFiles()?.filter { it.extension == "json" }?.forEach { file ->
            try {
                val json = file.readText()
                parseSpawnPoolJson(json, map)
                fileCount++
            } catch (_: Exception) { }
        }
        info("[CobbleSpawnPool] BucketLoader: 从目录读取了 $fileCount 个spawn文件")
    }

    private fun loadFromModsDir(map: MutableMap<String, SpawnBucket>) {
        try {
            val serverDir = java.io.File(".").canonicalFile
            info("[CobbleSpawnPool] BucketLoader: 服务器目录: $serverDir")
            val modsDir = java.io.File(serverDir, "mods")
            if (!modsDir.exists()) {
                info("[CobbleSpawnPool] BucketLoader: mods目录不存在: ${modsDir.absolutePath}")
                return
            }

            val allJars = modsDir.listFiles()?.filter { it.extension == "jar" }?.map { it.name } ?: emptyList()
            info("[CobbleSpawnPool] BucketLoader: mods目录中找到 ${allJars.size} 个JAR: ${allJars.take(5)}")

            val cobblemonJar = modsDir.listFiles()?.firstOrNull {
                it.name.lowercase().contains("cobblemon") && it.extension == "jar"
            }
            if (cobblemonJar == null) {
                info("[CobbleSpawnPool] BucketLoader: 未找到Cobblemon JAR!")
                return
            }

            info("[CobbleSpawnPool] BucketLoader: 找到 Cobblemon JAR: ${cobblemonJar.name}")
            loadFromJarFile(cobblemonJar, map)
        } catch (e: Exception) {
            warning("[CobbleSpawnPool] BucketLoader: 从mods加载失败: ${e.message}")
        }
    }

    private fun parseSpawnPoolJson(json: String, map: MutableMap<String, SpawnBucket>) {
        // 使用正则找到所有 "pokemon" 和 "bucket" 的值
        // 每个 spawn 文件的 spawns 数组中，pokemon 和 bucket 是同级字段
        val pokemonRegex = "\"pokemon\"\\s*:\\s*\"([^\"]+)\"".toRegex()
        val bucketRegex = "\"bucket\"\\s*:\\s*\"([^\"]+)\"".toRegex()

        val pokemonMatches = pokemonRegex.findAll(json).toList()
        val bucketMatches = bucketRegex.findAll(json).toList()

        // 通过位置配对: 找到每个 pokemon 后面最近的 bucket (或前面最近的)
        for (pm in pokemonMatches) {
            val pokemonPos = pm.range.first
            val species = pm.groupValues[1].removePrefix("cobblemon:").lowercase()

            // 找距离最近的 bucket
            var closestBucket: MatchResult? = null
            var closestDist = Int.MAX_VALUE
            for (bm in bucketMatches) {
                val dist = Math.abs(bm.range.first - pokemonPos)
                if (dist < closestDist) {
                    closestDist = dist
                    closestBucket = bm
                }
            }

            if (closestBucket != null) {
                val bucket = SpawnBucket.fromString(closestBucket.groupValues[1])
                val existing = map[species]
                if (existing == null || bucket.ordinal > existing.ordinal) {
                    map[species] = bucket
                }
            }
        }
    }
}
