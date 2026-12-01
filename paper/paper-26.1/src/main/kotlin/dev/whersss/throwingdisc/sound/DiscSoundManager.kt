package dev.whersss.throwingdisc.sound

import dev.whersss.throwingdisc.ThrowingDiscPlugin
import org.bukkit.Location
import org.bukkit.Sound
import org.bukkit.SoundCategory

class DiscSoundManager(private val plugin: ThrowingDiscPlugin) {

    enum class DiscSound(
        val configKey: String,
        val vanillaSound: Sound,
        val defaultVolume: Double,
        val defaultPitch: Double
    ) {
        THROW("throw", Sound.ITEM_TRIDENT_THROW, 1.0, 1.2),
        RICOCHET("ricochet", Sound.ITEM_TRIDENT_HIT_GROUND, 1.0, 1.5),
        HIT("hit", Sound.ITEM_TRIDENT_HIT, 1.0, 1.0),
        RETURN("return", Sound.ITEM_TRIDENT_RETURN, 1.0, 1.3)
    }

    fun play(location: Location, sound: DiscSound) {
        val world = location.world ?: return
        val vol = plugin.config.getDouble("sounds.${sound.configKey}.volume", sound.defaultVolume).toFloat()
        val pitch = plugin.config.getDouble("sounds.${sound.configKey}.pitch", sound.defaultPitch).toFloat()
        world.playSound(location, sound.vanillaSound, SoundCategory.MASTER, vol, pitch)
    }
}
