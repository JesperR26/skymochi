package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonDrops;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.fishing.Trophy;
import dev.skymochi.fishing.TrophyLog;
import dev.skymochi.goals.Goals;
import dev.skymochi.gui.Theme;
import dev.skymochi.hud.TextPanel.Content;
import dev.skymochi.mining.Bal;
import dev.skymochi.mining.BalMath;
import dev.skymochi.mining.MiningBlock;
import dev.skymochi.mining.MiningMath;
import dev.skymochi.mining.MiningSpeed;
import dev.skymochi.mining.Mineshafts;
import dev.skymochi.mining.Nucleus;
import dev.skymochi.mining.Route;
import dev.skymochi.mining.Shaft;
import dev.skymochi.pets.PetWatch;
import dev.skymochi.rng.MeterProfit;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.safari.Critters;
import dev.skymochi.safari.Safari;
import dev.skymochi.safari.SafariLog;
import dev.skymochi.session.Activity;
import dev.skymochi.session.Session;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.skills.Skills;
import dev.skymochi.slayer.SlayerTracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** What each HUD panel says. The {@code preview} versions fill the layout editor when nothing is going on. */
public final class Panels {
	private Panels() {
	}

	private static final String[] TIER_LETTERS = {"Bronze", "Silver", "Gold", "Diamond"};
	private static final int[] TIER_COLORS = {0xFFCD7F32, 0xFFC8CDD2, 0xFFFFD24A, 0xFF7FE9FF};

	private static Look l() {
		return Theme.look();
	}

	public static void register() {
		Hud.add(new ArmorHud());
		Hud.add(new TextPanel("session", "Session", true, 0.01F, 0.02F, Panels::sessionActive, Panels::session));
		Hud.add(new TextPanel("overdue", "Overdue Tracker", false, 0.01F, 0.6F, DropTracker::recentlySlaying, Panels::overdue));
		Hud.add(new TextPanel("mining", "Mining Ticks", true, 0.99F, 0.97F, () -> Config.get().mining.ticksHud && Sky.onMiningIsland() && MiningSpeed.current() != null,
			Panels::mining));
		Hud.add(new TextPanel("mineshaft", "Mineshaft", true, 0.99F, 0.02F, Mineshafts::inside, Panels::mineshaft));
		Hud.add(new TextPanel("nucleus", "Nucleus", true, 0.99F, 0.02F, () -> Config.get().mining.nucleus && Nucleus.here(), Panels::nucleus));
		Hud.add(new TextPanel("bal", "Bal", true, 0.5F, 0.05F, Bal::near, Panels::bal));
		Hud.add(new TextPanel("safari", "Safari Catch", true, 0.74F, 0.72F, () -> Config.get().safari.widget && Safari.here(), Panels::safari));
		Hud.add(new TextPanel("critters", "Critter Checklist", true, 0.99F, 0.02F, () -> Config.get().safari.checklist && Safari.here(), Panels::critters));
		Hud.add(new TextPanel("fishing", "Trophy Fishing", true, 0.99F, 0.97F, TrophyLog::here, Panels::fishing));
		Hud.add(new TextPanel("pet", "Active Pet", false, 0.01F, 0.75F, () -> Sky.onSkyblock() && !PetWatch.active().isEmpty(), Panels::pet));
		Hud.add(new TextPanel("goals", "Goals", false, 0.99F, 0.8F, () -> Sky.onSkyblock() && !Config.get().goals.list.isEmpty(), Panels::goals));
		Hud.add(new TextPanel("rng", "RNG Meter", false, 0.01F, 0.45F, () -> Sky.onSkyblock() && meter() != null, Panels::rng));
		Hud.add(new TextPanel("skill", "Skill Training", false, 0.99F, 0.6F, () -> Sky.onSkyblock() && Skills.perHour(Skills.lastSkill()) > 0, Panels::skill));
		Hud.add(new TextPanel("trophies", "Trophy Log", false, 0.99F, 0.3F, () -> Sky.inArea("Crimson Isle", "Lotus Atoll"), Panels::trophies));
		Hud.add(new TextPanel("totals", "All Sessions", false, 0.01F, 0.9F, () -> Sky.onSkyblock(), Panels::totals));
		Hud.add(MusicHud.player());
		Hud.add(MusicHud.lyrics());
		Hud.add(new AlertHud());
	}

