package com.ootruffle.killfeed;

/** One entry in the feed. {@code killer} is null for deaths with no killer (fell into the void, etc.). */
public final class KillEvent {
	public final String killer;
	public final String victim;
	public final boolean finalKill;

	/** Formatting color codes (e.g. "§c") for each name, taken from the original message. */
	public String killerColor = "\u00a7f";
	public String victimColor = "\u00a7f";
	public long time;

	/** True when this player is the killer or the victim. */
	public boolean involves(String name) {
		return name != null && (name.equalsIgnoreCase(victim) || name.equalsIgnoreCase(killer));
	}

	public KillEvent(String killer, String victim, boolean finalKill) {
		this.killer = killer;
		this.victim = victim;
		this.finalKill = finalKill;
	}

	@Override
	public String toString() {
		return (killer == null ? "-" : killer) + " -> " + victim + (finalKill ? " (FINAL)" : "");
	}
}
