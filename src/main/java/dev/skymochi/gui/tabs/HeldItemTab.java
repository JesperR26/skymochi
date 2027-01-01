package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.config.Undo;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.held.HandLooks;
import dev.skymochi.held.ItemKinds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class HeldItemTab extends Tab {
	private static final IntFunction<String> PERCENT = v -> v + "%";
	private static final IntFunction<String> DEGREES = v -> v + "°";
	private static final IntFunction<String> SIGNED = v -> v > 0 ? "+" + v : "" + v;
	private static final int MOST_KEPT = 8;
	/** Which look for one item or kind the sliders change, or null for every item. */
	private static Config.ItemLook chosen;
	private static String text = "";

	HeldItemTab() {
		super("Held Item", "Your hands and what they hold, also in F5");
	}

	@Override
	public boolean showsGame() {
		return true;
	}

	private static void size(List<Rows.Row> rows, Config.HeldPose p) {
		rows.add(new Rows.Slider("Size", null, 10, Config.HeldPose.BIGGEST, 5, () -> p.size, v -> p.size = v, PERCENT));
	}

	private static void place(List<Rows.Row> rows, Config.HeldPose p) {
		int far = Config.HeldPose.FAR;
		rows.add(new Rows.Slider("Left or right", null, -far, far, 1, () -> p.x, v -> p.x = v, SIGNED));
		rows.add(new Rows.Slider("Down or up", null, -far, far, 1, () -> p.y, v -> p.y = v, SIGNED));
		rows.add(new Rows.Slider("Away or closer", null, -far, far, 1, () -> p.z, v -> p.z = v, SIGNED));
	}

	private static void rotation(List<Rows.Row> rows, Config.HeldPose p) {
		rows.add(new Rows.Slider("Turn (yaw)", null, -180, 180, 1, () -> p.yaw, v -> p.yaw = v, DEGREES));
		rows.add(new Rows.Slider("Tilt (pitch)", null, -180, 180, 1, () -> p.pitch, v -> p.pitch = v, DEGREES));
		rows.add(new Rows.Slider("Roll", null, -180, 180, 1, () -> p.roll, v -> p.roll = v, DEGREES));
	}

	// ---- ready-made hands ----

	/** A tiny screen with the hand in its corner. */
	private static void paint(GuiGraphicsExtractor g, Config.Held h, int x, int y, int w, int height) {
		g.fillGradient(x, y, x + w, y + height, 0xFF6E9FD6, 0xFF6C9463);
		g.enableScissor(x, y, x + w, y + height);
		g.pose().pushMatrix();
		float s = 1.6F * h.hand.size / 100.0F * (100 - h.hand.z) / 100.0F;
		g.pose().translate(x + w - 15 + h.hand.x * 0.35F, y + height - 12 - h.hand.y * 0.35F);
		g.pose().scale(s, s);
		// The game tilts what you hold a little to the left.
		g.pose().rotate((float) Math.toRadians(-20 - h.hand.roll));
		g.item(new ItemStack(Items.DIAMOND_SWORD), -8, -8);
		g.pose().popMatrix();
		g.disableScissor();
	}

	private static void use(Config.Held h, MainScreen screen) {
		HandLooks.use(h);
		screen.refresh();
	}

	private static void looks(List<Rows.Row> rows, MainScreen screen) {
		rows.add(Parts.section("Ready-made"));
		List<Rows.Tile> tiles = new ArrayList<>();
		for (String name : HandLooks.READY) {
			Config.Held h = HandLooks.find(name);
			tiles.add(tile(name, h, b -> use(h, screen)));
		}
		List<Config.KeptHand> kept = Config.get().held.kept;
		for (Config.KeptHand k : kept) {
			tiles.add(tile(k.name, k.held, b -> {
				if (b == 1) kept.remove(k);
				else HandLooks.use(k.held);
				screen.refresh();
			}));
		}
		if (kept.size() < MOST_KEPT) {
			tiles.add(new Rows.Tile("Keep mine", () -> false, null, b -> {
				HandLooks.keep();
				screen.refresh();
			}));
		}
		rows.add(new Rows.Tiles(52, 36, true, tiles));
		rows.add(new Rows.Note("Pick one and change every part of it below. The plus keeps yours, and right click removes a kept one. The Share page can undo a pick."));
	}

	private static Rows.Tile tile(String name, Config.Held h, IntConsumer click) {
		// Comparing two hands is too much work for every frame.
		boolean[] on = {false};
		long[] next = {0};
		return new Rows.Tile(name, () -> {
			long now = System.currentTimeMillis();
			if (now >= next[0]) {
				on[0] = HandLooks.same(h);
				next[0] = now + 250;
			}
			return on[0];
		}, (g, x, y, w, height) -> {
			// Item stacks have no parts yet on the title screen.
			if (Minecraft.getInstance().level != null) paint(g, h, x, y, w, height);
		}, click);
	}

	// ---- looks for one item or a kind ----

	private static void add(int by, String key, String name, MainScreen screen) {
		List<Config.ItemLook> looks = Config.get().held.looks;
		Config.ItemLook l = looks.stream().filter(o -> o.by == by && o.key.equalsIgnoreCase(key)).findFirst().orElse(null);
		if (l == null) {
			l = new Config.ItemLook();
			l.by = by;
			l.key = key;
			l.name = name;
			looks.add(l);
		}
		chosen = l;
		screen.refresh();
	}

	private static String title(Config.ItemLook l) {
		return switch (l.by) {
			case Config.ItemLook.KIND -> "All " + ItemKinds.TITLES.getOrDefault(l.key, l.name).toLowerCase(java.util.Locale.ROOT);
			case Config.ItemLook.NAME -> "\"" + l.key + "\"";
			default -> l.name;
		};
	}

	private static ItemStack inHand() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
	}

	/** Says so when the sliders are for something else than what you see. */
	private static String about(Config.Held c) {
		Config.ItemLook own = ItemKinds.look(inHand());
		if (chosen == null) return own == null || own.pose.normal() ? "The sliders below change this" : "What you hold also has its own look on top";
		if (inHand().isEmpty() || own == chosen) return "This comes on top of every item";
		return chosen.on ? "Not for what you hold now, so you won't see it" : "This look is off, so you won't see it";
	}

	private static void which(List<Rows.Row> rows, Config.Held c, MainScreen screen) {
		rows.add(Parts.section("Which items"));
		List<String> names = new ArrayList<>(List.of("Every item"));
		c.looks.forEach(l -> names.add(title(l)));
		rows.add(new Rows.Dropdown(() -> about(c), "Settings for", () -> names, () -> c.looks.indexOf(chosen) + 1, v -> {
			chosen = v == 0 ? null : c.looks.get(v - 1);
			screen.refresh();
		}).input());
		rows.add(new Rows.Button("Own look for this item", () -> inHand().isEmpty() ? "Hold something first" : ItemKinds.of(inHand()).name(), () -> "Add", () -> {
			if (inHand().isEmpty()) return;
			ItemKinds.About a = ItemKinds.of(inHand());
			add(Config.ItemLook.ITEM, a.id(), a.name(), screen);
		}));
		List<String> kinds = List.copyOf(ItemKinds.TITLES.keySet());
		rows.add(new Rows.Dropdown("Own look for a kind", "All swords, all bows and so on", () -> {
			List<String> o = new ArrayList<>(List.of("Pick one"));
			o.addAll(ItemKinds.TITLES.values());
			return o;
		}, () -> 0, v -> {
			if (v > 0) add(Config.ItemLook.KIND, kinds.get(v - 1), ItemKinds.TITLES.get(kinds.get(v - 1)), screen);
		}).input());
		rows.add(new Rows.Text("Own look for a name", "Part of it is enough. Press Enter", "Hyperion", 110, () -> text, v -> text = v).onEnter(() -> {
			if (!text.isBlank()) add(Config.ItemLook.NAME, text.strip(), text.strip(), screen);
			text = "";
		}).input());
	}

	// ---- the rest ----

	private static void swing(List<Rows.Row> rows, Config.Held c) {
		rows.add(Parts.section("Swing"));
		rows.add(new Rows.Slider("Swing speed", "Only how it looks. You don't hit faster", 25, 300, 5, () -> c.swingSpeed, v -> c.swingSpeed = v, PERCENT));
		rows.add(new Rows.Slider("Swing strength", "How far your hand moves", 0, 200, 5, () -> c.swingStrength, v -> c.swingStrength = v, PERCENT));
		rows.add(new Rows.Dropdown("Swing style", "Also in F5", () -> List.of("As the item has it", "Swing", "Stab"), () -> c.swingStyle, v -> c.swingStyle = v));
		rows.add(new Rows.Dropdown("When you click again", "What happens to a swing that is not done yet", () -> List.of("Normal", "Start over", "Finish it first", "Wait at the bottom"),
			() -> c.swingAgain, v -> c.swingAgain = v));
		rows.add(new Rows.Toggle("Small items swing less", "The swing gets smaller and bigger with the item", () -> c.swingFollowsSize, v -> c.swingFollowsSize = v));
		rows.add(new Rows.Toggle("Ignore Haste", "Haste and Mining Fatigue don't change your swing", () -> c.ignoreHaste, v -> c.ignoreHaste = v));
		rows.add(new Rows.Toggle("No swing", "The item stays still when you click", () -> c.noSwing, v -> c.noSwing = v));
		rows.add(new Rows.Toggle("No swing with shortbows", "For the Terminator and other bows that shoot on a click", () -> c.noBowSwing, v -> c.noBowSwing = v));

		rows.add(Parts.closed("Every direction of a swing"));
		way(rows, "Sideways", () -> c.swingX, v -> c.swingX = v);
		way(rows, "Up and down", () -> c.swingY, v -> c.swingY = v);
		way(rows, "Forward", () -> c.swingZ, v -> c.swingZ = v);
		way(rows, "Turning", () -> c.swingYaw, v -> c.swingYaw = v);
		way(rows, "Tilting", () -> c.swingPitch, v -> c.swingPitch = v);
		way(rows, "Rolling", () -> c.swingRoll, v -> c.swingRoll = v);
		rows.add(new Rows.Note("100% is how the game does it, 0% leaves that direction out and below 0 it goes the other way."));
	}

	private static void way(List<Rows.Row> rows, String label, IntSupplier get, IntConsumer set) {
		rows.add(new Rows.Slider(label, null, -200, 200, 5, get, set, PERCENT).half());
	}

	private static void hands(List<Rows.Row> rows, Config.Held c, MainScreen screen) {
		rows.add(Parts.section("Other hand"));
		rows.add(new Rows.Toggle("Hide it", null, () -> c.hideOff, v -> c.hideOff = v));
		rows.add(new Rows.Toggle("Same as the main hand", "Mirrored, so both stay in their own corner", () -> c.offSame, v -> {
			c.offSame = v;
			screen.refresh();
		}));
		if (!c.offSame) {
			size(rows, c.off);
			place(rows, c.off);
			rotation(rows, c.off);
		}

		rows.add(Parts.closed("Empty hand"));
		rows.add(new Rows.Toggle("Hide an empty hand", null, () -> c.hideEmpty, v -> c.hideEmpty = v));
		size(rows, c.empty);
		place(rows, c.empty);
		rotation(rows, c.empty);

		rows.add(Parts.section("Movement and view"));
		rows.add(new Rows.Slider("Field of view of your hands", "The rest of the world keeps its own", 30, 120, 1, () -> c.fov, v -> c.fov = v, DEGREES));
		rows.add(new Rows.Slider("Sway", "When you look around", 0, 300, 5, () -> c.sway, v -> c.sway = v, PERCENT).half());
		rows.add(new Rows.Slider("Bobbing", "When you walk", 0, 300, 5, () -> c.bob, v -> c.bob = v, PERCENT).half());
		rows.add(new Rows.Toggle("No switch animation", "Items don't go down and up when you switch, or when the server changes them", () -> c.noSwitch, v -> {
			c.noSwitch = v;
			screen.refresh();
		}));
		if (!c.noSwitch) rows.add(new Rows.Slider("How far items go down", "When you switch", 0, 100, 5, () -> c.dip, v -> c.dip = v, PERCENT));
		rows.add(new Rows.Toggle("Stay up after a hit", "Items don't go down after you hit or use them", () -> c.noHitDip, v -> c.noHitDip = v));
		rows.add(new Rows.Toggle("Normal while you use an item", "Eating, drinking and drawing a bow look the way the game has them", () -> c.restWhileUsing, v -> c.restWhileUsing = v));
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config all = Config.get();
		Config.Held c = all.held;
		Minecraft mc = Minecraft.getInstance();
		if (!Config.showingDefaults() && !c.looks.contains(chosen)) chosen = null;
		rows.add(new Rows.Toggle("Your own hand", "Off shows it the way the game does and keeps your settings", () -> c.on, v -> c.on = v));
		rows.add(new Rows.Dropdown("Look at it in", "The menu makes room while you drag a slider", () -> List.of("First person", "F5, from behind", "F5, from the front"),
			() -> mc.options.getCameraType().ordinal(), v -> mc.options.setCameraType(CameraType.values()[v])).input());

		looks(rows, screen);
		which(rows, c, screen);
		Config.HeldPose pose = chosen == null || Config.showingDefaults() ? c.hand : chosen.pose;
		rows.add(Parts.section("Size and place"));
		size(rows, pose);
		place(rows, pose);
		rows.add(Parts.section("Rotation"));
		rotation(rows, pose);
		if (chosen != null && !Config.showingDefaults()) {
			Config.ItemLook l = chosen;
			rows.add(Parts.section("Only for " + title(l)));
			rows.add(new Rows.Toggle("On", null, () -> l.on, v -> l.on = v));
			rows.add(new Rows.Dropdown("Blocks like a sword in 1.8", null, () -> List.of("Like the rest", "Always", "Never"), () -> l.block, v -> l.block = v));
			rows.add(new Rows.Button("Remove this look", "It then looks like every other item", "Remove", () -> {
				Undo.remember("you removed the look for " + title(l));
				c.looks.remove(l);
				chosen = null;
				screen.refresh();
			}));
		}

		swing(rows, c);
		rows.add(Parts.section("Blocking like in 1.8"));
		rows.add(new Rows.Toggle("Block with your sword", "While you hold right click. Only how it looks, for you and in F5", () -> c.block, v -> {
			c.block = v;
			screen.refresh();
		}));
		if (c.block) rows.add(new Rows.Toggle("Swing while blocking", "Hit with your sword up, like you could in 1.8", () -> c.blockSwing, v -> c.blockSwing = v));
		hands(rows, c, screen);

		rows.add(Parts.section("F5"));
		rows.add(new Rows.Toggle("Show it in the corner too", "Like in first person, with the same settings and swings", () -> all.heldItemInThirdPerson, v -> all.heldItemInThirdPerson = v));
		rows.add(new Rows.Toggle("Same size and rotation in your hand", "Your character holds it the way you set it above. Only you see it", () -> c.sameInHand, v -> {
			c.sameInHand = v;
			screen.refresh();
		}));
		if (!c.sameInHand) {
			size(rows, c.body);
			rotation(rows, c.body);
		}
		place(rows, c.body);

		rows.add(Parts.section("Start over"));
		rows.add(new Rows.Button("Put everything on this page back", "The hands you kept stay", "Reset", () -> {
			Undo.remember("the reset of your hand");
			Config.Held fresh = new Config.Held();
			fresh.kept = c.kept;
			all.held = fresh;
			all.heldItemInThirdPerson = true;
			screen.refresh();
		}).confirm());
	}
}
