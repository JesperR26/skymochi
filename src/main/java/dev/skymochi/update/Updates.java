package dev.skymochi.update;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Chat;
import dev.skymochi.core.Http;
import dev.skymochi.core.Txt;
import dev.skymochi.hud.AlertHud;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Looks on GitHub for a newer version, and says so once each time the game runs. */
public final class Updates {
	private static final String REPO = "https://github.com/JesperR26/skymochi/";
	private static final long EVERY = 3_600_000;
	private static final long AGAIN = 600_000;
	/** How long the player has to be on the title screen, or playing without a menu open, in ticks. */
	private static final int CALM_TITLE = 10;
	private static final int CALM_PLAYING = 100;

	private static String source = "https://api.github.com/repos/JesperR26/skymochi/releases/latest";
	private static volatile Release available;
	private static volatile boolean looking;
	private static volatile long nextLook;
	private static String told = "";
	private static int calm;

	/**
	 * @param news what is new, one line for each change
	 * @param page where people can read about it
	 * @param file the jar, or the page when there is none
	 */
	public record Release(String version, List<String> news, String page, String file) {
	}

	private Updates() {
	}

	/** The version that is newer than this one, or null. */
	public static Release available() {
		return available;
	}

	public static void tick(Minecraft mc) {
		Config.Alerts c = Config.get().alerts;
		if (!c.updates) return;
		if (!looking && System.currentTimeMillis() >= nextLook) look();
		Release r = available;
		if (r == null || r.version.equals(told) || r.version.equals(c.skippedUpdate)) return;
		Screen screen = mc.gui.screen();
		boolean title = screen instanceof TitleScreen;
		calm = title || screen == null && mc.player != null ? calm + 1 : 0;
		if (calm < (title ? CALM_TITLE : CALM_PLAYING)) return;
		told = r.version;
		if (title) mc.gui.setScreen(new UpdateScreen(screen, r));
		else announce(r);
	}

	private static void look() {
		looking = true;
		Http.get(source).thenApply(Updates::parse).whenComplete((r, error) -> {
			nextLook = System.currentTimeMillis() + (error == null ? EVERY : AGAIN);
			if (error == null) available = newer(r.version, Skymochi.version()) ? r : null;
			else Skymochi.LOGGER.info("Could not look for updates: {}", error.getMessage());
			looking = false;
		});
	}

	/** While playing it stays out of the way: a short alert, and the links in chat. */
	private static void announce(Release r) {
		AlertHud.note("Update available", "SkyMochi " + r.version + ", the link is in chat");
		Chat.say(Component.literal("Update available: " + r.version + ", you have " + Skymochi.version() + ". ")
			.append(link("[Download]", r.file)).append(" ").append(link("[What's new]", r.page)));
	}

	private static Component link(String text, String url) {
		return Component.literal(text).withStyle(Style.EMPTY.withColor(Config.get().look.accent & 0xFFFFFF).withUnderlined(true)
			.withClickEvent(new ClickEvent.OpenUrl(URI.create(url))));
	}

	static boolean newer(String there, String here) {
		try {
			return Version.parse(there).compareTo(Version.parse(here)) > 0;
		} catch (VersionParsingException e) {
			return false;
		}
	}

	/** Reads what GitHub says about a release. */
	static Release parse(String json) {
		JsonObject o = new Gson().fromJson(json, JsonObject.class);
		String page = own(text(o, "html_url"), REPO + "releases");
		String file = page;
		if (o.get("assets") instanceof JsonArray assets) {
			for (JsonElement e : assets) {
				if (text(e.getAsJsonObject(), "name").endsWith(".jar")) file = own(text(e.getAsJsonObject(), "browser_download_url"), page);
			}
		}
		return new Release(text(o, "tag_name").replaceFirst("^v", ""), news(text(o, "body")), page, file);
	}

	private static String text(JsonObject o, String name) {
		JsonElement e = o.get(name);
		return e == null || !e.isJsonPrimitive() ? "" : e.getAsString();
	}

	/** Only ever sends people to this mod's own place on GitHub. */
	private static String own(String url, String otherwise) {
		return url.startsWith(REPO) ? url : otherwise;
	}

	/** The points of a list, without the marks that make text bold or a link on GitHub. */
	static List<String> news(String body) {
		List<String> out = new ArrayList<>();
		for (String line : body.split("\\R")) {
			if (!line.matches("\\s*[-*] .*")) continue;
			String s = Txt.strip(line.stripLeading().substring(2).replaceAll("\\[([^\\]]*)]\\([^)]*\\)", "$1").replaceAll("\\*\\*|`", "")
				.replaceAll("\\*(\\S[^*]*)\\*", "$1"));
			if (!s.isEmpty()) out.add(s);
		}
		return List.copyOf(out);
	}

	/** Looks somewhere else and starts over, for the in-game tests. */
	public static void use(String url) {
		source = url;
		available = null;
		told = "";
		calm = 0;
		nextLook = 0;
	}
}
