package com.ootruffle.killfeed;

import org.polyfrost.oneconfig.api.hypixel.v1.HypixelUtils;

/** Where you are on Hypixel, from the Hypixel Mod API (bundled with OneConfig), so the parser can match the mode. */
public final class GameContext {

    public enum Where {
        /** Not on Hypixel, or no location yet: accept every format, like before. */
        UNKNOWN,
        /** A Hypixel lobby: no kills to show. */
        LOBBY,
        /** The Pit: only "KILL! on ..." / "DEATH! by ..." messages. */
        PIT,
        /** Any other game: only the standard "Victim ... by Killer" messages. */
        GAME
    }

    private GameContext() {
    }

    public static void register() {
        // Load HypixelUtils now so it subscribes to location packets before we join a server;
        // if it only loads after the server's hello, Hypixel never sends us location updates.
        HypixelUtils.getLocation();
    }

    public static Where where() {
        try {
            if (!HypixelUtils.isHypixel()) {
                return Where.UNKNOWN;
            }
            HypixelUtils.Location location = HypixelUtils.getLocation();
            if (location.getGameType().map(type -> type.name().equals("PIT")).orElse(false)) {
                return Where.PIT;
            }
            if (location.inLobby()) {
                return Where.LOBBY;
            }
            if (location.getServerName().isPresent()) {
                return Where.GAME;
            }
            return Where.UNKNOWN;
        } catch (Throwable t) {
            // Mod API missing or changed: fall back to reading every format.
            return Where.UNKNOWN;
        }
    }

    /** For the parser: which message formats to accept here, or null for none. */
    public static KillParser.Formats formats(Where where) {
        switch (where) {
            case LOBBY:
                return KillFeedConfig.INSTANCE.ignoreLobbies ? null : KillParser.Formats.ALL;
            case PIT:
                return KillParser.Formats.PIT;
            case GAME:
                return KillParser.Formats.STANDARD;
            default:
                return KillParser.Formats.ALL;
        }
    }
}
