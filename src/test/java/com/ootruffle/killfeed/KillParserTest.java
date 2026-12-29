package com.ootruffle.killfeed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Real Hypixel message shapes the parser must read (or ignore). When a message in game is read wrong,
 * add it here first, then fix the parser.
 */
class KillParserTest {

    private static final String SELF = "Truffle";
    private static final List<String> TAB = Arrays.asList(SELF, "Steve_99", "xX_Pro_Xx", "Alex", "bob", "TheYonatanM");

    private static String parse(String message, KillParser.Formats formats) {
        KillEvent e = KillParser.parse(message, TAB, SELF, formats);
        return e == null ? null : e.toString();
    }

    private static String parse(String message) {
        return parse(message, KillParser.Formats.ALL);
    }

    @Nested
    class Standard {
        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "Steve_99 was killed by Truffle.                  | Truffle -> Steve_99",
            "Steve_99 was killed by Truffle. FINAL KILL!      | Truffle -> Steve_99 (FINAL)",
            "Alex was knocked into the void by xX_Pro_Xx.     | xX_Pro_Xx -> Alex",
            "bob was shot by Truffle.                         | Truffle -> bob",
            "bob was glazed in BBQ sauce by Alex.             | Alex -> bob",
            "bob was hit by Alex's arrow.                     | Alex -> bob",
            "Alex fell into the void.                         | - -> Alex",
            "Alex fell into the void. FINAL KILL!             | - -> Alex (FINAL)",
            "Steve_99 died.                                   | - -> Steve_99",
        })
        void kills(String message, String expected) {
            assertEquals(expected, parse(message));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
            "Truffle: bob was killed by Alex",
            "Alex has joined (5/8)!",
            "Alex invited bob to the party!",
            "Alex was kicked from the guild by bob!",
            "BED DESTRUCTION > Your Bed was destroyed by Alex!",
            "Alex and bob are on a team",
            "Nobody was killed by Alex.",
            "You purchased Wool",
        })
        void notKills(String message) {
            assertNull(parse(message));
        }

        @Test
        void emptyAndNullMessages() {
            assertNull(parse(""));
            assertNull(parse(null));
        }

        @Test
        void nameMatchIgnoresCaseButKeepsTabSpelling() {
            assertEquals("Alex -> bob", parse("BOB was killed by alex."));
        }
    }

    @Nested
    class Pit {
        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "KILL! on [13] TheYonatanM +18XP +20.52g          | Truffle -> TheYonatanM",
            "DOUBLE KILL! on [IV-50] Alex +18XP +20.52g       | Truffle -> Alex",
            "DEATH! by [68] Steve_99                          | Steve_99 -> Truffle",
            "DEATH! by [XII-120] bob with Mirror              | bob -> Truffle",
            "DEATH!                                           | - -> Truffle",
        })
        void killsAndDeaths(String message, String expected) {
            assertEquals(expected, parse(message, KillParser.Formats.PIT));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "STREAK! of 160 kills by [120] HeatedBow2  | HeatedBow2 streak 160",
            "STREAK! of 5 kills by [IV-95] laor_ya_    | laor_ya_ streak 5",
            "STREAK! of 1,000 kills by [120] bob       | bob streak 1000",
        })
        void streaks(String message, String expected) {
            assertEquals(expected, parse(message, KillParser.Formats.PIT));
            assertEquals(expected, parse(message, KillParser.Formats.ALL));
            assertNull(parse(message, KillParser.Formats.STANDARD));
        }

        @Test
        void otherStreakMessagesAreIgnored() {
            assertNull(parse("DEATH STREAK! You gained a consolation Golden Apple :(", KillParser.Formats.PIT));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "MEGASTREAK! [98] syoharu activated OVERDRIVE!                                   | syoharu megastreak OVERDRIVE",
            "MEGASTREAK! [99] H1tSelect activated BEASTMODE!                                 | H1tSelect megastreak BEASTMODE",
            "MEGASTREAK! [97] bob activated HIGHLANDER!                                      | bob megastreak HIGHLANDER",
            "MEGASTREAK! [98] rayahhh activated TO THE MOON!                                 | rayahhh megastreak TO THE MOON",
            "MEGASTREAK! [120] VoiceActing activated MAGNUM OPUS and exploded! So smart!     | VoiceActing megastreak MAGNUM OPUS",
            "MEGASTREAK! [120] bob activated MAGNUM OPUS and promptly exploded!              | bob megastreak MAGNUM OPUS",
            "MEGASTREAK! [95] Reflechi activated MAGNUM OPUS, then died.                     | Reflechi megastreak MAGNUM OPUS",
        })
        void megastreaks(String message, String expected) {
            assertEquals(expected, parse(message, KillParser.Formats.PIT));
            assertEquals(expected, parse(message, KillParser.Formats.ALL));
            assertNull(parse(message, KillParser.Formats.STANDARD));
        }

        @Test
        void assistIsNotAKill() {
            assertNull(parse("ASSIST! on [20] bob 52.3% +5XP +3.10g", KillParser.Formats.PIT));
        }

        @Test
        void needsYourName() {
            assertNull(KillParser.parse("KILL! on [13] TheYonatanM +18XP +20.52g", TAB, null, KillParser.Formats.PIT));
        }
    }

    /** Which formats are read depends on where the Hypixel Mod API says you are (see GameContext). */
    @Nested
    class FormatsByLocation {
        static final String PIT = "KILL! on [13] TheYonatanM +18XP +20.52g";
        static final String STANDARD = "bob was killed by Alex.";

        @Test
        void inThePitOnlyPitMessagesCount() {
            assertEquals("Truffle -> TheYonatanM", parse(PIT, KillParser.Formats.PIT));
            assertNull(parse(STANDARD, KillParser.Formats.PIT));
        }

        @Test
        void inOtherGamesOnlyStandardMessagesCount() {
            assertNull(parse(PIT, KillParser.Formats.STANDARD));
            assertEquals("Alex -> bob", parse(STANDARD, KillParser.Formats.STANDARD));
        }

        @Test
        void unknownLocationReadsBoth() {
            assertEquals("Truffle -> TheYonatanM", parse(PIT, KillParser.Formats.ALL));
            assertEquals("Alex -> bob", parse(STANDARD, KillParser.Formats.ALL));
        }

        @Test
        void lobbiesReadNothing() {
            assertNull(parse(STANDARD, null));
        }
    }

    @Nested
    class TeamColors {
        @Test
        void takesTheColorBeforeEachName() {
            String formatted = "\u00a7cbob \u00a77was killed by \u00a79Alex\u00a77.";
            assertEquals("\u00a7c", KillTracker.colorBefore(formatted, "bob"));
            assertEquals("\u00a79", KillTracker.colorBefore(formatted, "Alex"));
        }

        @Test
        void skipsFormattingCodesThatAreNotColors() {
            assertEquals("\u00a7a", KillTracker.colorBefore("\u00a7a\u00a7lbob \u00a7rdied.", "bob"));
        }

        @Test
        void defaultsToWhite() {
            assertEquals("\u00a7f", KillTracker.colorBefore("bob died.", "bob"));
            assertEquals("\u00a7f", KillTracker.colorBefore("someone died.", "bob"));
        }
    }
}