	// ---- session ----

	private static boolean sessionActive() {
		if (!Sky.onSkyblock()) return false;
		if (!SessionEngine.session().isEmpty()) return true;
		return SessionEngine.activity() == Activity.SLAYER;
	}

	private static Content session(boolean preview) {
		return preview ? sessionPreview() : session(SessionEngine.activity(), SessionEngine.session());
	}

	public static Content session(Activity a, Session s) {
		Config.Session cfg = Config.get().session;
		SlayerData.Boss boss = a == Activity.SLAYER ? DropTracker.currentBoss() : null;
		String title = boss != null ? boss.label() : a == Activity.DUNGEON && !DungeonTracker.floor().isEmpty() ? "Catacombs " + DungeonTracker.floor() : a.label;
		Content c = new Content(title).right(Txt.duration(s.activeMs / 1000.0) + (SessionEngine.paused() ? " paused" : ""));
		c.minWidth = 150;
		if (cfg.showProfit) profit(c, a, s, boss);
		if (cfg.showKills) kills(c, a, s);
		if (cfg.showXp) xp(c, s);
		if (cfg.showGoal) goal(c);
		if (cfg.showItems) items(c, s, cfg.itemLines);
		if (cfg.showDrops && !s.drops.isEmpty()) {
			c.header("Drops");
			for (int i = s.drops.size() - 1; i >= Math.max(0, s.drops.size() - cfg.dropLines); i--) {
				Session.Drop d = s.drops.get(i);
				String detail = d.after > 0 ? "after " + Txt.commas(d.after) : "";
				String value = d.value > 0 ? Txt.compact(d.value) : "";
				c.add(d.name, value + (value.isEmpty() || detail.isEmpty() ? "" : "  ") + detail, l().warn);
			}
		}
		if (cfg.showOverdue && a == Activity.SLAYER) {
			List<DropTracker.Line> lines = DropTracker.lines(cfg.overdueLines);
			if (!lines.isEmpty()) {
				c.header("Overdue");
				overdueLines(c, lines);
			}
		}
		return c;
	}

	private static void profit(Content c, Activity a, Session s, SlayerData.Boss boss) {
		if (!Prices.ready()) {
			c.add("Profit", Config.get().prices.online ? "waiting for prices" : "prices are off", l().muted);
			return;
		}
		double profit = s.profit(Prices::sell);
		double rate = s.perHour(profit);
		c.add("Profit/h", Txt.compact(rate), rate < 0 ? l().bad : rate > 0 ? l().good : l().hudText);
		c.add("Profit", Txt.compact(profit), profit < 0 ? l().bad : l().hudText);
		if (a == Activity.SLAYER && boss != null) {
			double per = SlayerTracker.profitPerBoss(boss);
			c.add("Average per boss", Txt.compact(per), per < 0 ? l().bad : l().hudText);
			if (SlayerTracker.bossesPerHour() > 0) {
				double hour = per * SlayerTracker.bossesPerHour();
				c.add("Average/h at your speed", Txt.compact(hour), hour < 0 ? l().bad : l().good);
			}
		} else if (a == Activity.DUNGEON && !DungeonDrops.of(DungeonTracker.floor()).isEmpty()) {
			double per = DungeonTracker.profitPerRun(DungeonTracker.floor());
			c.add("Average per run", Txt.compact(per), per < 0 ? l().bad : l().hudText);
			if (DungeonTracker.runsPerHour() > 0) c.add("Average/h at your speed", Txt.compact(per * DungeonTracker.runsPerHour()), per < 0 ? l().bad : l().good);
			if (s.keys + s.kismets > 0) c.add("Keys / Kismets", s.keys + " / " + s.kismets);
		}
	}

