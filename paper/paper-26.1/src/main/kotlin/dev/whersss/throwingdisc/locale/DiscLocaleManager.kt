package dev.whersss.throwingdisc.locale

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import org.bukkit.ChatColor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

enum class Lang {
    EN,
    RU
}

class DiscLocaleManager(private val plugin: ThrowingDiscPlugin) {

    fun resolveLang(sender: CommandSender?): Lang {
        val mode = plugin.config.getString("settings.language", "auto")?.trim()?.lowercase() ?: "auto"
        return when (mode) {
            "ru", "ru_ru", "russian" -> Lang.RU
            "en", "en_us", "english" -> Lang.EN
            else -> {
                val player = sender as? Player ?: return Lang.EN
                val clientLocale = runCatching { player.locale }.getOrDefault("en_us")
                if (clientLocale.startsWith("ru", ignoreCase = true)) Lang.RU else Lang.EN
            }
        }
    }

    fun defaultServerLang(): Lang {
        val mode = plugin.config.getString("settings.language", "auto")?.trim()?.lowercase() ?: "auto"
        return if (mode == "ru" || mode == "ru_ru" || mode == "russian") Lang.RU else Lang.EN
    }

    fun menuTitle(lang: Lang): String = when (lang) {
        Lang.RU -> "Метательные диски"
        Lang.EN -> "Throwing Discs"
    }

    fun noPermission(lang: Lang): String = when (lang) {
        Lang.RU -> "${ChatColor.RED}У вас нет прав для выполнения этой команды."
        Lang.EN -> "${ChatColor.RED}You do not have permission to execute this command."
    }

    fun playersOnly(lang: Lang): String = when (lang) {
        Lang.RU -> "${ChatColor.RED}Команда доступна только игрокам."
        Lang.EN -> "${ChatColor.RED}This command can only be used by players."
    }

    fun reloaded(lang: Lang): String = when (lang) {
        Lang.RU -> "${ChatColor.GREEN}Конфигурация ThrowingDisc перезагружена."
        Lang.EN -> "${ChatColor.GREEN}ThrowingDisc configuration reloaded."
    }

    fun giveUsage(lang: Lang, label: String): String = when (lang) {
        Lang.RU -> "${ChatColor.YELLOW}Использование: /$label give <copper_disc|iron_disc|golden_disc|diamond_disc|netherite_disc> [@s/@p/@a/@e/ник]"
        Lang.EN -> "${ChatColor.YELLOW}Usage: /$label give <copper_disc|iron_disc|golden_disc|diamond_disc|netherite_disc> [@s/@p/@a/@e/player]"
    }

    fun unknownDisc(lang: Lang, arg: String): String = when (lang) {
        Lang.RU -> "${ChatColor.RED}Неизвестный диск '$arg'. Доступно: copper_disc, iron_disc, golden_disc, diamond_disc, netherite_disc"
        Lang.EN -> "${ChatColor.RED}Unknown disc '$arg'. Available: copper_disc, iron_disc, golden_disc, diamond_disc, netherite_disc"
    }

    fun targetNotFound(lang: Lang): String = when (lang) {
        Lang.RU -> "${ChatColor.RED}Цель не найдена."
        Lang.EN -> "${ChatColor.RED}Target not found."
    }

    fun noValidRecipients(lang: Lang): String = when (lang) {
        Lang.RU -> "${ChatColor.RED}Подходящие получатели не найдены."
        Lang.EN -> "${ChatColor.RED}No valid recipients found."
    }

    fun givenSuccess(lang: Lang, discTitle: String, count: Int): String = when (lang) {
        Lang.RU -> "${ChatColor.GREEN}Выдано «$discTitle» ($count шт.)."
        Lang.EN -> "${ChatColor.GREEN}Gave \"$discTitle\" ($count)."
    }

    fun allDiscsLabel(lang: Lang): String = when (lang) {
        Lang.RU -> "все метательные диски"
        Lang.EN -> "all throwing discs"
    }

    fun helpLines(lang: Lang, label: String): List<String> = when (lang) {
        Lang.RU -> listOf(
            "${ChatColor.YELLOW}/$label give <вид_диска> [@s/@p/@a/@e/ник]",
            "${ChatColor.YELLOW}/$label show",
            "${ChatColor.YELLOW}/$label reload"
        )
        Lang.EN -> listOf(
            "${ChatColor.YELLOW}/$label give <disc_id> [@s/@p/@a/@e/player]",
            "${ChatColor.YELLOW}/$label show",
            "${ChatColor.YELLOW}/$label reload"
        )
    }
}
