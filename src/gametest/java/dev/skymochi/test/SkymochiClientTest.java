package dev.skymochi.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.sun.net.httpserver.HttpServer;
import dev.skymochi.config.Config;
import dev.skymochi.config.HudPos;
import dev.skymochi.config.PlayerLook;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Undo;
import dev.skymochi.config.View;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.cosmetics.Extras;
import dev.skymochi.cosmetics.Names;
import dev.skymochi.cosmetics.Outfit;
import dev.skymochi.cosmetics.Sharing;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.fishing.TrophyLog;
import dev.skymochi.gui.Backgrounds;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.gui.Theme;
import dev.skymochi.gui.tabs.Tabs;
import dev.skymochi.held.Blocking;
import dev.skymochi.held.HandLooks;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.hud.Hud;
import dev.skymochi.hud.HudEditScreen;
import dev.skymochi.hud.HudWidget;
import dev.skymochi.leaderboard.Boards;
import dev.skymochi.mining.Mineshafts;
import dev.skymochi.mining.MiningBlock;
import dev.skymochi.mining.MiningSpeed;
import dev.skymochi.mining.Nucleus;
import dev.skymochi.music.App;
import dev.skymochi.music.Lyrics;
import dev.skymochi.music.Music;
import dev.skymochi.music.Player;
import dev.skymochi.music.SpotifyKey;
import dev.skymochi.pets.PetWatch;
import dev.skymochi.rng.MeterProfit;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.safari.Safari;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.skills.Skills;
import dev.skymochi.slayer.SlayerTracker;
import dev.skymochi.update.UpdateScreen;
import dev.skymochi.update.Updates;
import dev.skymochi.world.Aim;
import dev.skymochi.world.Limits;
import dev.skymochi.world.Rules;
import dev.skymochi.world.Shape;
import dev.skymochi.world.Shapes;
import dev.skymochi.world.WorldCommands;
import dev.skymochi.zoom.Zoom;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Plays through every feature against a pretend SkyBlock server. */
@SuppressWarnings("unchecked")
public class SkymochiClientTest implements FabricClientGameTest {
	private static final List<String> FAILED = new ArrayList<>();
	private ClientGameTestContext c;
	private TestSingleplayerContext world;

	@Override
	public void runTest(ClientGameTestContext context) {
		try {
			play(context);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		if (!FAILED.isEmpty()) throw new AssertionError("Failed: " + String.join("; ", FAILED));
	}

	private void play(ClientGameTestContext context) throws ReflectiveOperationException {
		c = context;
		c.runOnClient(mc -> {
			Config.get().prices.online = false;
			Config.get().boards.elite = false;
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		HttpServer github = updateOnTitle();
		menuFromTitle();
		try (TestSingleplayerContext w = c.worldBuilder().create()) {
			world = w;
			w.getConnection().waitForChunksRender();
			command("scoreboard objectives add sb dummy \"SKYBLOCK\"");
			command("scoreboard objectives setdisplay sidebar sb");
			prices();
			// Both halves can run at the same time in two game folders.
			String part = System.getProperty("skymochi.test", "all");
			updateWhilePlaying(github);
			if (part.equals("update")) return;
			if (part.equals("loadouts")) {
				loadoutSwap();
				return;
			}
			if (part.equals("held")) {
				thirdPerson();
				heldItem();
				heldFromFile();
				return;
			}
			if (part.equals("held-file")) {
				heldFromFile();
				return;
			}
			if (part.equals("hands")) {
				hands();
				overlays();
				return;
			}
			if (part.equals("world")) {
				others();
				worldPages();
				return;
			}
			if (part.equals("music") || part.equals("all")) music();
			if (part.equals("music")) return;
			if (!part.equals("menus")) {
				loadoutSwap();
				slayer();
				dungeon();
				mineshaft();
				miningTicks();
				nucleus();
				bal();
				safari();
				fishing();
				pets();
				zoom();
				thirdPerson();
				heldItem();
				heldFromFile();
				hands();
				overlays();
				others();
				worldPages();
				cosmetics();
			}
			if (!part.equals("features")) {
				tab("Area: The End", " Mining Speed: ⸕2,431", " Pet Growth: 74", "Pet:", " [Lvl 100] Enderman");
				sidebar("§7Late Winter 1st", " §7⏣ §dVoid Sepulture", "Purse: §61,000,000");
				tabs();
				search();
				clicks();
				ownCape();
				dropdowns();
				leaderboard();
				picture();
				presets();
				looks();
				if (Boolean.getBoolean("skymochi.test.online")) online();
			}
		}
	}

	private static final Class<?> PAGE = page();

	private static Class<?> page() {
		try {
			return Class.forName("dev.skymochi.gui.tabs.CosmeticTabs$Page");
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---- pretend server ----

	private void command(String s) {
		world.getServer().runCommand(s);
	}

	private void sidebar(String... lines) {
		command("scoreboard players reset * sb");
		int score = 15;
		for (String l : lines) {
			command("scoreboard players set line" + score + " sb " + score);
			command("scoreboard players display name line" + score + " sb " + quote(l));
			score--;
		}
		settle();
	}

	private static String quote(String s) {
		return "\"" + s.replace("\"", "\\\"") + "\"";
	}

	private void chat(String s) {
		command("tellraw @a " + quote(s));
		settle();
	}

	private void actionBar(String s) {
		world.getServer().runOnServer(x -> x.getPlayerList().broadcastSystemMessage(Component.literal(s), true));
		settle();
	}

	private void settle() {
		world.getConnection().waitForClientboundPackets();
		c.waitTicks(6);
	}

	/** Hypixel fills the tab list with fake players whose names are the lines. */
	@SuppressWarnings("unchecked")
	private void tab(String... lines) throws ReflectiveOperationException {
		c.runOnClient(mc -> {
			Collection<PlayerInfo> listed = (Collection<PlayerInfo>) field(ClientPacketListener.class, "listedPlayers").get(mc.getConnection());
			listed.removeIf(p -> p.getProfile().name().startsWith("tab"));
			int order = 1000;
			for (String l : lines) {
				PlayerInfo p = new PlayerInfo(new GameProfile(UUID.randomUUID(), "tab" + order), false);
				p.setTabListDisplayName(Component.literal(l));
				p.setTabListOrder(order--);
				listed.add(p);
			}
		});
		c.waitTicks(6);
	}

	private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
		Field f = type.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	private void open(String title, ItemStack... items) {
		world.getServer().runOnServer(s -> FakeSkyblock.open(s.getPlayerList().getPlayers().getFirst(), title, List.of(items), slot -> {
		}));
		settle();
	}

	private void close() {
		c.runOnClient(mc -> mc.player.closeContainer());
		c.waitTicks(4);
	}

	private void hold(ItemStack s) {
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.MAINHAND, s));
		settle();
	}

	/** Collects failures, so one run shows everything that is wrong. */
	private static void check(boolean ok, String what) {
		if (!ok) FAILED.add(what);
	}

	/** Gives the client up to two seconds to catch up with the server. */
	private void checkClient(String what, java.util.function.BooleanSupplier ok) {
		for (int i = 0; i < 40; i++) {
			if (c.computeOnClient(mc -> {
				try {
					return ok.getAsBoolean();
				} catch (NullPointerException e) {
					return false;
				}
			})) return;
			c.waitTick();
		}
		check(false, what);
	}

	private void shot(String name) {
		c.waitTicks(12);
		c.takeScreenshot(name);
	}

	// ---- tests ----

	private void menuFromTitle() {
		c.setScreen(() -> new MainScreen(null));
		shot("title-menu");
		c.setScreen(() -> null);
	}

	/** A pretend GitHub with one release that is newer than this one. */
	private HttpServer updateOnTitle() {
		HttpServer server;
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		String at = "https://github.com/JesperR26/skymochi/releases/";
		String body = "- **Dragons**: a timer until the next one, and what your eyes are worth\n- The Spotify player remembers its place on every screen size, also after you made the window smaller\n"
			+ "- Fixed the *Nucleus* route\n\n### Install\n\n1. Download the jar";
		String newer = new Gson().toJson(Map.of("tag_name", "v99.1.0", "html_url", at + "tag/v99.1.0", "body", body,
			"assets", List.of(Map.of("name", "skymochi-99.1.0.jar", "browser_download_url", at + "download/v99.1.0/skymochi-99.1.0.jar"))));
		server.createContext("/new", x -> answer(x, 200, newer));
		server.createContext("/same", x -> answer(x, 200, newer.replace("99.1.0", dev.skymochi.Skymochi.version())));
		server.start();
		String me = "http://127.0.0.1:" + server.getAddress().getPort();
		c.setScreen(TitleScreen::new);
		c.runOnClient(mc -> Updates.use(me + "/same"));
		c.waitTicks(40);
		check(c.computeOnClient(mc -> Updates.available() == null && mc.gui.screen() instanceof TitleScreen), "no note without an update");

		c.runOnClient(mc -> Updates.use(me + "/new"));
		checkClient("the note about an update shows up", () -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof UpdateScreen);
		shot("update-title");
		check(c.computeOnClient(mc -> Updates.available().file()).endsWith("skymochi-99.1.0.jar"), "it leads to the jar");
		clickUpdate("Later");
		c.waitTicks(40);
		check(c.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen), "it goes away and stays away");

		c.setScreen(() -> new MainScreen(null, "Home"));
		shot("update-home");
		c.setScreen(() -> new UpdateScreen(new TitleScreen(), Updates.available()));
		c.runOnClient(mc -> poke(UpdateScreen.class, "downloaded", mc.gui.screen(), true));
		c.runOnClient(mc -> mc.resizeGui());
		shot("update-steps");

		c.setScreen(TitleScreen::new);
		c.runOnClient(mc -> Updates.use(me + "/new"));
		checkClient("the note comes back the next time", () -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof UpdateScreen);
		clickUpdate("Don't tell me about this one again");
		c.runOnClient(mc -> Updates.use(me + "/new"));
		c.waitTicks(40);
		check(c.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen && Updates.available() != null), "a skipped version stays quiet");
		return server;
	}

	private void updateWhilePlaying(HttpServer github) {
		c.runOnClient(mc -> {
			Config.get().alerts.skippedUpdate = "";
			AlertHud.clear();
			Updates.use("http://127.0.0.1:" + github.getAddress().getPort() + "/new");
		});
		for (int i = 0; i < 10 && !AlertHud.showing().equals("Update available"); i++) c.waitTicks(20);
		check(AlertHud.showing().equals("Update available"), "an alert while playing");
		check(c.computeOnClient(mc -> mc.gui.screen() == null), "no menu opens while playing");
		check(c.computeOnClient(mc -> ((List<GuiMessage>) peek(ChatComponent.class, "allMessages", mc.gui.hud.getChat())).stream()
			.anyMatch(m -> m.content().getString().contains("Update available: 99.1.0"))), "the links are in chat");
		shot("update-playing");
		c.runOnClient(mc -> {
			Config.get().alerts.updates = false;
			AlertHud.clear();
		});
		github.stop(0);
	}

	private void clickUpdate(String text) {
		double[] at = c.computeOnClient(mc -> {
			for (Object b : (List<Object>) peek(UpdateScreen.class, "buttons", mc.gui.screen())) {
				if (!b.toString().contains("text=" + text + ",")) continue;
				int scale = mc.getWindow().getGuiScale();
				return new double[]{((int) peek(b.getClass(), "x", b) + 5) * (double) scale, ((int) peek(b.getClass(), "y", b) + 5) * (double) scale};
			}
			return null;
		});
		click(at[0], at[1]);
	}

	private void prices() {
		c.runOnClient(mc -> Prices.set(Map.ofEntries(Map.entry("JUDGEMENT_CORE", 180e6), Map.entry("NULL_SPHERE", 9_000.0), Map.entry("HYPERION", 1.1e9),
			Map.entry("NECRON_HANDLE", 900e6), Map.entry("RECOMBOBULATOR_3000", 8e6), Map.entry("ESSENCE_WITHER", 3000.0), Map.entry("ESSENCE_CRIMSON", 1500.0),
			Map.entry("KUUDRA_TEETH", 60_000.0), Map.entry("HEAVY_PEARL", 90_000.0), Map.entry("ATTRIBUTE_SHARD_DEVOURING_SPREAD", 700_000.0), Map.entry("LVL_1_LEGENDARY_GRIFFIN", 20e6),
			Map.entry("LVL_100_LEGENDARY_GRIFFIN", 62e6), Map.entry("LVL_1_LEGENDARY_ENDERMAN", 45e6), Map.entry("LVL_100_LEGENDARY_ENDERMAN", 71e6),
			Map.entry("LVL_1_LEGENDARY_GOLDEN_DRAGON", 603e6), Map.entry("LVL_200_LEGENDARY_GOLDEN_DRAGON", 785e6))));
		check(c.computeOnClient(mc -> Prices.ready()), "prices are set");
	}

	/** A music app with two songs and an odd one out, which no lyrics are known for. */
	private static final class FakePlayer implements Player {
		private String[] titles = {"Mochi in the Morning", "A Song With a Title That Is Much Too Long for the Panel", "Humming"};
		/** Another one, which only answers for YouTube Music. */
		private FakePlayer youtube;
		volatile int song;
		volatile boolean playing = true;
		volatile long started = System.currentTimeMillis() - 9_000;
		volatile long stoppedAt;
		/** Starts further on in the song. */
		volatile long ahead;

		@Override
		public Now now(Source from) {
			if (youtube != null && from.app() == App.YOUTUBE) return youtube.now(from);
			return playing ? new Now(titles[song], "The Testers", "Album " + song, true, ahead, started, 200_000)
				: new Now(titles[song], "The Testers", "Album " + song, false, ahead + stoppedAt, started, 200_000);
		}

		@Override
		public byte[] cover(Source from) throws IOException {
			if (youtube != null && from.app() == App.YOUTUBE) return youtube.cover(from);
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(300, 300, java.awt.image.BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = img.createGraphics();
			int[][] colors = {{0xFF9A3C, 0x7A1FA2, 0xFFE27A}, {0x1B2A6B, 0x0BD3A7, 0xFF5C8A}, {0x2B2B2B, 0xB8B8B8, 0xF2F2F2}};
			java.util.Random r = new java.util.Random(song + 5);
			g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
			g.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(colors[song][0]), 300, 300, new java.awt.Color(colors[song][1])));
			g.fillRect(0, 0, 300, 300);
			for (int i = 0; i < 9; i++) {
				g.setColor(new java.awt.Color(colors[song][i % 3] | (i % 4 == 0 ? 0xFF : 0x90) << 24, true));
				int size = 40 + r.nextInt(150);
				if (i % 2 == 0) g.fillOval(r.nextInt(280) - 40, r.nextInt(280) - 40, size, size);
				else g.fillRect(r.nextInt(280) - 40, r.nextInt(280) - 40, size, size / 4);
			}
			g.dispose();
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			javax.imageio.ImageIO.write(img, "png", out);
			return out.toByteArray();
		}

		@Override
		public boolean press(Button b, Source from) {
			if (youtube != null && from.app() == App.YOUTUBE) return youtube.press(b, from);
			long now = System.currentTimeMillis();
			if (b == Button.PLAY_PAUSE) {
				if (playing) stoppedAt = now - started;
				else started = now - stoppedAt;
				playing = !playing;
			} else {
				song = Math.floorMod(song + (b == Button.NEXT ? 1 : -1), 3);
				started = now;
			}
			return true;
		}
	}

