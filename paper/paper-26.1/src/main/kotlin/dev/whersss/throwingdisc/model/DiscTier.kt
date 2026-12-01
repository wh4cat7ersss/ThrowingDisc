package dev.whersss.throwingdisc.model

import dev.whersss.throwingdisc.locale.Lang
import org.bukkit.Material
import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.inventory.ItemRarity

enum class DiscTier(
    val id: String,
    val shortAlias: String,
    val hoeMaterial: Material,
    val craftIngredient: Material,
    val defaultNameEn: String,
    val defaultNameRu: String,
    val defaultCmd: Int,
    val defaultThrownDamage: Double,
    val defaultMeleeDamage: Double,
    val defaultAttackSpeed: Double,
    val defaultDurability: Int,
    val defaultMaxBounces: Int,
    val defaultThrowSpeed: Double,
    val defaultOutwardTicks: Int,
    val defaultCooldownTicks: Int,
    val fireResistant: Boolean = false,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val craftableInTable: Boolean = true
) {
    COPPER(
        id = "copper_disc",
        shortAlias = "copper",
        hoeMaterial = Material.COPPER_HOE,
        craftIngredient = Material.COPPER_INGOT,
        defaultNameEn = "Copper Throwing Disc",
        defaultNameRu = "Медный метательный диск",
        defaultCmd = 1,
        defaultThrownDamage = 5.0,
        defaultMeleeDamage = 4.0,
        defaultAttackSpeed = 1.6,
        defaultDurability = 190,
        defaultMaxBounces = 4,
        defaultThrowSpeed = 1.10,
        defaultOutwardTicks = 24,
        defaultCooldownTicks = 10
    ),
    IRON(
        id = "iron_disc",
        shortAlias = "iron",
        hoeMaterial = Material.IRON_HOE,
        craftIngredient = Material.IRON_INGOT,
        defaultNameEn = "Iron Throwing Disc",
        defaultNameRu = "Железный метательный диск",
        defaultCmd = 1,
        defaultThrownDamage = 6.0,
        defaultMeleeDamage = 5.0,
        defaultAttackSpeed = 1.6,
        defaultDurability = 250,
        defaultMaxBounces = 5,
        defaultThrowSpeed = 1.12,
        defaultOutwardTicks = 25,
        defaultCooldownTicks = 10
    ),
    GOLDEN(
        id = "golden_disc",
        shortAlias = "golden",
        hoeMaterial = Material.GOLDEN_HOE,
        craftIngredient = Material.GOLD_INGOT,
        defaultNameEn = "Golden Throwing Disc",
        defaultNameRu = "Золотой метательный диск",
        defaultCmd = 1,
        defaultThrownDamage = 4.5,
        defaultMeleeDamage = 3.5,
        defaultAttackSpeed = 1.8,
        defaultDurability = 64,
        defaultMaxBounces = 6,
        defaultThrowSpeed = 1.28,
        defaultOutwardTicks = 24,
        defaultCooldownTicks = 8
    ),
    DIAMOND(
        id = "diamond_disc",
        shortAlias = "diamond",
        hoeMaterial = Material.DIAMOND_HOE,
        craftIngredient = Material.DIAMOND,
        defaultNameEn = "Diamond Throwing Disc",
        defaultNameRu = "Алмазный метательный диск",
        defaultCmd = 1,
        defaultThrownDamage = 7.0,
        defaultMeleeDamage = 6.0,
        defaultAttackSpeed = 1.6,
        defaultDurability = 1561,
        defaultMaxBounces = 6,
        defaultThrowSpeed = 1.15,
        defaultOutwardTicks = 26,
        defaultCooldownTicks = 10
    ),
    NETHERITE(
        id = "netherite_disc",
        shortAlias = "netherite",
        hoeMaterial = Material.NETHERITE_HOE,
        craftIngredient = Material.NETHERITE_INGOT,
        defaultNameEn = "Netherite Throwing Disc",
        defaultNameRu = "Незеритовый метательный диск",
        defaultCmd = 1,
        defaultThrownDamage = 8.0,
        defaultMeleeDamage = 7.0,
        defaultAttackSpeed = 1.6,
        defaultDurability = 2031,
        defaultMaxBounces = 7,
        defaultThrowSpeed = 1.20,
        defaultOutwardTicks = 28,
        defaultCooldownTicks = 10,
        fireResistant = true,
        craftableInTable = false
    );

    data class Stats(
        val nameEn: String,
        val nameRu: String,
        val customModelData: Int,
        val thrownDamage: Double,
        val meleeDamage: Double,
        val attackSpeed: Double,
        val durability: Int,
        val maxBounces: Int,
        val throwSpeed: Double,
        val outwardTicks: Int,
        val cooldownTicks: Int
    ) {
        fun displayName(lang: Lang): String = when (lang) {
            Lang.RU -> nameRu
            Lang.EN -> nameEn
        }
    }

    fun loadStats(config: FileConfiguration): Stats {
        val path = "tiers.$id"
        return Stats(
            nameEn = config.getString("$path.name-en", defaultNameEn) ?: defaultNameEn,
            nameRu = config.getString("$path.name-ru", defaultNameRu) ?: defaultNameRu,
            customModelData = config.getInt("$path.custom-model-data", defaultCmd),
            thrownDamage = config.getDouble("$path.thrown-damage", defaultThrownDamage),
            meleeDamage = config.getDouble("$path.melee-damage", defaultMeleeDamage),
            attackSpeed = config.getDouble("$path.attack-speed", defaultAttackSpeed),
            durability = config.getInt("$path.durability", defaultDurability).coerceAtLeast(1),
            maxBounces = config.getInt("$path.max-bounces", defaultMaxBounces).coerceAtLeast(0),
            throwSpeed = config.getDouble("$path.throw-speed", defaultThrowSpeed).coerceAtLeast(0.2),
            outwardTicks = config.getInt("$path.outward-ticks", defaultOutwardTicks).coerceAtLeast(5),
            cooldownTicks = config.getInt("$path.cooldown-ticks", defaultCooldownTicks).coerceAtLeast(0)
        )
    }

    companion object {
        fun fromId(input: String?): DiscTier? {
            if (input == null) return null
            return entries.firstOrNull {
                it.id.equals(input, ignoreCase = true) ||
                    it.shortAlias.equals(input, ignoreCase = true) ||
                    it.name.equals(input, ignoreCase = true)
            }
        }

        fun fromMaterialAndCmd(material: Material, cmdFloat: Float, config: FileConfiguration): DiscTier? {
            val cmdInt = cmdFloat.toInt()
            if (cmdFloat != cmdInt.toFloat()) return null
            return entries.firstOrNull { tier ->
                tier.hoeMaterial == material && tier.loadStats(config).customModelData == cmdInt
            }
        }
    }
}
