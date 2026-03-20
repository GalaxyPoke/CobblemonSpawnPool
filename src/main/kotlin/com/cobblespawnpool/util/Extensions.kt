package com.cobblespawnpool.util

import org.bukkit.ChatColor
import org.bukkit.entity.Player

fun String.colored(): String {
    return ChatColor.translateAlternateColorCodes('&', this)
}

fun Player.sendColored(message: String) {
    this.sendMessage(message.colored())
}

fun Player.sendPrefixed(prefix: String, message: String) {
    this.sendMessage("${prefix}${message}".colored())
}

fun Double.format(decimals: Int = 1): String {
    return "%.${decimals}f".format(this)
}

fun Long.toTimeAgo(): String {
    val seconds = (System.currentTimeMillis() - this) / 1000
    return when {
        seconds < 60 -> "${seconds}秒前"
        seconds < 3600 -> "${seconds / 60}分钟前"
        seconds < 86400 -> "${seconds / 3600}小时前"
        else -> "${seconds / 86400}天前"
    }
}

fun Int.toRoman(): String {
    val values = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
    val symbols = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
    val sb = StringBuilder()
    var remaining = this
    for (i in values.indices) {
        while (remaining >= values[i]) {
            sb.append(symbols[i])
            remaining -= values[i]
        }
    }
    return sb.toString()
}
