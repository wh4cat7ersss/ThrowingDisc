package dev.whersss.throwingdisc.gui

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.locale.Lang
import dev.whersss.throwingdisc.model.DiscTier
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder

class DiscShowMenu(plugin: ThrowingDiscPlugin, lang: Lang) : InventoryHolder {

    private val inventory: Inventory = Bukkit.createInventory(
        this,
        InventoryType.HOPPER,
        plugin.localeManager.menuTitle(lang)
    )

    init {
        DiscTier.entries.forEachIndexed { index, tier ->
            if (index < inventory.size) {
                inventory.setItem(index, plugin.itemManager.createDisc(tier, lang))
            }
        }
    }

    override fun getInventory(): Inventory = inventory

    companion object {
        fun open(plugin: ThrowingDiscPlugin, player: Player) {
            val lang = plugin.localeManager.resolveLang(player)
            player.openInventory(DiscShowMenu(plugin, lang).inventory)
        }
    }
}
