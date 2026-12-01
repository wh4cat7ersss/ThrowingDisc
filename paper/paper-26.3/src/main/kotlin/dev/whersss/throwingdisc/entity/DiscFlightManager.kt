package dev.whersss.throwingdisc.entity

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.model.DiscTier
import dev.whersss.throwingdisc.sound.DiscSoundManager.DiscSound
import org.bukkit.*
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Display
import org.bukkit.entity.Entity
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.scheduler.BukkitTask
import java.io.File
import java.util.UUID

class DiscFlightManager(private val plugin: ThrowingDiscPlugin) {

    val activeDiscMarkerKey = NamespacedKey(plugin, "active_disc")
    val ownerUuidKey = NamespacedKey(plugin, "disc_owner")
    val serializedItemKey = NamespacedKey(plugin, "disc_item_yaml")

    var currentTick: Long = 0L
        private set

    private val activeDiscs = mutableListOf<ActiveDisc>()
    private var tickTask: BukkitTask? = null

    private val pendingFile = File(plugin.dataFolder, "pending-returns.yml")
    private val pendingReturns = HashMap<UUID, MutableList<String>>()

    fun start() {
        loadPendingReturns()

        for (world in Bukkit.getWorlds()) {
            for (entity in world.entities) {
                recoverOrphanEntity(entity)
            }
        }

        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, Runnable {
            currentTick++
            if (activeDiscs.isEmpty()) return@Runnable
            val iterator = activeDiscs.iterator()
            while (iterator.hasNext()) {
                val disc = iterator.next()
                if (!disc.tick()) {
                    iterator.remove()
                }
            }
        }, 1L, 1L)
    }

    fun shutdown() {
        tickTask?.cancel()
        tickTask = null

        for (disc in activeDiscs.toList()) {
            disc.recoverOrDrop()
            disc.cleanupDisplay()
        }
        activeDiscs.clear()
        savePendingReturns()
    }

    fun throwDisc(player: Player, hand: EquipmentSlot, stackInHand: ItemStack, tier: DiscTier): Boolean {
        if (player.hasCooldown(stackInHand.type)) return false

        val stats = tier.loadStats(plugin.config)
        val lang = plugin.localeManager.resolveLang(player)
        val creative = player.gameMode == GameMode.CREATIVE
        val thrownStack = stackInHand.clone().apply { amount = 1 }
        plugin.itemManager.applyDiscMeta(thrownStack, tier, stats, lang, preserveDamageAndEnchants = true)

        val hotbarSlot = player.inventory.heldItemSlot

        if (stats.cooldownTicks > 0) {
            player.setCooldown(stackInHand.type, stats.cooldownTicks)
        }

        if (hand == EquipmentSlot.OFF_HAND) {
            player.swingOffHand()
        } else {
            player.swingMainHand()
        }

        plugin.soundManager.play(player.location, DiscSound.THROW)
        player.incrementStatistic(Statistic.USE_ITEM, stackInHand.type)

        if (!creative) {
            stackInHand.amount -= 1
        }

        val spawnLoc = player.eyeLocation.subtract(0.0, 0.14, 0.0).apply {
            this.yaw = 0f
            this.pitch = 0f
        }
        val initialVelocity = player.eyeLocation.direction.normalize().multiply(stats.throwSpeed)

        val display = player.world.spawn(spawnLoc, ItemDisplay::class.java) { entity ->
            entity.setItemStack(thrownStack.clone())
            entity.itemDisplayTransform = ItemDisplay.ItemDisplayTransform.FIXED
            entity.billboard = Display.Billboard.FIXED
            entity.teleportDuration = 1
            entity.interpolationDuration = 1
            entity.interpolationDelay = 0
            entity.viewRange = 1.5f
            entity.shadowRadius = 0.3f
            entity.shadowStrength = 0.55f
            entity.isPersistent = true

            val pdc = entity.persistentDataContainer
            pdc.set(activeDiscMarkerKey, PersistentDataType.BYTE, 1.toByte())
            pdc.set(ownerUuidKey, PersistentDataType.STRING, player.uniqueId.toString())
            if (!creative) {
                pdc.set(serializedItemKey, PersistentDataType.STRING, plugin.itemManager.serializeItem(thrownStack))
            }
        }

        val activeDisc = ActiveDisc(
            plugin = plugin,
            ownerUuid = player.uniqueId,
            itemStack = thrownStack,
            tier = tier,
            stats = stats,
            thrownHand = hand,
            thrownHotbarSlot = hotbarSlot,
            creativeThrow = creative,
            display = display,
            initialPosition = spawnLoc,
            initialVelocity = initialVelocity
        )

        activeDiscs.add(activeDisc)
        return true
    }

    fun recoverForPlayer(player: Player): Int {
        var count = 0
        val iterator = activeDiscs.iterator()
        while (iterator.hasNext()) {
            val disc = iterator.next()
            if (disc.ownerUuid == player.uniqueId) {
                disc.giveToPlayer(player)
                disc.cleanupDisplay()
                iterator.remove()
                count++
            }
        }
        return count
    }

    fun collectOnDeath(player: Player): List<ItemStack> {
        val recovered = mutableListOf<ItemStack>()
        val lang = plugin.localeManager.resolveLang(player)
        val iterator = activeDiscs.iterator()
        while (iterator.hasNext()) {
            val disc = iterator.next()
            if (disc.ownerUuid == player.uniqueId) {
                if (!disc.creativeThrow) {
                    plugin.itemManager.applyDiscMeta(disc.itemStack, disc.tier, disc.stats, lang, preserveDamageAndEnchants = true)
                    recovered.add(disc.itemStack)
                }
                disc.cleanupDisplay()
                iterator.remove()
            }
        }
        return recovered
    }

    fun recoverOrphanEntity(entity: Entity) {
        if (entity !is ItemDisplay) return
        if (activeDiscs.any { it.display.uniqueId == entity.uniqueId }) return

        val pdc = entity.persistentDataContainer
        if (!pdc.has(activeDiscMarkerKey, PersistentDataType.BYTE)) return

        val ownerStr = pdc.get(ownerUuidKey, PersistentDataType.STRING)
        val itemYaml = pdc.get(serializedItemKey, PersistentDataType.STRING)
        entity.remove()

        if (ownerStr != null && itemYaml != null) {
            val ownerUuid = runCatching { UUID.fromString(ownerStr) }.getOrNull() ?: return
            val stack = plugin.itemManager.deserializeItem(itemYaml) ?: return
            val online = Bukkit.getPlayer(ownerUuid)
            if (online != null && online.isOnline && !online.isDead) {
                val tier = plugin.itemManager.getDiscTier(stack)
                if (tier != null) {
                    val lang = plugin.localeManager.resolveLang(online)
                    plugin.itemManager.applyDiscMeta(stack, tier, lang = lang, preserveDamageAndEnchants = true)
                }
                val leftovers = online.inventory.addItem(stack)
                leftovers.values.forEach { online.world.dropItemNaturally(online.location, it) }
            } else {
                queueOfflineReturn(ownerUuid, stack)
            }
        }
    }

    fun queueOfflineReturn(ownerUuid: UUID, stack: ItemStack) {
        pendingReturns.getOrPut(ownerUuid) { mutableListOf() }.add(plugin.itemManager.serializeItem(stack))
        savePendingReturns()
    }

    @Suppress("DEPRECATION")
    fun deliverOfflineReturns(player: Player) {
        val list = pendingReturns.remove(player.uniqueId) ?: return
        val lang = plugin.localeManager.resolveLang(player)
        for (yamlStr in list) {
            val stack = plugin.itemManager.deserializeItem(yamlStr) ?: continue
            val tier = plugin.itemManager.getDiscTier(stack)
            if (tier != null) {
                plugin.itemManager.applyDiscMeta(stack, tier, lang = lang, preserveDamageAndEnchants = true)
            }
            val leftovers = player.inventory.addItem(stack)
            for (drop in leftovers.values) {
                val itemEnt = player.world.dropItemNaturally(player.location, drop)
                if (tier?.fireResistant == true) itemEnt.isInvulnerable = true
            }
        }
        savePendingReturns()
    }

    private fun loadPendingReturns() {
        pendingReturns.clear()
        if (!pendingFile.exists()) return
        val yaml = YamlConfiguration.loadConfiguration(pendingFile)
        for (key in yaml.getKeys(false)) {
            val uuid = runCatching { UUID.fromString(key) }.getOrNull() ?: continue
            val entries = yaml.getStringList(key).toMutableList()
            if (entries.isNotEmpty()) {
                pendingReturns[uuid] = entries
            }
        }
    }

    private fun savePendingReturns() {
        if (pendingReturns.isEmpty()) {
            if (pendingFile.exists()) pendingFile.delete()
            return
        }
        plugin.dataFolder.mkdirs()
        val yaml = YamlConfiguration()
        for ((uuid, list) in pendingReturns) {
            yaml.set(uuid.toString(), list)
        }
        runCatching { yaml.save(pendingFile) }
    }
}
