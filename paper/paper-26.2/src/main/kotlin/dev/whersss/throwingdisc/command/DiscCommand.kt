package dev.whersss.throwingdisc.command

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.gui.DiscShowMenu
import dev.whersss.throwingdisc.model.DiscTier
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player

class DiscCommand(private val plugin: ThrowingDiscPlugin) : CommandExecutor, TabCompleter {

    private val selectors = listOf("@s", "@p", "@a", "@r", "@e")

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val lang = plugin.localeManager.resolveLang(sender)
        if (!sender.hasPermission("throwingdisc.admin")) {
            sender.sendMessage(plugin.localeManager.noPermission(lang))
            return true
        }

        if (args.isEmpty()) {
            sendHelp(sender, label)
            return true
        }

        when (args[0].lowercase()) {
            "give" -> handleGive(sender, label, args)
            "show" -> {
                val player = sender as? Player
                if (player == null) {
                    sender.sendMessage(plugin.localeManager.playersOnly(lang))
                    return true
                }
                DiscShowMenu.open(plugin, player)
            }
            "reload" -> {
                plugin.reloadPluginConfig()
                val refreshedLang = plugin.localeManager.resolveLang(sender)
                sender.sendMessage(plugin.localeManager.reloaded(refreshedLang))
            }
            else -> sendHelp(sender, label)
        }
        return true
    }

    private fun handleGive(sender: CommandSender, label: String, args: Array<out String>) {
        val senderLang = plugin.localeManager.resolveLang(sender)
        if (args.size < 2) {
            sender.sendMessage(plugin.localeManager.giveUsage(senderLang, label))
            return
        }

        val discArg: String
        val targetArg: String?

        val directTier = DiscTier.fromId(args[1])
        if (directTier != null || args[1].equals("all", ignoreCase = true)) {
            discArg = args[1]
            targetArg = args.getOrNull(2)
        } else if (args.size >= 3 && (DiscTier.fromId(args[2]) != null || args[2].equals("all", ignoreCase = true))) {
            targetArg = args[1]
            discArg = args[2]
        } else {
            sender.sendMessage(plugin.localeManager.unknownDisc(senderLang, args[1]))
            return
        }

        val targets = resolveTargets(sender, targetArg)
        if (targets.isEmpty()) {
            sender.sendMessage(plugin.localeManager.targetNotFound(senderLang))
            return
        }

        val tiersToGive = if (discArg.equals("all", ignoreCase = true)) {
            DiscTier.entries
        } else {
            listOfNotNull(DiscTier.fromId(discArg))
        }

        var recipientsCount = 0
        for (entity in targets) {
            if (entity is Player) {
                val targetLang = plugin.localeManager.resolveLang(entity)
                for (tier in tiersToGive) {
                    val disc = plugin.itemManager.createDisc(tier, targetLang)
                    entity.inventory.addItem(disc).values.forEach {
                        entity.world.dropItemNaturally(entity.location, it)
                    }
                }
                plugin.recipeManager.discoverForPlayer(entity)
                recipientsCount++
            } else if (entity is LivingEntity) {
                val firstTier = tiersToGive.firstOrNull() ?: continue
                entity.equipment?.setItemInMainHand(plugin.itemManager.createDisc(firstTier, senderLang))
                recipientsCount++
            }
        }

        if (recipientsCount == 0) {
            sender.sendMessage(plugin.localeManager.noValidRecipients(senderLang))
            return
        }

        val discTitle = if (tiersToGive.size == 1) {
            tiersToGive[0].loadStats(plugin.config).displayName(senderLang)
        } else {
            plugin.localeManager.allDiscsLabel(senderLang)
        }
        sender.sendMessage(plugin.localeManager.givenSuccess(senderLang, discTitle, recipientsCount))
    }

    private fun resolveTargets(sender: CommandSender, targetArg: String?): List<Entity> {
        if (targetArg == null) {
            return if (sender is Player) listOf(sender) else emptyList()
        }

        if (targetArg.startsWith("@")) {
            val selected = runCatching { Bukkit.selectEntities(sender, targetArg) }.getOrDefault(emptyList())
            val players = selected.filterIsInstance<Player>()
            return if (players.isNotEmpty()) players else selected.filterIsInstance<LivingEntity>()
        }

        val exactPlayer = Bukkit.getPlayerExact(targetArg)
        return if (exactPlayer != null) listOf(exactPlayer) else emptyList()
    }

    private fun sendHelp(sender: CommandSender, label: String) {
        val lang = plugin.localeManager.resolveLang(sender)
        plugin.localeManager.helpLines(lang, label).forEach(sender::sendMessage)
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>
    ): List<String> {
        if (!sender.hasPermission("throwingdisc.admin")) return emptyList()

        val discIds = DiscTier.entries.map { it.id } + "all"
        return when (args.size) {
            1 -> listOf("give", "show", "reload").filter { it.startsWith(args[0], ignoreCase = true) }
            2 -> if (args[0].equals("give", ignoreCase = true)) {
                discIds.filter { it.startsWith(args[1], ignoreCase = true) }
            } else {
                emptyList()
            }
            3 -> if (args[0].equals("give", ignoreCase = true)) {
                (selectors + Bukkit.getOnlinePlayers().map { it.name })
                    .filter { it.startsWith(args[2], ignoreCase = true) }
            } else {
                emptyList()
            }
            else -> emptyList()
        }
    }
}