	private void music() {
		HttpServer server;
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		server.createContext("/api", x -> {
			String q = x.getRequestURI().getQuery();
			StringBuilder lrc = new StringBuilder();
			for (int i = 0; i < 40; i++) {
				lrc.append("[%02d:%02d.00] ".formatted(i * 4 / 60, i * 4 % 60)).append(i % 7 == 6 ? "" : i % 3 == 1 ? "A longer line of this song that needs two rows, number " + i : "Line number " + i).append("\n");
			}
			boolean known = !q.contains("Humming");
			boolean search = x.getRequestURI().getPath().endsWith("search");
			// The long one is only found by searching.
			boolean hit = known && (search || q.contains("Mochi"));
			String song = new Gson().toJson(Map.of("artistName", "The Testers", "duration", 200, "instrumental", false, "syncedLyrics", lrc.toString()));
			byte[] answer = (search ? hit ? "[" + song + "]" : "[]" : hit ? song : "{}").getBytes(StandardCharsets.UTF_8);
			x.sendResponseHeaders(search || hit ? 200 : 404, answer.length);
			x.getResponseBody().write(answer);
			x.close();
		});
		server.start();
		FakePlayer app = new FakePlayer();
		c.runOnClient(mc -> Music.use(app, "http://127.0.0.1:" + server.getAddress().getPort()));
		checkClient("the song shows up", () -> Music.view().song().title().startsWith("Mochi"));
		checkClient("its lyrics load", () -> Music.view().lyrics().state() == Lyrics.State.READY);
		checkClient("its cover loads", () -> Music.art() != null);
		checkClient("the time is right", () -> Math.abs(Music.view().at(System.currentTimeMillis()) - (System.currentTimeMillis() - app.started)) < 1000);
		shot("music");
		c.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		checkClient("the key pauses", () -> !Music.view().beat().playing());
		shot("music-paused");
		c.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		checkClient("the key plays again", () -> Music.view().beat().playing());
		c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		checkClient("the key skips", () -> Music.view().song().title().startsWith("A Song"));
		checkClient("lyrics are found by searching", () -> Music.view().lyrics().state() == Lyrics.State.READY);
		c.runOnClient(mc -> {
			Config.get().music.look.lyricMotion = 1;
			Config.get().music.look.lyricLines = 5;
			Config.get().music.look.coverSize = 60;
			Config.get().music.look.album = true;
			app.started -= 24_000;
		});
		c.waitTicks(60);
		shot("music-large");
		c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		checkClient("a song without lyrics", () -> Music.view().lyrics().state() == Lyrics.State.NONE);
		shot("music-no-lyrics");
		c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		checkClient("round again", () -> app.song == 0);
		looks(app);
		c.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
		checkClient("back to the last one", () -> app.song == 2);
		c.setScreen(() -> new MainScreen(null, "Spotify"));
		c.waitTicks(10);
		shot("music-page");
		clickRow("Skip", 40);
		c.getInput().pressKey(GLFW.GLFW_KEY_N);
		c.waitTicks(4);
		check(c.computeOnClient(mc -> Music.key(Player.Button.NEXT)).equals("key.keyboard.n"), "a key can be changed on the page");
		shot("music-page-key");
		c.setScreen(() -> null);
		c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		c.waitTicks(10);
		check(app.song == 2, "the old key does nothing any more");
		c.getInput().pressKey(GLFW.GLFW_KEY_N);
		checkClient("the new key skips", () -> app.song == 0);
		c.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
		checkClient("the key goes back", () -> app.song == 2);
		c.runOnClient(mc -> {
			Music.key(Player.Button.NEXT, "key.keyboard.right");
			Config.get().music = new Config.Music();
			Hud.setOn("music", false);
		});
		c.waitTicks(20);
		youtube(app);
		ownKey(server);
		server.stop(0);
		if (Boolean.getBoolean("skymochi.test.online")) realLyrics();
	}

	/** Goes over to YouTube Music on the page and back again, with another song in each. */
	private void youtube(FakePlayer app) {
		app.youtube = new FakePlayer();
		app.youtube.titles = new String[]{"Song on YouTube", "Next on YouTube", "Last on YouTube"};
		app.youtube.song = 1;
		int spotifySong = app.song;
		c.runOnClient(mc -> {
			Hud.setOn("music", true);
			mc.options.guiScale().set(1);
			mc.resizeGui();
		});
		c.setScreen(() -> new MainScreen(null, "youtube music"));
		c.waitTicks(10);
		check(c.computeOnClient(mc -> Music.view().song().title()).equals(app.titles[spotifySong]), "Spotify is the normal choice");
		shot("page-spotify");
		clickRow("YouTube Music", 20);
		checkClient("the page goes over to YouTube Music", () -> Music.app() == App.YOUTUBE && Music.view().song().title().equals("Next on YouTube"));
		c.waitTicks(30);
		shot("page-youtube");
		scrollTo("ABOUT YOUTUBE MUSIC");
		shot("page-youtube-help");
		c.setScreen(() -> null);
		c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		checkClient("the key skips on YouTube Music", () -> Music.view().song().title().equals("Last on YouTube"));
		check(app.song == spotifySong, "and leaves Spotify alone");
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		c.waitTicks(10);
		shot("youtube");
		c.setScreen(() -> new MainScreen(null, "Spotify"));
		c.waitTicks(10);
		shot("page-youtube-large");
		clickRow("Spotify", 20);
		checkClient("and back to Spotify", () -> Music.view().song().title().equals(app.titles[spotifySong]));
		c.setScreen(() -> null);
		c.runOnClient(mc -> Hud.setOn("music", false));
	}

