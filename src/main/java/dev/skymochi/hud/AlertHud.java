package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.core.Chat;
import dev.skymochi.gui.Theme;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Big on-screen notifications, shown one after another. */
public final class AlertHud extends HudWidget {
	private record Alert(String title, String detail, int color) {
	}

	private static final Alert SAMPLE = new Alert("Alerts appear here", "Worth it or not, campfires, wrong pet", 0);
	private static final Deque<Alert> QUEUE = new ArrayDeque<>();
	private static Alert current;
	private static long shownAt;

	public AlertHud() {
		super("alerts", "Alerts", true, 0.5F, 0.2F);
	}

	public static void good(String title, String detail) {
		show(title, detail, Theme.look().good, 1.4F);
		tell(title, detail);
	}

	public static void warn(String title, String detail) {
		show(title, detail, Theme.look().warn, 1.0F);
		tell(title, detail);
	}

	public static void bad(String title, String detail) {
		show(title, detail, Theme.look().bad, 0.6F);
		tell(title, detail);
	}

	/** News from the mod itself, which puts its own message in chat. */
	public static void note(String title, String detail) {
		show(title, detail, Theme.look().accent, 1.2F);
	}

	private static void tell(String title, String detail) {
		if (Config.get().alerts.chat) Chat.say(detail.isEmpty() ? title : title + ": " + detail);
	}

	private static void show(String title, String detail, int color, float pitch) {
		Config.Alerts c = Config.get().alerts;
		if (c.onScreen) {
			if (QUEUE.size() < 4) QUEUE.add(new Alert(title, detail, color));
		}
		if (c.sound) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, pitch));
	}

	/** Title of the alert on screen, used by the in-game tests. */
	public static String showing() {
		return current == null ? QUEUE.isEmpty() ? "" : QUEUE.peek().title : current.title;
	}

	public static void clear() {
		QUEUE.clear();
		current = null;
	}

	private static long life() {
		// Hurry up a little when more are waiting.
		return Config.get().alerts.seconds * 1000L / (QUEUE.isEmpty() ? 1 : 2);
	}

	@Override
	public boolean active() {
		long now = System.currentTimeMillis();
		if (current == null || now - shownAt > life()) {
			current = QUEUE.poll();
			shownAt = now;
		}
		return current != null;
	}

	@Override
	public boolean hideInScreens() {
		return false;
	}

	private static Alert get(boolean preview) {
		return preview || current == null ? SAMPLE : current;
	}

	@Override
	protected int baseWidth(boolean preview) {
		Alert a = get(preview);
		return Math.max(Math.round(Theme.width(a.title) * 1.5F), Theme.width(a.detail)) + 24;
	}

	@Override
	protected int baseHeight(boolean preview) {
		return get(preview).detail.isEmpty() ? 26 : 38;
	}

	@Override
	protected void paint(GuiGraphicsExtractor g, boolean preview, float partialTick) {
		Alert a = get(preview);
		Look l = Theme.look();
		int w = baseWidth(preview);
		int h = baseHeight(preview);
		int color = a.color == 0 ? l.accent : a.color;
		Theme.panel(g, 0, 0, w, h, l.hudBackground);
		Theme.border(g, 0, 0, w, h, Theme.withAlpha(color, 180));
		g.pose().pushMatrix();
		g.pose().translate(w / 2.0F, 7);
		g.pose().scale(1.5F, 1.5F);
		Theme.hudText(g, a.title, -Theme.width(a.title) / 2, 0, color);
		g.pose().popMatrix();
		if (!a.detail.isEmpty()) Theme.hudText(g, a.detail, (w - Theme.width(a.detail)) / 2, 24, l.hudText);
		if (!preview && l.animations) {
			double left = 1 - (System.currentTimeMillis() - shownAt) / (double) life();
			Theme.bar(g, 4, h - 3, w - 8, 1, left, color, 0);
		}
	}
}
