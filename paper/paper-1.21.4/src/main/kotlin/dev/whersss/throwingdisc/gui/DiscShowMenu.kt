package dev.whersss.throwingdisc.gui

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.model.DiscTier
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder

class DiscShowMenu(plugin: ThrowingDiscPlugin) : InventoryHolder {

    private val inventory: Inventory = Bukkit.createInventory(
        this,
        InventoryType.HOPPER,
        Component.text("Метательные диски")
    )

    init {
        DiscTier.entries.forEachIndexed { index, tier ->
            if (index < inventory.size) {
                inventory.setItem(index, plugin.itemManager.createDisc(tier))
            }
        }
    }

    override fun getInventory(): Inventory = inventory

    companion object {
        fun open(plugin: ThrowingDiscPlugin, player: Player) {
            player.openInventory(DiscShowMenu(plugin).inventory)
        }
    }
}
