package dev.whersss.throwingdisc.listener

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.gui.DiscShowMenu
import dev.whersss.throwingdisc.model.DiscTier
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.Tag
import org.bukkit.block.Block
import org.bukkit.block.Container
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.event.inventory.PrepareGrindstoneEvent
import org.bukkit.event.inventory.PrepareItemCraftEvent
import org.bukkit.event.inventory.PrepareSmithingEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.world.EntitiesLoadEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.EnchantmentStorageMeta
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.Repairable
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

class DiscListener(private val plugin: ThrowingDiscPlugin) : Listener {

    private val lastThrowTick = HashMap<UUID, Long>()

    private val damageEnchants = setOf(
        Enchantment.SHARPNESS,
        Enchantment.SMITE,
        Enchantment.BANE_OF_ARTHROPODS
    )

    private val allowedBookEnchants = setOf(
        Enchantment.SHARPNESS,
        Enchantment.SMITE,
        Enchantment.BANE_OF_ARTHROPODS,
        Enchantment.FIRE_ASPECT,
        Enchantment.KNOCKBACK,
        Enchantment.LOOTING,
        Enchantment.UNBREAKING,
        Enchantment.MENDING,
        Enchantment.VANISHING_CURSE
    )

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val topInv = event.view.topInventory
        if (topInv.holder !is DiscShowMenu) return

        event.isCancelled = true

        val clickedInv = event.clickedInventory ?: return
        if (clickedInv != topInv) return
        if (!event.isLeftClick) return

        val clickedItem = event.currentItem ?: return
        val tier = plugin.itemManager.getDiscTier(clickedItem) ?: return
        val player = event.whoClicked as? Player ?: return

