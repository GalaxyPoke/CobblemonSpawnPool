import io.izzel.taboolib.gradle.*

plugins {
    java
    kotlin("jvm") version "2.0.21"
    id("io.izzel.taboolib") version "2.0.28"
}

group = "com.cobblespawnpool"
version = "1.0.0"

taboolib {
    env {
        install(Basic)
        install(Bukkit)
        install(BukkitUtil)
        install(BukkitUI)
        install(BukkitNMS)
        install(BukkitNMSUtil)
        install(CommandHelper)
        install(MinecraftChat)
    }
    description {
        name = "CobbleSpawnPool"
        desc("宝可梦刷新池 - 查看并挑战当前刷新的野生宝可梦")
        contributors {
            name("CobbleSpawnPool Team")
        }
        dependencies {
            name("Cobblemon").optional(true)
            name("Vault").optional(true)
            name("PlaceholderAPI").optional(true)
        }
    }
    version {
        taboolib = "6.2.4-65252583"
        isSkipKotlinRelocate = true
        isSkipKotlin = true
    }
}

repositories {
    mavenCentral()
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://maven.impactdev.net/repository/development/")
    maven("https://jitpack.io")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
}

dependencies {
    compileOnly("org.spigotmc:spigot-api:1.21.1-R0.1-SNAPSHOT")
    compileOnly("com.zaxxer:HikariCP:5.1.0")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly(kotlin("stdlib"))
    compileOnly(fileTree("libs"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

kotlin {
    jvmToolchain(21)
}