	private static void kills(Content c, Activity a, Session s) {
		if (s.kills > 0) c.add(a.unit, Txt.commas(s.kills) + "  (" + Txt.compact(Math.round(s.perHour(s.kills))) + "/h)");
		if (a == Activity.SLAYER && Config.get().slayer.timers) {
			if (SlayerTracker.killSeconds() > 0) {
				c.add("Spawn / kill", Txt.seconds(SlayerTracker.spawnSeconds()) + " / " + Txt.seconds(SlayerTracker.killSeconds()));
			}
			if (SlayerTracker.currentFight() > 0) c.add("This boss", Txt.seconds(SlayerTracker.currentFight()), l().warn);
		} else if (a == Activity.DUNGEON) {
			if (DungeonTracker.currentRun() > 0) c.add("This run", Txt.duration(DungeonTracker.currentRun()), l().warn);
			if (DungeonTracker.runSeconds() > 0) c.add("Average run", Txt.duration(DungeonTracker.runSeconds()));
		}
	}

	private static void xp(Content c, Session s) {
		if (s.xp.isEmpty()) return;
		String skill = s.xp.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
		double rate = Skills.perHour(skill);
		c.add(skill + " XP/h", Txt.compact(rate > 0 ? rate : s.perHour(s.xp.get(skill))));
		Skills.Progress p = Skills.progress(skill);
		if (p.next > 0 && p.level >= 0) {
			c.add("Level " + (p.level + 1) + " in", Txt.duration(Skills.hoursToNext(skill) * 3600));
			c.bar(p.current / p.next, l().accent);
		}
	}

	private static void goal(Content c) {
		for (Goals.Status g : Goals.statuses()) {
			if (g.affordable()) continue;
			c.add(g.goal().name, time(g), l().accent);
			c.bar(g.fraction(), l().accent);
			return;
		}
	}

	private static String time(Goals.Status g) {
		if (g.affordable()) return "ready to buy";
		if (Double.isNaN(g.hours())) return "no price";
		return Double.isInfinite(g.hours()) ? "no income yet" : Txt.duration(g.hours() * 3600);
	}

	private static void items(Content c, Session s, int max) {
		List<Map.Entry<String, Integer>> top = new ArrayList<>(s.items.entrySet());
		top.removeIf(e -> e.getValue() <= 0);
		top.sort(Comparator.comparingDouble((Map.Entry<String, Integer> e) -> e.getValue() * Prices.sell(e.getKey())).reversed());
		if (top.isEmpty()) return;
		c.header("Loot");
		for (Map.Entry<String, Integer> e : top.subList(0, Math.min(max, top.size()))) {
			c.add(Txt.commas(e.getValue()) + "x " + ItemNames.name(e.getKey()), Txt.compact(e.getValue() * Prices.sell(e.getKey())));
		}
	}

	private static Content sessionPreview() {
		Content c = new Content("Voidgloom Seraph IV").right("1h 12m");
		c.minWidth = 150;
		c.add("Profit/h", "14.20M", l().good).add("Profit", "17.04M").add("Bosses", "64  (53/h)").add("Combat XP/h", "1.85M");
		c.bar(0.62, l().accent).add("Necron's Handle", "26h 10m", l().accent).bar(0.31, l().accent).header("Overdue");
		c.raw("Judgement Core", l().hudText, "1,204/1,770  49%", Theme.heat(0.49));
		return c;
	}

	// ---- overdue ----

	private static void overdueLines(Content c, List<DropTracker.Line> lines) {
		for (DropTracker.Line d : lines) {
			c.raw(d.drop().name(), d.overdue() ? l().bad : l().hudText, Txt.commas(d.counter().kills) + "/" + Txt.commas(d.expected()) + "  " + Txt.percent(d.byNow()),
				Theme.heat(d.byNow()));
		}
	}

	private static Content overdue(boolean preview) {
		SlayerData.Boss boss = DropTracker.currentBoss();
		Content c = new Content(boss == null ? "Revenant Horror V" : boss.label()).right("MF " + DropTracker.magicFind());
		c.minWidth = 178;
		if (preview || boss == null) {
			c.raw("Warden Heart", l().hudText, "4,210/5,882  51%", Theme.heat(0.51)).raw("Severed Hand", l().hudText, "380/1,681  20%", Theme.heat(0.2));
			return c;
		}
		List<DropTracker.Line> lines = DropTracker.lines(Config.get().trackerLines);
		if (lines.isEmpty()) c.note("No tracked drops for this boss", l().subtextOnHud());
		overdueLines(c, lines);
		return c;
	}

	// ---- RNG meter ----

