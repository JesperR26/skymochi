package dev.skymochi.gui.tabs;

import com.google.gson.JsonElement;
import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Sizes.Group;
import dev.skymochi.config.Sizes.Hiding;
import dev.skymochi.config.Sizes.Names;
import dev.skymochi.config.Sizes.Rule;
import dev.skymochi.config.Sizes.Size;
import dev.skymochi.config.Undo;
import dev.skymochi.config.View;
import dev.skymochi.core.Sky;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.world.Aim;
import dev.skymochi.world.Limits;
import dev.skymochi.world.Party;
import dev.skymochi.world.Rules;
import dev.skymochi.world.Share;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** How everyone else, dropped items and what the game lays over your screen look. */
final class WorldTabs {
	private static final IntFunction<String> PERCENT = v -> v + "%";
	private static final List<String> ISLANDS = List.of("Hub", "Dungeon Hub", "The Farming Islands", "Garden", "The Park", "Galatea", "Spider's Den", "The End", "Crimson Isle",
		"Gold Mine", "Deep Caverns", "Dwarven Mines", "Crystal Hollows", "Mineshaft", "Backwater Bayou", "Jerry's Workshop", "Private Island", "Catacombs", "Kuudra");
	/** Everything with a name of its own above it. */
	private static final List<Group> NAMED = List.of(Group.PLAYERS, Group.NPCS, Group.MONSTERS, Group.NEUTRAL, Group.ANIMALS, Group.BOSSES);

	private WorldTabs() {
	}

	static List<Tab> all() {
		return List.of(new SizesPage(), new RulesPage(), new NamesPage(), new HidePage(), new ScreenPage(), new SharePage());
	}

	private static Sizes c() {
		return Config.get().sizes;
	}

	/** Says what the server does not want, and takes no room anywhere else. */
	static Rows.Row limits() {
		return new Rows.Info(() -> Limits.place().note.isEmpty() ? List.of() : List.of(Rows.InfoLine.of(Limits.place().note, Parts.l().warn)));
	}

	/** Tells why nothing on a page does anything. */
	private static void off(List<Rows.Row> rows, MainScreen screen) {
		if (!c().on) {
			rows.add(new Rows.Button("These settings are switched off", "The switch is on the Sizes page", "Switch on", () -> {
				c().on = true;
				screen.refresh();
			}));
		}
	}

	private static Rows.Slider percent(String label, String desc, int min, int max, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
		return new Rows.Slider(label, desc, min, max, 5, get, set, PERCENT);
	}

	/** Height and width at once. */
	private static Rows.Slider whole(String label, String desc, Size s) {
		return new Rows.Slider(label, desc, Size.SMALLEST, Size.BIGGEST, 5, () -> s.height, v -> s.height = s.width = v,
			v -> s.height == s.width ? v + "%" : s.height + "% x " + s.width + "%");
	}

	private static void size(List<Rows.Row> rows, Size s, boolean name, boolean held) {
		rows.add(percent("Height", null, Size.SMALLEST, Size.BIGGEST, () -> s.height, v -> s.height = v).half());
		rows.add(percent("Width", null, Size.SMALLEST, Size.BIGGEST, () -> s.width, v -> s.width = v).half());
		if (name) rows.add(percent("Name", null, Size.SMALLEST, Size.BIGGEST_NAME, () -> s.name, v -> s.name = v).half());
		if (held) rows.add(percent("Item in the hand", null, Size.SMALLEST, Size.BIGGEST, () -> s.held, v -> s.held = v).half());
	}

	static final class SizesPage extends Tab {
		private static final List<Group> QUICK = List.of(Group.YOU, Group.PLAYERS, Group.NPCS, Group.MONSTERS, Group.NEUTRAL, Group.ANIMALS, Group.BOSSES, Group.DROPS);
		private static final List<Group> LONG = List.of(Group.STANDS, Group.OTHERS);
		private static int chosen;

		SizesPage() {
			super("Sizes", "How big everything looks to you");
		}