	/** Every ready-made look on the screen, and the page where all of it is changed. */
	private void looks(FakePlayer app) {
		c.runOnClient(mc -> {
			app.ahead = 76_000;
			HudPos p = Hud.find("music").pos();
			p.x = p.y = 0.5F;
		});
		for (String style : PlayerLook.STYLES.keySet()) {
			c.runOnClient(mc -> Config.get().music.look = PlayerLook.of(style));
			c.waitTicks(30);
			shot("look-" + style.toLowerCase(Locale.ROOT));
		}
		c.runOnClient(mc -> {
			PlayerLook l = Config.get().music.look = PlayerLook.of("Vinyl");
			l.layout = PlayerLook.RIGHT;
			l.shape = PlayerLook.RECORD;
			l.beats = PlayerLook.BEATS_BELOW;
			l.barStyle = PlayerLook.BAR_SOUND;
			l.barHeight = 10;
			l.font = "skymochi:poppins";
			l.titleSize = 150;
			l.lyricBack = true;
			l.lyricFill = true;
			l.lyricLines = 5;
			Hud.setOn("lyrics", true);
		});
		c.waitTicks(20);
		shot("look-mixed");
		c.setScreen(() -> new HudEditScreen(null));
		c.waitTicks(10);
		shot("music-editor");
		// Small letters, so one picture shows a whole page.
		c.runOnClient(mc -> {
			mc.options.guiScale().set(1);
			mc.resizeGui();
		});
		c.setScreen(() -> new MainScreen(null, "Spotify"));
		c.waitTicks(10);
		shot("music-page-apart");
		c.runOnClient(mc -> {
			Hud.find("music").reset();
			Hud.setOn("lyrics", false);
			Config.get().music.look = PlayerLook.of("Neon");
		});
		c.setScreen(() -> new MainScreen(null, "Spotify"));
		c.waitTicks(10);
		scrollTo("READY-MADE");
		clickTile(0, 1, GLFW.GLFW_MOUSE_BUTTON_LEFT);
		check(c.computeOnClient(mc -> Config.get().music.look.style).equals("Vinyl"), "a click puts on a ready-made look");
		c.runOnClient(mc -> Config.get().music.look.width = 300);
		clickTile(1, 0, GLFW.GLFW_MOUSE_BUTTON_LEFT);
		check(c.computeOnClient(mc -> Config.get().music.kept.size() == 1 && Config.get().music.look.style.equals("Mine 1")), "the plus keeps an own look");
		clickTile(0, 5, GLFW.GLFW_MOUSE_BUTTON_LEFT);
		clickTile(1, 0, GLFW.GLFW_MOUSE_BUTTON_LEFT);
		check(c.computeOnClient(mc -> Config.get().music.look.width) == 300, "a kept look comes back");
		scrollTo("READY-MADE");
		shot("page-looks");
		clickTile(1, 0, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		check(c.computeOnClient(mc -> Config.get().music.kept.isEmpty()), "right click removes a kept look");
		for (String section : List.of("LAYOUT", "COLORS", "BACKGROUND", "COVER", "TITLE AND ARTIST", "PROGRESS BAR", "LYRICS", "YOUR OWN SPOTIFY KEY")) clickRow(section, 200);
		c.runOnClient(mc -> {
			PlayerLook l = Config.get().music.look;
			l.colors = PlayerLook.OWN;
			l.border = 10;
			l.glow = 9;
		});
		for (String section : List.of("LAYOUT", "COLORS", "BACKGROUND", "TITLE AND ARTIST", "LYRICS", "WHEN IT SHOWS")) {
			c.runOnClient(mc -> ((MainScreen) mc.gui.screen()).refresh());
			scrollTo(section);
			shot("page-" + section.toLowerCase(Locale.ROOT).replace(' ', '-'));
		}
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		c.runOnClient(mc -> Config.get().music.look = new PlayerLook());
		c.setScreen(() -> null);
	}

	/** Clicks on a tile of the given row of tiles, counted from 0. */
	private void clickTile(int row, int tile, int button) {
		c.runOnClient(mc -> {
			MainScreen s = (MainScreen) mc.gui.screen();
			toTop(s, ((List<Rows.Row>) peek(MainScreen.class, "rows", s)).stream().filter(r -> r instanceof Rows.Tiles).skip(row).findFirst().orElseThrow());
		});
		c.waitTicks(20);
		double[] at = c.computeOnClient(mc -> {
			int n = 0;
			for (Rows.Row r : (List<Rows.Row>) peek(MainScreen.class, "rows", mc.gui.screen())) {
				if (!(r instanceof Rows.Tiles) || n++ != row) continue;
				int x = (int) peek(Rows.Row.class, "x", r);
				int w = (int) peek(Rows.Row.class, "w", r);
				int columns = (w + 2) / 77;
				double scale = mc.getWindow().getGuiScale();
				return new double[]{(x + (w - columns * 77 + 6) / 2 + tile % columns * 77 + 20) * scale, ((int) peek(Rows.Row.class, "y", r) + 24 + tile / columns * 61) * scale};
			}
			return null;
		});
		c.getInput().setCursorPos(at[0], at[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(button);
		c.waitTicks(4);
	}

	/** Logs in at a pretend Spotify, and follows and steers what plays there. */
	private void ownKey(HttpServer server) {
		String me = "http://127.0.0.1:" + server.getAddress().getPort();
		String key = "0123456789abcdef0123456789abcdef";
		String[] challenge = {""};
		boolean[] playing = {true};
		int[] song = {1};
		List<String> wrong = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
		server.createContext("/authorize", x -> {
			Map<String, String> q = form(x.getRequestURI().getRawQuery());
			if (!key.equals(q.get("client_id")) || !"code".equals(q.get("response_type")) || !"S256".equals(q.get("code_challenge_method"))) wrong.add("authorize " + q);
			challenge[0] = q.get("code_challenge");
			x.getResponseHeaders().add("Location", q.get("redirect_uri") + "?code=yes&state=" + q.get("state"));
			x.sendResponseHeaders(302, -1);
			x.close();
		});
		server.createContext("/api/token", x -> {
			Map<String, String> q = form(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			boolean first = "authorization_code".equals(q.get("grant_type"));
			boolean ok = key.equals(q.get("client_id")) && (first ? "yes".equals(q.get("code")) && challenge[0].equals(hash(q.get("code_verifier"))) : "again-1".equals(q.get("refresh_token")));
			if (!ok) wrong.add("token " + q.get("grant_type"));
			// The first one is old right away, so the mod has to ask for the next.
			answer(x, ok ? 200 : 400, ok ? new Gson().toJson(Map.of("access_token", first ? "one" : "two", "expires_in", first ? 60 : 3600, "refresh_token", first ? "again-1" : "again-2"))
				: "{\"error\":\"invalid_grant\"}");
		});
		server.createContext("/cover.png", x -> {
			FakePlayer art = new FakePlayer();
			byte[] file = art.cover(new Player.Source(App.SPOTIFY, false));
			x.sendResponseHeaders(200, file.length);
			x.getResponseBody().write(file);
			x.close();
		});
		server.createContext("/v1/me/player", x -> {
			if (!"Bearer two".equals(x.getRequestHeaders().getFirst("Authorization"))) {
				wrong.add("a question with the wrong token");
				answer(x, 401, "{}");
				return;
			}
			switch (x.getRequestMethod() + x.getRequestURI().getPath()) {
				case "GET/v1/me/player" -> answer(x, 200, """
					{"is_playing":%s,"progress_ms":61000,"item":{"name":"Phone Song %d","duration_ms":180000,"artists":[{"name":"Far"},{"name":"Away"}],
					"album":{"name":"Elsewhere","images":[{"url":"%s/cover.png","width":640,"height":640},{"url":"%s/none.png","width":64,"height":64}]}}}""".formatted(playing[0], song[0], me, me));
				case "PUT/v1/me/player/pause", "PUT/v1/me/player/play" -> {
					playing[0] = x.getRequestURI().getPath().endsWith("play");
					x.sendResponseHeaders(204, -1);
					x.close();
				}
				case "POST/v1/me/player/next" -> {
					song[0]++;
					x.sendResponseHeaders(204, -1);
					x.close();
				}
				default -> answer(x, 404, "{}");
			}
		});
		c.runOnClient(mc -> {
			Hud.setOn("music", true);
			Music.useWeb(me, url -> java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.ALWAYS).build()
				.sendAsync(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).build(), java.net.http.HttpResponse.BodyHandlers.ofString()));
			SpotifyKey.id("too short");
			SpotifyKey.connect();
			check(!SpotifyKey.busy() && !SpotifyKey.message().isEmpty(), "a wrong key is noticed");
			SpotifyKey.id(key);
			SpotifyKey.connect();
		});
		checkClient("logging in works, " + wrong, SpotifyKey::on);
		checkClient("the song on the phone shows up", () -> Music.view().song().title().equals("Phone Song 1") && Music.view().song().artist().equals("Far, Away"));
		checkClient("with its time", () -> Math.abs(Music.view().at(System.currentTimeMillis()) - 61_000) < 6000);
		checkClient("and its cover", () -> Music.art() != null);
		c.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		checkClient("the key pauses the phone", () -> !playing[0] && !Music.view().beat().playing());
		c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		checkClient("the key skips on the phone", () -> Music.view().song().title().equals("Phone Song 2"));
		shot("music-web");
		check(wrong.isEmpty(), "Spotify gets the right questions: " + wrong);
		c.runOnClient(mc -> Config.get().music.show = Config.Music.SHOW_PLAYING);
		c.waitTicks(120);
		check(!c.computeOnClient(mc -> Hud.find("music").active()), "it hides after a pause");
		c.runOnClient(mc -> Config.get().music.show = Config.Music.SHOW_ALWAYS);
		c.runOnClient(mc -> {
			mc.options.guiScale().set(1);
			mc.resizeGui();
		});
		c.setScreen(() -> new MainScreen(null, "Spotify"));
		c.waitTicks(10);
		scrollTo("YOUR OWN SPOTIFY KEY");
		shot("page-connected");
		c.runOnClient(mc -> {
			SpotifyKey.disconnect();
			((MainScreen) mc.gui.screen()).refresh();
		});
		c.waitTicks(10);
		scrollTo("YOUR OWN SPOTIFY KEY");
		shot("page-key-steps");
		c.setScreen(() -> null);
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		c.runOnClient(mc -> SpotifyKey.id(""));
		check(c.computeOnClient(mc -> !SpotifyKey.on()), "another key ends the login");
		c.runOnClient(mc -> Hud.setOn("music", false));
	}

	private static Map<String, String> form(String s) {
		Map<String, String> out = new java.util.HashMap<>();
		for (String pair : s.split("&")) out.put(pair.substring(0, pair.indexOf('=')), java.net.URLDecoder.decode(pair.substring(pair.indexOf('=') + 1), StandardCharsets.UTF_8));
		return out;
	}

	private static String hash(String s) {
		try {
			return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void answer(com.sun.net.httpserver.HttpExchange x, int status, String json) throws IOException {
		byte[] b = json.getBytes(StandardCharsets.UTF_8);
		x.sendResponseHeaders(status, b.length);
		x.getResponseBody().write(b);
		x.close();
	}

	/** Whether the lyrics server still answers the way it did. */
	private void realLyrics() {
		for (String[] song : new String[][]{{"Bohemian Rhapsody - Remastered 2011", "Queen", "A Night At The Opera (2011 Remaster)", "354320"},
			{"Under Pressure - Remastered 2011", "Queen, David Bowie", "Hot Space (2011 Remaster)", "248440"},
			// The way YouTube Music names a song and a video.
			{"Bohemian Rhapsody", "Queen", "", "355000"}, {"Rick Astley - Never Gonna Give You Up (Official Video) (4K Remaster)", "RickAstleyVEVO", "", "213000"}}) {
			c.runOnClient(mc -> {
				Hud.setOn("music", true);
				Music.use(new Player() {
					@Override
					public Now now(Source from) {
						return new Now(song[0], song[1], song[2], true, 70_000, 1, Long.parseLong(song[3]));
					}

					@Override
					public byte[] cover(Source from) {
						return null;
					}

					@Override
					public boolean press(Button b, Source from) {
						return true;
					}
				}, "https://lrclib.net");
			});
			checkClient("a real song", () -> Music.view().song().title().equals(song[0]));
			for (int i = 0; i < 20 && c.computeOnClient(mc -> Music.view().lyrics().state() == Lyrics.State.LOADING); i++) c.waitTicks(20);
			Lyrics l = c.computeOnClient(mc -> Music.view().lyrics());
			System.out.println("Real lyrics: " + song[0] + " " + l.state() + ", lines: " + l.lines().size());
			check(l.state() == Lyrics.State.READY, "real lyrics for " + song[0]);
		}
		c.runOnClient(mc -> Hud.setOn("music", false));
	}

	private void loadoutSwap() {
		c.runOnClient(mc -> {
			Config.get().swapKey = "key.keyboard.r";
			Config.get().ping = 50;
		});
		swapBothWays("loadouts with their first name", 1, 3, java.util.Map.of());
		swapBothWays("renamed loadouts", 1, 3, java.util.Map.of(1, "§6Mining", 3, "§d§lDiana ✿"));
		swapBothWays("one renamed loadout", 2, 4, java.util.Map.of(4, "§bLocked in"));
		swapBothWays("names that look like another loadout", 2, 3, java.util.Map.of(1, "§aLoadout 3", 3, "§aLoadout 1"));

		// Loadout 5 is empty and 8 is locked: nothing happens, whatever the others are called.
		for (int other : new int[] {5, 8}) {
			FakeSkyblock.equipped = 1;
			swap(1, other);
			check(FakeSkyblock.equipped == 1, "loadout " + other + " can't be equipped, was " + FakeSkyblock.equipped);
		}
		FakeSkyblock.loadoutNames = java.util.Map.of();
		c.runOnClient(mc -> Config.get().setB = 3);
	}

	private void swapBothWays(String what, int a, int b, java.util.Map<Integer, String> names) {
		FakeSkyblock.loadoutNames = names;
		FakeSkyblock.equipped = a;
		swap(a, b);
		check(FakeSkyblock.equipped == b, what + ": the key equips loadout " + b + ", was " + FakeSkyblock.equipped);
		check(c.computeOnClient(mc -> mc.gui.screen() == null && mc.player.containerMenu == mc.player.inventoryMenu), what + ": the menu is closed again");
		swap(a, b);
		check(FakeSkyblock.equipped == a, what + ": a second press swaps back, was " + FakeSkyblock.equipped);
	}

	private void swap(int a, int b) {
		c.runOnClient(mc -> {
			Config.get().setA = a;
			Config.get().setB = b;
			dev.skymochi.swap.SwapHandler.start(mc);
		});
		c.waitFor(mc -> !dev.skymochi.swap.SwapHandler.isActive(), 100);
		settle();
	}

	private void slayer() throws ReflectiveOperationException {
		tab("Area: The End", "Profile: Mango", " Magic Find: ✯212", " Pet Growth: 74", "Pet:", " [Lvl 100] Enderman");
		sidebar("§7Late Winter 1st", " §7⏣ §dVoid Sepulture", "Purse: §61,000,000", "§fSlayer Quest", "§5Voidgloom Seraph IV", "§7(§e10§7/§c22 Kills)");
		checkClient("SkyBlock is detected", Sky::onSkyblock);
		checkClient("the purse is read", () -> Sky.purse() == 1_000_000);
		checkClient("a slayer quest is a slayer session", () -> SessionEngine.activity() == Activity.SLAYER);
		chat("  §a§lSLAYER QUEST STARTED!");
		c.waitTicks(5);
		sidebar("§7Late Winter 1st", " §7⏣ §dVoid Sepulture", "Purse: §6952,000", "§fSlayer Quest", "§5Voidgloom Seraph IV", "§7(§e12§7/§c22 Kills)");
		c.waitTicks(60);
		checkClient("the discount on the quest is seen", () -> SessionEngine.session(Activity.SLAYER).costs == 48_000 && Math.abs(SlayerTracker.discount() - 0.04) < 1e-9);
		sidebar("§7Late Winter 1st", " §7⏣ §dVoid Sepulture", "Purse: §61,002,000", "§fSlayer Quest", "§5Voidgloom Seraph IV", "§eSlay the boss!");
		c.waitTicks(40);
		actionBar("§c5,000/5,000❤     §3+207.5 Combat (5,183,244/0)     §b500/500✎");
		chat("  §a§lSLAYER QUEST COMPLETE!");
		chat("§b§lCRAZY RARE DROP! §r§7(§r§5Judgement Core§r§7) §b(+212% §b✯ Magic Find)");
		checkClient("the boss is counted", () -> SessionEngine.session(Activity.SLAYER).kills == 1);
		checkClient("the drop resets its counter", () -> DropTracker.counter("JUDGEMENT_CORE").kills == 0 && DropTracker.counter("JUDGEMENT_CORE").dropped == 1);
		checkClient("magic find is read", () -> DropTracker.magicFind() == 212);
		tab("Area: The End", "Profile: Mango", " Magic Find: ✯250", " Pet Growth: 74", "Pet:", " [Lvl 100] Enderman");
		checkClient("magic find follows the tab list", () -> DropTracker.magicFind() == 250);
		checkClient("spawn and kill are timed", () -> SlayerTracker.spawnSeconds() > 1 && SlayerTracker.killSeconds() > 1);
		checkClient("mob coins count for this boss only", () -> SlayerTracker.otherLoot(SlayerData.find("Voidgloom Seraph", 4)) == 50_000
			&& SlayerTracker.otherLoot(SlayerData.find("Sven Packmaster", 4)) == 0);
		chat("  §d§lRNG Meter §f- §d12,000 Stored XP");
		chat("  §a§lSLAYER QUEST STARTED!");
		c.waitTicks(60);
		chat("  §c§lSLAYER QUEST FAILED!");
		chat("  §a§lSLAYER QUEST STARTED!");
		c.waitTicks(60);
		chat("  §a§lSLAYER QUEST COMPLETE!");
		chat("  §d§lRNG Meter §f- §d12,625 Stored XP");
		checkClient("a failed quest is paid for too", () -> SlayerTracker.questsPerBoss(SlayerData.find("Voidgloom Seraph", 4)) == 1.5);
		checkClient("bonus slayer XP is learned", () -> SlayerTracker.meterXp(SlayerData.find("Voidgloom Seraph", 4)) == 625);
		checkClient("combat xp is counted", () -> Skills.perHour("Combat") > 0);
		c.runOnClient(mc -> {
			for (int i = 0; i < 400; i++) SessionEngine.tick(mc);
			Config.Goal g = new Config.Goal();
			g.id = "HYPERION";
			g.name = "Hyperion";
			Config.get().goals.list.add(g);
		});
		shot("hud-slayer");
		rngMeter();
	}

	/** Every item on a meter shows what you earn with it, in the game's own menu and in ours. */
	private void rngMeter() {
		open("Voidgloom Seraph RNG Meter", FakeSkyblock.item(Items.STICK, "§5Judgement Core", "§7Odds: §d§lRNGesus Incarnate §7(§b0.06%§7)", "§7Slayer XP: §d12,000§5/§d666.7k"),
			FakeSkyblock.item(Items.PAPER, "§5Void Conqueror Enderman Skin", "§7Odds: §d§lRNGesus §7(§b0.1%§7)", "§7Slayer XP: §d12,000§5/§d250k"));
		checkClient("the meter knows your speed", () -> RngMeters.open().equals("Voidgloom Seraph") && MeterProfit.of(RngMeters.open()).runsPerHour() > 0);
		shot("rng-menu-slayer");
		close();
		checkClient("a closed meter is not open", () -> RngMeters.open().isEmpty());
		open("Experimentation Table RNG Meter", FakeSkyblock.item(Items.PLAYER_HEAD, "§6Recombobulator 3000", "§7Odds: §9Rare §7(§b1%§7)", "§7Experimental XP: §d20,105§5/§d150,000"));
		shot("rng-menu-experiments");
		close();
		c.runOnClient(mc -> {
			Hud.setOn("rng", true);
			Hud.setOn("armor", true);
			// Next to the session panel instead of behind it.
			Hud.find("armor").pos().x = 0.5F;
			Hud.find("rng").pos().x = 0.99F;
			Config.get().rng.item.put("Voidgloom Seraph", "best");
		});
		command("scoreboard objectives add hp dummy \"HP\"");
		command("scoreboard objectives setdisplay below_name hp");
		command("scoreboard players set @a hp 5000");
		c.waitTicks(10);
		shot("hud-rng-and-armor");
		c.setScreen(() -> new MainScreen(null, "Slayers"));
		shot("page-slayers-profit");
		clickRow("RNG meter item", 30);
		shot("rng-dropdown");
		c.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		c.setScreen(() -> new MainScreen(null, "Player Model"));
		shot("page-model-with-score");
		c.setScreen(() -> null);
		command("scoreboard objectives remove hp");
		c.runOnClient(mc -> {
			Hud.setOn("rng", false);
			Hud.setOn("armor", false);
			Hud.find("armor").reset();
			Hud.find("rng").reset();
			Config.get().rng.item.clear();
		});
	}

	private void dungeon() throws ReflectiveOperationException {
		tab("Dungeon: Catacombs");
		sidebar("§7Late Winter 1st", " §7⏣ §cThe Catacombs §7(M7)", "Purse: §61,050,000");
		checkClient("a dungeon session starts", () -> SessionEngine.activity() == Activity.DUNGEON);
		checkClient("the floor is read", () -> DungeonTracker.floor().equals("M7"));
		open("(1/2) Catacombs (M7) RNG Meter", FakeSkyblock.item(Items.STICK, "§6Necron's Handle", "§7Odds: §d§lRNGesus Incarnate §7(§b0.12%§7)", "§7Dungeon Score: §d12,000§5/§d500k"),
			FakeSkyblock.item(Items.PLAYER_HEAD, "§6Recombobulator 3000", "§7Odds: §9Rare §7(§b12%§7)"));
		c.runOnClient(mc -> check(!RngMeters.get("Catacombs M7").complete(), "one page of two is not a full scan"));
		close();
		open("(2/2) Catacombs (M7) RNG Meter", FakeSkyblock.item(Items.PAPER, "§5Wither Shield", "§7Odds: §5Crazy Rare §7(§b1%§7)"));
		close();
		checkClient("both pages are read", () -> RngMeters.get("Catacombs M7").complete() && RngMeters.get("Catacombs M7").items.size() == 3);
		checkClient("odds become coins", () -> DungeonTracker.profitPerRun("M7") > 1_000_000);
		open("Master Catacombs - Floor VII", FakeSkyblock.item(Items.PLAYER_HEAD, "§5Obsidian", "§7Contents", "§6Recombobulator 3000", "§dWither Essence §8x12", "", "§7Cost",
				"§61,000,000 Coins", "", "§eClick to open!"), FakeSkyblock.item(Items.PLAYER_HEAD, "§8Bedrock", "§7Contents", "§6Necron's Handle", "", "§7Cost", "§62,000,000 Coins"),
			FakeSkyblock.item(Items.PLAYER_HEAD, "§fWood", "§7Contents", "§dWither Essence §8x5", "", "§7Cost", "§aFREE"));
		checkClient("chests are listed best first", () -> DungeonTracker.shown().size() == 3 && DungeonTracker.shown().getFirst().name.equals("Bedrock")
			&& Math.abs(DungeonTracker.shown().get(0).profit() - 898e6 * 1) < 20e6);
		shot("chest-profit");
		close();
		ItemStack loot = FakeSkyblock.item(Items.PLAYER_HEAD, "§6Recombobulator 3000");
		open("Obsidian", loot, FakeSkyblock.item(Items.CHEST, "§aOpen Reward Chest", "§7Cost", "§61,000,000 Coins", "§9Dungeon Chest Key"),
			FakeSkyblock.item(Items.FEATHER, "§aReroll Chest", "§7Reroll with a Kismet Feather"));
		c.runOnClient(mc -> DungeonTracker.onClick("Reroll Chest"));
		open("Obsidian", loot, FakeSkyblock.item(Items.CHEST, "§aOpen Reward Chest", "§7Cost", "§61,000,000 Coins", "§9Dungeon Chest Key"),
			FakeSkyblock.item(Items.FEATHER, "§aReroll Chest", "§aYou already rerolled a chest!"));
		checkClient("a Kismet is counted", () -> SessionEngine.session(Activity.DUNGEON).kismets == 1);
		c.runOnClient(mc -> DungeonTracker.onClick("Open Reward Chest"));
		checkClient("a chest key is counted", () -> SessionEngine.session(Activity.DUNGEON).keys == 1);
		close();
		chat("§aYou set your §cCatacombs (M7) §aRNG Meter §ato drop §5Implosion§a!");
		checkClient("the selected item is read from chat", () -> RngMeters.dungeon("M7").selected.equals("Implosion"));
		double before = c.computeOnClient(mc -> RngMeters.dungeon("M7").stored);
		chat("                Team Score: 305 (S+)");
		checkClient("the score fills the meter", () -> RngMeters.dungeon("M7").stored == before + 305);
	}

	private void mineshaft() throws ReflectiveOperationException {
		tab("Area: Mineshaft", " Mining Speed: ⸕2,431", "Frozen Corpses:", " Lapis: LOOTED", " Umber: NOT LOOTED", " Vanguard: NOT LOOTED");
		sidebar("§712/22/26 §8m12A JASP_C", " §7⏣ §bGlacite Mineshafts", "Purse: §61,050,000", "§fCold: §b-52❄");
		checkClient("the shaft is recognised", () -> Mineshafts.inside() && Mineshafts.type().label().equals("Jasper Crystal shaft"));
		checkClient("it is worth it", () -> Mineshafts.verdict().worth());
		checkClient("the campfire plan follows the opened corpse", () -> Mineshafts.plan().equals(List.of(50)));
		checkClient("cold is read", () -> Sky.cold() == 52);
		c.waitTicks(10);
		check(!c.computeOnClient(mc -> AlertHud.showing()).isEmpty(), "an alert is on screen");
		shot("hud-mineshaft");
	}

	private void miningTicks() throws ReflectiveOperationException {
		sidebar("§712/22/26 §8m12A JASP_C", " §7⏣ §bGlacite Mineshafts", "Purse: §61,050,000");
		command("execute at @p positioned ~ ~1.6 ~ run setblock ^ ^ ^2 minecraft:magenta_stained_glass");
		checkClient("the block is recognised", () -> MiningSpeed.current() == MiningBlock.JASPER);
		checkClient("speed comes from the tab list", () -> MiningSpeed.live() && MiningSpeed.on(MiningBlock.JASPER) == 2431);
		c.runOnClient(mc -> AlertHud.clear());
		shot("hud-mining-ticks");
		tab("Area: The End", " Mining Speed: ⸕2,431");
		checkClient("the mining panel stays away on other islands", () -> !Sky.onMiningIsland() && !Hud.find("mining").active());
		tab("Area: Mineshaft", " Mining Speed: ⸕2,431");
		command("execute at @p positioned ~ ~1.6 ~ run setblock ^ ^ ^2 minecraft:air");
	}

	private void nucleus() throws ReflectiveOperationException {
		tab("Area: Crystal Hollows", " Mining Speed: ⸕2,431");
		sidebar("§712/22/26 §8m12A", " §7⏣ §5Jungle", "Purse: §61,050,000");
		c.runOnClient(mc -> Nucleus.importRoute((int) mc.player.getX() + 6 + " " + (int) mc.player.getY() + " " + (int) mc.player.getZ() + " Automaton 1\n"
			+ ((int) mc.player.getX() + 20) + " " + (int) mc.player.getY() + " " + ((int) mc.player.getZ() + 6) + " Automaton 2"));
		c.runOnClient(mc -> mc.player.setYRot(-90));
		check(c.computeOnClient(mc -> Nucleus.route().size()) == 2, "the route is imported");
		shot("hud-nucleus");
		open("Crystal Nucleus RNG Meter", FakeSkyblock.item(Items.PLAYER_HEAD, "§6Recombobulator 3000", "§7Odds: §9Rare §7(§8§m1%§r §71.4%)", "§d§l§m    §f§l§m      §r §d32,000§5/§d320k", "§a§lSELECTED"),
			FakeSkyblock.item(Items.STICK, "§5Jaderald", "§7Odds: §5Rare §7(§b2%§7)", "§7Nucleus XP: §d32,000§5/§d100k"));
		checkClient("the nucleus meter is read", () -> RngMeters.get("Crystal Nucleus").selected.equals("Recombobulator 3000")
			&& RngMeters.get("Crystal Nucleus").items.get("Recombobulator 3000").required == 320_000);
		shot("rng-menu-nucleus");
		close();
		c.runOnClient(mc -> Nucleus.clearCustom());
	}

	private void bal() {
		command("execute at @p run summon armor_stand ~3 ~ ~ {CustomName:\"§e﴾ §c§lBal §a143§f/§a200§c❤ §e﴿\",CustomNameVisible:1b,Invulnerable:1b}");
		settle();
		checkClient("Bal is seen", () -> dev.skymochi.mining.Bal.near() && dev.skymochi.mining.Bal.health() == 143);
		shot("hud-bal");
		command("kill @e[type=armor_stand]");
	}

	private void safari() throws ReflectiveOperationException {
		tab("Area: Safari", "Profile: Mango");
		sidebar("§712/22/26 §8m12A", " §7⏣ §aCavern", "Purse: §61,050,000");
		hold(FakeSkyblock.skyblock(Items.HEART_OF_THE_SEA, "§aCritter Capsule", "CRITTER_CAPSULE", t -> {
		}).copyWithCount(10));
		command("execute at @p run summon armor_stand ^ ^ ^4 {CustomName:\"§5Gemzie\",CustomNameVisible:1b,NoGravity:1b}");
		settle();
		checkClient("the critter in front is found", () -> Safari.target() != null && Safari.target().name().equals("Gemzie"));
		checkClient("capsules are counted", () -> Safari.capsules() == 10);
		hold(FakeSkyblock.skyblock(Items.HEART_OF_THE_SEA, "§aCritter Capsule", "CRITTER_CAPSULE", t -> {
		}).copyWithCount(9));
		c.waitTicks(200);
		checkClient("a lost capsule is a failed try", () -> Safari.log().failed("Gemzie") == 1);
		shot("hud-safari-try");
		c.runOnClient(mc -> {
			for (int i = 0; i < 3; i++) Safari.log().thrown("Gemzie", false, System.currentTimeMillis() - 20_000);
		});
		c.waitTicks(4);
		checkClient("the fifth hit is guaranteed", () -> Safari.target().rarity().chance(Safari.log().failed("Gemzie")) == 1);
		shot("hud-safari");
		chat("§a§lCAPTURE! §7You caught a §5Gemzie §7and gained §b2x Gemzie Shard§7!");
		checkClient("the catch is on the list", () -> Safari.log().count("Gemzie") == 1 && Safari.totals().get("Gemzie") == 1);
		checkClient("the shards are worth money", () -> SessionEngine.session(Activity.SAFARI).profit(Prices::sell) > 1_000_000);
		shot("hud-safari-caught");
		command("kill @e[type=armor_stand]");
		hold(ItemStack.EMPTY);
	}

	private void fishing() throws ReflectiveOperationException {
		tab("Area: Crimson Isle");
		sidebar("§712/22/26 §8m12A", " §7⏣ §cBlazing Volcano", "Purse: §61,050,000");
		chat("§6§lTROPHY FISH! §bYou caught a §9Volcanic Stonefish §6§lGOLD§b!");
		checkClient("the trophy is logged", () -> TrophyLog.count("Volcanic Stonefish", 2) == 1);
		checkClient("a fishing session starts", () -> SessionEngine.activity() == Activity.FISHING);
		c.runOnClient(mc -> field(TrophyLog.class, "lastHook").set(null, System.currentTimeMillis()));
		c.runOnClient(mc -> field(TrophyLog.class, "fishingSince").set(null, System.currentTimeMillis() - 9 * 60_000));
		shot("hud-fishing");
	}

	private void pets() throws ReflectiveOperationException {
		tab("Area: Catacombs", " Pet Growth: 74", "Pet:", " [Lvl 100] Golden Dragon");
		sidebar("§712/22/26 §8m12A", " §7⏣ §cThe Catacombs §7(M7)", "Purse: §61,050,000");
		chat("§cAutopet §eequipped your §7[Lvl 100] §6Golden Dragon§e! §a§lVIEW RULE");
		checkClient("the rule is learned", () -> PetWatch.expected(Activity.DUNGEON).equals(List.of("Golden Dragon")) && !PetWatch.wrong());
		tab("Area: Catacombs", " Pet Growth: 74", "Pet:", " [Lvl 100] Rabbit");
		checkClient("another pet is wrong", PetWatch::wrong);
		c.runOnClient(mc -> AlertHud.clear());
		// The warning waits a few real seconds, and test ticks can run faster than that.
		c.waitFor(mc -> AlertHud.showing().contains("Wrong pet"), 2000);
		c.runOnClient(mc -> Hud.setOn("pet", true));
		shot("hud-pet");
		checkClient("growth comes from the tab list", () -> PetWatch.growth("Combat") == 74);
	}

	private void zoom() {
		hold(FakeSkyblock.skyblock(Items.DIAMOND_SHOVEL, "§5Aspect of the Void", "ASPECT_OF_THE_VOID", t -> t.putInt("ethermerge", 1)));
		c.waitTicks(10);
		checkClient("no zoom while standing", () -> !Zoom.active());
		c.getInput().holdKey(o -> o.keyShift);
		c.waitTicks(20);
		checkClient("sneaking zooms in", () -> Zoom.active() && Math.abs(Zoom.factor() - 3) < 0.05);
		checkClient("the mouse is slowed", () -> Math.abs(Zoom.mouse(3) - 1) < 0.05);
		shot("zoom");
		c.getInput().releaseKey(o -> o.keyShift);
		c.waitTicks(20);
		checkClient("letting go zooms out", () -> !Zoom.active());
		hold(FakeSkyblock.skyblock(Items.DIAMOND_SHOVEL, "§5Aspect of the Void", "ASPECT_OF_THE_VOID", t -> {
		}));
		c.getInput().holdKey(o -> o.keyShift);
		c.waitTicks(20);
		checkClient("without Etherwarp there is no zoom", () -> !Zoom.active());
		c.getInput().releaseKey(o -> o.keyShift);
	}

	/** The held item stays on the screen when you look at yourself. */
	private void thirdPerson() {
		hold(FakeSkyblock.skyblock(Items.DIAMOND_SWORD, "§dHeroic Aspect of the End", "ASPECT_OF_THE_END", t -> {
		}));
		c.waitTicks(20);
		for (CameraType type : CameraType.values()) {
			c.runOnClient(mc -> mc.options.setCameraType(type));
			c.waitTicks(5);
			shot("camera-" + type.name().toLowerCase(Locale.ROOT).replace('_', '-'));
		}
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			Config.get().heldItemInThirdPerson = false;
		});
		c.waitTicks(5);
		shot("camera-switched-off");
		c.runOnClient(mc -> Config.get().heldItemInThirdPerson = true);
		hold(ItemStack.EMPTY);
		c.waitTicks(20);
		shot("camera-empty-hand");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private void heldItem() {
		hold(FakeSkyblock.skyblock(Items.DIAMOND_SWORD, "§dHeroic Aspect of the End", "ASPECT_OF_THE_END", t -> {
		}));
		c.waitTicks(20);
		c.runOnClient(mc -> {
			Config.HeldPose p = Config.get().held.hand;
			p.size = 60;
			p.x = -20;
			p.y = 15;
			p.yaw = 40;
			p.roll = 30;
		});
		everyCamera("held-changed");
		c.runOnClient(mc -> {
			Config.Held held = Config.get().held;
			held.sameInHand = false;
			held.body.size = 250;
			held.body.pitch = 60;
			held.body.y = 10;
		});
		everyCamera("held-body");
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND_SWORD)));
		settle();
		c.runOnClient(mc -> Config.get().held.sameInHand = true);
		c.waitTicks(20);
		everyCamera("held-both");
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY));
		settle();

		c.runOnClient(mc -> Config.get().held = new Config.Held());
		check(swingTicks() == 6, "a normal swing");
		c.runOnClient(mc -> Config.get().held.swingSpeed = 50);
		check(swingTicks() == 12, "a slow swing");
		c.runOnClient(mc -> Config.get().held.swingSpeed = 100);
		command("effect give @a minecraft:haste 60 2 true");
		settle();
		check(swingTicks() == 3, "Haste makes it faster");
		c.runOnClient(mc -> Config.get().held.ignoreHaste = true);
		check(swingTicks() == 6, "Haste can be ignored");
		command("effect clear @a");
		settle();
		check(swings(), "it swings");
		c.runOnClient(mc -> Config.get().held.noBowSwing = true);
		check(swings(), "a sword still swings");
		hold(FakeSkyblock.item(Items.BOW, "§dHasty Terminator", "§7Damage: §c+310", "§6Shortbow: Instantly shoots!"));
		check(!swings(), "a shortbow does not");
		c.runOnClient(mc -> {
			Config.get().held.noBowSwing = false;
			Config.get().held.noSwing = true;
		});
		check(!swings(), "nothing swings");

		c.waitTicks(20);
		c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(4));
		c.waitTicks(3);
		check(c.computeOnClient(mc -> (float) peek(ItemInHandRenderer.class, "mainHandHeight", mc.gameRenderer.itemInHandRenderer)) < 1, "switching is animated");
		c.runOnClient(mc -> {
			Config.get().held.noSwitch = true;
			mc.player.getInventory().setSelectedSlot(0);
		});
		c.waitTicks(1);
		check(c.computeOnClient(mc -> (float) peek(ItemInHandRenderer.class, "mainHandHeight", mc.gameRenderer.itemInHandRenderer)) == 1, "or not");

		c.runOnClient(mc -> Config.get().held = new Config.Held());
		c.setScreen(() -> new MainScreen(null, "Held Item"));
		c.waitTicks(10);
		shot("held-page");
		slide("Size", 90, "held-sliding");
		check(c.computeOnClient(mc -> Config.get().held.hand.size) < 100, "the slider changes the size");
		slide("Roll", 80, "held-sliding-roll");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		slide("Tilt (pitch)", 80, "held-sliding-f5");
		clickRow("Same size and rotation in your hand", 20);
		check(!c.computeOnClient(mc -> Config.get().held.sameInHand), "the hand can have its own");
		shot("held-page-f5");
		clickRow("Put everything on this page back", 30);
		c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		c.waitTicks(4);
		check(c.computeOnClient(mc -> Config.get().held.hand.size == 100 && Config.get().held.hand.roll == 0 && Config.get().held.sameInHand), "everything goes back");
		c.setScreen(() -> null);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/**
	 * Settings a player had in 2.8.0: a ready-made hand, and a look for all swords that was never changed.
	 * The sword then looked like nothing was set, in every view.
	 */
	private void heldFromFile() {
		// A sword that looks like a block, because you hardly see a real one from behind.
		hold(c.computeOnClient(mc -> FakeSkyblock.item(Items.DIAMOND_BLOCK, "§dHeroic Hyperion", "§7Damage: §c+260", "", "§d§lMYTHIC DUNGEON SWORD")));
		c.runOnClient(mc -> {
			JsonObject o = Config.GSON.toJsonTree(Config.get()).getAsJsonObject();
			o.addProperty("version", 23);
			o.add("held", JsonParser.parseString("""
				{"on":true,"hand":{"size":45,"x":8,"y":-8},"body":{"size":100},"sameInHand":false,"empty":{"size":60},"swingFollowsSize":true,
				"looks":[{"on":true,"by":1,"key":"SWORD","name":"Swords","pose":{"size":100}}]}"""));
			Config.write(Config.dir().resolve("config.json"), o);
			Config.load();
			// The one in the corner would hide whether the one in the hand changes.
			Config.get().heldItemInThirdPerson = false;
		});
		// The name of the item fades away first.
		c.waitTicks(60);
		for (CameraType type : CameraType.values()) {
			c.runOnClient(mc -> {
				mc.options.setCameraType(type);
				mc.gui.hud.getChat().clearMessages(true);
			});
			c.waitTicks(5);
			String name = "held-file-" + type.name().toLowerCase(Locale.ROOT).replace('_', '-');
			Path mine = c.takeScreenshot(name);
			c.runOnClient(mc -> Config.get().held.on = false);
			c.waitTicks(3);
			Path game = c.takeScreenshot(name + "-game");
			c.waitTicks(3);
			int noise = different(game, c.takeScreenshot(name + "-game-again"), type);
			c.runOnClient(mc -> Config.get().held.on = true);
			int change = different(mine, game, type);
			System.out.println(type + " changes " + change + " pixels, by itself " + noise);
			check(change > 100 + noise, "the settings from 2.8.0 work in " + type);
		}
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.setScreen(() -> new MainScreen(null, "Held Item"));
		c.waitTicks(10);
		c.runOnClient(mc -> Config.get().held.looks.getFirst().pose.roll = 40);
		scrollTo("WHICH ITEMS");
		shot("held-file-page");
		slide("Size", 30, "held-file-sliding");
		check(c.computeOnClient(mc -> Config.get().held.hand.size) > 100, "the slider is for every item");
		c.setScreen(() -> null);
		c.runOnClient(mc -> {
			Config.get().held = new Config.Held();
			Config.get().heldItemInThirdPerson = true;
		});
	}

	/** How many pixels differ around the item. */
	private static int different(Path a, Path b, CameraType type) {
		try {
			BufferedImage one = ImageIO.read(a.toFile());
			BufferedImage two = ImageIO.read(b.toFile());
			int w = one.getWidth();
			int h = one.getHeight();
			boolean first = type == CameraType.FIRST_PERSON;
			int n = 0;
			for (int y = h / 4; y < h * 4 / 5; y++) {
				for (int x = w * (first ? 55 : 40) / 100; x < w * (first ? 87 : 60) / 100; x++) {
					int p = one.getRGB(x, y);
					int q = two.getRGB(x, y);
					int d = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
					if (d > 60) n++;
				}
			}
			return n;
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private void everyCamera(String name) {
		for (CameraType type : CameraType.values()) {
			c.runOnClient(mc -> mc.options.setCameraType(type));
			c.waitTicks(5);
			shot(name + "-" + type.name().toLowerCase(Locale.ROOT).replace('_', '-'));
		}
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Takes a picture with the mouse still down on a slider. */
	private void slide(String label, int fromRight, String picture) {
		clickRow(label, 240);
		double[] at = c.computeOnClient(mc -> {
			for (Rows.Row row : (List<Rows.Row>) peek(MainScreen.class, "rows", mc.gui.screen())) {
				if (!label.equals(peek(Rows.Row.class, "label", row))) continue;
				int scale = mc.getWindow().getGuiScale();
				return new double[]{((int) peek(Rows.Row.class, "x", row) + (int) peek(Rows.Row.class, "w", row) - fromRight) * (double) scale,
					((int) peek(Rows.Row.class, "y", row) + row.height() / 2.0 - 2) * scale};
			}
			return null;
		});
		c.getInput().setCursorPos(at[0], at[1]);
		c.waitTicks(2);
		c.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		shot(picture);
		c.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		c.waitTicks(4);
	}

	private int swingTicks() {
		return c.computeOnClient(mc -> {
			try {
				java.lang.reflect.Method m = LivingEntity.class.getDeclaredMethod("getCurrentSwingDuration");
				m.setAccessible(true);
				return (int) m.invoke(mc.player);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private boolean swings() {
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(3);
		boolean moved = c.computeOnClient(mc -> mc.player.getAttackAnim(1) > 0);
		c.waitTicks(20);
		return moved;
	}

	// ---- hands, sizes, camera and overlays ----

	private static Shape shape(Entity e) {
		EntityRenderState s = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(e, 1);
		Shape own = ((Shape.Shaped) s).skymochi$shape();
		return own == null ? new Shape(1, 1, 1, 1, false, false, 0, 0, 0) : own;
	}

	private static Entity find(String name) {
		for (Entity e : net.minecraft.client.Minecraft.getInstance().level.entitiesForRendering()) {
			if (e.getName().getString().contains(name)) return e;
		}
		throw new NullPointerException("no " + name);
	}

	/** Swings and takes a picture halfway. */
	private void swinging(String name) {
		c.waitTicks(20);
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(3);
		c.takeScreenshot(name);
	}

	private static float swingAt() {
		return net.minecraft.client.Minecraft.getInstance().player.getAttackAnim(1);
	}

	private void hands() {
		hold(FakeSkyblock.skyblock(Items.DIAMOND_SWORD, "§dHeroic Aspect of the End", "ASPECT_OF_THE_END", t -> {
		}));
		c.waitTicks(20);
		for (String look : HandLooks.READY) {
			c.runOnClient(mc -> mc.getConnection().sendCommand("skymochi hand " + look));
			c.waitTicks(10);
			check(c.computeOnClient(mc -> HandLooks.same(HandLooks.find(look))), "the command picks the hand " + look);
			shot("hand-" + look.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-"));
		}
		c.runOnClient(mc -> {
			while (Undo.back()) {
			}
			Config.get().held = new Config.Held();
			Config.get().held.hand.size = 40;
			Config.get().held.on = false;
		});
		c.waitTicks(5);
		shot("hand-switched-off");

		// A look for just this sword, and one for all bows.
		c.runOnClient(mc -> {
			Config.Held h = Config.get().held = new Config.Held();
			for (int i = 0; i < 2; i++) {
				Config.ItemLook l = new Config.ItemLook();
				l.by = i == 0 ? Config.ItemLook.ITEM : Config.ItemLook.KIND;
				l.key = i == 0 ? "ASPECT_OF_THE_END" : "BOW";
				l.pose.size = i == 0 ? 40 : 220;
				h.looks.add(l);
			}
		});
		c.waitTicks(5);
		shot("hand-own-look");
		hold(FakeSkyblock.item(Items.BOW, "§dHasty Terminator", "§7Damage: §c+310", "§6Shortbow: Instantly shoots!", "", "§d§lMYTHIC DUNGEON BOW"));
		c.waitTicks(15);
		shot("hand-own-look-bow");

		// Swings.
		hold(new ItemStack(Items.DIAMOND_SWORD));
		c.runOnClient(mc -> Config.get().held = new Config.Held());
		swinging("swing-normal");
		c.runOnClient(mc -> Config.get().held.swingStrength = 30);
		swinging("swing-weak");
		c.runOnClient(mc -> {
			Config.get().held.swingStrength = 100;
			Config.get().held.swingStyle = Config.Held.SWING_STAB;
		});
		swinging("swing-stab");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		swinging("swing-stab-f5");
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			Config.get().held.swingStyle = Config.Held.SWING_OWN;
		});
		again();
		blocking();
		view();
	}

	/** Clicks a second time while a swing of 12 ticks is still in its first half. */
	private float secondClick(int again) {
		c.runOnClient(mc -> {
			Config.get().held.swingSpeed = 50;
			Config.get().held.swingAgain = again;
		});
		c.waitTicks(30);
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(4);
		float before = c.computeOnClient(mc -> swingAt());
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(1);
		return c.computeOnClient(mc -> swingAt()) - before;
	}

	private void again() {
		check(secondClick(Config.Held.AGAIN_NORMAL) > 0, "the game lets the first half of a swing finish");
		check(secondClick(Config.Held.AGAIN_RESTART) < 0, "a swing can start over");
		c.runOnClient(mc -> Config.get().held.swingAgain = Config.Held.AGAIN_FINISH);
		c.waitTicks(30);
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(9);
		float late = c.computeOnClient(mc -> swingAt());
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(1);
		check(c.computeOnClient(mc -> swingAt()) > late, "a swing can finish first");
		c.runOnClient(mc -> Config.get().held.swingAgain = Config.Held.AGAIN_HOLD);
		c.waitTicks(30);
		for (int i = 0; i < 15; i++) {
			c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
			c.waitTicks(1);
		}
		float low = c.computeOnClient(mc -> swingAt());
		check(low > 0.1F && low < 0.6F, "a swing waits at the bottom, but was at " + low);
		c.waitTicks(30);
		check(c.computeOnClient(mc -> swingAt()) == 0, "and ends after the last click");
		c.runOnClient(mc -> Config.get().held = new Config.Held());
	}

	private void blocking() {
		hold(FakeSkyblock.item(Items.IRON_SWORD, "§6Heroic Hyperion", "§7Damage: §c+260", "", "§6§lLEGENDARY DUNGEON SWORD"));
		c.waitTicks(15);
		c.getInput().holdKey(o -> o.keyUse);
		c.waitTicks(5);
		check(!c.computeOnClient(mc -> Blocking.now(mc.player)), "no blocking unless you want it");
		shot("block-off");
		c.runOnClient(mc -> Config.get().held.block = true);
		c.waitTicks(3);
		check(c.computeOnClient(mc -> Blocking.now(mc.player)), "a sword blocks");
		shot("block-on");
		c.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
		c.waitTicks(3);
		c.takeScreenshot("block-swing");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		shot("block-f5");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		hold(new ItemStack(Items.STICK));
		check(!c.computeOnClient(mc -> Blocking.now(mc.player)), "a stick does not block");
		c.getInput().releaseKey(o -> o.keyUse);
		c.waitTicks(3);
		c.runOnClient(mc -> Config.get().held = new Config.Held());
	}

	private void view() {
		hold(new ItemStack(Items.DIAMOND_SWORD));
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD)));
		settle();
		c.runOnClient(mc -> Config.get().held.fov = 110);
		c.waitTicks(15);
		shot("hand-fov");
		c.runOnClient(mc -> {
			Config.get().held.fov = 70;
			Config.get().held.hideOff = true;
		});
		shot("hand-no-off");
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY));
		hold(ItemStack.EMPTY);
		c.runOnClient(mc -> {
			Config.get().held.empty.size = 60;
			Config.get().held.empty.roll = 20;
		});
		c.waitTicks(15);
		shot("hand-empty-small");
		c.runOnClient(mc -> Config.get().held.hideEmpty = true);
		shot("hand-empty-hidden");
		c.runOnClient(mc -> Config.get().held = new Config.Held());
	}

	private void wear(EquipmentSlot slot, ItemStack stack) {
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setItemSlot(slot, stack));
		settle();
	}

	private void overlays() {
		c.runOnClient(mc -> mc.player.snapTo(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0));
		wear(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
		shot("pumpkin");
		c.runOnClient(mc -> Config.get().view.pumpkin = 25);
		shot("pumpkin-less");
		wear(EquipmentSlot.HEAD, ItemStack.EMPTY);

		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().setRemainingFireTicks(2000));
		settle();
		shot("fire");
		c.runOnClient(mc -> {
			Config.get().view.fire = 50;
			Config.get().view.fireHeight = 40;
		});
		shot("fire-less");
		c.runOnClient(mc -> Config.get().view.fire = 0);
		shot("fire-none");
		world.getServer().runOnServer(x -> x.getPlayerList().getPlayers().getFirst().clearFire());
		settle();

		command("execute at @p run fill ~-1 ~ ~-1 ~1 ~3 ~1 minecraft:water");
		settle();
		shot("water");
		c.runOnClient(mc -> Config.get().view.water = 0);
		shot("water-none");
		command("execute at @p run fill ~-3 ~ ~-3 ~3 ~4 ~3 minecraft:air");
		settle();

		hold(new ItemStack(Items.SPYGLASS));
		c.getInput().holdKey(o -> o.keyUse);
		shot("spyglass");
		c.runOnClient(mc -> Config.get().view.spyglass = 30);
		shot("spyglass-less");
		c.getInput().releaseKey(o -> o.keyUse);
		hold(ItemStack.EMPTY);

		c.runOnClient(mc -> mc.gameRenderer.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING)));
		c.waitTicks(15);
		c.takeScreenshot("totem");
		c.waitTicks(40);
		c.runOnClient(mc -> {
			Config.get().view.totemSize = 40;
			Config.get().view.totemHeight = 25;
			mc.gameRenderer.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING));
		});
		c.waitTicks(15);
		c.takeScreenshot("totem-small");
		c.waitTicks(30);
		c.runOnClient(mc -> Config.get().view = new View());
	}

	/** Someone in front of you, as the server would have sent them. */
	private void stand(UUID id, String name, int number, double side) {
		c.runOnClient(mc -> {
			GameProfile profile = new GameProfile(id, name);
			try {
				((Map<UUID, PlayerInfo>) field(ClientPacketListener.class, "playerInfoMap").get(mc.getConnection())).put(id, new PlayerInfo(profile, false));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			RemotePlayer p = new RemotePlayer(mc.level, profile);
			p.setId(number);
			p.snapTo(mc.player.getX() + side, mc.player.getY(), mc.player.getZ() + 6, 180, 0);
			p.setYBodyRot(180);
			p.setYHeadRot(180);
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			mc.level.addEntity(p);
		});
	}

	private void pretend(Limits.Place place) {
		c.runOnClient(mc -> poke(Limits.class, "pretend", null, place));
		c.waitTicks(3);
	}

	private void others() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		c.runOnClient(mc -> {
			Config.get().sizes = new Sizes();
			mc.player.snapTo(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0);
		});
		stand(UUID.fromString("11111111-2222-4333-8444-777777777777"), "Buddy", 91_000, -2);
		stand(UUID.fromString("11111111-2222-2333-8444-888888888888"), "Banker", 91_001, 0);
		String at = "execute at @p rotated 0 0 run summon minecraft:";
		command(at + "husk ~2 ~ ~6 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		command(at + "armor_stand ~2 ~2.05 ~6 {Invisible:1b,Marker:1b,NoGravity:1b,CustomNameVisible:1b,CustomName:\"[Lv55] Zealot 13k/13k❤\"}");
		command(at + "pig ~4 ~ ~6 {NoAI:1b,Silent:1b,HasVisualFire:1b,Rotation:[180f,0f]}");
		command(at + "item ~-0.7 ~ ~3 {Item:{id:\"minecraft:diamond\",count:40},PickupDelay:32767,Age:-32768}");
		command(at + "item ~0.7 ~ ~3 {Item:{id:\"minecraft:stone\",count:1},PickupDelay:32767,Age:-32768}");
		settle();
		c.waitTicks(20);
		shot("others-normal");
		check(c.computeOnClient(mc -> shape(find("Zealot")).height() == 1), "everyone starts with a normal size");

		c.runOnClient(mc -> {
			Sizes s = Config.get().sizes;
			s.of(Sizes.Group.PLAYERS).height = s.of(Sizes.Group.PLAYERS).width = 50;
			s.of(Sizes.Group.NPCS).height = 130;
			s.of(Sizes.Group.MONSTERS).height = s.of(Sizes.Group.MONSTERS).width = 200;
			s.of(Sizes.Group.MONSTERS).name = 200;
			s.of(Sizes.Group.ANIMALS).height = s.of(Sizes.Group.ANIMALS).width = 160;
			s.of(Sizes.Group.DROPS).height = s.of(Sizes.Group.DROPS).width = 200;
		});
		c.waitTicks(30);
		checkClient("players, NPCs and mobs each have a size", () -> shape(find("Buddy")).height() == 0.5F && shape(find("Banker")).height() == 1.3F && shape(find("Husk")).height() == 2);
		checkClient("a floating name goes up with its mob", () -> Math.abs(shape(find("Zealot")).lift() - find("Husk").getBbHeight()) < 0.2 && shape(find("Zealot")).name() == 2);
		check(c.computeOnClient(mc -> find("Husk").getBbHeight() < 2.1F), "the hitbox stays");
		shot("others-sized");
		c.runOnClient(mc -> Config.get().sizes.flat = true);
		shot("others-flat-items");
		c.runOnClient(mc -> mc.player.setXRot(40));
		shot("others-flat-items-close");
		c.runOnClient(mc -> mc.player.setXRot(0));

		names();
		rules();
		hiding();
		limits();
		cameraDistance();
		c.runOnClient(mc -> {
			mc.level.removeEntity(91_000, Entity.RemovalReason.DISCARDED);
			mc.level.removeEntity(91_001, Entity.RemovalReason.DISCARDED);
			((Map<UUID, PlayerInfo>) peek(ClientPacketListener.class, "playerInfoMap", mc.getConnection())).values().removeIf(p -> List.of("Buddy", "Banker").contains(p.getProfile().name()));
			Config.get().sizes = new Sizes();
			Config.get().view = new View();
		});
		command("kill @e[type=!player]");
		settle();
	}

	private void names() {
		c.runOnClient(mc -> {
			Sizes s = Config.get().sizes = new Sizes();
			s.names.background = Sizes.Names.OWN;
			s.names.color = 0x8040A0FF;
			s.names.shadow = true;
			s.of(Sizes.Group.PLAYERS).name = 180;
		});
		shot("names-look");
		c.runOnClient(mc -> {
			Config.get().sizes.names.background = Sizes.Names.NORMAL;
			Config.get().sizes.names.throughWalls = false;
		});
		command("execute at @p rotated 0 0 run fill ~-3 ~ ~5 ~-1 ~4 ~5 minecraft:stone");
		settle();
		shot("names-behind-wall-hidden");
		c.runOnClient(mc -> Config.get().sizes.names.throughWalls = true);
		shot("names-behind-wall");
		command("execute at @p rotated 0 0 run fill ~-3 ~ ~5 ~-1 ~4 ~5 minecraft:air");
		c.runOnClient(mc -> {
			Config.get().sizes.names.readable = true;
			Config.get().sizes.names.readableFrom = 3;
			Config.get().sizes.names.own = true;
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		settle();
		shot("names-own-and-readable");
		c.runOnClient(mc -> {
			Config.get().sizes.names.distance = 4;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
		});
		shot("names-too-far");
		c.runOnClient(mc -> Config.get().sizes = new Sizes());
	}

	private void rules() {
		c.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, find("Husk").getEyePosition()));
		c.waitTicks(3);
		check(c.computeOnClient(mc -> {
			Sizes.Rule r = Aim.rule(Aim.at(mc));
			return r.by == Sizes.Rule.NAME && r.who.equals("Zealot");
		}), "a rule for the mob you look at");
		c.runOnClient(mc -> {
			Sizes.Rule zealot = Aim.rule(Aim.at(mc));
			zealot.size.height = zealot.size.width = 150;
			zealot.glow = true;
			Rules.add(zealot);
			Sizes.Rule husk = new Sizes.Rule(Sizes.Rule.KIND, "minecraft:husk");
			husk.size.height = 30;
			Rules.add(husk);
			Sizes.Rule buddy = new Sizes.Rule(Sizes.Rule.PLAYER, "buddy");
			buddy.size.height = 70;
			buddy.size.held = 250;
			Rules.add(buddy);
			mc.player.snapTo(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0);
		});
		c.waitTicks(5);
		checkClient("a name counts more than a kind", () -> shape(find("Husk")).height() == 1.5F && shape(find("Husk")).glow() != 0);
		checkClient("one player has a size of their own", () -> shape(find("Buddy")).height() == 0.7F && shape(find("Banker")).height() == 1);
		shot("rules");
	}

	private void hiding() {
		c.runOnClient(mc -> {
			Config.get().sizes = new Sizes();
			WorldCommands.hidePlayers();
		});
		c.waitTicks(3);
		check(c.computeOnClient(mc -> Shapes.hidden(find("Buddy")) && !Shapes.hidden(find("Banker")) && !Shapes.hidden(find("Husk"))), "only players are hidden");
		shot("hidden");
		chat("§9Party §8> §b[MVP§c+§b] Buddy§f: hello");
		check(c.computeOnClient(mc -> !Shapes.hidden(find("Buddy"))), "your party stays");
		chat("§eYou left the party.");
		check(c.computeOnClient(mc -> Shapes.hidden(find("Buddy"))), "until you leave it");
		c.runOnClient(mc -> Config.get().sizes.hiding.ghost = true);
		shot("hidden-see-through");
		c.runOnClient(mc -> {
			Config.get().sizes.hiding.who = Sizes.Hiding.CLOSE;
			Config.get().sizes.hiding.radius = 4;
		});
		c.waitTicks(3);
		check(c.computeOnClient(mc -> !shape(find("Buddy")).ghost()), "not from further away");
		c.runOnClient(mc -> {
			WorldCommands.hidePlayers();
			Config.get().sizes = new Sizes();
		});
	}

	private void limits() {
		c.runOnClient(mc -> {
			Sizes s = Config.get().sizes;
			s.of(Sizes.Group.PLAYERS).height = 200;
			s.of(Sizes.Group.PLAYERS).width = 50;
			s.of(Sizes.Group.MONSTERS).height = 200;
			s.hiding.who = Sizes.Hiding.EVERYONE;
			s.rules.add(new Sizes.Rule(Sizes.Rule.NAME, "Zealot"));
			s.rules.getFirst().glow = true;
			s.rules.getFirst().size.height = 200;
			Config.get().view.distance = 90;
		});
		pretend(Limits.Place.MINIGAME);
		check(c.computeOnClient(mc -> shape(find("Buddy")).height() == 1 && shape(find("Buddy")).width() == 1 && !Shapes.hidden(find("Buddy"))
			&& shape(find("Husk")).height() == 1 && shape(find("Husk")).glow() == 0), "minigames leave everyone alone");
		pretend(Limits.Place.DUNGEON);
		check(c.computeOnClient(mc -> shape(find("Buddy")).height() == 1 && shape(find("Buddy")).width() == 0.5F && shape(find("Husk")).height() == 1), "in Dungeons players only get smaller");
		pretend(Limits.Place.SKYBLOCK);
		check(c.computeOnClient(mc -> shape(find("Husk")).height() == 2 && shape(find("Husk")).glow() != 0), "SkyBlock allows more");
		check(Math.abs(cameraAway() - 4) < 0.3, "the camera stays within 4 blocks on Hypixel, but was at " + cameraAway());
		pretend(null);
		c.runOnClient(mc -> Config.get().sizes = new Sizes());
	}

	private double cameraAway() {
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(40);
		double d = c.computeOnClient(mc -> mc.gameRenderer.mainCamera().position().distanceTo(mc.player.getEyePosition()));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(3);
		return d;
	}

	private void cameraDistance() {
		check(Math.abs(cameraAway() - 9) < 0.5, "the camera goes further away, but was at " + cameraAway());
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			Config.get().view.crosshair = View.CROSSHAIR_BEHIND;
		});
		c.waitTicks(20);
		shot("camera-far");
		c.runOnClient(mc -> Config.get().view.skipFront = true);
		c.getInput().pressKey(o -> o.keyTogglePerspective);
		c.waitTicks(3);
		check(c.computeOnClient(mc -> mc.options.getCameraType() == CameraType.FIRST_PERSON), "F5 can skip the view from the front");
	}

	private void worldPages() {
		c.runOnClient(mc -> {
			Config.get().sizes = new Sizes();
			Config.get().view = new View();
		});
		c.setScreen(() -> new MainScreen(null, "Sizes"));
		c.waitTicks(10);
		slide("Monsters", 30, "world-sizes-sliding");
		check(c.computeOnClient(mc -> Config.get().sizes.of(Sizes.Group.MONSTERS).height > 100 && !Config.get().sizes.of(Sizes.Group.MONSTERS).normal()), "a slider changes a size");
		shot("world-sizes");

		c.setScreen(() -> new MainScreen(null, "Rules"));
		c.waitTicks(10);
		clickRow("A player", 40);
		c.getInput().typeChars("Notch");
		c.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		c.waitTicks(5);
		check(c.computeOnClient(mc -> Config.get().sizes.rules.size() == 1 && Config.get().sizes.rules.getFirst().who.equals("Notch")), "a rule for a player");
		clickRow("Everyone in your party", 30);
		clickRow("Outline", 20);
		shot("world-rules");
		scrollTo("MY PARTY");
		shot("world-rules-party");
		c.setScreen(() -> new MainScreen(null, "Name Tags"));
		shot("world-names");
		c.runOnClient(mc -> Config.get().sizes.hiding.who = Sizes.Hiding.CLOSE);
		c.setScreen(() -> new MainScreen(null, "Hide Players"));
		shot("world-hide");
		c.setScreen(() -> new MainScreen(null, "Screen Effects"));
		shot("world-screen");

		// A code there and back.
		c.setScreen(() -> null);
		c.runOnClient(mc -> mc.getConnection().sendCommand("skymochi share"));
		c.waitTicks(10);
		String code = c.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
		check(code.startsWith("SM1:"), "the code is on the clipboard");
		c.runOnClient(mc -> {
			while (Undo.back()) {
			}
			Config.get().sizes = new Sizes();
			mc.getConnection().sendCommand("skymochi paste");
		});
		c.waitTicks(15);
		shot("world-share");
		check(c.computeOnClient(mc -> Config.get().sizes.rules.isEmpty()), "nothing changes by itself");
		clickRow("Try it", 20);
		check(c.computeOnClient(mc -> Config.get().sizes.rules.size() == 2 && Config.get().sizes.hiding.who == Sizes.Hiding.CLOSE), "trying a code");
		shot("world-share-trying");
		clickRow("Try it", 20);
		check(c.computeOnClient(mc -> Config.get().sizes.rules.isEmpty() && Config.get().sizes.of(Sizes.Group.MONSTERS).normal()), "and back");
		clickRow("Use it", 20);
		check(c.computeOnClient(mc -> Config.get().sizes.rules.size() == 2 && Undo.next().equals("the code")), "using a code");
		clickRow("Go back to before the code", 20);
		check(c.computeOnClient(mc -> Config.get().sizes.rules.isEmpty()), "undoing it");

		hold(FakeSkyblock.skyblock(Items.DIAMOND_SWORD, "§dHeroic Aspect of the End", "ASPECT_OF_THE_END", t -> {
		}));
		c.setScreen(() -> new MainScreen(null, "Held Item"));
		c.waitTicks(10);
		clickRow("Own look for this item", 20);
		check(c.computeOnClient(mc -> Config.get().held.looks.size() == 1 && Config.get().held.looks.getFirst().key.equals("ASPECT_OF_THE_END")), "a look for the item in your hand");
		scrollTo("WHICH ITEMS");
		shot("held-page-own-look");
		slide("Size", 90, "held-page-own-size");
		check(c.computeOnClient(mc -> Config.get().held.looks.getFirst().pose.size < 100 && Config.get().held.hand.size == 100), "the sliders are for that look");
		c.setScreen(() -> new MainScreen(null, "Camera"));
		c.waitTicks(10);
		scrollTo("F5");
		shot("camera-page");
		c.setScreen(() -> null);
		c.runOnClient(mc -> {
			Config.get().held = new Config.Held();
			Config.get().sizes = new Sizes();
			Config.get().view = new View();
		});
	}

	private static Outfit outfit(java.util.function.Consumer<Outfit> change) {
		Outfit o = new Outfit();
		change.accept(o);
		return o;
	}

	private void cosmetics() throws ReflectiveOperationException {
		command("time set noon");
		hold(ItemStack.EMPTY);
		UUID buddy = UUID.fromString("11111111-2222-4333-8444-555555555555");
		UUID shy = UUID.fromString("11111111-2222-4333-8444-666666666666");
		Outfit big = outfit(o -> {
			o.cape = "black_hole";
			o.name = "Biggest Fan";
			o.nameColors = List.of(0xFF7AA8, 0x7AD7FF);
			o.wings = "Butterfly";
			o.wingsColor = 0x3FA2FF;
			o.hat = "Crown";
			o.head = 150;
		});
		Outfit small = outfit(o -> {
			o.cape = "mochi";
			o.height = 60;
			o.hat = "Bunny Ears";
			o.hatColor = 0xF7F0EC;
		});
		byte[] list = new Gson().toJson(Map.of("players", Map.of(buddy.toString(), big, shy.toString(), small))).getBytes(StandardCharsets.UTF_8);
		HttpServer server;
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		server.createContext("/outfits", x -> {
			x.sendResponseHeaders(200, list.length);
			x.getResponseBody().write(list);
			x.close();
		});
		server.start();
		c.runOnClient(mc -> {
			Config.get().cosmetics.server = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
			Sharing.refresh();
		});
		c.waitTicks(40);
		checkClient("looks of others come from the server", () -> Sharing.players() == 2);
		server.stop(0);
		c.runOnClient(mc -> {
			poke(net.minecraft.client.gui.Hud.class, "isHidden", mc.gui.hud, true);
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			Config.get().cosmetics.share = false;
			Outfit own = Config.get().cosmetics.own;
			own.cape = "portal";
			own.name = "Mochi King";
			Names.PRESETS.getFirst().apply(own);
			own.letterColors = List.of(-1, -1, 0xFFFFFF);
			own.badge = "★";
			try {
				Map<UUID, PlayerInfo> known = (Map<UUID, PlayerInfo>) field(ClientPacketListener.class, "playerInfoMap").get(mc.getConnection());
				int i = 0;
				for (UUID id : List.of(buddy, shy)) {
					GameProfile profile = new GameProfile(id, i == 0 ? "Buddy" : "Shy");
					known.put(id, new PlayerInfo(profile, false));
					RemotePlayer p = new RemotePlayer(mc.level, profile);
					p.setId(90_000 + i);
					double side = i == 0 ? -2.2 : 2.2;
					p.snapTo(mc.player.getX() + side, mc.player.getY(), mc.player.getZ() + 0.5, 0, 0);
					p.setYBodyRot(0);
					p.setYHeadRot(0);
					mc.level.addEntity(p);
					i++;
				}
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			mc.player.snapTo(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0);
			mc.player.setYBodyRot(0);
		});
		c.waitTicks(50);
		shot("cape-portal");
		for (String cape : List.of("wasbever", "gateway", "void_tunnel", "lava", "hologram")) {
			c.runOnClient(mc -> Config.get().cosmetics.own.cape = cape);
			c.waitTicks(20);
			shot("cape-" + cape);
		}
		c.runOnClient(mc -> mc.player.setYRot(35));
		c.getInput().holdKey(o -> o.keyUp);
		c.getInput().holdKey(o -> o.keySprint);
		c.waitTicks(16);
		c.takeScreenshot("cape-running");
		c.getInput().pressKey(o -> o.keyJump);
		c.waitTicks(7);
		c.takeScreenshot("cape-jumping");
		c.getInput().releaseKey(o -> o.keyUp);
		c.getInput().releaseKey(o -> o.keySprint);
		c.waitTicks(30);
		c.getInput().holdKey(o -> o.keyShift);
		c.waitTicks(30);
		shot("cape-sneaking");
		c.getInput().releaseKey(o -> o.keyShift);
		c.runOnClient(mc -> {
			poke(net.minecraft.client.gui.Hud.class, "isHidden", mc.gui.hud, false);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
		});
		String real = c.computeOnClient(mc -> mc.getUser().getName());
		chat("§b[MVP§c+§b] " + real + "§f: hello");
		chat("§9Party §8> §a[VIP] Buddy§f: hey " + real);
		chat("Shylock and buddy are not players");
		c.waitTicks(4);
		List<String> lines = c.computeOnClient(mc -> {
			try {
				List<GuiMessage> all = (List<GuiMessage>) field(ChatComponent.class, "allMessages").get(mc.gui.hud.getChat());
				return all.stream().limit(3).map(m -> m.content().getString()).toList();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		check(lines.get(2).contains("★ Mochi King") && !lines.get(2).contains(real), "your own name changes in chat: " + lines.get(2));
		check(lines.get(1).contains("Biggest Fan") && lines.get(1).contains("Mochi King"), "names of others change in chat: " + lines.get(1));
		check(lines.get(0).equals("Shylock and buddy are not players"), "other words stay the same: " + lines.get(0));
		shot("chat-names");
		c.runOnClient(mc -> {
			Outfit own = Config.get().cosmetics.own;
			own.hat = "Wizard Hat";
			own.hatColor = 0x4B3AA8;
			own.wings = "Dragon";
			own.wingsColor = 0x8E2BD9;
		});
		for (String page : List.of("Capes", "Name", "Player Model", "Sharing")) {
			c.setScreen(() -> new MainScreen(null, page));
			c.waitTicks(60);
			shot("tab-" + page.toLowerCase(Locale.ROOT).replace(' ', '-'));
		}
		// Every hat and every pair of wings once, next to each other.
		c.runOnClient(mc -> Config.get().cosmetics.own.cape = "");
		c.setScreen(() -> new MainScreen(null, "Player Model"));
		c.waitTicks(10);
		int size = c.computeOnClient(mc -> mc.getWindow().getGuiScale());
		check(size > 0, "the menu has a scale");
		for (int i = 1; i < Extras.HATS.size(); i++) {
			String hat = Extras.HATS.get(i);
			String wings = Extras.WINGS.get(i % Extras.WINGS.size());
			boolean front = i > 6;
			c.runOnClient(mc -> {
				Outfit own = Config.get().cosmetics.own;
				own.hat = hat;
				own.hatColor = Extras.hatColor(hat);
				own.wings = wings;
				own.wingsColor = Extras.wingsColor(wings);
				poke(PAGE, "turn", null, front ? 25F : 155F);
			});
			c.waitTicks(4);
			c.takeScreenshot("wear-" + hat.toLowerCase(Locale.ROOT).replace(' ', '-'));
		}
		c.setScreen(() -> null);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (int height : List.of(50, 100, 150)) {
			c.runOnClient(mc -> {
				Config.get().cosmetics.own = outfit(o -> {
					o.cape = "sky";
					o.upsideDown = true;
					o.height = height;
				});
			});
			c.waitTicks(20);
			c.takeScreenshot("flipped-" + height);
		}
		c.runOnClient(mc -> Config.get().cosmetics.own = outfit(o -> {
			o.cape = "sky";
			o.height = 150;
			o.width = 60;
			o.head = 60;
		}));
		c.waitTicks(20);
		c.takeScreenshot("tall");
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			Config.get().cosmetics.own = new Outfit();
			Config.get().cosmetics.server = "";
			mc.level.removeEntity(90_000, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			mc.level.removeEntity(90_001, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
		});
	}

	private void tabs() throws ReflectiveOperationException {
		hold(FakeSkyblock.skyblock(Items.GOLDEN_HELMET, "§6Hot Crimson Helmet", "HOT_CRIMSON_HELMET", t -> t.putInt("upgrade_level", 3)));
		c.runOnClient(mc -> Config.get().pets.xpPerHour.put("Combat", 1_500_000));
		for (Tab t : c.computeOnClient(mc -> Tabs.all())) {
			c.setScreen(() -> new MainScreen(null, t.name));
			shot("tab-" + t.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "-"));
			// Scroll through the whole page, so every row is drawn once.
			int w = c.computeOnClient(mc -> mc.getWindow().getScreenWidth());
			int h = c.computeOnClient(mc -> mc.getWindow().getScreenHeight());
			c.getInput().setCursorPos(w * 0.6, h * 0.5);
			for (int i = 0; i < 4; i++) {
				c.getInput().scroll(-9);
				c.waitTicks(6);
				if (i < 3 && Boolean.getBoolean("skymochi.test.pages")) shot("tab-" + t.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "-") + "-" + (i + 2));
			}
		}
		for (HudWidget x : c.computeOnClient(mc -> Hud.all())) c.runOnClient(mc -> Hud.setOn(x.id, true));
		c.setScreen(() -> new HudEditScreen(null));
		shot("hud-editor");
		c.runOnClient(mc -> mc.gui.setScreen(null));
	}

	private void click(double x, double y) {
		c.getInput().setCursorPos(x, y);
		c.waitTicks(2);
		c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		c.waitTicks(4);
	}

	private static Object peek(Class<?> type, String name, Object of) {
		try {
			return field(type, name).get(of);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void poke(Class<?> type, String name, Object of, Object value) {
		try {
			field(type, name).set(of, value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Clicks the control of a row, scrolling to it first. */
	/** Where the rows start, which is lower on pages that keep something in view above them. */
	private static int headH(MainScreen s) {
		int head = Math.min(((List<Tab>) peek(MainScreen.class, "tabs", s)).get((int) peek(MainScreen.class, "tab", s)).head(), (int) peek(MainScreen.class, "ph", s) / 3);
		return head == 0 ? 38 : 44 + head;
	}

	/** Puts a row at the top. */
	private void scrollTo(String label) {
		c.runOnClient(mc -> {
			MainScreen s = (MainScreen) mc.gui.screen();
			for (Rows.Row row : (List<Rows.Row>) peek(MainScreen.class, "rows", s)) {
				if (label.equals(peek(Rows.Row.class, "label", row))) toTop(s, row);
			}
		});
		c.waitTicks(20);
	}

	private static void toTop(MainScreen s, Rows.Row row) {
		poke(MainScreen.class, "scrollTarget", s, (int) peek(Rows.Row.class, "y", row) - (int) peek(MainScreen.class, "py", s) - headH(s) + (float) peek(MainScreen.class, "scroll", s));
	}

	private void clickRow(String label, int fromRight) {
		double[] at = c.computeOnClient(mc -> {
			MainScreen s = (MainScreen) mc.gui.screen();
			for (Rows.Row row : (List<Rows.Row>) peek(MainScreen.class, "rows", s)) {
				if (!label.equals(peek(Rows.Row.class, "label", row))) continue;
				float top = (int) peek(Rows.Row.class, "y", row) - (int) peek(MainScreen.class, "py", s) - headH(s) + (float) peek(MainScreen.class, "scroll", s);
				poke(MainScreen.class, "scrollTarget", s, Math.max(0, top - 60));
				return new double[]{0};
			}
			return null;
		});
		if (at == null) {
			check(false, "there is a row " + label);
			return;
		}
		c.waitTicks(20);
		at = c.computeOnClient(mc -> {
			for (Rows.Row row : (List<Rows.Row>) peek(MainScreen.class, "rows", mc.gui.screen())) {
				if (!label.equals(peek(Rows.Row.class, "label", row))) continue;
				int scale = mc.getWindow().getGuiScale();
				return new double[]{((int) peek(Rows.Row.class, "x", row) + (int) peek(Rows.Row.class, "w", row) - fromRight) * (double) scale,
					((int) peek(Rows.Row.class, "y", row) + row.height() / 2.0 - 2) * scale};
			}
			return null;
		});
		click(at[0], at[1]);
	}

	private void dropdowns() {
		c.setScreen(() -> new MainScreen(null, "Dungeons"));
		c.waitTicks(10);
		clickRow("Floor", 30);
		shot("dropdown");
		c.getInput().typeChars("m5");
		c.waitTicks(4);
		shot("dropdown-search");
		c.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		c.waitTicks(4);
		check(c.computeOnClient(mc -> Config.get().dungeons.floor).equals("M5"), "typing in a dropdown picks a floor");
		c.runOnClient(mc -> Config.get().dungeons.floor = "");
		c.setScreen(() -> new MainScreen(null, "Pets"));
		c.waitTicks(10);
		clickRow("Pet", 30);
		c.getInput().typeChars("golden drag");
		c.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		c.waitTicks(4);
		check(c.computeOnClient(mc -> Config.get().pets.plan).equals("GOLDEN_DRAGON"), "a pet is picked by typing");
		shot("pet-calculator");
	}

	private void clicks() {
		c.setScreen(() -> new MainScreen(null, "Goals"));
		c.waitTicks(10);
		clickRow("Search an item", 40);
		c.getInput().typeChars("hyperi");
		c.waitTicks(8);
		shot("goal-search");
		click(600, 298);
		check(c.computeOnClient(mc -> Config.get().goals.list).stream().anyMatch(g -> g.id.equals("HYPERION")), "clicking a search result adds a goal");
		shot("goal-added");
		c.setScreen(() -> new MainScreen(null, "Appearance"));
		c.waitTicks(10);
		int before = c.computeOnClient(mc -> Theme.look().gradientTop);
		clickRow("Gradient top", 95);
		c.waitTicks(4);
		clickRow("Gradient top", 200);
		shot("color-picker");
		check(c.computeOnClient(mc -> Theme.look().gradientTop) != before, "the color picker changes the color");
		c.runOnClient(mc -> Theme.applyPreset("Mochi"));
		c.setScreen(() -> new MainScreen(null, "Crimson Gear"));
		c.waitTicks(10);
		clickRow("Item in your hand", 25);
		check(c.computeOnClient(mc -> Config.get().crimson.fromTier == 1 && Config.get().crimson.fromStars == 3), "the held helmet is read");
	}

	private void search() {
		c.setScreen(() -> new MainScreen(null, "Home"));
		c.waitTicks(10);
		c.getInput().typeChars("magic find");
		c.waitTicks(10);
		shot("search");
		List<String> found = c.computeOnClient(mc -> labels());
		check(found.contains("Count Magic Find") && !found.contains("Swap key"), "typing searches the settings: " + found);
		boolean before = c.computeOnClient(mc -> Config.get().slayer.countMagicFind);
		clickRow("Count Magic Find", 20);
		check(c.computeOnClient(mc -> Config.get().slayer.countMagicFind) != before, "a found setting works right there");
		// The arrow behind the name brings it back.
		double[] at = c.computeOnClient(mc -> {
			for (Rows.Row row : (List<Rows.Row>) peek(MainScreen.class, "rows", mc.gui.screen())) {
				if (!"Count Magic Find".equals(peek(Rows.Row.class, "label", row))) continue;
				double scale = mc.getWindow().getGuiScale();
				return new double[]{((int) peek(Rows.Row.class, "x", row) + 15 + Theme.width("Count Magic Find")) * scale, ((int) peek(Rows.Row.class, "y", row) + 10) * scale};
			}
			return null;
		});
		c.getInput().setCursorPos(at[0], at[1]);
		c.waitTicks(4);
		shot("search-changed");
		click(at[0], at[1]);
		check(c.computeOnClient(mc -> Config.get().slayer.countMagicFind) == before, "the arrow puts a setting back to normal");
		c.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		c.waitTicks(4);
		check(c.computeOnClient(mc -> mc.gui.screen() instanceof MainScreen), "Esc first clears the search");
		c.setScreen(() -> new MainScreen(null, "Pets"));
		c.waitTicks(10);
		check(!c.computeOnClient(mc -> labels()).contains("Taming level"), "advanced settings start folded");
		clickRow("PET GROWTH", 60);
		check(c.computeOnClient(mc -> labels()).contains("Taming level"), "a heading unfolds");
		shot("unfolded");
		clickRow("PET GROWTH", 60);
	}

	private static List<String> labels() {
		return ((List<Rows.Row>) peek(MainScreen.class, "rows", net.minecraft.client.Minecraft.getInstance().gui.screen())).stream().map(r -> (String) peek(Rows.Row.class, "label", r)).toList();
	}

	private void ownCape() {
		java.nio.file.Path file = c.takeScreenshot("cape-source");
		c.setScreen(() -> new MainScreen(null, "Capes"));
		c.waitTicks(4);
		c.runOnClient(mc -> ((MainScreen) mc.gui.screen()).onFilesDrop(List.of(file)));
		c.waitTicks(30);
		shot("own-cape");
		Outfit own = c.computeOnClient(mc -> Config.get().cosmetics.own.copy());
		check(own.cape.equals("picture") && own.picture.length() == 64, "a dropped picture becomes your cape");
		c.runOnClient(mc -> Config.get().cosmetics.own = new Outfit());
		c.setScreen(() -> new MainScreen(null, "Name"));
		c.waitTicks(10);
		clickRow("Colors", 200);
		check(c.computeOnClient(mc -> Config.get().cosmetics.own.nameColors.size()) <= 1, "colors start empty");
		c.runOnClient(mc -> {
			Names.PRESETS.getFirst().apply(Config.get().cosmetics.own);
			((MainScreen) mc.gui.screen()).refresh();
		});
		c.waitTicks(4);
		shot("name-colors");
		c.runOnClient(mc -> Config.get().cosmetics.own = new Outfit());
	}

	private void leaderboard() throws ReflectiveOperationException {
		c.runOnClient(mc -> {
			Config.get().boards.elite = true;
			Config.get().boards.showOwnRank = false;
			field(Boards.class, "boards").set(null, List.of(new Boards.Board("networth-normal", "Networth", "General"), new Boards.Board("combat", "Combat XP", "Skills")));
			List<Boards.Entry> e = new ArrayList<>();
			for (int i = 0; i < 20; i++) e.add(new Boards.Entry("Player" + i, "Mango", 2e12 - i * 3e10));
			var cached = Class.forName("dev.skymochi.leaderboard.Boards$Cached").getDeclaredConstructors()[0];
			cached.setAccessible(true);
			@SuppressWarnings("unchecked")
			Map<String, Object> pages = (Map<String, Object>) field(Boards.class, "PAGES").get(null);
			pages.put("networth-normal@0", cached.newInstance(new Boards.Page("networth-normal", 0, e, 5000, 0), System.currentTimeMillis()));
		});
		c.setScreen(() -> new MainScreen(null, "Leaderboards"));
		shot("leaderboard");
		c.runOnClient(mc -> Config.get().boards.elite = false);
	}

	private void picture() {
		java.nio.file.Path file = c.takeScreenshot("background-source");
		c.setScreen(() -> new MainScreen(null, "Appearance"));
		c.runOnClient(mc -> ((MainScreen) mc.gui.screen()).onFilesDrop(List.of(file)));
		c.waitTicks(20);
		shot("picture-background");
		check(c.computeOnClient(mc -> Theme.look().background) == 2, "a dropped picture becomes the background");
	}

	private void presets() {
		for (String name : List.of("preset:wasbever", "preset:aurora", "preset:mountains")) {
			c.runOnClient(mc -> Backgrounds.select(name));
			c.setScreen(() -> new MainScreen(null, name.endsWith("r") ? "Home" : "Appearance"));
			c.waitTicks(20);
			shot("background-" + name.substring(7));
		}
	}

	/** Only on request, because it needs the internet. */
	private void online() {
		c.runOnClient(mc -> {
			Prices.set(Map.of());
			Config.get().prices.online = true;
			Prices.refresh();
		});
		c.waitFor(mc -> Prices.get("HYPERION") > 0, 600);
		c.setScreen(() -> new MainScreen(null, "Pets"));
		shot("online-pets");
	}

	private void looks() {
		List<String> fonts = List.copyOf(Theme.FONTS.keySet());
		int i = 0;
		for (String p : Theme.PRESETS.keySet()) {
			String font = fonts.get(i++ % fonts.size());
			c.runOnClient(mc -> {
				Theme.applyPreset(p);
				Theme.look().font = font;
			});
			c.setScreen(() -> new MainScreen(null, "Appearance"));
			shot("look-" + p.toLowerCase(Locale.ROOT));
		}
		// The key that opens colors and typing in a field.
		c.setScreen(() -> new MainScreen(null, "Goals"));
		c.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		c.waitTicks(3);
		check(c.computeOnClient(mc -> mc.gui.screen() == null), "Esc closes the menu");
	}
}
