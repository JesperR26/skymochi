package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.pets.PetData;
import dev.skymochi.pets.PetWatch;
import dev.skymochi.session.Activity;
import dev.skymochi.skills.Skills;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class PetsTab extends Tab {
	private static final int LISTED = 15;
	private static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");

	PetsTab() {
		super("Pets", "What levelling a pet costs, takes and earns");
	}

	private static Config.Pets c() {
		return Config.get().pets;
	}

	/** The picked skill, or the one trained last. */
	private static String skill() {
		if (!c().skill.isEmpty()) return c().skill;
		return PetData.SKILLS.contains(Skills.lastSkill()) ? Skills.lastSkill() : "Combat";
	}

	private static int rarityColor(String rarity) {
		return switch (rarity) {
			case "UNCOMMON" -> 0xFF55FF55;
			case "RARE" -> 0xFF6C8CFF;
			case "EPIC" -> 0xFFC050E0;
			case "LEGENDARY" -> 0xFFFFAA00;
			case "MYTHIC" -> 0xFFFF55FF;
			default -> Parts.l().text;
		};
	}

	private static List<String> rarities() {
		return PetData.all().get(c().plan).rarities();
	}

	private static int target() {
		int max = PetData.maxLevel(c().plan);
		return c().planTo <= 0 ? max : Math.clamp(c().planTo, 1, max);
	}

	/** Skill XP per hour: measured while training, else what was typed plus Wisdom. */
	private static double xpPerHour(String skill) {
		double measured = c().useMeasuredXp ? Skills.perHour(skill) : 0;
		return measured > 0 ? measured : c().xpPerHour.getOrDefault(skill, 0) * (1 + c().wisdom / 100.0);
	}

	private static List<InfoLine> plan() {
		PetData.Pet p = PetData.all().get(c().plan);
		List<InfoLine> out = new ArrayList<>();
		if (p == null) return List.of(Parts.quiet("Pick a pet"));
		String skill = skill();
		int max = PetData.maxLevel(c().plan);
		int to = target();
		double xp = Math.max(0, PetData.xpTo(c().plan, c().planRarity, to) - PetData.xpTo(c().plan, c().planRarity, c().planLevel));
		double rate = PetData.rate(c().plan, skill, PetWatch.growth(skill));
		double perHour = xpPerHour(skill);
		out.add(InfoLine.of(Txt.title(c().planRarity) + " " + p.name(), rarityColor(c().planRarity), "level " + c().planLevel + " to " + to, Parts.l().text));
		out.add(Parts.line("Pet XP needed", Txt.commas(xp)));
		out.add(Parts.line(skill + " XP needed", rate > 0 ? Txt.commas(xp / rate) + String.format(Locale.ROOT, "  (%.2f pet XP each)", rate) : "this skill does not level it"));
		out.add(Parts.line("Time", rate > 0 && perHour > 0 ? Parts.hours(xp / rate / perHour) + " at " + Txt.compact(perHour) + "/h" : "fill in your XP per hour"));
		double market = Prices.get("LVL_1_" + c().planRarity + "_" + c().plan);
		double buy = c().planPaid > 0 ? c().planPaid : market;
		double sell = Prices.sell("LVL_" + max + "_" + c().planRarity + "_" + c().plan);
		out.add(Parts.line(c().planPaid > 0 ? "You paid" : "Buy at level 1", buy > 0 ? Txt.compact(buy) : "no price"));
		out.add(Parts.line("Sell at level " + max + ", after fee", sell > 0 ? Txt.compact(sell) : "no price"));
		if (buy > 0 && sell > 0 && to == max) {
			out.add(Parts.money("Profit", sell - buy));
			if (rate > 0 && perHour > 0 && xp > 0) out.add(Parts.money("Profit per hour", (sell - buy) / (xp / rate / perHour)));
		}
		return out;
	}

	private static List<InfoLine> best(MainScreen screen) {
		String skill = skill();
		double perHour = xpPerHour(skill);
		List<InfoLine> out = new ArrayList<>();
		if (!Prices.ready()) return List.of(Parts.quiet("Waiting for prices"));
		for (PetData.Offer o : PetData.offers(skill, PetWatch.growth(skill), Prices::get, Prices::sell)) {
			if (o.profit() < c().minProfit || !c().onlyRarity.isEmpty() && !o.rarity().equals(c().onlyRarity)) continue;
			String right = String.format(Locale.ROOT, "%.2f per XP", o.perXp());
			if (perHour > 0) right += ", " + Txt.compact(o.perXp() * perHour) + "/h, " + Parts.hours(o.skillXp() / perHour);
			out.add(new InfoLine(null, Txt.title(o.rarity()) + " " + o.name() + "  +" + Txt.compact(o.profit()), rarityColor(o.rarity()), right, Parts.l().good, () -> {
				c().plan = o.id();
				c().planRarity = o.rarity();
				c().planLevel = 1;
				fix();
				screen.refresh();
			}));
			if (out.size() == LISTED) break;
		}
		if (out.isEmpty()) out.add(Parts.quiet("No pet of this rarity makes a profit with this skill right now"));
		return out;
	}

	private static List<InfoLine> active() {
		String pet = PetWatch.active();
		List<InfoLine> out = new ArrayList<>();
		out.add(Parts.line("Active pet", pet.isEmpty() ? "none seen" : pet + (PetWatch.level() > 0 ? ", level " + PetWatch.level() : "")));
		out.add(Parts.line("Pet Growth", String.format(Locale.ROOT, "%.1f", PetWatch.growth(skill())) + (c().autoGrowth && Sky.stat("Pet Growth", -1) >= 0 ? " from the tab list" : " from the settings")));
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Dropdown("Skill you train", "Automatic follows what you are doing", () -> {
			List<String> out = new ArrayList<>(List.of(c().skill.isEmpty() ? "Automatic (" + skill() + ")" : "Automatic"));
			out.addAll(PetData.SKILLS);
			return out;
		}, () -> PetData.SKILLS.indexOf(c().skill) + 1, v -> {
			c().skill = v == 0 ? "" : PetData.SKILLS.get(v - 1);
			screen.refresh();
		}));
		rows.add(new Rows.Number(skill() + " XP per hour", "Before Wisdom. Your measured speed is used while you train", "/h", () -> c().xpPerHour.getOrDefault(skill(), 0),
			v -> c().xpPerHour.put(skill(), (int) v)));

		rows.add(Parts.section("Calculate one pet"));
		List<String> ids = PetData.all().keySet().stream().sorted(Comparator.comparing(i -> PetData.all().get(i).name())).toList();
		List<String> names = ids.stream().map(i -> PetData.all().get(i).name()).toList();
		rows.add(new Rows.Dropdown("Pet", null, () -> names, () -> Math.max(0, ids.indexOf(c().plan)), v -> {
			c().plan = ids.get(v);
			fix();
			screen.refresh();
		}).half().input());
		rows.add(new Rows.Dropdown("Rarity", null, () -> rarities().stream().map(Txt::title).toList(), () -> Math.max(0, rarities().indexOf(c().planRarity)),
			v -> c().planRarity = rarities().get(v)).colors(i -> rarityColor(rarities().get(i))).half().input());
		int max = PetData.maxLevel(c().plan);
		rows.add(new Rows.Slider("From level", null, 1, max, 1, () -> c().planLevel, v -> c().planLevel = v, v -> "" + v).half().input());
		rows.add(new Rows.Slider("To level", null, 1, max, 1, PetsTab::target, v -> c().planTo = v == max ? 0 : v, v -> "" + v).half().input());
		rows.add(new Rows.Number("Price you paid", "Leave at 0 to use the lowest price", "coins", () -> c().planPaid, v -> c().planPaid = (long) v).input());
		rows.add(new Rows.Info(PetsTab::plan));
		rows.add(Parts.priceWarning());

		rows.add(Parts.section("Most profitable"));
		rows.add(new Rows.Dropdown("Rarity", null, () -> {
			List<String> out = new ArrayList<>(List.of("Every rarity"));
			RARITIES.forEach(x -> out.add(Txt.title(x)));
			return out;
		}, () -> RARITIES.indexOf(c().onlyRarity) + 1, v -> c().onlyRarity = v == 0 ? "" : RARITIES.get(v - 1)).colors(i -> i == 0 ? Parts.l().text : rarityColor(RARITIES.get(i - 1))).half());
		rows.add(new Rows.Number("Hide profit below", null, "coins", () -> c().minProfit, v -> c().minProfit = (int) v).half());
		rows.add(new Rows.Info(() -> best(screen)));
		rows.add(new Rows.Note("Click one to calculate it above. Based on the lowest auctions right now, so check how often a pet really sells before you buy one."));

		rows.add(Parts.section("On screen"));
		rows.add(Parts.panel("pet", "Active pet panel", "Pet, level, growth and whether it is the correct one"));
		rows.add(Parts.closed("Pet Growth"));
		rows.add(new Rows.Note("Every point of Pet Growth adds 1% pet XP. The mod reads it from the Stats widget in the tab list. Without that it adds up the sources below."));
		rows.add(new Rows.Info(PetsTab::active));
		rows.add(new Rows.Toggle("Read from tab list", null, () -> c().autoGrowth, v -> c().autoGrowth = v));
		rows.add(new Rows.Slider("Taming level", null, 0, 60, 1, () -> c().taming, v -> c().taming = v, v -> "+" + v));
		rows.add(new Rows.Slider("Beastmaster Crest", "The pet XP bonus on yours", 0, 500, 5, () -> c().crest, v -> c().crest = v, v -> String.format(Locale.ROOT, "+%.2f", v / 100.0)));
		rows.add(new Rows.Slider("Exp Boost pet item", "Rare Mining Exp Boost and so on", 0, 60, 5, () -> c().expBoost, v -> c().expBoost = v, v -> "+" + v));
		rows.add(new Rows.Slider("Falcon Shard level", "Combat only", 0, 10, 1, () -> c().falcon, v -> c().falcon = v, v -> "+" + v));
		rows.add(new Rows.Toggle("Diana's pet XP perk", "Active while Diana is mayor", () -> c().diana, v -> c().diana = v));
		rows.add(new Rows.Slider("Other sources", "Potions, urns, century cake and so on", 0, 150, 1, () -> c().otherGrowth, v -> c().otherGrowth = v, v -> "+" + v));
		rows.add(new Rows.Slider("Wisdom", "Raises the XP per hour you typed", 0, 400, 5, () -> c().wisdom, v -> c().wisdom = v, v -> "+" + v + "%"));
		rows.add(new Rows.Toggle("Use measured XP", "Your own XP per hour while you are training", () -> c().useMeasuredXp, v -> c().useMeasuredXp = v));
		rows.add(Parts.closed("Correct pet check"));
		rows.add(new Rows.Note("The mod learns from your Autopet rules: when a rule equips a pet during slayers, that pet counts as correct for slayers. You can also type names, split by commas."));
		rows.add(new Rows.Toggle("Warn about a wrong pet", null, () -> c().ruleCheck, v -> c().ruleCheck = v));
		rows.add(new Rows.Toggle("Learn from Autopet", null, () -> c().learnFromAutopet, v -> c().learnFromAutopet = v));
		for (Activity a : Activity.values()) {
			if (a == Activity.OTHER) continue;
			rows.add(new Rows.Text(a.label, null, "any pet", 200, () -> c().expected.getOrDefault(a.name(), ""), v -> c().expected.put(a.name(), v)));
		}
	}

	private static void fix() {
		List<String> r = rarities();
		if (!r.contains(c().planRarity)) c().planRarity = r.getLast();
		c().planTo = 0;
		c().planPaid = 0;
		c().planLevel = Math.min(c().planLevel, PetData.maxLevel(c().plan));
	}
}
