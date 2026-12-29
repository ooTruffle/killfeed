package com.ootruffle.killfeed;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.EnumChatFormatting;

/** Reads chat messages into kill events and keeps the most recent ones for the HUD. */
public final class KillTracker {

    private static final int HISTORY = 30;
    private static final List<KillEvent> EVENTS = new ArrayList<KillEvent>();
    private static Object lastWorld;

    private KillTracker() {
    }

    /** Newest first. Only touched on the client thread. */
    public static List<KillEvent> events() {
        return Collections.unmodifiableList(EVENTS);
    }

    public static void clear() {
        EVENTS.clear();
    }

    /**
     * Clears the feed when the client gets a new world, which happens on every lobby/game switch but not when you
     * die and respawn in the same game.
     */
    public static void checkWorld() {
        Object world = Minecraft.getMinecraft().theWorld;
        if (world != lastWorld) {
            lastWorld = world;
            if (KillFeedConfig.INSTANCE.clearOnWorldChange) {
                clear();
            }
        }
    }

    public static void onMessage(String formatted) {
        KillFeedConfig cfg = KillFeedConfig.INSTANCE;
        if (!cfg.enabled || formatted == null) {
            return;
        }
        checkWorld();
        KillParser.Formats formats = GameContext.formats(GameContext.where());
        if (formats == null) {
            return;
        }
        NetHandlerPlayClient handler = Minecraft.getMinecraft().getNetHandler();
        if (handler == null) {
            return;
        }

        List<String> names = new ArrayList<String>();
        for (NetworkPlayerInfo info : handler.getPlayerInfoMap()) {
            if (info.getGameProfile() != null && info.getGameProfile().getName() != null) {
                names.add(info.getGameProfile().getName());
            }
        }

        String self = Minecraft.getMinecraft().thePlayer != null ? Minecraft.getMinecraft().thePlayer.getName() : null;
        KillEvent event = KillParser.parse(EnumChatFormatting.getTextWithoutFormattingCodes(formatted), names, self, formats);
        if (event == null) {
            return;
        }
        if (event.killer == null && !cfg.showSelfDeaths) {
            return;
        }
        if (event.streak > 0 && (!cfg.showStreaks || event.streak < cfg.minStreak)) {
            return;
        }
        if (event.megastreak != null && !cfg.showMegastreaks) {
            return;
        }
        if (cfg.finalKillsOnly && !event.finalKill) {
            return;
        }

        if (event.victim != null) {
            event.victimColor = colorBefore(formatted, event.victim);
        }
        if (event.killer != null) {
            event.killerColor = colorBefore(formatted, event.killer);
        }
        event.time = System.currentTimeMillis();
        EVENTS.add(0, event);
        while (EVENTS.size() > HISTORY) {
            EVENTS.remove(EVENTS.size() - 1);
        }
    }

    /** The last color code (§0-§f) before the name in a formatted message, so names keep their team color. */
    static String colorBefore(String formatted, String name) {
        int idx = formatted.indexOf(name);
        for (int i = idx - 2; i >= 0; i--) {
            if (formatted.charAt(i) == '\u00a7') {
                char c = Character.toLowerCase(formatted.charAt(i + 1));
                if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) {
                    return "\u00a7" + c;
                }
            }
        }
        return "\u00a7f";
    }
}
