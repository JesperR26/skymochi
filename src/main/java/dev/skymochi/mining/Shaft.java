package dev.skymochi.mining;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decides whether a mineshaft is worth it. Works on plain text so it can be tested. */
public final class Shaft {
	private static final Pattern CODE = Pattern.compile("\\b(TOPA|SAPP|AMET|AMBE|JADE|RUBY|ONYX|AQUA|CITR|PERI|TITA|UMBE|TUNG|FAIR|JASP|OPAL|LITT)_([12CL])\\b");
	private static final Pattern CORPSE = Pattern.compile("^\\s*(\\w+): (NOT )?LOOTED\\s*$");
	private static final Map<String, String> TYPES = new LinkedHashMap<>();
	public static final List<String> CORPSES = List.of("Lapis", "Umber", "Tungsten", "Vanguard");

	static {
		TYPES.put("JASP", "Jasper");
		TYPES.put("OPAL", "Opal");
		TYPES.put("RUBY", "Ruby");
		TYPES.put("TOPA", "Topaz");
		TYPES.put("SAPP", "Sapphire");
		TYPES.put("AMET", "Amethyst");
		TYPES.put("AMBE", "Amber");
		TYPES.put("JADE", "Jade");
		TYPES.put("ONYX", "Onyx");
		TYPES.put("AQUA", "Aquamarine");
		TYPES.put("CITR", "Citrine");
		TYPES.put("PERI", "Peridot");
		TYPES.put("TITA", "Titanium");
		TYPES.put("UMBE", "Umber");
		TYPES.put("TUNG", "Tungsten");
		TYPES.put("FAIR", "Vanguard");
		TYPES.put("LITT", "Littlefoot");
	}

	/** @param crystal whether the shaft has a gemstone crystal in it */
	public record Type(String code, String name, boolean crystal) {
		public String label() {
			return name + (crystal ? " Crystal" : "") + " shaft";
		}
	}

	public record Corpse(String type, boolean looted) {
	}

	public record Verdict(boolean worth, String reason) {
	}

	private Shaft() {
	}

	public static List<String> typeNames() {
		return new ArrayList<>(TYPES.values());
	}

	/** Finds the shaft code on the sidebar, such as "12/22/26 m12A JASP_C". */
	public static Type type(List<String> sidebar) {
		for (String l : sidebar) {
			Matcher m = CODE.matcher(l);
			if (m.find()) return new Type(m.group(), TYPES.get(m.group(1)), m.group(2).equals("C"));
		}
		return null;
	}

	public static List<Corpse> corpses(List<String> tab) {
		List<Corpse> out = new ArrayList<>();
		for (String l : tab) {
			Matcher m = CORPSE.matcher(l);
			if (m.matches() && CORPSES.contains(m.group(1))) out.add(new Corpse(m.group(1), m.group(2) == null));
		}
		return out;
	}

	/** "3 corpses: 2 Lapis, 1 Umber" */
	public static String describe(List<Corpse> corpses) {
		if (corpses.isEmpty()) return "no corpses";
		StringBuilder sb = new StringBuilder(corpses.size() + (corpses.size() == 1 ? " corpse: " : " corpses: "));
		boolean first = true;
		for (String t : CORPSES) {
			long n = corpses.stream().filter(c -> c.type.equals(t)).count();
			if (n == 0) continue;
			if (!first) sb.append(", ");
			sb.append(n).append(' ').append(t);
			first = false;
		}
		return sb.toString();
	}

	/**
	 * @param wantedTypes   gemstones worth staying for
	 * @param wantedCorpses corpse types worth staying for on their own
	 * @param minCorpses    this many corpses of any kind are worth it, 0 to ignore the count
	 * @param crystalWorth  any crystal shaft is worth it
	 * @param both          the gemstone and the corpses must both match
	 */
	public static Verdict judge(Type type, List<Corpse> corpses, Collection<String> wantedTypes, Collection<String> wantedCorpses, int minCorpses,
		boolean crystalWorth, boolean both) {
		boolean gem = wantedTypes.contains(type.name);
		boolean crystal = crystalWorth && type.crystal;
		Corpse special = corpses.stream().filter(c -> wantedCorpses.contains(c.type)).findFirst().orElse(null);
		boolean many = minCorpses > 0 && corpses.size() >= minCorpses;
		boolean typeOk = gem || crystal;
		boolean corpseOk = special != null || many;
		boolean worth = both ? typeOk && corpseOk : typeOk || corpseOk;
		List<String> why = new ArrayList<>();
		if (crystal) why.add("has a crystal");
		else if (gem) why.add("wanted gemstone");
		if (special != null) why.add(special.type + " corpse");
		if (many) why.add(corpses.size() + " corpses");
		if (worth) return new Verdict(true, String.join(", ", why));
		if (both && typeOk) return new Verdict(false, "too few corpses");
		if (both && corpseOk) return new Verdict(false, "not a wanted gemstone");
		return new Verdict(false, "nothing on your list");
	}
}