		@Override
		public boolean showsGame() {
			return true;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Sizes c = c();
			rows.add(limits());
			rows.add(new Rows.Toggle("Change how the world looks", "Off shows it the way the game does and keeps your settings",
				() -> c.on, v -> {
					c.on = v;
					screen.refresh();
				}));

			rows.add(Parts.section("How big"));
			for (Group g : QUICK) rows.add(whole(g.title, null, c.of(g)).half());
			for (Group g : LONG) rows.add(whole(g.title, null, c.of(g)));
			rows.add(new Rows.Note("Only you see this, and what you can hit or reach stays the same. Your size for others who use SkyMochi is under Cosmetics."));

			rows.add(Parts.section("Every part on its own"));
			List<String> names = java.util.Arrays.stream(Group.values()).map(g -> g.title).toList();
			rows.add(new Rows.Dropdown("Settings for", null, () -> names, () -> chosen, v -> {
				chosen = v;
				screen.refresh();
			}).input());
			Group g = Group.values()[chosen];
			boolean body = g != Group.DROPS && g != Group.OTHERS;
			size(rows, c.of(g), body, body && g != Group.YOU);

			rows.add(Parts.section("Dropped items"));
			rows.add(new Rows.Toggle("Lie on the ground", "Items lie still instead of floating around", () -> c.flat, v -> {
				c.flat = v;
				screen.refresh();
			}));
			if (!c.flat) {
				rows.add(percent("Spinning", null, 0, 400, () -> c.spin, v -> c.spin = v).half());
				rows.add(percent("Bobbing", null, 0, 300, () -> c.bob, v -> c.bob = v).half());
			}

			rows.add(Parts.section("Start over"));
			rows.add(new Rows.Button("Put all sizes back", "Your rules and name tags stay", "Reset", () -> {
				Undo.remember("the reset of your sizes");
				c.groups.clear();
				c.spin = c.bob = 100;
				c.flat = false;
				screen.refresh();
			}).confirm());
		}
	}

	static final class RulesPage extends Tab {
		private static String player = "";
		private static String text = "";
		private static List<EntityType<?>> kinds;
		private static final List<String> KIND_NAMES = new ArrayList<>();

		RulesPage() {
			super("Rules", "One player, mob or item on its own");
		}

		@Override
		public boolean showsGame() {
			return true;
		}

		private static String key(Rule r) {
			return "Rules/" + title(r).toUpperCase(Locale.ROOT);
		}

		private static void add(Rule r, MainScreen screen) {
			Rules.add(r);
			// A new one starts open.
			Config.get().look.flippedSections.add(key(r));
			screen.refresh();
		}

		private static Rule rule(int by, String who, Group like) {
			Rule r = new Rule(by, who);
			if (like != null) r.size = c().of(like).copy();
			return r;
		}

		static String title(Rule r) {
			return switch (r.by) {
				case Rule.PLAYER -> r.who.equals(Rule.PARTY) ? "My party" : r.who;
				case Rule.KIND -> kindName(r.who);
				default -> "\"" + r.who + "\"";
			};
		}

		private static String kindName(String id) {
			Identifier i = Identifier.tryParse(id);
			return i == null ? id : BuiltInRegistries.ENTITY_TYPE.getOptional(i).map(t -> t.getDescription().getString()).orElse(id);
		}

		private static List<EntityType<?>> kinds() {
			if (kinds == null) {
				List<EntityType<?>> all = new ArrayList<>();
				BuiltInRegistries.ENTITY_TYPE.forEach(all::add);
				all.sort(Comparator.comparing(t -> t.getDescription().getString()));
				kinds = all;
				KIND_NAMES.add("Pick one");
				all.forEach(t -> KIND_NAMES.add(t.getDescription().getString()));
			}
			return kinds;
		}

		private static String aim() {
			Entity e = Aim.at(Minecraft.getInstance());
			return e == null ? "Look at someone, then open the menu" : "Now " + title(Aim.rule(e));
		}

