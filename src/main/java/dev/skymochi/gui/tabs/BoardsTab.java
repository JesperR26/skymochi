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
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;

final class BoardsTab extends Tab {
	private static final String ALL = "All categories";
	private static int offset;
	private static String category = "";
	private static String player = "";

	BoardsTab() {
		super("Leaderboards", "Networth, collections, skills, slayers and more");
	}

	private static Config.Boards c() {
		return Config.get().boards;
	}

	private static void select(String id) {
		c().last = id;
		offset = 0;
		Config.save();
	}

	private static Boards.Board board() {
		Boards.Board b = Boards.find(c().last);
		return b == null && !Boards.boards().isEmpty() ? Boards.boards().getFirst() : b;
	}

	private static String category() {
		return category.isEmpty() && board() != null ? board().category() : category;
	}

	/** Boards in the chosen category. */
	private static List<Boards.Board> choices() {
		return category().equals(ALL) ? Boards.boards() : Boards.in(category());
	}

	private static List<String> categories() {
		List<String> out = new ArrayList<>(List.of(ALL));
		out.addAll(Boards.categories());
		return out;
	}

	private static String number(double v) {
		return v >= 1e9 ? Txt.compact(v) : Txt.commas(v);
	}

	private static Boards.Spot ownSpot() {
		return board() == null || !c().showOwnRank ? null : Boards.spot(board().id(), Boards.ownUuid(), c().profileId);
	}

	/** Opens the page a place is on. */
	private static void jump(int rank) {
		if (rank > 0) offset = (rank - 1) / Boards.PAGE * Boards.PAGE;
	}

	private static List<InfoLine> own() {
		if (!c().showOwnRank) return List.of(Parts.quiet("Your own rank is switched off below"));
		if (c().profileId.isEmpty()) return List.of(Parts.quiet("Join SkyBlock once so the mod knows your profile"));
		Boards.Spot s = ownSpot();
		if (s == null) return List.of(Parts.quiet(Boards.status().isEmpty() ? "Loading..." : Boards.status()));
		if (s.rank() <= 0) {
			List<InfoLine> out = new ArrayList<>(List.of(Parts.line("You", "not on this leaderboard yet")));
			if (s.minimum() > 0) out.add(Parts.line("Needed for a place", number(s.minimum())));
			return out;
		}
		List<InfoLine> out = new ArrayList<>();
		out.add(InfoLine.of("Your rank", Parts.l().accent, "#" + Txt.commas(s.rank()), Parts.l().accent));
		out.add(Parts.line("You have", number(s.amount())));
		if (s.next() != null) out.add(Parts.line("To pass " + s.next().name(), "+" + number(Math.max(0, s.next().amount() - s.amount()))));
		return out;
	}

	private static List<InfoLine> page() {
		if (Boards.boards().isEmpty()) return List.of(Parts.quiet(Boards.status().isEmpty() ? "Loading..." : Boards.status()));
		Boards.Page p = Boards.page(board().id(), offset);
		List<InfoLine> out = new ArrayList<>();
		if (p == null) return List.of(Parts.quiet(Boards.status().isEmpty() ? "Loading..." : Boards.status()));
		String me = Minecraft.getInstance().getUser().getName();
		String other = Boards.found() == null ? "" : Boards.found().name();
		int rank = p.offset();
		for (Boards.Entry e : p.entries()) {
			rank++;
			boolean mine = e.name().equalsIgnoreCase(me);
			int color = mine ? Parts.l().accent : e.name().equalsIgnoreCase(other) ? Parts.l().good : rank == 1 ? 0xFFFFD700 : rank == 2 ? 0xFFC0C0C0 : rank == 3 ? 0xFFCD7F32 : Parts.l().text;
			out.add(InfoLine.of("#" + Txt.commas(rank) + "  " + e.name() + (e.profile().isEmpty() ? "" : "  (" + e.profile() + ")") + (mine ? "  < you" : ""), color, number(e.amount()),
				mine ? Parts.l().accent : Parts.l().text));
		}
		if (p.entries().isEmpty()) out.add(Parts.quiet("Nobody on this page"));
		return out;
	}

