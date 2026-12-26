package com.ootruffle.killfeed;

import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;

/**
 * Mod-wide settings: which messages count. How the feed looks is set per HUD (see KillFeedHud).
 */
public class KillFeedConfig extends Config {

    private static final String KILLS = "Kills";

    @Switch(title = "Enable Mod")
    public boolean enabled = true;

    @Switch(title = "Show Deaths Without a Killer", description = "Like falling into the void with nobody hitting you.", subcategory = KILLS)
    public boolean showSelfDeaths = true;

    @Switch(title = "Final Kills Only", subcategory = KILLS)
    public boolean finalKillsOnly = false;

    @Switch(title = "Clear On World Change", description = "Empty the feed when you switch lobby or game.", subcategory = KILLS)
    public boolean clearOnWorldChange = true;

    @Switch(title = "Ignore Lobbies", description = "Don't read kill messages while you're in a Hypixel lobby. Uses the Hypixel Mod API's location.", subcategory = KILLS)
    public boolean ignoreLobbies = true;

    public static final KillFeedConfig INSTANCE = new KillFeedConfig();

    private KillFeedConfig() {
        super("killfeed.json", "/assets/killfeed/oneconfig_icon.svg", "Kill Feed", Category.HYPIXEL);
    }
}