		private void make(List<Rows.Row> rows, MainScreen screen) {
			List<EntityType<?>> kinds = kinds();
			rows.add(Parts.section("Add a rule for"));
			rows.add(new Rows.Button("Whoever you look at", RulesPage::aim, () -> "Add", () -> {
				Entity e = Aim.at(Minecraft.getInstance());
				if (e != null) add(Aim.rule(e), screen);
			}));
			rows.add(new Rows.Text("A player", "Press Enter to add", "Name", 120, () -> player, v -> player = v.strip()).onEnter(() -> {
				if (!player.isEmpty()) add(rule(Rule.PLAYER, player, Group.PLAYERS), screen);
				player = "";
			}).input());
			rows.add(new Rows.Button("Everyone in your party", "Read from chat, or from /party list", "Add", () -> add(rule(Rule.PLAYER, Rule.PARTY, Group.PLAYERS), screen)));
			rows.add(new Rows.Dropdown("A kind of mob", "Click it and type to search", () -> KIND_NAMES, () -> 0, v -> {
				if (v > 0) add(rule(Rule.KIND, BuiltInRegistries.ENTITY_TYPE.getKey(kinds.get(v - 1)).toString(), null), screen);
			}).input());
			rows.add(new Rows.Text("Text in a name", "Also for items. Press Enter to add", "Zealot", 120, () -> text, v -> text = v).onEnter(() -> {
				if (!text.isBlank()) add(rule(Rule.NAME, text.strip(), null), screen);
				text = "";
			}).input());
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			off(rows, screen);
			rows.add(limits());
			make(rows, screen);
			List<Rule> rules = c().rules;
			if (rules.isEmpty()) {
				rows.add(new Rows.Note("A rule gives one player, one kind of mob or everything with a word in its name its own size, hides it or puts an outline around it. "
					+ "Text between slashes is a regular expression, such as /zealot|enderman/."));
			}
			for (Rule r : rules) {
				rows.add(Parts.closed(title(r)));
				if (!Rules.works(r.who)) rows.add(new Rows.Info(() -> List.of(Rows.InfoLine.of("This regular expression has a mistake in it, or takes too long", Parts.l().bad))));
				if (r.who.equals(Rule.PARTY)) {
					rows.add(new Rows.Info(() -> List.of(Party.members().isEmpty() ? Parts.quiet("Nobody yet. Type /party list if you are in one")
						: Rows.InfoLine.of("Now in it", String.join(", ", Party.members())))));
				}
				rows.add(new Rows.Toggle("On", null, () -> r.on, v -> r.on = v));
				size(rows, r.size, true, true);
				rows.add(new Rows.Dropdown("Show", r.by == Rule.PLAYER ? "Always beats the Hide Players page" : null,
					() -> List.of("Like the rest", "Always", "Never"), () -> r.show, v -> r.show = v));
				rows.add(new Rows.Toggle("Outline", "Only while you can see it anyway, never through walls", () -> r.glow, v -> {
					r.glow = v;
					screen.refresh();
				}));
				if (r.glow) rows.add(Rows.Color.solid("Outline color", () -> r.color, v -> r.color = v));
				rows.add(new Rows.Button("Remove this rule", null, "Remove", () -> {
					Undo.remember("you removed the rule for " + title(r));
					Config.get().look.flippedSections.remove(key(r));
					rules.remove(r);
					screen.refresh();
				}));
			}
		}
	}

	static final class NamesPage extends Tab {
		NamesPage() {
			super("Name Tags", "The names above everyone's heads");
		}

		@Override
		public boolean showsGame() {
			return true;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Sizes c = c();
			Names n = c.names;
			off(rows, screen);
			rows.add(Parts.section("How big"));
			for (Group g : NAMED) {
				Size s = c.of(g);
				rows.add(percent(g.title, null, Size.SMALLEST, Size.BIGGEST_NAME, () -> s.name, v -> s.name = v).half());
			}
			rows.add(percent(Group.STANDS.title, null, Size.SMALLEST, Size.BIGGEST_NAME, () -> c.of(Group.STANDS).name, v -> c.of(Group.STANDS).name = v));
			rows.add(new Rows.Toggle("Grow along", "Someone twice as big gets a name twice as big", () -> n.follow, v -> n.follow = v));
			rows.add(new Rows.Toggle("Readable from far away", "Names stop getting smaller on your screen after a distance", () -> n.readable, v -> {
				n.readable = v;
				screen.refresh();
			}));
			if (n.readable) rows.add(new Rows.Slider("After", null, 3, 40, 1, () -> n.readableFrom, v -> n.readableFrom = v, v -> v + " blocks"));

			rows.add(Parts.section("Look"));
			rows.add(new Rows.Dropdown("Background", null, () -> List.of("Normal", "None", "Own color"), () -> n.background, v -> {
				n.background = v;
				screen.refresh();
			}));
			if (n.background == Names.OWN) rows.add(new Rows.Color("Background color", () -> n.color, v -> n.color = v));
			rows.add(new Rows.Toggle("Shadow behind the letters", null, () -> n.shadow, v -> n.shadow = v));

			rows.add(Parts.section("Which ones"));
			rows.add(new Rows.Toggle("Your own name in F5", null, () -> n.own, v -> n.own = v));
			rows.add(new Rows.Toggle("Through walls", "The dim part of a name that the game shows behind blocks", () -> n.throughWalls, v -> n.throughWalls = v));
			rows.add(new Rows.Slider("Up to", null, 4, Names.FAR, 1, () -> n.distance, v -> n.distance = v, v -> v == Names.FAR ? "As the game has it" : v + " blocks"));
		}
	}

	static final class HidePage extends Tab {
		private static String player = "";

		HidePage() {
			super("Hide Players", "Get the crowd out of your way");
		}

