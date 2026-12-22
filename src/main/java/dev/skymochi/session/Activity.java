package dev.skymochi.session;

/** What the player is doing. Every tracker feeds the session of one of these. */
public enum Activity {
	SLAYER("Slayer", "Bosses"),
	DUNGEON("Dungeons", "Runs"),
	KUUDRA("Kuudra", "Runs"),
	DIANA("Diana", "Mobs"),
	MINING("Mining", "Kills"),
	FISHING("Fishing", "Catches"),
	SAFARI("Safari", "Catches"),
	FARMING("Farming", "Kills"),
	FORAGING("Foraging", "Kills"),
	COMBAT("Combat", "Kills"),
	OTHER("General", "Kills");

	public final String label;
	public final String unit;

	Activity(String label, String unit) {
		this.label = label;
		this.unit = unit;
	}

	public static Activity parse(String name) {
		for (Activity a : values()) {
			if (a.name().equalsIgnoreCase(name)) return a;
		}
		return null;
	}
}
