package dev.whersss.throwingdisc.recipe

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.model.DiscTier
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ShapedRecipe
import org.bukkit.inventory.SmithingTransformRecipe
import org.bukkit.inventory.recipe.CraftingBookCategory

class DiscRecipeManager(private val plugin: ThrowingDiscPlugin) {

    val recipeKeys = mutableListOf<NamespacedKey>()
    lateinit var netheriteSmithingKey: NamespacedKey
        private set

    fun registerAll() {
        unregisterAll()
        val defaultLang = plugin.localeManager.defaultServerLang()

        for (tier in DiscTier.entries) {
            if (!tier.craftableInTable) continue

            val key = NamespacedKey(plugin, tier.id)
            val result = plugin.itemManager.createDisc(tier, defaultLang)

            val recipe = ShapedRecipe(key, result).apply {
                shape(
                    " M ",
                    "M M",
                    " M "
                )
                setIngredient('M', tier.craftIngredient)
                category = CraftingBookCategory.EQUIPMENT
                group = "throwing_disc"
            }

            if (Bukkit.addRecipe(recipe)) {
                recipeKeys.add(key)
            }
        }

        netheriteSmithingKey = NamespacedKey(plugin, "netherite_disc_smithing")
        val diamondDisc = plugin.itemManager.createDisc(DiscTier.DIAMOND, defaultLang)
        val netheriteDisc = plugin.itemManager.createDisc(DiscTier.NETHERITE, defaultLang)

        val smithingRecipe = SmithingTransformRecipe(
            netheriteSmithingKey,
            netheriteDisc,
            CompatChoices.material(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
            CompatChoices.exact(diamondDisc),
            CompatChoices.material(Material.NETHERITE_INGOT),
            false
        )

        if (Bukkit.addRecipe(smithingRecipe)) {
            recipeKeys.add(netheriteSmithingKey)
        }

        if (plugin.config.getBoolean("settings.auto-discover-recipes", true)) {
            Bukkit.getOnlinePlayers().forEach(::discoverForPlayer)
        }
    }

    fun discoverForPlayer(player: Player) {
        if (recipeKeys.isNotEmpty()) {
            player.discoverRecipes(recipeKeys)
        }
    }

    fun unregisterAll() {
        for (key in recipeKeys) {
            Bukkit.removeRecipe(key)
        }
        recipeKeys.clear()
    }
}
