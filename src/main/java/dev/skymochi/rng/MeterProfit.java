package dev.skymochi.rng;

import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonDrops;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.mining.Nucleus;
import dev.skymochi.slayer.SlayerTracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What you earn in total with each item on a meter, at your own speed.
 *
 * @param units what fills the meter, such as "bosses"
 * @param choices every item, best first
 * @param base coins per run with nothing selected
 * @param cost what every run costs you, already taken off {@code base}
 * @param runsPerHour your own speed, or 0 before it is measured
 * @param xp meter XP of one run, or 0 when that is not known
 */
public record MeterProfit(String unit, String units, RngMeters.Meter meter, List<RngMeters.Choice> choices, double base, double cost, double runsPerHour, double xp, double multiplier) {
	private static final long KEEP_MS = 500;
	private static final Map<String, Cached> CACHE = new HashMap<>();

	/** From now until the item drops, with average luck. {@code others} is all other loot along the way. */
	public record Until(double runs, double costs, double others, double item) {
		public double total() {
			return item + others - costs;
		}
	}

	private record Cached(MeterProfit value, long at) {
	}

	private static MeterProfit cached(String key, java.util.function.Supplier<MeterProfit> make) {
		long now = System.currentTimeMillis();
		Cached c = CACHE.get(key);
		if (c == null || now - c.at > KEEP_MS) {
			c = new Cached(make.get(), now);
			CACHE.put(key, c);
		}
		return c.value;
	}

	public static MeterProfit slayer(SlayerData.Boss b) {
		return cached(b.label(), () -> {
			RngMeters.Meter m = RngMeters.slayer(b);
			double luck = SlayerTracker.magicFind(b);
			double xp = SlayerTracker.meterXp(b);
			return new MeterProfit("boss", "bosses", m, RngMeters.choices(m, Prices::sell, luck, xp), SlayerTracker.profitPerBoss(b, ""), SlayerTracker.costPerBoss(b),
				SlayerTracker.bossesPerHour(b.label()), xp, luck);
		});
	}

	public static MeterProfit dungeon(String floor) {
		return cached(floor, () -> {
			RngMeters.Meter m = RngMeters.dungeon(floor);
			return new MeterProfit("run", "S+ runs", m, RngMeters.choices(m, Prices::sell, 1, DungeonDrops.S_PLUS), DungeonTracker.profitPerRun(floor, ""), DungeonTracker.extrasPerRun(),
				DungeonTracker.runsPerHour(floor), DungeonDrops.S_PLUS, 1);
		});
	}

	/** Null until its menu was open once, because only the game knows these odds. */
	public static MeterProfit nucleus() {
		RngMeters.Meter m = RngMeters.get(Nucleus.METER);
		if (m == null || m.items.isEmpty()) return null;
		return cached(Nucleus.METER, () -> new MeterProfit("run", "runs", m, RngMeters.choices(m, Prices::sell, 1, Nucleus.METER_XP),
			Nucleus.commonLoot() + RngMeters.average(m, "", Prices::sell, 1, Nucleus.METER_XP), 0, Nucleus.runsPerHour(), Nucleus.METER_XP, 1));
	}

	/** Meters without a known run, such as experiments: only what the XP on them is worth. */
	static MeterProfit other(RngMeters.Meter m) {
		List<RngMeters.Choice> out = new ArrayList<>();
		m.items.forEach((name, i) -> {
			double profit = i.profit(Prices::sell);
			if (i.required > 0) out.add(new RngMeters.Choice(name, i, profit, profit / i.required * 1000, 0, 0));
		});
		out.sort(Comparator.comparingDouble(RngMeters.Choice::extra).reversed());
		return new MeterProfit("1k XP", "", m, out, 0, 0, 0, 0, 1);
	}

	/** By the name in the title of its menu. Null when nothing is known about it. */
	public static MeterProfit of(String key) {
		if (key.startsWith("Catacombs ")) {
			String floor = key.substring(10);
			return DungeonDrops.of(floor).isEmpty() ? null : dungeon(floor);
		}
		if (key.equals(Nucleus.METER)) return nucleus();
		SlayerData.Boss boss = boss(key);
		if (boss != null) return slayer(boss);
		RngMeters.Meter m = RngMeters.get(key);
		return m == null || m.items.isEmpty() ? null : cached(key, () -> other(m));
	}

	/** The tier you do now, else the highest one you did, else the highest one there is. */
	private static SlayerData.Boss boss(String name) {
		SlayerData.Boss now = DropTracker.currentBoss();
		if (now != null && now.boss().equals(name)) return now;
		SlayerData.Boss highest = null;
		SlayerData.Boss done = null;
		for (SlayerData.Boss b : SlayerData.bosses()) {
			if (!b.boss().equals(name)) continue;
			if (highest == null || b.tier() > highest.tier()) highest = b;
			if (SlayerTracker.bossesPerHour(b.label()) > 0 && (done == null || b.tier() > done.tier())) done = b;
		}
		return done != null ? done : highest;
	}

	/** Coins per run, or per 1,000 XP when there are no runs. */
	public double perRun(RngMeters.Choice c) {
		return base + c.extra();
	}

	/** Such as "+14.2M/h". Before your speed is known it is per run. */
	public String text(RngMeters.Choice c) {
		double v = perRun(c);
		String s = Txt.compact(runsPerHour > 0 ? v * runsPerHour : v);
		return (v > 0 ? "+" : "") + s + (runsPerHour > 0 ? "/h" : " per " + unit);
	}

	/** How long the item takes from now, such as "9h 20m". Before your speed is known it is in runs. */
	public String time(RngMeters.Choice c) {
		return runsPerHour > 0 ? Txt.duration(c.next() / runsPerHour * 3600) : Txt.commas(c.next()) + " " + units;
	}

	public Until until(RngMeters.Choice c) {
		// The base counts this item at its normal chance, but here it drops once, at the end.
		double own = c.profit() / c.runs() - c.extra();
		return new Until(c.next(), c.next() * cost, c.next() * (base + cost - own), c.profit());
	}

	public RngMeters.Choice find(String name) {
		for (RngMeters.Choice c : choices) {
			if (c.name().equals(name)) return c;
		}
		return null;
	}
}
