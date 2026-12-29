package com.ootruffle.killfeed;

/**
 * One entry in the feed. {@code killer} is null for deaths with no killer (fell into the void, etc.).
 * Streak announcements have a killer and a {@code streak} count or {@code megastreak} name, but no {@code victim}.
 */
public final class KillEvent {
	public final String killer;
	public final String victim;
	public final boolean finalKill;
	/** Kills in a row for a streak announcement, 0 for ordinary kills. */
	public final int streak;
	/** Name of the megastreak the player activated, e.g. "OVERDRIVE"; null for everything else. */
	public final String megastreak;

	/** Formatting color codes (e.g. "§c") for each name, taken from the original message. */
	public String killerColor = "\u00a7f";
	public String victimColor = "\u00a7f";
	public long time;

	/** True when this player is the killer or the victim. */
	public boolean involves(String name) {
		return name != null && (name.equalsIgnoreCase(victim) || name.equalsIgnoreCase(killer));
	}

	public KillEvent(String killer, String victim, boolean finalKill) {
		this(killer, victim, finalKill, 0, null);
	}

	/** "{@code player} is on a streak of {@code kills}". */
	public static KillEvent streak(String player, int kills) {
		return new KillEvent(player, null, false, kills, null);
	}

	/** "{@code player} activated {@code name}". */
	public static KillEvent megastreak(String player, String name) {
		return new KillEvent(player, null, false, 0, name);
	}

	private KillEvent(String killer, String victim, boolean finalKill, int streak, String megastreak) {
		this.killer = killer;
		this.victim = victim;
		this.finalKill = finalKill;
		this.streak = streak;
		this.megastreak = megastreak;
	}

	@Override
	public String toString() {
		if (streak > 0) {
			return killer + " streak " + streak;
		}
		if (megastreak != null) {
			return killer + " megastreak " + megastreak;
		}
		return (killer == null ? "-" : killer) + " -> " + victim + (finalKill ? " (FINAL)" : "");
	}
}
