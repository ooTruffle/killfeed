package com.ootruffle.killfeed;

import net.ornithemc.osl.entrypoints.api.ModInitializer;
import org.polyfrost.oneconfig.api.hud.v1.HudManager;

public class KillFeed implements ModInitializer {

    public static final String ID = "killfeed";

    @Override
    public void init() {
        KillFeedConfig.INSTANCE.preload();
        GameContext.register();
        HudManager.register(new KillFeedHud(), ID);
        // "/killfeed" opens the settings.
        KillFeedCommands.register();
        System.out.println("[Kill Feed] Initialized. Run /" + ID + " to open settings.");
    }
}