        val lang = plugin.localeManager.resolveLang(player)
        val disc = plugin.itemManager.createDisc(tier, lang)
        player.inventory.addItem(disc).values.forEach {
            player.world.dropItemNaturally(player.location, it)
        }
        player.playSound(player.location, Sound.ENTITY_ITEM_PICKUP, SoundCategory.MASTER, 0.5f, 1.4f)
    }

    @EventHandler
    fun onInventoryDrag(event: InventoryDragEvent) {
        if (event.view.topInventory.holder is DiscShowMenu) {
            event.isCancelled = true
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val action = event.action
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return

        val hand = event.hand ?: return
        val player = event.player
        val item = player.inventory.getItem(hand)
        val tier = plugin.itemManager.getDiscTier(item) ?: return

        val clickedBlock = event.clickedBlock
        if (action == Action.RIGHT_CLICK_BLOCK && clickedBlock != null && !player.isSneaking) {
            if (isInteractiveBlock(clickedBlock)) {
                return
            }
        }

        if (hand == EquipmentSlot.OFF_HAND) {
            val mainItem = player.inventory.itemInMainHand
            if (!mainItem.type.isAir) {
                if (plugin.itemManager.isThrowingDisc(mainItem)) return
                if (isUsableMainHandItem(mainItem.type, player, action == Action.RIGHT_CLICK_BLOCK)) return
            }
        }

        event.setUseInteractedBlock(Event.Result.DENY)
        event.setUseItemInHand(Event.Result.DENY)
        event.isCancelled = true

        val nowTick = plugin.flightManager.currentTick
        if (lastThrowTick[player.uniqueId] == nowTick) return

        if (plugin.flightManager.throwDisc(player, hand, item, tier)) {
            lastThrowTick[player.uniqueId] = nowTick
        }
    }

    @EventHandler
    fun onPrepareSmithing(event: PrepareSmithingEvent) {
        val inv = event.inventory
        val template = inv.inputTemplate
        val base = inv.inputEquipment
        val mineral = inv.inputMineral

        val baseTier = plugin.itemManager.getDiscTier(base) ?: return
        val viewer = event.view.player as? Player
        val lang = plugin.localeManager.resolveLang(viewer)

        if (baseTier == DiscTier.DIAMOND &&
            template?.type == Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE &&
            mineral?.type == Material.NETHERITE_INGOT &&
            base != null
        ) {
            event.result = plugin.itemManager.upgradeDisc(base, DiscTier.NETHERITE, lang)
        } else {
            event.result = null
        }
    }

    @EventHandler
    fun onPrepareItemCraft(event: PrepareItemCraftEvent) {
        val viewer = event.view.player as? Player
        val lang = plugin.localeManager.resolveLang(viewer)

        val currentResult = event.inventory.result
        val craftedTier = plugin.itemManager.getDiscTier(currentResult)
        if (craftedTier != null && currentResult != null) {
            val localized = currentResult.clone()
            plugin.itemManager.applyDiscMeta(localized, craftedTier, lang = lang, preserveDamageAndEnchants = true)
            event.inventory.result = localized
        }

        val items = event.inventory.matrix.filterNotNull().filter { !it.type.isAir }
        if (items.none { plugin.itemManager.isThrowingDisc(it) }) return

        if (items.size == 2) {
            val t1 = plugin.itemManager.getDiscTier(items[0])
            val t2 = plugin.itemManager.getDiscTier(items[1])
            if (t1 != null && t1 == t2) {
                val stats = t1.loadStats(plugin.config)
                val maxDur = stats.durability
                val rem1 = maxDur - ((items[0].itemMeta as? Damageable)?.damage ?: 0)
                val rem2 = maxDur - ((items[1].itemMeta as? Damageable)?.damage ?: 0)
                val combined = min(maxDur, rem1 + rem2 + (maxDur * 5 / 100))

                val repaired = plugin.itemManager.createDisc(t1, lang)
                val meta = repaired.itemMeta
                if (meta is Damageable) {
                    meta.damage = (maxDur - combined).coerceAtLeast(0)
                    repaired.itemMeta = meta
                }
                event.inventory.result = repaired
                return
            }
        }

        event.inventory.result = null
    }

    @EventHandler
    fun onPrepareGrindstone(event: PrepareGrindstoneEvent) {
        val upper = event.inventory.upperItem
        val lower = event.inventory.lowerItem
        val t1 = plugin.itemManager.getDiscTier(upper)
        val t2 = plugin.itemManager.getDiscTier(lower)

        if (t1 == null && t2 == null) return

        if (upper != null && !upper.type.isAir && lower != null && !lower.type.isAir && t1 != t2) {
            event.result = null
            return
        }

        val targetTier = t1 ?: t2 ?: return
        val currentResult = event.result ?: return
        if (!currentResult.type.isAir) {
            val viewer = event.view.player as? Player
            val lang = plugin.localeManager.resolveLang(viewer)
            plugin.itemManager.applyDiscMeta(currentResult, targetTier, lang = lang, preserveDamageAndEnchants = true)
            event.result = currentResult
        }
    }

    @Suppress("DEPRECATION")
    @EventHandler
    fun onPrepareAnvil(event: PrepareAnvilEvent) {
        val inv = event.inventory
        val first = inv.firstItem ?: return
        if (first.type.isAir) return
        val second = inv.secondItem

        val firstTier = plugin.itemManager.getDiscTier(first)
        val secondTier = plugin.itemManager.getDiscTier(second)

        if (firstTier == null && secondTier != null) {
            event.result = null
            return
        }

        if (firstTier == null) return

        val viewer = event.view.player as? Player
        val lang = plugin.localeManager.resolveLang(viewer)
        val stats = firstTier.loadStats(plugin.config)
        val renameText = event.view.renameText

        if (second == null || second.type.isAir) {
            val result = first.clone()
            val meta = result.itemMeta ?: return
            applyAnvilRename(meta, renameText, stats)
            val baseCost = (meta as? Repairable)?.repairCost ?: 0
            if (meta is Repairable) {
                meta.repairCost = baseCost * 2 + 1
            }
            result.itemMeta = meta
            plugin.itemManager.applyDiscMeta(result, firstTier, stats, lang, preserveDamageAndEnchants = true)

            val oldCustom = if (first.itemMeta?.hasDisplayName() == true) first.itemMeta?.displayName else null
            val newCustom = if (result.itemMeta?.hasDisplayName() == true) result.itemMeta?.displayName else null
            if (oldCustom == newCustom) {
                event.result = null
                return
            }

            event.view.repairCost = baseCost + 1
            event.result = result
            return
        }

        if (second.type == first.type && secondTier != firstTier) {
            event.result = null
            return
        }

        if (second.type == firstTier.craftIngredient) {
            val firstDmgMeta = first.itemMeta as? Damageable ?: return
            if (!firstDmgMeta.hasDamage() || firstDmgMeta.damage <= 0) {
                event.result = null
                return
            }

            val stepRepair = ceil(stats.durability / 4.0).toInt().coerceAtLeast(1)
            var damageLeft = firstDmgMeta.damage
            var usedUnits = 0
            while (damageLeft > 0 && usedUnits < second.amount) {
                damageLeft = max(0, damageLeft - stepRepair)
                usedUnits++
            }

            val result = first.clone()
            val meta = result.itemMeta as Damageable
            meta.damage = damageLeft
            var cost = usedUnits
            if (applyAnvilRename(meta, renameText, stats)) {
                cost += 1
            }
            val priorPenalty = (meta as? Repairable)?.repairCost ?: 0
            if (meta is Repairable) {
                meta.repairCost = priorPenalty * 2 + 1
            }
            result.itemMeta = meta
            plugin.itemManager.applyDiscMeta(result, firstTier, stats, lang, preserveDamageAndEnchants = true)

            event.view.repairItemCountCost = usedUnits
            event.view.repairCost = (priorPenalty + cost).coerceAtLeast(1)
            event.result = result
            return
        }

        if (secondTier == firstTier) {
            val result = first.clone()
            val meta = result.itemMeta ?: return
            var addedCost = 0

            if (meta is Damageable) {
                val dmg1 = meta.damage
                val dmg2 = (second.itemMeta as? Damageable)?.damage ?: 0
                if (dmg1 > 0) {
                    val rem1 = stats.durability - dmg1
                    val rem2 = stats.durability - dmg2
                    val newRem = min(stats.durability, rem1 + rem2 + (stats.durability * 12 / 100))
                    val newDmg = (stats.durability - newRem).coerceAtLeast(0)
                    if (newDmg < dmg1) {
                        meta.damage = newDmg
                        addedCost += 2
                    }
                }
            }

            addedCost += mergeEnchantsOntoDisc(meta, second.enchantments)
            if (applyAnvilRename(meta, renameText, stats)) {
                addedCost += 1
            }

            if (addedCost <= 0) {
                event.result = null
                return
            }

            val p1 = (first.itemMeta as? Repairable)?.repairCost ?: 0
            val p2 = (second.itemMeta as? Repairable)?.repairCost ?: 0
            val prior = max(p1, p2)
            if (meta is Repairable) {
                meta.repairCost = prior * 2 + 1
            }
            result.itemMeta = meta
            plugin.itemManager.applyDiscMeta(result, firstTier, stats, lang, preserveDamageAndEnchants = true)

            event.view.repairCost = (p1 + p2 + addedCost).coerceAtLeast(1)
            event.result = result
            return
        }

        if (second.type == Material.ENCHANTED_BOOK) {
            val bookMeta = second.itemMeta as? EnchantmentStorageMeta ?: return
            val stored = bookMeta.storedEnchants
            if (stored.isEmpty()) return

            val result = first.clone()
            val meta = result.itemMeta ?: return
            var addedCost = mergeEnchantsOntoDisc(meta, stored)

            if (applyAnvilRename(meta, renameText, stats)) {
                addedCost += 1
            }

            if (addedCost <= 0) {
                event.result = null
                return
            }

            val p1 = (first.itemMeta as? Repairable)?.repairCost ?: 0
            val p2 = (second.itemMeta as? Repairable)?.repairCost ?: 0
            val prior = max(p1, p2)
            if (meta is Repairable) {
                meta.repairCost = prior * 2 + 1
            }
            result.itemMeta = meta
            plugin.itemManager.applyDiscMeta(result, firstTier, stats, lang, preserveDamageAndEnchants = true)

            event.view.repairCost = (p1 + p2 + addedCost).coerceAtLeast(1)
            event.result = result
            return
        }
    }

    private fun mergeEnchantsOntoDisc(targetMeta: ItemMeta, incoming: Map<Enchantment, Int>): Int {
        var cost = 0
        for ((enchant, incLevel) in incoming) {
            if (enchant !in allowedBookEnchants) continue

            if (enchant in damageEnchants) {
                val hasConflict = targetMeta.enchants.keys.any { it in damageEnchants && it != enchant }
                if (hasConflict) {
                    cost += 1
                    continue
                }
            }

            val currentLevel = targetMeta.getEnchantLevel(enchant)
            val newLevel = when {
                currentLevel == incLevel -> min(enchant.maxLevel, currentLevel + 1)
                else -> max(currentLevel, incLevel).coerceAtMost(enchant.maxLevel)
            }

            if (newLevel > currentLevel) {
                targetMeta.addEnchant(enchant, newLevel, true)
                cost += newLevel * 2
            }
        }
        return cost
    }

    @Suppress("DEPRECATION")
    private fun applyAnvilRename(meta: ItemMeta, renameText: String?, stats: DiscTier.Stats): Boolean {
        val trimmed = renameText?.trim() ?: ""
        return if (trimmed.isEmpty() || trimmed == stats.nameEn || trimmed == stats.nameRu) {
            val hadCustom = meta.hasDisplayName()
            meta.setDisplayName(null)
            hadCustom
        } else {
            val old = if (meta.hasDisplayName()) meta.displayName else null
            val changed = old != trimmed
            meta.setDisplayName(trimmed)
            changed
        }
    }

    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        if (plugin.config.getBoolean("settings.auto-discover-recipes", true)) {
            plugin.recipeManager.discoverForPlayer(player)
        }
        plugin.flightManager.deliverOfflineReturns(player)
    }

    @EventHandler
    fun onEntityPickupItem(event: EntityPickupItemEvent) {
        val player = event.entity as? Player ?: return
        val pickedType = event.item.itemStack.type
        if (pickedType == Material.COPPER_INGOT ||
            pickedType == Material.IRON_INGOT ||
            pickedType == Material.GOLD_INGOT ||
            pickedType == Material.DIAMOND ||
            pickedType == Material.NETHERITE_INGOT
        ) {
            plugin.recipeManager.discoverForPlayer(player)
        }
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        lastThrowTick.remove(event.player.uniqueId)
        plugin.flightManager.recoverForPlayer(event.player)
    }

    @EventHandler
    fun onPlayerDeath(event: PlayerDeathEvent) {
        val recovered = plugin.flightManager.collectOnDeath(event.player)
        if (recovered.isEmpty()) return

        for (disc in recovered) {
            if (event.keepInventory) {
                event.player.inventory.addItem(disc)
            } else if (!disc.containsEnchantment(Enchantment.VANISHING_CURSE)) {
                event.drops.add(disc)
            }
        }
    }

    @EventHandler
    fun onEntitiesLoad(event: EntitiesLoadEvent) {
        for (entity in event.entities) {
            plugin.flightManager.recoverOrphanEntity(entity)
        }
    }

    private fun isUsableMainHandItem(type: Material, player: Player, clickedBlock: Boolean): Boolean {
        if (clickedBlock && type.isBlock) return true
        if (type.isEdible && (player.foodLevel < 20 || type == Material.GOLDEN_APPLE || type == Material.ENCHANTED_GOLDEN_APPLE || type == Material.CHORUS_FRUIT)) {
            return true
        }
        return when (type) {
            Material.BOW,
            Material.CROSSBOW,
            Material.SHIELD,
            Material.TRIDENT,
            Material.FISHING_ROD,
            Material.ENDER_PEARL,
            Material.ENDER_EYE,
            Material.SNOWBALL,
            Material.EGG,
            Material.WIND_CHARGE,
            Material.EXPERIENCE_BOTTLE,
            Material.POTION,
            Material.SPLASH_POTION,
            Material.LINGERING_POTION,
            Material.GLASS_BOTTLE,
            Material.BUCKET,
            Material.WATER_BUCKET,
            Material.LAVA_BUCKET,
            Material.POWDER_SNOW_BUCKET,
            Material.MILK_BUCKET,
            Material.SPYGLASS,
            Material.GOAT_HORN,
            Material.FLINT_AND_STEEL,
            Material.FIRE_CHARGE,
            Material.BONE_MEAL,
            Material.FIREWORK_ROCKET -> true
            else -> false
        }
    }

    private fun isInteractiveBlock(block: Block): Boolean {
        val type = block.type
        if (block.state is Container) return true
        if (Tag.DOORS.isTagged(type) ||
            Tag.TRAPDOORS.isTagged(type) ||
            Tag.FENCE_GATES.isTagged(type) ||
            Tag.BUTTONS.isTagged(type) ||
            Tag.BEDS.isTagged(type) ||
            Tag.ANVIL.isTagged(type) ||
            Tag.SHULKER_BOXES.isTagged(type) ||
            Tag.ALL_SIGNS.isTagged(type) ||
            Tag.CAMPFIRES.isTagged(type) ||
            Tag.CAULDRONS.isTagged(type)
        ) {
            return true
        }
        return when (type) {
            Material.CRAFTING_TABLE,
            Material.SMITHING_TABLE,
            Material.CARTOGRAPHY_TABLE,
            Material.GRINDSTONE,
            Material.LOOM,
            Material.STONECUTTER,
            Material.ENCHANTING_TABLE,
            Material.ENDER_CHEST,
            Material.BEACON,
            Material.LEVER,
            Material.REPEATER,
            Material.COMPARATOR,
            Material.DAYLIGHT_DETECTOR,
            Material.NOTE_BLOCK,
            Material.JUKEBOX,
            Material.BELL,
            Material.LECTERN,
            Material.CAKE,
            Material.COMPOSTER,
            Material.RESPAWN_ANCHOR,
            Material.DECORATED_POT,
            Material.CHISELED_BOOKSHELF,
            Material.VAULT,
            Material.SWEET_BERRY_BUSH,
            Material.CAVE_VINES,
            Material.CAVE_VINES_PLANT -> true
            else -> false
        }
    }
}
