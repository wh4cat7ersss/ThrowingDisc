package dev.whersss.throwingdisc.recipe;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;

public final class CompatChoices {
    private CompatChoices() {
    }

    @SuppressWarnings("deprecation")
    public static RecipeChoice material(Material material) {
        return new RecipeChoice.MaterialChoice(material);
    }

    @SuppressWarnings("deprecation")
    public static RecipeChoice exact(ItemStack stack) {
        return new RecipeChoice.ExactChoice(stack);
    }
}
