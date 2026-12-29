package com.ootruffle.killfeed;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a Hypixel kill message into a {@link KillEvent}. Has no Minecraft dependencies so it can be tested on its own.
 *
 * Hypixel uses hundreds of themed kill messages ("X was spooked by Y", "X was glazed in BBQ sauce by Y."), so instead of
 * matching each one this works structurally: the message must start with the name of a player in the tab list (the
 * victim), and the killer is the last other tab-list player named after it.
 */
public final class KillParser {
	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
	private static final String FINAL_SUFFIX = "FINAL KILL!";

	/** The Pit: "KILL! on [13] Name +18XP +20.52g" (you killed Name). The level may carry a prestige, e.g. [IV-50]. */
	private static final Pattern PIT_KILL = Pattern.compile("^(?:DOUBLE |TRIPLE |QUADRA |PENTA |MULTI )?KILL!.*? on \\[[^\\]]*\\] ([A-Za-z0-9_]{1,16})\\b.*");
	/** The Pit: "DEATH! by [68] Name" (Name killed you), or just "DEATH!" when nobody did. */
	private static final Pattern PIT_DEATH = Pattern.compile("^DEATH!(?: by \\[[^\\]]*\\] ([A-Za-z0-9_]{1,16})\\b)?.*");

	/** The Pit: "STREAK! of 160 kills by [120] Name", announced for anyone in the lobby. */
	private static final Pattern PIT_STREAK = Pattern.compile("^STREAK! of ([0-9,]{1,9}) kills? by \\[[^\\]]*\\] ([A-Za-z0-9_]{1,16})\\b.*");

	/** The Pit: "MEGASTREAK! [98] Name activated OVERDRIVE!". Some add an ending: "MAGNUM OPUS and exploded!". */
	private static final Pattern PIT_MEGASTREAK = Pattern.compile("^MEGASTREAK! \\[[^\\]]*\\] ([A-Za-z0-9_]{1,16}) activated ([A-Z](?:[A-Z0-9' -]*[A-Z0-9])?)(?![A-Za-z0-9]).*");

	/** Messages containing these are never kills (guild/party/friend notices, bed destruction, chat). */
	private static final String[] REJECT = {
		": ", ">", "guild", "party", "friend", "joined", "left", "invited", "disconnected", "reconnected",
		"bed destruction", "has quit", "lobby", "whisper"
	};

	/** Words that mark a death with no killer, e.g. "X fell into the void." */
	private static final String[] DEATH_WORDS = {
		"died", "void", "fell", "burn", "drown", "blew up", "exploded", "slain", "killed", "shot", "suffocated",
		"lava", "fire", "starved", "squashed", "eliminated", "perished"
	};

	/** Which message formats to look for. */
	public enum Formats {
		/** Both, when the mode isn't known. */
		ALL,
		/** "Victim ... by Killer." (Bed Wars, SkyWars, Duels, ...). */
		STANDARD,
		/** The Pit's "KILL! on ...", "DEATH! by ...", "STREAK! of ..." and "MEGASTREAK! ...". */
		PIT
	}

	private KillParser() {
	}

	/**
	 * @param message      the chat message with formatting codes removed
	 * @param onlineNames  names of players currently in the tab list
	 * @return the kill, or null if the message is not a kill
	 */
	public static KillEvent parse(String message, Collection<String> onlineNames) {
		return parse(message, onlineNames, null);
	}

	/**
	 * @param selfName your own name, needed for message formats that leave it out (The Pit's "KILL! on ..."); may be null
	 */
	public static KillEvent parse(String message, Collection<String> onlineNames, String selfName) {
		return parse(message, onlineNames, selfName, Formats.ALL);
	}

	public static KillEvent parse(String message, Collection<String> onlineNames, String selfName, Formats formats) {
		if (message == null || formats == null) {
			return null;
		}
		String msg = message.trim();

		if (formats != Formats.STANDARD) {
			Matcher streak = PIT_STREAK.matcher(msg);
			if (streak.matches()) {
				String count = streak.group(1).replace(",", "");
				return count.isEmpty() ? null : KillEvent.streak(streak.group(2), Integer.parseInt(count));
			}
		}
		if (formats != Formats.STANDARD) {
			Matcher mega = PIT_MEGASTREAK.matcher(msg);
			if (mega.matches()) {
				return KillEvent.megastreak(mega.group(1), mega.group(2));
			}
		}
		if (selfName != null && formats != Formats.STANDARD) {
			Matcher pit = PIT_KILL.matcher(msg);
			if (pit.matches()) {
				return new KillEvent(selfName, pit.group(1), false);
			}
			pit = PIT_DEATH.matcher(msg);
			if (pit.matches()) {
				return new KillEvent(pit.group(1), selfName, false);
			}
		}
		if (formats == Formats.PIT) {
			return null;
		}

		if (msg.isEmpty() || msg.length() > 200) {
			return null;
		}

		boolean finalKill = false;
		if (msg.endsWith(FINAL_SUFFIX)) {
			finalKill = true;
			msg = msg.substring(0, msg.length() - FINAL_SUFFIX.length()).trim();
		}

		String lower = msg.toLowerCase(Locale.ROOT);
		for (String r : REJECT) {
			if (lower.contains(r)) {
				return null;
			}
		}

		List<String> names = new ArrayList<String>();
		List<Integer> starts = new ArrayList<Integer>();
		Matcher m = NAME.matcher(msg);
		while (m.find()) {
			// Only whole words: skip if glued to other word characters.
			int s = m.start();
			int e = m.end();
			if (s > 0 && isWordChar(msg.charAt(s - 1))) continue;
			if (e < msg.length() && isWordChar(msg.charAt(e))) continue;
			String word = m.group();
			if (containsIgnoreCase(onlineNames, word)) {
				names.add(canonical(onlineNames, word));
				starts.add(s);
			}
		}

		if (names.isEmpty() || starts.get(0) != 0) {
			return null; // must start with the victim's name
		}
		String victim = names.get(0);

		String killer = null;
		for (int i = names.size() - 1; i > 0; i--) {
			if (!names.get(i).equalsIgnoreCase(victim)) {
				killer = names.get(i);
				break;
			}
		}

		if (killer != null) {
			// "X ... by Y" or "X ... Y's <weapon>": the text between them must say who did it.
			String between = lower.substring(victim.length(), lower.lastIndexOf(killer.toLowerCase(Locale.ROOT)));
			if (!between.contains(" by ") && !between.contains("with ") && !between.contains("of ") && !between.contains("thanks to")) {
				return null;
			}
			return new KillEvent(killer, victim, finalKill);
		}

		String rest = lower.substring(victim.length());
		for (String w : DEATH_WORDS) {
			if (rest.contains(w)) {
				return new KillEvent(null, victim, finalKill);
			}
		}
		return null;
	}

	private static boolean isWordChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	private static boolean containsIgnoreCase(Collection<String> names, String word) {
		return canonical(names, word) != null;
	}

	private static String canonical(Collection<String> names, String word) {
		for (String n : names) {
			if (n.equalsIgnoreCase(word)) {
				return n;
			}
		}
		return null;
	}
}
