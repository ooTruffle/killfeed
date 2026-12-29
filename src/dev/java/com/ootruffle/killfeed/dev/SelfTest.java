package com.ootruffle.killfeed.dev;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import com.ootruffle.killfeed.GameContext;
import com.ootruffle.killfeed.KillEvent;
import com.ootruffle.killfeed.KillFeedConfig;
import com.ootruffle.killfeed.KillFeedHud;
import com.ootruffle.killfeed.KillTracker;
import org.polyfrost.oneconfig.api.hud.v1.Hud;
import org.polyfrost.oneconfig.api.hud.v1.HudManager;

import io.netty.buffer.Unpooled;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S38PacketPlayerListItem;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

/**
 * In-game self-test, dev runs only (gradlew runSelfTest). Starts when -Dkillfeed.selftest=true is set:
 * opens a flat test world, sends real tab-list and chat packets through the client's network handler (so the
 * chat mixin runs), checks what Kill Feed recorded, saves a screenshot, writes run/killfeed-selftest.txt and quits.
 */
public class SelfTest implements ClientModInitializer {

    private static final String WORLD = "killfeed-selftest";
    private final List<String> lines = new ArrayList<String>();
    private int failures;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("killfeed.selftest")) {
            return;
        }
        Thread thread = new Thread(this::runSafely, "KillFeed self-test");
        thread.setDaemon(true);
        thread.start();
    }

    private void runSafely() {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            run(mc);
        } catch (Throwable t) {
            fail("self-test crashed: " + t);
            t.printStackTrace();
        } finally {
            writeReport(mc);
            try {
                onClient(() -> { mc.shutdown(); return null; });
            } catch (Throwable ignored) {
            }
        }
    }

    private void run(Minecraft mc) throws Exception {
        log("Waiting for the title screen");
        waitFor("title screen", 180, () -> mc.currentScreen instanceof GuiMainMenu);

        log("Opening a flat test world");
        onClient(() -> {
            mc.launchIntegratedServer(WORLD, WORLD,
                    new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            return null;
        });
        waitFor("player in world", 180, () -> mc.thePlayer != null && mc.getNetHandler() != null && mc.currentScreen == null);
        Thread.sleep(2000);

        String self = onClient(() -> mc.thePlayer.getName());
        log("Playing as " + self + ", location: " + onClient(GameContext::where));
        check("not on Hypixel, so every format is read", "UNKNOWN", String.valueOf(onClient(GameContext::where)));

        onClient(() -> {
            KillFeedConfig.INSTANCE.enabled = true;
            KillFeedConfig.INSTANCE.showSelfDeaths = true;
            KillFeedConfig.INSTANCE.finalKillsOnly = false;
            KillFeedConfig.INSTANCE.showStreaks = true;
            KillFeedConfig.INSTANCE.minStreak = 5;
            KillFeedConfig.INSTANCE.showMegastreaks = true;
            KillTracker.checkWorld();
            KillTracker.clear();
            addTabPlayers(mc.getNetHandler(), "Alex", "bob", "TheYonatanM");
            return null;
        });

        // Standard kill with team colors and FINAL KILL!
        chat(mc, "\u00a7cbob \u00a77was killed by \u00a79Alex\u00a77. \u00a7b\u00a7lFINAL KILL!", (byte) 1);
        expectLatest("standard final kill", "Alex -> bob (FINAL)");
        check("killer keeps team color", "\u00a79", onClient(() -> KillTracker.events().get(0).killerColor));
        check("victim keeps team color", "\u00a7c", onClient(() -> KillTracker.events().get(0).victimColor));

        // The Pit line from real play
        chat(mc, "\u00a7a\u00a7lKILL!\u00a77 on \u00a77[13] \u00a77TheYonatanM \u00a7b+18\u00a7bXP \u00a76+20.52g", (byte) 1);
        expectLatest("Pit kill", self + " -> TheYonatanM");

        // Death with no killer
        chat(mc, "\u00a7ebob \u00a77fell into the void.", (byte) 1);
        expectLatest("death without killer", "- -> bob");

        int before = onClient(() -> KillTracker.events().size());
        chat(mc, "\u00a7b[MVP\u00a7c+\u00a7b] Alex\u00a7f: bob was killed by Alex", (byte) 0);
        check("player chat is ignored", before, onClient(() -> KillTracker.events().size()));
        chat(mc, "bob was killed by Alex.", (byte) 2);
        check("action bar is ignored", before, onClient(() -> KillTracker.events().size()));
        check("three kills recorded", 3, before);

        // What the HUD would draw
        List<String> hud = onClient(() -> new KillFeedHud().currentLines());
        log("HUD lines: " + hud);
        check("HUD shows every kill", 3, hud.size());
        check("HUD newest line", "\u00a7f" + self + "\u00a77 \u279c \u00a77TheYonatanM", hud.size() > 1 ? hud.get(1) : "");
        check("HUD death line", "\u00a77\u2716 \u00a7ebob", hud.size() > 0 ? hud.get(0) : "");
        check("HUD final kill line", "\u00a79Alex\u00a77 \u279c \u00a7cbob \u00a7c\u00a7lFINAL", hud.size() > 2 ? hud.get(2) : "");

        // A Pit kill streak by someone who isn't in the tab list
        chat(mc, "\u00a7c\u00a7lSTREAK!\u00a77 of \u00a7c160 \u00a77kills by \u00a77[120] \u00a7bHeatedBow2", (byte) 1);
        expectLatest("Pit streak", "HeatedBow2 streak 160");
        check("HUD streak line", "\u00a7bHeatedBow2 \u00a76\u00a7l160\u00a7r \u00a76kill streak",
                onClient(() -> new KillFeedHud().currentLines().get(0)));
        int withStreak = onClient(() -> { KillFeedConfig.INSTANCE.minStreak = 50; return KillTracker.events().size(); });
        chat(mc, "\u00a7c\u00a7lSTREAK!\u00a77 of \u00a7c5 \u00a77kills by \u00a77[95] \u00a7bAlex", (byte) 1);
        check("streak below the minimum is hidden", withStreak, onClient(() -> KillTracker.events().size()));
        onClient(() -> { KillFeedConfig.INSTANCE.minStreak = 5; return null; });

        // A megastreak, first switched off, then on
        String mega = "\u00a7c\u00a7lMEGASTREAK! \u00a77[98] \u00a7bsyoharu \u00a77activated \u00a7c\u00a7lOVERDRIVE\u00a77!";
        onClient(() -> { KillFeedConfig.INSTANCE.showMegastreaks = false; return null; });
        chat(mc, mega, (byte) 1);
        check("megastreaks can be hidden", withStreak, onClient(() -> KillTracker.events().size()));
        onClient(() -> { KillFeedConfig.INSTANCE.showMegastreaks = true; return null; });
        chat(mc, mega, (byte) 1);
        expectLatest("Pit megastreak", "syoharu megastreak OVERDRIVE");
        check("HUD megastreak line", "\u00a7bsyoharu \u00a7d\u00a7lOVERDRIVE",
                onClient(() -> new KillFeedHud().currentLines().get(0)));

        // Place a Kill Feed HUD on screen the way OneConfig's editor does, so the screenshot shows the feed.
        Hud placed = onClient(SelfTest::placeHud);
        log("Placed HUD at " + onClient(placed::getX) + ", " + onClient(placed::getY)
                + " (layout width " + HudManager.getLayoutReferenceWidth() + ", gui width " + HudManager.guiScreenWidth + ")");
        Thread.sleep(1500); // let OneConfig update and draw it
        check("placed HUD is drawn", true, onClient(() -> placed.getRenderedW() > 0f));
        // Now that its size is known, line it up with the top-right corner, and clear the
        // "Press E to open your inventory" achievement popup that would cover it.
        onClient(() -> {
            mc.guiAchievement.clearAchievements();
            placed.setAbsolutePosition(screenWidth() - placed.getRenderedW() - 4f, 4f);
            HudManager.invalidate();
            return null;
        });
        Thread.sleep(500);

        // Screenshot of the game with the feed and the kills in chat, for a look
        String shot = onClient(() -> ScreenShotHelper.saveScreenshot(mc.mcDataDir, "killfeed-selftest.png",
                mc.displayWidth, mc.displayHeight, mc.getFramebuffer()).getUnformattedText());
        log("Screenshot: " + shot);
        onClient(() -> { HudManager.INSTANCE.removeHud(placed, false); return null; });

        symbolSheet(mc);

        // Leaving the world clears the feed
        onClient(() -> {
            mc.theWorld.sendQuittingDisconnectingPacket();
            mc.loadWorld(null);
            // Same as the Disconnect button: with no screen open the next tick would touch the (gone) player.
            mc.displayGuiScreen(new GuiMainMenu());
            KillTracker.checkWorld();
            return null;
        });
        check("feed clears when the world changes", 0, onClient(() -> KillTracker.events().size()));
    }

    // ---- helpers ----

    /** Same steps as OneConfig's HUD editor: make an instance from the registered provider, position it, activate it. */
    private static Hud placeHud() {
        // Kill Feed HUDs left in the dev config by earlier runs would show up in the screenshot too.
        for (KillFeedHud old : HudManager.INSTANCE.getHudsOfType(KillFeedHud.class)) {
            HudManager.INSTANCE.removeHud(old, false);
        }
        Hud provider = HudManager.INSTANCE.getProvider(KillFeedHud.class);
        Hud hud = provider.make(null);
        hud.setAbsolutePosition(screenWidth() - 170f, 4f);
        HudManager.INSTANCE.getActiveInstances().add(hud);
        hud.setup();
        HudManager.invalidate();
        return hud;
    }

    /** Kill separator and death marker pairs to compare in killfeed-symbols.png, read left to right, top to bottom. */
    private static final String[][] SYMBOLS = {
        {"\u2694", "\u2620"}, {"\u00bb", "\u00d7"},
        {"\u279c", "\u2716"}, {"\u2192", "\u2020"},
        {"\u00d7", "\u2717"}, {"\u25b6", "\u25aa"},
        {"\u25c6", "\u25a0"}, {"\u2502", "\u2612"},
    };

    /** One small feed per symbol pair, all on screen at once, then a screenshot to compare them. */
    private void symbolSheet(Minecraft mc) throws Exception {
        List<Hud> huds = onClient(() -> {
            List<Hud> list = new ArrayList<Hud>();
            Hud provider = HudManager.INSTANCE.getProvider(KillFeedHud.class);
            for (int i = 0; i < SYMBOLS.length; i++) {
                KillFeedHud hud = (KillFeedHud) provider.make(null);
                hud.setSeparatorOverride(SYMBOLS[i][0]);
                hud.setDeathMarkerOverride(SYMBOLS[i][1]);
                hud.setMaxEntries(2);
                hud.setAbsolutePosition(4f + (i % 2) * 210f, 4f + (i / 2) * 34f);
                HudManager.INSTANCE.getActiveInstances().add(hud);
                hud.setup();
                list.add(hud);
            }
            mc.guiAchievement.clearAchievements();
            HudManager.invalidate();
            return list;
        });
        Thread.sleep(1500);
        String shot = onClient(() -> ScreenShotHelper.saveScreenshot(mc.mcDataDir, "killfeed-symbols.png",
                mc.displayWidth, mc.displayHeight, mc.getFramebuffer()).getUnformattedText());
        log("Symbol sheet: " + shot);
        StringBuilder order = new StringBuilder();
        for (String[] pair : SYMBOLS) order.append(pair[0]).append(' ').append(pair[1]).append(" | ");
        log("Symbol order: " + order);
        onClient(() -> {
            for (Hud hud : huds) HudManager.INSTANCE.removeHud(hud, false);
            return null;
        });
    }

    private static float screenWidth() {
        float width = HudManager.getLayoutReferenceWidth();
        if (width <= 0f) width = HudManager.guiScreenWidth;
        if (width <= 0f) width = new ScaledResolution(Minecraft.getMinecraft()).getScaledWidth();
        return width;
    }

    /** Adds fake players to the tab list through a real S38 packet. */
    private static void addTabPlayers(NetHandlerPlayClient handler, String... names) throws Exception {
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        buf.writeVarIntToBuffer(0); // ADD_PLAYER
        buf.writeVarIntToBuffer(names.length);
        for (String name : names) {
            buf.writeUuid(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)));
            buf.writeString(name);
            buf.writeVarIntToBuffer(0); // no skin properties
            buf.writeVarIntToBuffer(0); // survival
            buf.writeVarIntToBuffer(50); // ping
            buf.writeBoolean(false); // no display name
        }
        S38PacketPlayerListItem packet = new S38PacketPlayerListItem();
        packet.readPacketData(buf);
        handler.handlePlayerListItem(packet);
    }

    /** Sends a chat packet through the client's handler, like the server would. Type 2 is the action bar. */
    private void chat(Minecraft mc, String text, byte type) throws Exception {
        onClient(() -> {
            mc.getNetHandler().handleChat(new S02PacketChat(new ChatComponentText(text), type));
            return null;
        });
    }

    private void expectLatest(String name, String expected) throws Exception {
        String got = onClient(() -> {
            List<KillEvent> events = KillTracker.events();
            return events.isEmpty() ? "nothing" : events.get(0).toString();
        });
        check(name, expected, got);
    }

    private void check(String name, Object expected, Object actual) {
        boolean ok = String.valueOf(expected).equals(String.valueOf(actual));
        if (!ok) failures++;
        log((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  expected <" + expected + "> but was <" + actual + ">"));
    }

    private void fail(String message) {
        failures++;
        log("FAIL " + message);
    }

    private void log(String line) {
        lines.add(line);
        System.out.println("[Kill Feed self-test] " + line);
    }

    private static <V> V onClient(Callable<V> task) throws Exception {
        return Minecraft.getMinecraft().addScheduledTask(task).get(60, TimeUnit.SECONDS);
    }

    private interface Condition {
        boolean test() throws Exception;
    }

    private static void waitFor(String what, int seconds, Condition condition) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            if (onClient(condition::test)) return;
            Thread.sleep(250);
        }
        throw new IllegalStateException("timed out waiting for " + what);
    }

    private void writeReport(Minecraft mc) {
        lines.add(failures == 0 ? "RESULT: PASSED" : "RESULT: FAILED (" + failures + ")");
        File file = new File(mc.mcDataDir, "killfeed-selftest.txt");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            for (String line : lines) w.write(line + "\n");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
