package dev.skymochi.mining;

import java.util.ArrayList;
import java.util.List;

/** At which cold to use each campfire, depending on how many corpses there are. */
public final class CampfirePlan {
	private CampfirePlan() {
	}

	/** Reads "30, 50, 70", ignoring anything that is not a cold between 1 and 99. */
	public static List<Integer> parse(String s) {
		List<Integer> out = new ArrayList<>();
		for (String p : s.split("[^0-9]+")) {
			if (p.isEmpty() || p.length() > 3) continue;
			int v = Integer.parseInt(p);
			if (v > 0 && v < 100) out.add(v);
		}
		return out;
	}

	public static List<Integer> plan(int corpses, String one, String three, String four) {
		if (corpses <= 0) return List.of();
		return parse(corpses <= 2 ? one : corpses == 3 ? three : four);
	}

	/**
	 * Whether it is time for the next campfire.
	 *
	 * @param used campfires already used in this shaft
	 */
	public static boolean due(List<Integer> plan, int used, int cold) {
		return used < plan.size() && cold >= plan.get(used);
	}
}
