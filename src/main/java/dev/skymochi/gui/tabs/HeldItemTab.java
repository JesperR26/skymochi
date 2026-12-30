package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

final class HeldItemTab extends Tab {
	private static final IntFunction<String> PERCENT = v -> v + "%";
	private static final IntFunction<String> DEGREES = v -> v + "°";
	private static final IntFunction<String> SIGNED = v -> v > 0 ? "+" + v : "" + v;

	HeldItemTab() {
		super("Held Item", "Change how it looks, also in F5");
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

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config all = Config.get();
		Config.Held c = all.held;
		Minecraft mc = Minecraft.getInstance();
		rows.add(new Rows.Dropdown("Look at it in", "The menu makes room while you drag a slider", () -> List.of("First person", "F5, from behind", "F5, from the front"),
			() -> mc.options.getCameraType().ordinal(), v -> mc.options.setCameraType(CameraType.values()[v])).input());

		rows.add(Parts.section("Size and place"));
		size(rows, c.hand);
		place(rows, c.hand);
		rows.add(Parts.section("Rotation"));
		rotation(rows, c.hand);

		rows.add(Parts.section("Swing"));
		rows.add(new Rows.Slider("Swing speed", "Only how it looks. You don't hit faster", 25, 300, 5, () -> c.swingSpeed, v -> c.swingSpeed = v, PERCENT));
		rows.add(new Rows.Toggle("Ignore Haste", "Haste and Mining Fatigue don't change your swing", () -> c.ignoreHaste, v -> c.ignoreHaste = v));
		rows.add(new Rows.Toggle("No swing", "The item stays still when you click", () -> c.noSwing, v -> c.noSwing = v));
		rows.add(new Rows.Toggle("No swing with shortbows", "For the Terminator and other bows that shoot on a click", () -> c.noBowSwing, v -> c.noBowSwing = v));
		rows.add(new Rows.Toggle("No switch animation", "Items don't go down and up when you switch, or when the server changes them", () -> c.noSwitch, v -> c.noSwitch = v));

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
		rows.add(new Rows.Button("Put everything on this page back", null, "Reset", () -> {
			all.held = new Config.Held();
			all.heldItemInThirdPerson = true;
			screen.refresh();
		}).confirm());
	}
}