		private static List<Rule> kept() {
			return c().rules.stream().filter(r -> r.by == Rule.PLAYER && r.show == Rule.SHOW_ALWAYS && !r.who.equals(Rule.PARTY)).toList();
		}

		private static List<Rows.InfoLine> friends(MainScreen screen) {
			List<Rows.InfoLine> out = new ArrayList<>();
			for (Rule r : kept()) {
				out.add(new Rows.InfoLine(null, r.who, Parts.l().text, "Click to remove", Parts.l().muted, () -> {
					r.show = Rule.SHOW_LIKE_THE_REST;
					// Without anything else in it the rule was only made for this.
					if (!r.glow && r.size.normal()) c().rules.remove(r);
					screen.refresh();
				}));
			}
			return out;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Hiding h = c().hiding;
			off(rows, screen);
			rows.add(limits());
			rows.add(Parts.section("Hide"));
			rows.add(new Rows.Dropdown("Hide other players", "There is a key for this in Controls", () -> List.of("No", "Everyone", "Who is close"), () -> h.who, v -> {
				h.who = v;
				if (v != Hiding.NOBODY) h.last = v;
				screen.refresh();
			}));
			if (h.who == Hiding.CLOSE) rows.add(new Rows.Slider("Closer than", null, 1, 32, 1, () -> h.radius, v -> h.radius = v, v -> v == 1 ? "1 block" : v + " blocks"));
			rows.add(new Rows.Dropdown("They are", "See-through ones show no armor", () -> List.of("Gone", "See-through"), () -> h.ghost ? 1 : 0, v -> h.ghost = v == 1));

			rows.add(Parts.section("Always show"));
			rows.add(new Rows.Toggle("Your party", "Read from chat, or from /party list", () -> h.party, v -> h.party = v));
			rows.add(new Rows.Text("Add a player", "Press Enter to add", "Name", 120, () -> player, v -> player = v.strip()).onEnter(() -> {
				if (!player.isEmpty()) {
					Rule r = new Rule(Rule.PLAYER, player);
					r.size = c().of(Group.PLAYERS).copy();
					Rules.add(r);
					// There may already have been a rule for them, which then came to the top.
					c().rules.getFirst().show = Rule.SHOW_ALWAYS;
				}
				player = "";
				screen.refresh();
			}).input());
			rows.add(new Rows.Info(() -> friends(screen)));

			rows.add(Parts.section("Where"));
			Set<String> islands = new TreeSet<>(ISLANDS);
			islands.addAll(h.islands);
			if (Sky.onSkyblock() && !Sky.area().isEmpty()) islands.add(Sky.area());
			rows.add(new Rows.Chips("Only on these islands", "Nothing ticked means everywhere", List.copyOf(islands), s -> s, h.islands, Config::save));
		}
	}

	static final class ScreenPage extends Tab {
		ScreenPage() {
			super("Screen Effects", "What the game lays over your screen");
		}

