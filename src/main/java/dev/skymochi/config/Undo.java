package dev.skymochi.config;

import java.util.ArrayDeque;
import java.util.Deque;

/** Goes back to how hands, sizes and the camera were before a big change, such as a ready-made look or a code. */
public final class Undo {
	private static final int MOST = 20;
	private static final Deque<Step> STEPS = new ArrayDeque<>();

	/** Kept as text, so later changes can't touch it. */
	private record Step(String what, String held, boolean corner, String sizes, String view) {
	}

	private Undo() {
	}

	private static Step now(String what) {
		Config c = Config.get();
		return new Step(what, Config.GSON.toJson(c.held), c.heldItemInThirdPerson, Config.GSON.toJson(c.sizes), Config.GSON.toJson(c.view));
	}

	/** Call this right before the change. */
	public static void remember(String what) {
		STEPS.push(now(what));
		if (STEPS.size() > MOST) STEPS.removeLast();
	}

	/** What going back would undo, or an empty text when there is nothing. */
	public static String next() {
		return STEPS.isEmpty() ? "" : STEPS.peek().what;
	}

	public static boolean back() {
		if (STEPS.isEmpty()) return false;
		Step s = STEPS.pop();
		Config c = Config.get();
		c.held = Config.GSON.fromJson(s.held, Config.Held.class);
		c.heldItemInThirdPerson = s.corner;
		c.sizes = Config.GSON.fromJson(s.sizes, Sizes.class);
		c.view = Config.GSON.fromJson(s.view, View.class);
		c.clamp();
		return true;
	}
}