	/** The meter of what you are doing: the slayer boss, the dungeon floor or the nucleus. */
	private static MeterProfit meter() {
		return switch (SessionEngine.activity()) {
			case SLAYER -> DropTracker.currentBoss() == null ? null : MeterProfit.slayer(DropTracker.currentBoss());
			case DUNGEON -> DungeonDrops.of(DungeonTracker.floor()).isEmpty() ? null : MeterProfit.dungeon(DungeonTracker.floor());
			case MINING -> Nucleus.here() ? MeterProfit.nucleus() : null;
			default -> null;
		};
	}

	private static Content rng(boolean preview) {
		if (preview) {
			return new Content("RNG Meter").right("62%").add("Judgement Core", "1 in 790", l().accent).bar(0.62, l().accent).add("Full in", "507 bosses, 9h 34m").add("Average wait", "6h 50m").add("Profit", "+14.20M/h", l().good);
		}
		MeterProfit p = meter();
		Content c = new Content("RNG Meter");
		if (p == null) return c;
		RngMeters.Meter m = p.meter();
		RngMeters.Item i = m.items.get(m.selected);
		if (i != null && i.required > 0) {
			double full = Math.min(1, m.stored / i.required);
			c.right(Txt.percent(full)).add(m.selected, "1 in " + Txt.commas(1 / Math.min(1, RngMeters.boosted(i, m, m.selected) * (i.fixed ? 1 : p.multiplier()))), l().accent).bar(full, l().accent);
			double left = Math.ceil(Math.max(0, i.required - m.stored) / p.xp());
			c.add("Full in", Txt.commas(left) + " " + p.units() + (p.runsPerHour() > 0 ? ", " + Txt.duration(left / p.runsPerHour() * 3600) : ""));
			RngMeters.Choice next = p.find(m.selected);
			if (next != null && p.runsPerHour() > 0) c.add("Average wait", p.time(next));
		} else {
			c.note(m.selected.isEmpty() ? "No item selected" : m.selected + " does not drop here", l().warn);
		}
		if (!Prices.ready() || p.choices().isEmpty()) return c;
		RngMeters.Choice mine = p.find(m.selected);
		if (mine != null) c.add("Profit", p.text(mine), p.perRun(mine) < 0 ? l().bad : l().good);
		RngMeters.Choice best = p.choices().getFirst();
		if (best.extra() > 0 && !best.name().equals(m.selected)) c.add("Best: " + best.name(), p.text(best), l().warn);
		return c;
	}

	// ---- skills and totals ----

	private static Content skill(boolean preview) {
		if (preview) return new Content("Combat 54").right("1.85M/h").add("Level 55 in", "3h 12m").bar(0.62, l().accent).add("Level 60 in", "41h");
		String s = Skills.lastSkill();
		Skills.Progress p = Skills.progress(s);
		Content c = new Content(s + (p.level >= 0 ? " " + p.level : "")).right(Txt.compact(Skills.perHour(s)) + "/h");
		if (p.next > 0 && p.level >= 0) {
			c.add("Level " + (p.level + 1) + " in", Txt.duration(Skills.hoursToNext(s) * 3600)).bar(p.current / p.next, l().accent);
			if (p.target > p.level + 1) c.add("Level " + p.target + " in", Txt.duration(Skills.hoursToTarget(s) * 3600));
		} else {
			c.note(p.level < 0 ? "Open /skills once to load your level" : "Highest level", l().subtextOnHud());
		}
		return c;
	}

	private static Content totals(boolean preview) {
		if (preview) return new Content("All Sessions").add("Voidgloom Seraph", "14.2M/h", l().good).add("Dungeons", "31.0M/h", l().good).add("Mining", "9.8M/h", l().good);
		Content c = new Content("All Sessions");
		double sum = 0;
		for (Activity a : Activity.values()) {
			Session s = SessionEngine.session(a);
			if (s.isEmpty()) continue;
			double profit = s.profit(Prices::sell);
			sum += profit;
			c.add(a.label, Txt.compact(profit) + "  " + Txt.compact(s.perHour(profit)) + "/h", profit < 0 ? l().bad : l().good);
		}
		return c.right(Txt.compact(sum));
	}

