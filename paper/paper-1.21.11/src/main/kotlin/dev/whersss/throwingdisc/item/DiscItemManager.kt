package dev.whersss.throwingdisc.item

import com.google.common.collect.HashMultimap
import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.locale.Lang
import dev.whersss.throwingdisc.model.DiscTier
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.Repairable
import org.bukkit.persistence.PersistentDataType
import java.util.concurrent.ThreadLocalRandom

class DiscItemManager(private val plugin: ThrowingDiscPlugin) {

    val tierKey = NamespacedKey(plugin, "disc_tier")

    private val baseAttackDamageKey = NamespacedKey.minecraft("base_attack_damage")
    private val baseAttackSpeedKey = NamespacedKey.minecraft("base_attack_speed")

    fun createDisc(tier: DiscTier, lang: Lang = plugin.localeManager.defaultServerLang()): ItemStack {
        val stats = tier.loadStats(plugin.config)
        val stack = ItemStack(tier.hoeMaterial, 1)
        applyDiscMeta(stack, tier, stats, lang, preserveDamageAndEnchants = false)
        return stack
    }

    @Suppress("DEPRECATION")
    fun applyDiscMeta(
        stack: ItemStack,
        tier: DiscTier,
        stats: DiscTier.Stats = tier.loadStats(plugin.config),
        lang: Lang = plugin.localeManager.defaultServerLang(),
        preserveDamageAndEnchants: Boolean = true
    ) {
        val meta = stack.itemMeta ?: return
        val existingDamage = if (preserveDamageAndEnchants && meta is Damageable && meta.hasDamage()) meta.damage else 0

        val cmdComponent = meta.customModelDataComponent
        cmdComponent.floats = listOf(stats.customModelData.toFloat())
        meta.setCustomModelDataComponent(cmdComponent)

        meta.persistentDataContainer.set(tierKey, PersistentDataType.STRING, tier.id)
        meta.setItemName(stats.displayName(lang))
        meta.setRarity(tier.rarity)

        if (tier.fireResistant) {
            meta.isFireResistant = true
        }

        if (meta is Damageable) {
            meta.setMaxDamage(stats.durability)
            if (preserveDamageAndEnchants && existingDamage > 0) {
                meta.damage = existingDamage.coerceAtMost(stats.durability - 1)
            }
        }

        val tool = meta.tool
        tool.rules.toList().forEach { tool.removeRule(it) }
        tool.defaultMiningSpeed = 1.0f
        tool.damagePerBlock = 0
        meta.setTool(tool)

        val modifiers = HashMultimap.create<Attribute, AttributeModifier>()
        modifiers.put(
            Attribute.ATTACK_DAMAGE,
            AttributeModifier(
                baseAttackDamageKey,
                stats.meleeDamage - 1.0,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlotGroup.MAINHAND
            )
        )
        modifiers.put(
            Attribute.ATTACK_SPEED,
            AttributeModifier(
                baseAttackSpeedKey,
                stats.attackSpeed - 4.0,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlotGroup.MAINHAND
            )
        )
        meta.attributeModifiers = modifiers

        stack.itemMeta = meta
    }

    fun getDiscTier(stack: ItemStack?): DiscTier? {
        if (stack == null || stack.type.isAir || !stack.hasItemMeta()) return null
        val meta = stack.itemMeta ?: return null

        val pdcId = meta.persistentDataContainer.get(tierKey, PersistentDataType.STRING)
        if (pdcId != null) {
            return DiscTier.fromId(pdcId)
        }

        val cmdFloats = meta.customModelDataComponent.floats
        if (cmdFloats.isNotEmpty()) {
            return DiscTier.fromMaterialAndCmd(stack.type, cmdFloats[0], plugin.config)
        }
        return null
    }

    fun isThrowingDisc(stack: ItemStack?): Boolean = getDiscTier(stack) != null

    fun damageDisc(stack: ItemStack, amount: Int, tier: DiscTier): Boolean {
        if (amount <= 0) return false
        val meta = stack.itemMeta as? Damageable ?: return false
        val unbreaking = meta.getEnchantLevel(Enchantment.UNBREAKING)

        var appliedDamage = 0
        repeat(amount) {
            if (unbreaking <= 0 || ThreadLocalRandom.current().nextInt(unbreaking + 1) == 0) {
                appliedDamage++
            }
        }
        if (appliedDamage <= 0) return false

        val maxDamage = if (meta.hasMaxDamage()) meta.maxDamage else tier.loadStats(plugin.config).durability
        val newDamage = meta.damage + appliedDamage
        if (newDamage >= maxDamage) {
            return true
        }

        meta.damage = newDamage
        stack.itemMeta = meta
        return false
    }

    @Suppress("DEPRECATION")
    fun upgradeDisc(
        baseStack: ItemStack,
        targetTier: DiscTier,
        lang: Lang = plugin.localeManager.defaultServerLang()
    ): ItemStack {
        val result = createDisc(targetTier, lang)
        val baseMeta = baseStack.itemMeta ?: return result
        val resultMeta = result.itemMeta ?: return result

        if (baseMeta.hasDisplayName()) {
            resultMeta.setDisplayName(baseMeta.displayName)
        }

        for ((enchant, level) in baseMeta.enchants) {
            resultMeta.addEnchant(enchant, level, true)
        }

        if (baseMeta is Damageable && resultMeta is Damageable && baseMeta.hasDamage()) {
            val maxDur = targetTier.loadStats(plugin.config).durability
            resultMeta.damage = baseMeta.damage.coerceAtMost(maxDur - 1)
        }

        if (baseMeta is Repairable && resultMeta is Repairable && baseMeta.hasRepairCost()) {
            resultMeta.repairCost = baseMeta.repairCost
        }

        result.itemMeta = resultMeta
        return result
    }

    fun serializeItem(stack: ItemStack): String {
        val yaml = YamlConfiguration()
        yaml.set("i", stack)
        return yaml.saveToString()
    }

    fun deserializeItem(data: String): ItemStack? {
        val yaml = YamlConfiguration()
        return runCatching {
            yaml.loadFromString(data)
            yaml.getItemStack("i")
        }.getOrNull()
    }
}
