package dev.whersss.throwingdisc

import dev.whersss.throwingdisc.command.DiscCommand
import dev.whersss.throwingdisc.entity.DiscFlightManager
import dev.whersss.throwingdisc.item.DiscItemManager
import dev.whersss.throwingdisc.listener.DiscListener
import dev.whersss.throwingdisc.locale.DiscLocaleManager
import dev.whersss.throwingdisc.recipe.DiscRecipeManager
import dev.whersss.throwingdisc.sound.DiscSoundManager
import org.bukkit.plugin.java.JavaPlugin

class ThrowingDiscPlugin : JavaPlugin() {

    lateinit var localeManager: DiscLocaleManager
        private set
    lateinit var itemManager: DiscItemManager
        private set
    lateinit var soundManager: DiscSoundManager
        private set
    lateinit var recipeManager: DiscRecipeManager
        private set
    lateinit var flightManager: DiscFlightManager
        private set

    override fun onEnable() {
        saveDefaultConfig()

        localeManager = DiscLocaleManager(this)
        itemManager = DiscItemManager(this)
        soundManager = DiscSoundManager(this)
        recipeManager = DiscRecipeManager(this)
        flightManager = DiscFlightManager(this)

        recipeManager.registerAll()
        flightManager.start()

        server.pluginManager.registerEvents(DiscListener(this), this)

        val discCmd = DiscCommand(this)
        getCommand("throwingdisc")?.apply {
            setExecutor(discCmd)
            tabCompleter = discCmd
        }
    }

    override fun onDisable() {
        if (::flightManager.isInitialized) {
            flightManager.shutdown()
        }
        if (::recipeManager.isInitialized) {
            recipeManager.unregisterAll()
        }
    }

    fun reloadPluginConfig() {
        reloadConfig()
        recipeManager.registerAll()
    }
}