	private static Content trophies(boolean preview) {
		boolean frog = !preview && TrophyLog.frogs();
		List<Trophy.Fish> all = frog ? Trophy.FROGS : Trophy.FISH;
		Content c = new Content(frog ? "Trophy Frogs" : "Trophy Fish");
		int goal = Config.get().fishing.minTier;
		int done = 0;
		for (Trophy.Fish f : all) {
			int best = TrophyLog.best(f.name());
			if (best >= goal) done++;
			c.raw(f.name(), best >= goal ? l().good : l().hudText, best == 0 ? "-" : TIER_LETTERS[best - 1] + " " + TrophyLog.total(f.name()), best == 0 ? l().bad : TIER_COLORS[best - 1]);
		}
		return c.right(done + "/" + all.size());
	}

	// ---- mining ----

	private static Content mining(boolean preview) {
		MiningBlock b = MiningSpeed.current();
		if (preview || b == null) b = MiningBlock.JASPER;
		double speed = MiningSpeed.on(b);
		int ticks = MiningMath.ticks(b.strength, speed, b.oreLike());
		Content c = new Content(b.label).right(ticks == 0 ? "instant" : ticks == Integer.MAX_VALUE ? "?" : ticks + " ticks");
		c.add("Your speed", Txt.commas(speed) + (MiningSpeed.live() ? "" : " (set by hand)"));
		MiningMath.Threshold next = MiningMath.next(b.strength, speed, b.oreLike());
		if (next == null) {
			c.note("Nothing faster to reach", l().good);
		} else {
			c.add(next.ticks() == 0 ? "Instant break at" : next.ticks() + " ticks at", Txt.commas(next.speed()));
			c.add("You need", "+" + Txt.commas(Math.max(0, next.speed() - speed)), l().warn);
			int from = ticks >= MiningMath.SOFT_CAP && ticks < Integer.MAX_VALUE ? MiningMath.speedFor(b.strength, ticks) : 0;
			c.bar((speed - from) / Math.max(1, next.speed() - from), l().accent);
		}
		return c;
	}

	private static Content mineshaft(boolean preview) {
		if (preview || Mineshafts.type() == null) {
			Content c = new Content("Jasper Crystal shaft").right("Worth it");
			return c.add("Corpses", "2 Lapis, 1 Umber").add("Opened", "1 of 3").add("Cold", "34").add("Next campfire", "at 50 cold", l().warn);
		}
		Shaft.Verdict v = Mineshafts.verdict();
		Content c = new Content(Mineshafts.type().label()).right(v == null ? "" : v.worth() ? "Worth it" : "Skip");
		List<Shaft.Corpse> corpses = Mineshafts.corpses();
		if (corpses.isEmpty()) {
			c.note("No corpses in the tab list", l().subtextOnHud());
		} else {
			c.add("Corpses", Shaft.describe(corpses).replaceFirst("^\\d+ corpses?: ", ""));
			c.add("Opened", corpses.stream().filter(Shaft.Corpse::looted).count() + " of " + corpses.size());
		}
		if (v != null) c.add(v.worth() ? "Because" : "Reason", v.reason(), v.worth() ? l().good : l().bad);
		c.add("Cold", "" + Sky.cold(), Theme.heat(Sky.cold() / 100.0));
		if (Mineshafts.campfiresHere()) {
			List<Integer> plan = Mineshafts.plan();
			int used = Mineshafts.campfiresUsed();
			if (plan.isEmpty()) {
				c.add("Campfires", "open a corpse first", l().subtextOnHud());
			} else if (used >= plan.size()) {
				c.add("Campfires", "all " + plan.size() + " used", l().good);
			} else {
				boolean due = Sky.cold() >= plan.get(used);
				c.add("Campfire " + (used + 1) + " of " + plan.size(), due ? "NOW" : "at " + plan.get(used) + " cold", due ? l().bad : l().warn);
			}
		}
		return c;
	}