	private static List<InfoLine> found(MainScreen screen) {
		Boards.Player p = Boards.found();
		if (p == null) return List.of(Parts.quiet(Boards.searchStatus().isEmpty() ? "Type a name and press Enter" : Boards.searchStatus()));
		List<InfoLine> out = new ArrayList<>();
		Integer here = board() == null ? null : p.ranks().get(board().id());
		out.add(new InfoLine(null, p.name() + " on " + (board() == null ? "this board" : board().title()), Parts.l().good, here == null ? "no place" : "#" + Txt.commas(here), Parts.l().good,
			here == null ? null : () -> jump(here)));
		out.addAll(best(p.ranks(), 6, screen));
		return out;
	}

	private static List<InfoLine> best(Map<String, Integer> ranks, int max, MainScreen screen) {
		List<InfoLine> out = new ArrayList<>();
		ranks.entrySet().stream().filter(e -> Boards.find(e.getKey()) != null).sorted(Map.Entry.comparingByValue()).limit(max)
			.forEach(e -> out.add(new InfoLine(null, Boards.find(e.getKey()).title(), Parts.l().text, "#" + Txt.commas(e.getValue()), Parts.l().accent, () -> {
				select(e.getKey());
				category = "";
				jump(e.getValue());
				screen.refresh();
			})));
		return out;
	}

	private static List<InfoLine> ranks(MainScreen screen) {
		List<InfoLine> out = best(Boards.ranks(), 10, screen);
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

	private static void credit(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Button("Data from Elite SkyBlock", "eliteskyblock.com", "Open site", () -> ConfirmLinkScreen.confirmLinkNow(screen, Boards.CREDIT_URL)));
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		if (!c().elite) {
			rows.add(new Rows.Note("The leaderboards come from Elite SkyBlock. Their rules ask every public project to get their permission first, so this page stays off until you "
				+ "switch it on yourself."));
			rows.add(new Rows.Toggle("Load leaderboards", "Only while this page is open", () -> c().elite, v -> {
				c().elite = v;
				Boards.retry();
				screen.refresh();
			}));
			credit(rows, screen);
		} else {
			credit(rows, screen);
			rows.add(new Rows.Dropdown("Category", "Click it and type to search", BoardsTab::categories, () -> Math.max(0, categories().indexOf(category())), v -> {
				category = categories().get(v);
				if (v > 0) select(Boards.in(category).getFirst().id());
			}));
			rows.add(new Rows.Dropdown("Leaderboard", "Click it and type to search", () -> choices().stream().map(Boards.Board::title).toList(),
				() -> board() == null ? 0 : Math.max(0, choices().indexOf(board())), v -> select(choices().get(v).id())));
			rows.add(Parts.section("Your spot"));
			rows.add(new Rows.Info(BoardsTab::own));
			rows.add(Parts.section("Players"));
			rows.add(new Rows.Buttons("Places", () -> Txt.commas(offset + 1) + " to " + Txt.commas(offset + Boards.PAGE),
				List.of(new Rows.Action("Top", () -> offset = 0), new Rows.Action("‹", () -> offset = Math.max(0, offset - Boards.PAGE)), new Rows.Action("›", () -> offset += Boards.PAGE),
					new Rows.Action("My spot", () -> jump(ownSpot() == null ? 0 : ownSpot().rank())))));
			rows.add(new Rows.Info(BoardsTab::page));
			rows.add(Parts.section("Find a player"));
			rows.add(new Rows.Text("Player name", "Press Enter to search", "Name", 120, () -> player, v -> player = v).onEnter(() -> Boards.search(player)));
			rows.add(new Rows.Info(() -> found(screen)));
			rows.add(Parts.section("Your best ranks"));
			rows.add(new Rows.Info(() -> ranks(screen)));
		}
		rows.add(Parts.section("Your best times"));
		rows.add(new Rows.Note("There is no public leaderboard for times, so these are your own records."));
		rows.add(new Rows.Info(BoardsTab::times));
		if (!c().elite) return;
		rows.add(Parts.section("Options"));
		rows.add(new Rows.Toggle("Load leaderboards", "Only while this page is open", () -> c().elite, v -> {
			c().elite = v;
			screen.refresh();
		}));
		rows.add(new Rows.Toggle("Look up my own ranks", "Sends your public player and profile id to Elite", () -> c().showOwnRank, v -> c().showOwnRank = v));
	}
}
