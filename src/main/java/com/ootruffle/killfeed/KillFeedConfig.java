package com.ootruffle.killfeed;

import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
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

    @Switch(title = "Show Kill Streaks", description = "The Pit's \"STREAK! of 50 kills by ...\" announcements.", subcategory = KILLS)
    public boolean showStreaks = true;

    @Slider(title = "Smallest Streak Shown", description = "The Pit announces streaks from 5 kills. Raise this if small ones crowd out kills.", min = 5, max = 100, step = 5, subcategory = KILLS)
    public int minStreak = 5;

    @Switch(title = "Show Megastreaks", description = "The Pit's megastreak activations, like OVERDRIVE and BEASTMODE.", subcategory = KILLS)
    public boolean showMegastreaks = true;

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
