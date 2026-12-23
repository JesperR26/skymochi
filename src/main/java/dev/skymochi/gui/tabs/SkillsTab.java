package dev.skymochi.gui.tabs;

import dev.skymochi.core.Txt;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.skills.SkillTable;
import dev.skymochi.skills.Skills;
import java.util.ArrayList;
import java.util.List;

final class SkillsTab extends Tab {
	private static int skill = -1;
	private static double manual;

	SkillsTab() {
		super("Skills", "XP per hour and time until the next level");
	}

	private static String current() {
		if (skill < 0) skill = Math.max(0, Skills.NAMES.indexOf(Skills.lastSkill()));
		return Skills.NAMES.get(skill);
	}

	private static List<InfoLine> lines() {
		String s = current();
		Skills.Progress p = Skills.progress(s);
		List<InfoLine> out = new ArrayList<>();
		if (p.level < 0) {
			out.add(Parts.quiet("Open /skills once, or gain some " + s + " XP, to load your level"));
			return out;
		}
		double rate = manual > 0 ? manual : Skills.perHour(s);
		out.add(Parts.line("Level", p.level + (p.next > 0 ? "  (" + Txt.compact(p.current) + " / " + Txt.compact(p.next) + ")" : "  (highest)")));
		out.add(Parts.line("XP per hour", rate > 0 ? Txt.commas(rate) + (manual > 0 ? " (typed)" : "") : "not training"));
		if (p.next > 0) {
			out.add(Parts.line("XP to level " + (p.level + 1), Txt.commas(p.next - p.current)));
			out.add(Parts.line("Time to level " + (p.level + 1), rate > 0 ? Parts.hours((p.next - p.current) / rate) : "-"));
		}
		if (p.target > p.level) {
			double left = SkillTable.remaining(p.level, p.current, p.target);
			out.add(Parts.line("XP to level " + p.target, Txt.commas(left)));
			out.add(Parts.line("Time to level " + p.target, rate > 0 ? Parts.hours(left / rate) : "-"));
		}
		return out;
	}

	private static List<InfoLine> all() {
		List<InfoLine> out = new ArrayList<>();
		if (Skills.NAMES.stream().allMatch(s -> Skills.progress(s).level < 0)) return List.of(Parts.quiet("Open /skills once and every level shows here"));
		for (String s : Skills.NAMES) {
			Skills.Progress p = Skills.progress(s);
			double rate = Skills.perHour(s);
			String right = p.level < 0 ? "?" : "level " + p.level + (rate > 0 ? ", " + Txt.compact(rate) + "/h" : "") + (p.next > 0 && rate > 0 ? ", next in " + Parts.hours(Skills.hoursToNext(s)) : "");
			out.add(Parts.line(s, right));
		}
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Dropdown("Skill", null, () -> Skills.NAMES, () -> Skills.NAMES.indexOf(current()), v -> skill = v).input());
		rows.add(new Rows.Info(SkillsTab::lines));
		rows.add(new Rows.Slider("Target level", null, 1, SkillTable.maxLevel(), 1, () -> Math.max(1, Skills.progress(current()).target), v -> Skills.progress(current()).target = v,
			v -> "level " + v).input());
		rows.add(new Rows.Number("Try another XP per hour", "Leave at 0 to use your own speed", "/h", () -> manual, v -> manual = v).input());
		rows.add(Parts.section("All skills"));
		rows.add(new Rows.Info(SkillsTab::all));
		rows.add(Parts.panel("session", "Session panel", "XP per hour and time to level for the skill you train"));
	}
}