	private static Content nucleus(boolean preview) {
		Content c = new Content("Nucleus Run");
		if (Nucleus.runSeconds() > 0) c.right(Txt.duration(Nucleus.runSeconds()) + "/run");
		if (preview) {
			c.raw("Jade", l().good, "found", l().good).raw("Amber", l().hudText, "missing", l().subtextOnHud());
			return c.add("Automatons", "6 spots").add("Next: Automaton 3", "42m", l().accent);
		}
		for (String s : Nucleus.CRYSTALS) {
			boolean placed = Nucleus.placed(s);
			boolean has = Nucleus.has(s);
			c.raw(s, placed || has ? l().good : l().hudText, placed ? "placed" : has ? "found" : "missing", placed || has ? l().good : l().subtextOnHud());
		}
		List<Route.Point> route = Nucleus.route();
		if (!Nucleus.customRoute()) c.add("Automaton spots", Nucleus.automatons() == 0 ? "none seen yet" : "" + Nucleus.automatons());
		if (!route.isEmpty() && Nucleus.index() < route.size()) {
			Route.Point p = route.get(Nucleus.index());
			var pl = Minecraft.getInstance().player;
			c.add("Next: " + p.name(), pl == null ? "" : Math.round(p.distance(pl.getX(), pl.getY(), pl.getZ())) + "m", l().accent);
		}
		return c;
	}

	private static Content bal(boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		BalMath.Setup s = mc.player == null ? new BalMath.Setup(true, 4, false, 4) : Bal.setup(mc);
		double hp = preview ? 143 : Bal.health();
		BalMath.Result r = BalMath.solve(hp, s);
		Content c = new Content("Bal").right(Math.round(hp) + "/" + BalMath.HEALTH);
		c.add("Hits left", Txt.commas(r.hits()), l().warn);
		c.add(s.terminator() ? "Shots left" : "Clicks left", Txt.commas(r.uses()));
		double measured = Bal.measured();
		c.add("Time left", Txt.duration(measured > 0 ? hp / measured : r.seconds()));
		c.add("Gear", (s.terminator() ? "Terminator" : "Melee") + (s.terrorPieces() >= 2 ? ", " + s.terrorPieces() + " Terror" : "") + (s.cloak() ? ", Wither Cloak" : ""));
		c.bar(1 - hp / BalMath.HEALTH, l().good);
		return c;
	}

	// ---- safari ----

	private static Content safari(boolean preview) {
		SafariLog log = Safari.log();
		Critters.Critter t = preview ? Critters.find("Gemzie") : Safari.target();
		int failed = preview ? 2 : t == null ? 0 : log.failed(t.name());
		long now = System.currentTimeMillis();
		if (t == null) {
			Content c = new Content("Safari").right(log.kinds() + "/" + Critters.all().size() + " kinds");
			String last = log.lastResult(now);
			c.note(last.isEmpty() ? "Look at a critter" : last, l().subtextOnHud());
			lastCatch(c, log);
			return c;
		}
		boolean master = Safari.holdingMasterful(Minecraft.getInstance());
		double chance = master ? 1 : t.rarity().chance(failed);
		Content c = new Content(t.name()).right(t.rarity().label);
		c.minWidth = 140;
		if (chance >= 1) {
			c.note("GUARANTEED CATCH", l().good);
		} else {
			c.add("Catch chance", Txt.percent(chance), Theme.heat(1 - chance));
			c.add("Guaranteed in", t.rarity().triesLeft(failed) + " more hits", l().warn);
		}
		c.add("Failed so far", "" + failed);
		c.bar(1 - (t.rarity().triesLeft(failed) - 1) / (double) t.rarity().guaranteed, l().accent);
		if (!preview && log.count(t.name()) > 0) c.add("Caught this run", log.count(t.name()) + "x", l().good);
		if (log.inAir(now) >= 0) c.add("Capsule thrown", Txt.seconds(log.inAir(now)) + " ago", l().warn);
		String last = log.lastResult(now);
		if (!last.isEmpty()) c.note(last, l().hudText);
		lastCatch(c, log);
		return c;
	}

	private static void lastCatch(Content c, SafariLog log) {
		if (log.catches().isEmpty()) return;
		SafariLog.Catch x = log.catches().getLast();
		c.add("Last: " + x.critter(), "at " + Txt.duration((x.at() - log.started()) / 1000.0) + (x.afterThrow() > 0 ? ", took " + Txt.seconds(x.afterThrow()) : ""));
	}