		@Override
		public boolean showsGame() {
			return true;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			View c = Config.get().view;
			rows.add(Parts.section("How much of it you see"));
			rows.add(percent("Fire", null, 0, 100, () -> c.fire, v -> c.fire = v).half());
			rows.add(percent("How high the fire is", null, 0, 100, () -> c.fireHeight, v -> c.fireHeight = v).half());
			rows.add(percent("Pumpkin", null, 0, 100, () -> c.pumpkin, v -> c.pumpkin = v).half());
			rows.add(percent("Powder snow", null, 0, 100, () -> c.snow, v -> c.snow = v).half());
			rows.add(percent("Under water", null, 0, 100, () -> c.water, v -> c.water = v).half());
			rows.add(percent("Nether portal", null, 0, 100, () -> c.portal, v -> c.portal = v).half());
			rows.add(percent("Spyglass", null, 0, 100, () -> c.spyglass, v -> c.spyglass = v).half());
			rows.add(new Rows.Info(() -> Limits.keepsOverlays() ? List.of(Rows.InfoLine.of("In Hypixel's minigames the pumpkin and powder snow stay", Parts.l().warn)) : List.of()));

			rows.add(Parts.section("When a totem saves you"));
			rows.add(percent("Size", "0% leaves it out", 0, 200, () -> c.totemSize, v -> c.totemSize = v));
			rows.add(percent("How long", null, 0, 200, () -> c.totemTime, v -> c.totemTime = v).half());
			rows.add(new Rows.Slider("Down or up", null, -50, 50, 1, () -> c.totemHeight, v -> c.totemHeight = v, v -> v > 0 ? "+" + v : "" + v).half());
			rows.add(new Rows.Button("Try it", null, "Show", () -> {
				Minecraft mc = Minecraft.getInstance();
				if (mc.level == null) return;
				mc.gui.setScreen(null);
				mc.gameRenderer.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING));
			}));
		}
	}

	static final class SharePage extends Tab {
		private static final Set<String> GIVE = new TreeSet<>(java.util.Arrays.stream(Share.Part.values()).map(p -> p.id).toList());
		private static final Set<String> TAKE = new TreeSet<>();
		private static Map<Share.Part, JsonElement> found;
		private static boolean trying;
		private static String told = "";

		SharePage() {
			super("Share", "Your setup as one line of text");
		}

		@Override
		public boolean showsGame() {
			return true;
		}

		/** Opening the page is enough to see what is in a code you copied. */
		@Override
		public void opened() {
			if (!trying) look();
			told = "";
		}

		private static void look() {
			found = Share.open(Minecraft.getInstance().keyboardHandler.getClipboard());
			TAKE.clear();
			if (found != null) found.keySet().forEach(p -> TAKE.add(p.id));
		}

		private static String title(String id) {
			Share.Part p = Share.named(id);
			String more = found == null || !found.containsKey(p) ? "" : Share.about(p, found.get(p));
			return more.isEmpty() ? p.title : p.title + " (" + more + ")";
		}

		private static List<Share.Part> parts(Set<String> ids) {
			return ids.stream().map(Share::named).toList();
		}

		/** Undoing it some other way also ends the try. */
		private static boolean trying() {
			return trying = trying && Undo.next().equals("the code");
		}

		private static void attempt(boolean on) {
			if (trying()) Undo.back();
			trying = false;
			if (!on || found == null) return;
			Share.use(found, parts(TAKE));
			trying = true;
		}

		private void give(List<Rows.Row> rows) {
			rows.add(Parts.section("Give yours"));
			List<String> mine = parts(GIVE_ALL).stream().filter(p -> Share.changed(Config.get(), p)).map(p -> p.id).toList();
			if (mine.isEmpty()) {
				rows.add(new Rows.Note("You haven't changed anything yet that others could use."));
				return;
			}
			rows.add(new Rows.Chips("What to share", "Everything you changed", mine, id -> Share.named(id).title, GIVE, () -> told = ""));
			rows.add(new Rows.Button("Your code", () -> told.isEmpty() ? "Send it to a friend, in a message or on Discord" : told, () -> "Copy", () -> {
				String code = Share.code(Config.get(), parts(GIVE));
				if (code != null) Minecraft.getInstance().keyboardHandler.setClipboard(code);
				told = code == null ? "Pick at least one part first" : "Copied";
			}));
		}

		private static final Set<String> GIVE_ALL = new java.util.LinkedHashSet<>(java.util.Arrays.stream(Share.Part.values()).map(p -> p.id).toList());

		private void take(List<Rows.Row> rows, MainScreen screen) {
			rows.add(Parts.section("Use someone else's"));
			Supplier<String> state = () -> found == null ? "No code found on your clipboard yet" : "Found one with " + (found.size() == 1 ? "one part" : found.size() + " parts");
			rows.add(new Rows.Button("The code you copied", state, () -> "Look again", () -> {
				if (trying()) attempt(false);
				look();
				screen.refresh();
			}));
			if (found == null) return;
			List<String> in = new EnumMap<>(found).keySet().stream().map(p -> p.id).toList();
			rows.add(new Rows.Chips("What to use", "Untick what you want to keep as it is", in, SharePage::title, TAKE, () -> {
				if (trying()) attempt(true);
				screen.refresh();
			}));
			rows.add(new Rows.Toggle("Try it", "Shows it in the game right away. Off puts yours back", SharePage::trying, v -> {
				attempt(v);
				screen.refresh();
			}).input());
			rows.add(new Rows.Button("Use it", "You can still undo it below", "Use", () -> {
				if (!trying()) attempt(true);
				trying = false;
				found = null;
				Config.save();
				screen.refresh();
			}));
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			give(rows);
			take(rows, screen);
			rows.add(Parts.section("Go back"));
			if (Undo.next().isEmpty()) {
				rows.add(new Rows.Note("Picked a hand or used a code and don't like it? Then you can undo it here."));
			} else {
				rows.add(new Rows.Button("Go back to before " + Undo.next(), "Hands, sizes, rules, camera and screen effects as they were then", "Undo", () -> {
					Undo.back();
					Config.save();
					screen.refresh();
				}));
			}
		}
	}
}
