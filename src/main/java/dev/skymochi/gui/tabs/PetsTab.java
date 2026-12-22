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
import net.minecraft.world.item.Items;

final class PetsTab extends Tab {
	private static final int LISTED = 15;

	PetsTab() {
		super("Pets", "What levelling a pet costs, takes and earns", Items.BONE);
	}

	private static Config.Pets c() {
		return Config.get().pets;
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
		String skill = c().skill;
		int max = PetData.maxLevel(c().plan);
		double xp = Math.max(0, PetData.xpTo(c().plan, c().planRarity, max) - PetData.xpTo(c().plan, c().planRarity, c().planLevel));
		double rate = PetData.rate(c().plan, skill, PetWatch.growth(skill));
		double perHour = xpPerHour(skill);
		out.add(Parts.line("Pet XP to level " + max, Txt.commas(xp)));
		out.add(Parts.line("Pet XP per " + skill + " XP", String.format(Locale.ROOT, "%.2f", rate)));
		out.add(Parts.line(skill + " XP needed", rate > 0 ? Txt.commas(xp / rate) : "this skill does not level it"));
		out.add(Parts.line("Time", rate > 0 && perHour > 0 ? Parts.hours(xp / rate / perHour) : "fill in your XP per hour below"));
		double buy = Prices.get("LVL_1_" + c().planRarity + "_" + c().plan);
		double sell = Prices.sell("LVL_" + max + "_" + c().planRarity + "_" + c().plan);
		out.add(Parts.line("Buy at level 1", buy > 0 ? Txt.compact(buy) : "no price"));
		out.add(Parts.line("Sell at level " + max + ", after fee", sell > 0 ? Txt.compact(sell) : "no price"));
		if (buy > 0 && sell > 0) {
			out.add(Parts.money("Profit", sell - buy));
			if (rate > 0 && perHour > 0 && xp > 0) out.add(Parts.money("Profit per hour", (sell - buy) / (xp / rate / perHour)));
		}
		return out;
	}

	private static List<InfoLine> best(MainScreen screen) {
		String skill = c().skill;
		double perHour = xpPerHour(skill);
		List<InfoLine> out = new ArrayList<>();
		if (!Prices.ready()) return List.of(Parts.quiet("Waiting for prices"));
		for (PetData.Offer o : PetData.offers(skill, PetWatch.growth(skill), Prices::get, Prices::sell)) {
			if (o.profit() < c().minProfit) continue;
			String right = String.format(Locale.ROOT, "%.2f per XP", o.perXp());
			if (perHour > 0) right += ", " + Txt.compact(o.perXp() * perHour) + "/h, " + Parts.hours(o.skillXp() / perHour);
			out.add(new InfoLine(null, Txt.title(o.rarity()) + " " + o.name() + "  +" + Txt.compact(o.profit()), Parts.l().text, right, Parts.l().good, () -> {
				c().plan = o.id();
				c().planRarity = o.rarity();
				c().planLevel = 1;
				screen.refresh();
			}));
			if (out.size() == LISTED) break;
		}
		if (out.isEmpty()) out.add(Parts.quiet("No pet makes a profit with this skill right now"));
		return out;
	}

	private static List<InfoLine> active() {
		String pet = PetWatch.active();
		List<InfoLine> out = new ArrayList<>();
		out.add(Parts.line("Active pet", pet.isEmpty() ? "none seen" : pet + (PetWatch.level() > 0 ? ", level " + PetWatch.level() : "")));
		out.add(Parts.line("Pet Growth", String.format(Locale.ROOT, "%.1f", PetWatch.growth(c().skill)) + (c().autoGrowth && Sky.stat("Pet Growth", -1) >= 0 ? " from the tab list" : " from the settings")));
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Cycle("While doing", "The skill you level the pet with", () -> PetData.SKILLS, () -> Math.max(0, PetData.SKILLS.indexOf(c().skill)), v -> {
			c().skill = PetData.SKILLS.get(v);
			screen.refresh();
		}));
		rows.add(new Rows.Number(c().skill + " XP per hour", "Before Wisdom. Your measured speed is used while you train", "/h", () -> c().xpPerHour.getOrDefault(c().skill, 0),
			v -> c().xpPerHour.put(c().skill, (int) v)));
		rows.add(Parts.section("Most profitable with " + c().skill));
		rows.add(new Rows.Info(() -> best(screen)));
		rows.add(new Rows.Note("Based on the lowest auctions right now. Check how often a pet really sells before you buy one."));
		rows.add(new Rows.Number("Hide profit below", null, "coins", () -> c().minProfit, v -> c().minProfit = (int) v));
		rows.add(Parts.section("Level one pet"));
		List<String> ids = PetData.all().keySet().stream().sorted(Comparator.comparing(i -> PetData.all().get(i).name())).toList();
		List<String> names = ids.stream().map(i -> PetData.all().get(i).name()).toList();
		rows.add(new Rows.Cycle("Pet", "Or click one in the list above", () -> names, () -> Math.max(0, ids.indexOf(c().plan)), v -> {
			c().plan = ids.get(v);
			fixRarity();
			screen.refresh();
		}));
		rows.add(new Rows.Text("Find a pet", "Type a name", "Golden Dragon", 120, () -> "", v -> {
			for (int i = 0; i < names.size(); i++) {
				if (v.length() > 1 && names.get(i).toLowerCase(Locale.ROOT).startsWith(v.toLowerCase(Locale.ROOT))) {
					c().plan = ids.get(i);
					fixRarity();
					return;
				}
			}
		}));
		rows.add(new Rows.Cycle("Rarity", null, () -> PetData.all().get(c().plan).rarities().stream().map(Txt::title).toList(),
			() -> Math.max(0, PetData.all().get(c().plan).rarities().indexOf(c().planRarity)), v -> c().planRarity = PetData.all().get(c().plan).rarities().get(v)));
		rows.add(new Rows.Slider("Current level", null, 1, 200, 1, () -> c().planLevel, v -> c().planLevel = Math.min(v, PetData.maxLevel(c().plan)), v -> "level " + v));
		rows.add(new Rows.Info(PetsTab::plan));
		rows.add(Parts.section("Pet Growth"));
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
		rows.add(Parts.section("Correct pet check"));
		rows.add(new Rows.Note("The mod learns from your Autopet rules: when a rule equips a pet during slayers, that pet counts as correct for slayers. You can also type names, split by commas."));
		rows.add(new Rows.Toggle("Warn about a wrong pet", null, () -> c().ruleCheck, v -> c().ruleCheck = v));
		rows.add(new Rows.Toggle("Learn from Autopet", null, () -> c().learnFromAutopet, v -> c().learnFromAutopet = v));
		for (Activity a : Activity.values()) {
			if (a == Activity.OTHER) continue;
			rows.add(new Rows.Text(a.label, null, "any pet", 200, () -> c().expected.getOrDefault(a.name(), ""), v -> c().expected.put(a.name(), v)));
		}
		rows.add(Parts.panel("pet", "Active pet panel", "Pet, level, growth and whether it is the correct one"));
	}

	private static void fixRarity() {
		List<String> r = PetData.all().get(c().plan).rarities();
		if (!r.contains(c().planRarity)) c().planRarity = r.getLast();
		c().planLevel = Math.min(c().planLevel, PetData.maxLevel(c().plan));
	}
}
