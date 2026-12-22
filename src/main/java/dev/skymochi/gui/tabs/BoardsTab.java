package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Txt;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.leaderboard.Boards;
import dev.skymochi.slayer.SlayerTracker;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.world.item.Items;

final class BoardsTab extends Tab {
	private static int offset;
	private static String query = "";

	BoardsTab() {
		super("Leaderboards", "Networth, collections, skills, slayers and more", Items.GOLDEN_HELMET);
	}

	private static Config.Boards c() {
		return Config.get().boards;
	}

	private static void select(String id, MainScreen screen) {
		c().last = id;
		offset = 0;
		query = "";
		Config.save();
		screen.refresh();
	}

	private static Boards.Board board() {
		Boards.Board b = Boards.find(c().last);
		return b == null && !Boards.boards().isEmpty() ? Boards.boards().getFirst() : b;
	}

	private static List<InfoLine> page() {
		if (!c().online) return List.of(Parts.quiet("Online leaderboards are switched off below"));
		if (Boards.boards().isEmpty()) return List.of(Parts.quiet(Boards.status().isEmpty() ? "Loading..." : Boards.status()));
		Boards.Board b = board();
		Boards.Page p = Boards.page(b.id(), offset);
		List<InfoLine> out = new ArrayList<>();
		Integer own = Boards.ranks().get(b.id());
		if (own != null) out.add(InfoLine.of("Your rank", Parts.l().accent, "#" + Txt.commas(own), Parts.l().accent));
		if (p == null) {
			out.add(Parts.quiet(Boards.status().isEmpty() ? "Loading..." : Boards.status()));
			return out;
		}
		int rank = p.offset();
		for (Boards.Entry e : p.entries()) {
			rank++;
			int color = rank == 1 ? 0xFFFFD700 : rank == 2 ? 0xFFC0C0C0 : rank == 3 ? 0xFFCD7F32 : Parts.l().text;
			out.add(InfoLine.of("#" + rank + "  " + e.name() + (e.profile().isEmpty() ? "" : "  (" + e.profile() + ")"), color,
				e.amount() >= 1e9 ? Txt.compact(e.amount()) : Txt.commas(e.amount()), Parts.l().text));
		}
		if (p.entries().isEmpty()) out.add(Parts.quiet("Nobody on this page"));
		return out;
	}

	private static List<InfoLine> found(MainScreen screen) {
		List<InfoLine> out = new ArrayList<>();
		String q = query.toLowerCase(Locale.ROOT);
		for (Boards.Board b : Boards.boards()) {
			if (q.length() < 2 || !b.title().toLowerCase(Locale.ROOT).contains(q)) continue;
			out.add(new InfoLine(null, b.title(), Parts.l().text, b.category(), Parts.l().subtext, () -> select(b.id(), screen)));
			if (out.size() == 8) break;
		}
		if (out.isEmpty()) out.add(Parts.quiet(q.length() < 2 ? "Type at least two letters" : "Nothing found"));
		return out;
	}

	private static List<InfoLine> ranks(MainScreen screen) {
		List<InfoLine> out = new ArrayList<>();
		Boards.ranks().entrySet().stream().filter(e -> Boards.find(e.getKey()) != null).sorted(Map.Entry.comparingByValue()).limit(10)
			.forEach(e -> out.add(new InfoLine(null, Boards.find(e.getKey()).title(), Parts.l().text, "#" + Txt.commas(e.getValue()), Parts.l().accent,
				() -> select(e.getKey(), screen))));
		if (out.isEmpty()) out.add(Parts.quiet(c().profileId.isEmpty() ? "Join SkyBlock once so the mod knows your profile" : "No ranks found for this profile yet"));
		return out;
	}

	private static List<InfoLine> times() {
		List<InfoLine> out = new ArrayList<>();
		DungeonTracker.bests().forEach((k, v) -> out.add(Parts.line("Catacombs " + k, Txt.duration(v))));
		SlayerTracker.bests().forEach((k, v) -> out.add(Parts.line(k, Txt.seconds(v))));
		if (out.isEmpty()) out.add(Parts.quiet("Your fastest runs and boss kills appear here"));
		return out;
	}

	@Override
	public void opened() {
		Boards.retry();
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Cycle("Category", null, Boards::categories, () -> board() == null ? 0 : Math.max(0, Boards.categories().indexOf(board().category())),
			v -> select(Boards.in(Boards.categories().get(v)).getFirst().id(), screen)));
		rows.add(new Rows.Cycle("Leaderboard", null, () -> board() == null ? List.of() : Boards.in(board().category()).stream().map(Boards.Board::title).toList(),
			() -> board() == null ? 0 : Math.max(0, Boards.in(board().category()).indexOf(board())), v -> select(Boards.in(board().category()).get(v).id(), screen)));
		rows.add(new Rows.Info(BoardsTab::page));
		rows.add(new Rows.Button("Page", () -> "Places " + (offset + 1) + " to " + (offset + Boards.PAGE), () -> "Next", () -> offset += Boards.PAGE));
		rows.add(new Rows.Button("Back to the top", null, "Top", () -> offset = 0));
		rows.add(new Rows.Text("Search", "Every collection, skill, boss and more", "Wheat", 140, () -> query, v -> query = v));
		rows.add(new Rows.Info(() -> found(screen)));
		rows.add(Parts.section("Your best ranks"));
		rows.add(new Rows.Info(() -> ranks(screen)));
		rows.add(Parts.section("Your best times"));
		rows.add(new Rows.Note("There is no public leaderboard for times, so these are your own records."));
		rows.add(new Rows.Info(BoardsTab::times));
		rows.add(Parts.section("Source"));
		rows.add(new Rows.Button("Data from Elite SkyBlock", "eliteskyblock.com", "Open site", () -> ConfirmLinkScreen.confirmLinkNow(screen, Boards.CREDIT_URL)));
		rows.add(new Rows.Toggle("Load leaderboards", "Only while this page is open", () -> c().online, v -> {
			c().online = v;
			if (v) Boards.retry();
		}));
		rows.add(new Rows.Toggle("Look up my own ranks", "Sends your public player and profile id to Elite", () -> c().showOwnRank, v -> c().showOwnRank = v));
	}
}