	private static Content critters(boolean preview) {
		SafariLog log = Safari.log();
		Content c = new Content("Critters").right(log.kinds() + "/" + Critters.all().size());
		boolean only = Config.get().safari.onlyMissing;
		String here = Config.get().safari.allBiomes ? "" : preview ? "Cavern" : Safari.biome();
		for (String biome : Critters.BIOMES) {
			List<Critters.Critter> in = Critters.in(biome);
			long done = in.stream().filter(x -> log.count(x.name()) > 0).count();
			c.raw(biome, l().accent2, done + "/" + in.size(), done == in.size() ? l().good : l().subtextOnHud());
			if (!here.isEmpty() && !here.equals(biome)) continue;
			List<Critters.Critter> list = in.stream().filter(x -> !only || log.count(x.name()) == 0).toList();
			if (here.isEmpty()) {
				// Two columns, or the list would be taller than the screen.
				for (int i = 0; i < list.size(); i += 2) {
					Critters.Critter a = list.get(i);
					Critters.Critter b = i + 1 < list.size() ? list.get(i + 1) : null;
					c.raw(mark(log, a), color(log, a), b == null ? "" : mark(log, b), b == null ? 0 : color(log, b));
				}
				continue;
			}
			for (Critters.Critter x : list) {
				int n = log.count(x.name());
				c.raw(mark(log, x), color(log, x), n == 0 ? "" : "at " + Txt.duration(log.caughtAt(x.name())) + (n > 1 ? ", " + n + "x" : ""), l().subtextOnHud());
			}
		}
		return c;
	}

	private static String mark(SafariLog log, Critters.Critter x) {
		return (log.count(x.name()) > 0 ? "+ " : "- ") + x.name();
	}

	private static int color(SafariLog log, Critters.Critter x) {
		return log.count(x.name()) > 0 ? l().good : x.rarity().color;
	}

	// ---- fishing ----

	private static Content fishing(boolean preview) {
		boolean frog = !preview && TrophyLog.frogs();
		Content c = new Content(frog ? "Trophy Frogs" : "Trophy Fishing");
		double min = TrophyLog.minutesFishing();
		if (min > 0) c.right(Txt.duration(min * 60));
		List<Trophy.Spot> spots = TrophyLog.spots(frog);
		if (spots.isEmpty()) {
			c.note("Nothing left to catch with these boxes", l().subtextOnHud());
			return c;
		}
		Trophy.Spot s = spots.getFirst();
		c.add("Best spot", s.place(), l().accent);
		for (Trophy.Fish f : s.fish().subList(0, Math.min(6, s.fish().size()))) {
			int best = TrophyLog.best(f.name());
			int color = best >= Config.get().fishing.minTier ? l().good : l().hudText;
			c.raw(f.name(), color, f.chance() > 0 ? Txt.percent(f.chance() / 100) : "timed", l().subtextOnHud());
		}
		if (!s.setup().isEmpty()) c.note(String.join(", ", s.setup()), l().warn);
		if (!frog && Config.get().fishing.goldenTimer && min > 0) {
			double p = Trophy.goldenChance(min);
			c.add("Golden Fish", p > 0 ? Txt.percent(p) : "in " + Txt.duration((8 - min) * 60), p > 0 ? l().warn : l().subtextOnHud());
		}
		return c;
	}

	// ---- pet and goals ----

	private static Content pet(boolean preview) {
		if (preview) return new Content("Griffin").right("Lvl 100").add("Pet Growth", "90").add("Rule", "correct for Diana", l().good);
		Content c = new Content(PetWatch.active()).right(PetWatch.level() > 0 ? "Lvl " + PetWatch.level() : "");
		c.add("Pet Growth", String.format(java.util.Locale.ROOT, "%.0f", PetWatch.growth(Skills.lastSkill())));
		List<String> want = PetWatch.expected(SessionEngine.activity());
		if (!want.isEmpty()) {
			boolean wrong = PetWatch.wrong();
			c.add("Rule", wrong ? "should be " + String.join(" or ", want) : "correct", wrong ? l().bad : l().good);
		}
		return c;
	}

	private static Content goals(boolean preview) {
		Content c = new Content("Goals").right(Txt.compact(Goals.perHour()) + "/h");
		List<Goals.Status> all = Goals.statuses();
		if (all.isEmpty()) return c.add("Hyperion", "41h 20m", l().accent).bar(0.4, l().accent);
		for (Goals.Status g : all) c.add(g.goal().name, time(g), g.affordable() ? l().good : l().accent).bar(g.fraction(), l().accent);
		return c;
	}
}
