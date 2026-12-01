package dev.whersss.throwingdisc.entity

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import dev.whersss.throwingdisc.model.DiscTier
import dev.whersss.throwingdisc.sound.DiscSoundManager.DiscSound
import org.bukkit.*
import org.bukkit.block.Bell
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.block.data.Powerable
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.*
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Transformation
import org.bukkit.util.Vector
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class ActiveDisc(
    private val plugin: ThrowingDiscPlugin,
    val ownerUuid: UUID,
    val itemStack: ItemStack,
    val tier: DiscTier,
    val stats: DiscTier.Stats,
    val thrownHand: EquipmentSlot,
    val thrownHotbarSlot: Int,
    val creativeThrow: Boolean,
    val display: ItemDisplay,
    initialPosition: Location,
    initialVelocity: Vector
) {
    var position: Location = initialPosition.clone()
        private set

    var velocity: Vector = initialVelocity.clone()
        private set

    var returning: Boolean = false
        private set

    var flightTicks: Int = 0
        private set

    private var returnTicks: Int = 0
    var bounces: Int = 0
        private set

    private var maxOutwardTicks: Int = stats.outwardTicks
    private val hitEntities = HashSet<UUID>()
    private val previousRotation = Quaternionf()
    var finished: Boolean = false
        private set

    init {
        updateDisplayTransform(0f)
    }

    fun tick(): Boolean {
        if (finished) return false
        if (!display.isValid || display.isDead) {
            recoverOrDrop()
            finished = true
            return false
        }

        flightTicks++
        val maxTotalTicks = plugin.config.getInt("settings.max-total-flight-ticks", 240)
        if (flightTicks > maxTotalTicks) {
            recoverOrDrop()
            cleanupDisplay()
            finished = true
            return false
        }

        val owner = Bukkit.getPlayer(ownerUuid)

        if (returning) {
            return tickReturning(owner)
        }

        if (flightTicks >= maxOutwardTicks) {
            startReturning()
            return tickReturning(owner)
        }

        return tickOutward(owner)
    }

    private fun tickOutward(owner: Player?): Boolean {
        val world = position.world ?: run {
            recoverOrDrop()
            cleanupDisplay()
            finished = true
            return false
        }

        val speed = velocity.length()
        if (speed < 1.0e-4) {
            startReturning()
            return true
        }

        val dir = velocity.clone().normalize()
        val blockHit = world.rayTraceBlocks(position, dir, speed, FluidCollisionMode.NEVER, true)

        val endPos = if (blockHit != null) {
            blockHit.hitPosition.toLocation(world)
        } else {
            position.clone().add(velocity)
        }

        if (!sweepEntities(world, position, endPos, owner)) {
            cleanupDisplay()
            finished = true
            return false
        }

        if (returning) {
            moveDisplayTo(position)
            return true
        }

        if (blockHit != null && blockHit.hitBlock != null && blockHit.hitBlockFace != null) {
            handleBlockCollision(blockHit.hitBlock!!, blockHit.hitBlockFace!!, blockHit.hitPosition.toLocation(world))
        } else {
            position = endPos
        }

        moveDisplayTo(position)
        return true
    }

    private fun tickReturning(owner: Player?): Boolean {
        returnTicks++

        if (owner == null || !owner.isOnline || owner.isDead || owner.world != position.world) {
            recoverOrDrop()
            cleanupDisplay()
            finished = true
            return false
        }

        val targetLoc = owner.eyeLocation.subtract(0.0, 0.22, 0.0)
        val toOwner = targetLoc.toVector().subtract(position.toVector())
        val dist = toOwner.length()

        if (dist < 1.35) {
            giveToPlayer(owner)
            plugin.soundManager.play(owner.location, DiscSound.RETURN)
            cleanupDisplay()
            finished = true
            return false
        }

        val desiredSpeed = min(1.65, max(stats.throwSpeed, 0.55 + flightTicks * 0.022))
        val desiredVelocity = toOwner.clone().normalize().multiply(desiredSpeed)
        val lerpFactor = min(0.65, 0.28 + returnTicks * 0.006)

        velocity = Vector(
            velocity.x + (desiredVelocity.x - velocity.x) * lerpFactor,
            velocity.y + (desiredVelocity.y - velocity.y) * lerpFactor,
            velocity.z + (desiredVelocity.z - velocity.z) * lerpFactor
        )

        val nextPos = position.clone().add(velocity)

        if (plugin.config.getBoolean("settings.damage-on-return", true)) {
            val world = position.world
            if (world != null && !sweepEntities(world, position, nextPos, owner)) {
                cleanupDisplay()
                finished = true
                return false
            }
        }

        position = nextPos
        moveDisplayTo(position)
        return true
    }

    @Suppress("DEPRECATION")
    private fun sweepEntities(world: World, from: Location, to: Location, owner: Player?): Boolean {
        val segment = to.toVector().subtract(from.toVector())
        val segLen = segment.length()
        val segDir = if (segLen > 1.0e-5) segment.clone().normalize() else velocity.clone().normalize()

        val midPoint = from.clone().add(segment.clone().multiply(0.5))
        val searchRadius = (segLen * 0.5) + 1.6

        val candidates = world.getNearbyEntities(midPoint, searchRadius, searchRadius, searchRadius) { entity ->
            canHitEntity(entity, owner)
        }.sortedBy { it.location.distanceSquared(from) }

        for (entity in candidates) {
            val expandedBox = entity.boundingBox.clone().expand(0.45, 0.25, 0.45)
            val hit = expandedBox.contains(from.toVector()) ||
                (segLen > 1.0e-5 && expandedBox.rayTrace(from.toVector(), segDir, segLen) != null)

            if (!hit) continue

            if (entity is EnderCrystal) {
                hitEntities.add(entity.uniqueId)
                if (!entity.isInvulnerable) {
                    val crystalLoc = entity.location.clone()
                    entity.remove()
                    world.createExplosion(crystalLoc, 6.0f, false, true, owner ?: display)
                }
                continue
            }

            if (entity !is LivingEntity) continue

            if (entity is Player && entity.isBlocking) {
                val victimLook = entity.eyeLocation.direction.setY(0.0)
                val incoming = velocity.clone().setY(0.0)
                if (victimLook.lengthSquared() > 1.0e-4 && incoming.lengthSquared() > 1.0e-4) {
                    if (victimLook.normalize().dot(incoming.normalize()) < -0.15) {
                        world.playSound(entity.location, Sound.ITEM_SHIELD_BLOCK, SoundCategory.MASTER, 1.0f, 1.0f)
                        velocity.multiply(-0.85)
                        startReturning()
                        return true
                    }
                }
            }

            hitEntities.add(entity.uniqueId)

            val totalDamage = calculateThrownDamage(entity)
            val fireAspect = itemStack.getEnchantmentLevel(Enchantment.FIRE_ASPECT)
            if (fireAspect > 0) {
                entity.fireTicks = max(entity.fireTicks, fireAspect * 80)
            }

            val prevNoDamageTicks = entity.noDamageTicks
            entity.noDamageTicks = 0
            entity.damage(totalDamage, owner ?: display)

            if (entity.isValid && !entity.isDead) {
                val knockbackLevel = itemStack.getEnchantmentLevel(Enchantment.KNOCKBACK)
                val kbStrength = 0.22 + knockbackLevel * 0.35
                val kbVec = segDir.clone().setY(0.0)
                if (kbVec.lengthSquared() > 1.0e-4) {
                    kbVec.normalize().multiply(kbStrength).setY(0.12)
                    entity.velocity = entity.velocity.add(kbVec)
                }

                val baneLevel = itemStack.getEnchantmentLevel(Enchantment.BANE_OF_ARTHROPODS)
                if (baneLevel > 0 && Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS.isTagged(entity.type)) {
                    val duration = 20 + (baneLevel * 10)
                    entity.addPotionEffect(PotionEffect(PotionEffectType.SLOWNESS, duration, 3))
                }
            } else {
                entity.noDamageTicks = prevNoDamageTicks
            }

            val hitCenter = entity.location.add(0.0, entity.height * 0.5, 0.0)
            plugin.soundManager.play(hitCenter, DiscSound.HIT)
            world.spawnParticle(Particle.CRIT, hitCenter, 12, 0.25, 0.25, 0.25, 0.15)
            if (itemStack.enchantments.isNotEmpty()) {
                world.spawnParticle(Particle.ENCHANTED_HIT, hitCenter, 8, 0.25, 0.25, 0.25, 0.15)
            }

            if (!creativeThrow) {
                val durCost = plugin.config.getInt("settings.durability-per-hit", 1)
                if (plugin.itemManager.damageDisc(itemStack, durCost, tier)) {
                    world.playSound(hitCenter, Sound.ENTITY_ITEM_BREAK, SoundCategory.MASTER, 0.9f, 1.0f)
                    world.spawnParticle(Particle.ITEM, hitCenter, 18, 0.2, 0.2, 0.2, 0.08, itemStack)
                    owner?.playSound(owner.location, Sound.ENTITY_ITEM_BREAK, SoundCategory.MASTER, 0.8f, 1.0f)
                    return false
                }
                syncItemToDisplayAndPdc()
            }
        }

        return true
    }

    private fun calculateThrownDamage(target: LivingEntity): Double {
        var dmg = stats.thrownDamage

        val sharpness = itemStack.getEnchantmentLevel(Enchantment.SHARPNESS)
        if (sharpness > 0) {
            dmg += 0.5 * sharpness + 0.5
        }

        val smite = itemStack.getEnchantmentLevel(Enchantment.SMITE)
        if (smite > 0 && Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(target.type)) {
            dmg += 2.5 * smite
        }

        val bane = itemStack.getEnchantmentLevel(Enchantment.BANE_OF_ARTHROPODS)
        if (bane > 0 && Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS.isTagged(target.type)) {
            dmg += 2.5 * bane
        }

        return dmg
    }

    private fun handleBlockCollision(block: Block, face: BlockFace, hitLoc: Location) {
        val world = block.world
        val type = block.type

        if (type == Material.DECORATED_POT && plugin.config.getBoolean("settings.shatter-decorated-pots", true)) {
            world.playSound(block.location.add(0.5, 0.5, 0.5), Sound.BLOCK_DECORATED_POT_SHATTER, SoundCategory.BLOCKS, 1.0f, 1.0f)
            block.breakNaturally()
            position = position.add(velocity)
            return
        }

        if (plugin.config.getBoolean("settings.interact-redstone-blocks", true)) {
            if (type == Material.BELL) {
                (block.state as? Bell)?.ring(face)
            } else if (type == Material.TARGET) {
                world.playSound(hitLoc, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.BLOCKS, 0.9f, 1.3f)
                position = hitLoc.clone().add(face.direction.multiply(0.08))
                startReturning()
                return
            } else if (Tag.BUTTONS.isTagged(type)) {
                val data = block.blockData
                if (data is Powerable && !data.isPowered) {
                    data.isPowered = true
                    block.blockData = data
                    world.playSound(block.location.add(0.5, 0.5, 0.5), Sound.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS, 0.6f, 1.0f)
                    Bukkit.getScheduler().runTaskLater(plugin, Runnable {
                        val current = block.blockData
                        if (current is Powerable && current.isPowered) {
                            current.isPowered = false
                            block.blockData = current
                        }
                    }, if (Tag.WOODEN_BUTTONS.isTagged(type)) 30L else 20L)
                }
            }
        }

        if (isSoftAbsorbingBlock(type)) {
            world.playSound(hitLoc, block.blockData.soundGroup.hitSound, SoundCategory.BLOCKS, 0.8f, 0.9f)
            world.spawnParticle(Particle.BLOCK, hitLoc, 8, 0.15, 0.15, 0.15, 0.05, block.blockData)
            position = hitLoc.clone().add(face.direction.multiply(0.08))
            startReturning()
            return
        }

        val normal = face.direction
        val dot = velocity.dot(normal)
        if (dot < 0.0) {
            var reflected = velocity.clone().subtract(normal.clone().multiply(2.0 * dot))
            var bouncePos = hitLoc.clone().add(normal.clone().multiply(0.06))

            val cornerCheck = world.rayTraceBlocks(bouncePos, reflected.clone().normalize(), 0.25, FluidCollisionMode.NEVER, true)
            if (cornerCheck?.hitBlockFace != null) {
                val n2 = cornerCheck.hitBlockFace!!.direction
                val d2 = reflected.dot(n2)
                if (d2 < 0.0) {
                    reflected = reflected.subtract(n2.clone().multiply(2.0 * d2))
                    bouncePos = cornerCheck.hitPosition.toLocation(world).add(n2.clone().multiply(0.06))
                }
            }

            position = bouncePos
            velocity = reflected

            if (type == Material.SLIME_BLOCK) {
                world.playSound(hitLoc, Sound.BLOCK_SLIME_BLOCK_FALL, SoundCategory.BLOCKS, 1.0f, 1.2f)
            } else {
                plugin.soundManager.play(hitLoc, DiscSound.RICOCHET)
            }

            world.spawnParticle(Particle.CRIT, hitLoc, 4, 0.08, 0.08, 0.08, 0.08)
            world.spawnParticle(Particle.BLOCK, hitLoc, 6, 0.1, 0.1, 0.1, 0.05, block.blockData)

            bounces++
            if (bounces >= stats.maxBounces) {
                startReturning()
            } else {
                val extraTicks = plugin.config.getInt("settings.extra-flight-ticks-per-bounce", 7)
                maxOutwardTicks += extraTicks
            }
        } else {
            position = position.add(velocity)
        }
    }

    private fun isSoftAbsorbingBlock(type: Material): Boolean {
        if (Tag.WOOL.isTagged(type) || Tag.WOOL_CARPETS.isTagged(type) || Tag.LEAVES.isTagged(type)) {
            return true
        }
        return when (type) {
            Material.MOSS_BLOCK,
            Material.PALE_MOSS_BLOCK,
            Material.HAY_BLOCK,
            Material.HONEY_BLOCK,
            Material.SPONGE,
            Material.WET_SPONGE,
            Material.POWDER_SNOW,
            Material.COBWEB,
            Material.SNOW_BLOCK -> true
            else -> false
        }
    }

    fun startReturning() {
        if (!returning) {
            returning = true
            hitEntities.clear()
        }
    }

    private fun canHitEntity(entity: Entity, owner: Player?): Boolean {
        if (!entity.isValid || entity.isDead) return false
        if (entity.uniqueId == ownerUuid || entity == owner || entity == display) return false
        if (entity is Player && entity.gameMode == GameMode.SPECTATOR) return false
        if (entity is ArmorStand && entity.isMarker) return false
        if (entity !is LivingEntity && entity !is EnderCrystal) return false
        return !hitEntities.contains(entity.uniqueId)
    }

    private fun moveDisplayTo(loc: Location) {
        if (!display.isValid) return
        val cleanLoc = loc.clone().apply {
            yaw = 0f
            pitch = 0f
        }
        display.teleport(cleanLoc)
        updateDisplayTransform((flightTicks * 40.0f) % 360.0f)
    }

    private fun updateDisplayTransform(spinDegrees: Float) {
        if (!display.isValid) return
        val scaleVal = plugin.config.getDouble("settings.display-scale", 1.3).toFloat().coerceIn(0.4f, 4.0f)
        val wobbleDeg = plugin.config.getDouble("settings.wobble-degrees", 10.0)
        val wobbleSpeed = plugin.config.getDouble("settings.wobble-speed", 0.7)

        val phase = flightTicks * wobbleSpeed
        val wobbleX = Math.toRadians(sin(phase) * wobbleDeg).toFloat()
        val wobbleZ = Math.toRadians(cos(phase * 0.83) * wobbleDeg).toFloat()

        val leftRot = Quaternionf()
            .rotateX(wobbleX)
            .rotateZ(wobbleZ)
            .rotateX(Math.toRadians(90.0).toFloat())
            .rotateZ(Math.toRadians(spinDegrees.toDouble()).toFloat())

        if (abs(previousRotation.lengthSquared()) > 0.001f && previousRotation.dot(leftRot) < 0f) {
            leftRot.mul(-1f)
        }
        previousRotation.set(leftRot)

        display.interpolationDelay = 0
        display.interpolationDuration = 1
        display.transformation = Transformation(
            Vector3f(0f, 0.06f, 0f),
            leftRot,
            Vector3f(scaleVal, scaleVal, scaleVal),
            Quaternionf()
        )
    }

    private fun syncItemToDisplayAndPdc() {
        if (!display.isValid) return
        display.setItemStack(itemStack.clone())
        if (!creativeThrow) {
            display.persistentDataContainer.set(
                plugin.flightManager.serializedItemKey,
                PersistentDataType.STRING,
                plugin.itemManager.serializeItem(itemStack)
            )
        }
    }

    @Suppress("DEPRECATION")
    fun giveToPlayer(player: Player) {
        if (creativeThrow) return

        val lang = plugin.localeManager.resolveLang(player)
        plugin.itemManager.applyDiscMeta(itemStack, tier, stats, lang, preserveDamageAndEnchants = true)

        val inv = player.inventory
        when {
            thrownHand == EquipmentSlot.OFF_HAND && inv.itemInOffHand.type.isAir -> {
                inv.setItemInOffHand(itemStack)
            }
            thrownHand == EquipmentSlot.HAND && (inv.getItem(thrownHotbarSlot)?.type?.isAir != false) -> {
                inv.setItem(thrownHotbarSlot, itemStack)
            }
            else -> {
                val leftovers = inv.addItem(itemStack)
                for (drop in leftovers.values) {
                    val dropped = player.world.dropItemNaturally(player.location, drop)
                    if (tier.fireResistant) dropped.isInvulnerable = true
                }
            }
        }
    }

    fun recoverOrDrop() {
        if (creativeThrow) return

        val owner = Bukkit.getPlayer(ownerUuid)
        if (owner != null && owner.isOnline && !owner.isDead) {
            giveToPlayer(owner)
        } else {
            val lang = plugin.localeManager.defaultServerLang()
            plugin.itemManager.applyDiscMeta(itemStack, tier, stats, lang, preserveDamageAndEnchants = true)
            plugin.flightManager.queueOfflineReturn(ownerUuid, itemStack)
        }
    }

    fun cleanupDisplay() {
        if (display.isValid) {
            display.remove()
        }
    }
}
