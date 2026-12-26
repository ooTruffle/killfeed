package com.ootruffle.killfeed

import org.polyfrost.oneconfig.api.commands.v1.CommandManager
import org.polyfrost.oneconfig.utils.v1.dsl.addDefaultCommand

/**
 * /killfeed        opens the settings
 * /killfeed clear  empties the feed
 */
object KillFeedCommands {

    @JvmStatic
    fun register() {
        CommandManager.register(
            KillFeedConfig.INSTANCE.addDefaultCommand(KillFeed.ID)
                .then(CommandManager.literal("clear").executes { KillTracker.clear(); 1 })
        )
    }
}
