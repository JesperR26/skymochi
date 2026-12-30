package dev.skymochi;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.skymochi.config.Config;
import dev.skymochi.core.Keys;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.cosmetics.CosmeticLayer;
import dev.skymochi.cosmetics.Cosmetics;
import dev.skymochi.diana.Diana;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.fishing.TrophyLog;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.held.HandLooks;
import dev.skymochi.hud.ChestOverlay;
import dev.skymochi.hud.Hud;
import dev.skymochi.hud.HudEditScreen;
import dev.skymochi.hud.Panels;
import dev.skymochi.hud.Waypoints;
import dev.skymochi.leaderboard.Boards;
import dev.skymochi.mining.Bal;
import dev.skymochi.mining.Mineshafts;
import dev.skymochi.mining.MiningSpeed;
import dev.skymochi.mining.Nucleus;
import dev.skymochi.music.Music;
import dev.skymochi.pets.PetWatch;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.safari.Safari;
import dev.skymochi.session.Gains;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.skills.Skills;
import dev.skymochi.slayer.SlayerTracker;
import dev.skymochi.swap.SwapHandler;
import dev.skymochi.update.Updates;
import dev.skymochi.world.Limits;
import dev.skymochi.world.Party;
import dev.skymochi.world.Shapes;
import dev.skymochi.world.Share;
import dev.skymochi.world.WorldCommands;
import dev.skymochi.zoom.ThirdPerson;
import dev.skymochi.zoom.Zoom;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Skymochi implements ClientModInitializer {
	public static final String MOD_ID = "skymochi";
	public static final Logger LOGGER = LoggerFactory.getLogger("SkyMochi");
	private static KeyMapping openMenu;
	private static KeyMapping nextWaypoint;
	private static KeyMapping previousWaypoint;
	private static KeyMapping hidePlayers;
	private static KeyMapping ownHand;
	private static boolean swapWasDown;
	private static Runnable nextTick;

	public static String version() {
		return FabricLoader.getInstance().getModContainer(MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("dev");
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitializeClient() {
		Config.load();
		DropTracker.load();
		SessionEngine.load();
		RngMeters.load();
		SlayerTracker.load();
		DungeonTracker.load();
		Skills.load();
		Mineshafts.load();
		Nucleus.load();
		Safari.load();
		TrophyLog.load();
		Panels.register();

		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		openMenu = key("open_menu", category);
		nextWaypoint = key("next_waypoint", category);
		previousWaypoint = key("previous_waypoint", category);
		hidePlayers = key("hide_players", category);
		ownHand = key("own_hand", category);
		Music.keys(key("music_previous", category, GLFW.GLFW_KEY_LEFT), key("music_play_pause", category, GLFW.GLFW_KEY_DOWN),
			key("music_next", category, GLFW.GLFW_KEY_RIGHT));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
			dispatcher.register(command("skymochi"));
			// The old command keeps working for anyone used to it.
			dispatcher.register(command("loadoutswapper"));
		});

		Menus.listen(RngMeters::onMenu);
		Menus.listen(DungeonTracker::onMenu);
		Menus.listen(Skills::onMenu);
		Menus.listen(TrophyLog::onMenu);

		ClientTickEvents.END_CLIENT_TICK.register(Skymochi::tick);
		ClientReceiveMessageEvents.GAME.register(Skymochi::onMessage);
		HudElementRegistry.addLast(id("waypoints"), (g, delta) -> Waypoints.render(g));
		HudElementRegistry.addLast(id("hud"), (g, delta) -> Hud.render(g, delta.getGameTimeDeltaPartialTick(false)));
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof AbstractContainerScreen<?> c) ScreenEvents.afterExtract(screen).register((s, g, mx, my, d) -> ChestOverlay.render(c, g));
		});
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new CosmeticLayer(avatar));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
			saveAll();
			Party.clear();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> saveAll());
	}

	private static KeyMapping key(String name, KeyMapping.Category category) {
		return key(name, category, InputConstants.UNKNOWN.getValue());
	}

	private static KeyMapping key(String name, KeyMapping.Category category, int key) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skymochi." + name, InputConstants.Type.KEYSYM, key, category));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
		return ClientCommands.literal(name).executes(c -> later(() -> openMenu(Minecraft.getInstance())))
			.then(ClientCommands.literal("hud").executes(c -> later(() -> Minecraft.getInstance().gui.setScreen(new HudEditScreen(null)))))
			.then(ClientCommands.literal("reset").executes(c -> later(() -> SessionEngine.reset(SessionEngine.activity()))))
			.then(ClientCommands.literal("tab").then(ClientCommands.argument("name", StringArgumentType.greedyString())
				.executes(c -> {
					String tab = StringArgumentType.getString(c, "name");
					return later(() -> Minecraft.getInstance().gui.setScreen(new MainScreen(null, tab)));
				})))
			.then(ClientCommands.literal("undo").executes(c -> later(WorldCommands::undo)))
			.then(ClientCommands.literal("paste").executes(c -> later(WorldCommands::paste)))
			.then(ClientCommands.literal("share").executes(c -> later(() -> WorldCommands.share("")))
				.then(ClientCommands.argument("part", StringArgumentType.word()).suggests((c, b) -> suggest(b, Arrays.stream(Share.Part.values()).map(p -> p.id)))
					.executes(c -> {
						String part = StringArgumentType.getString(c, "part");
						return later(() -> WorldCommands.share(part));
					})))
			.then(ClientCommands.literal("hand").then(ClientCommands.argument("look", StringArgumentType.greedyString()).suggests((c, b) -> suggest(b, HandLooks.names().stream()))
				.executes(c -> {
					String look = StringArgumentType.getString(c, "look");
					return later(() -> WorldCommands.hand(look));
				})))
			.then(ClientCommands.literal("hide").executes(c -> later(WorldCommands::hidePlayers)))
			.then(ClientCommands.literal("rule").executes(c -> later(() -> WorldCommands.rule("")))
				.then(ClientCommands.argument("player", StringArgumentType.word()).suggests((c, b) -> suggest(b, c.getSource().getOnlinePlayerNames().stream()))
					.executes(c -> {
						String player = StringArgumentType.getString(c, "player");
						return later(() -> WorldCommands.rule(player));
					})));
	}

	private static CompletableFuture<Suggestions> suggest(SuggestionsBuilder b, Stream<String> words) {
		String typed = b.getRemainingLowerCase();
		words.filter(w -> w.toLowerCase(Locale.ROOT).startsWith(typed)).forEach(b::suggest);
		return b.buildFuture();
	}

	/** Chat closes itself after a command runs, so opening a screen has to wait for the next tick. */
	private static int later(Runnable r) {
		nextTick = r;
		return 1;
	}

	public static void openMenu(Minecraft mc) {
		mc.gui.setScreen(new MainScreen(mc.gui.screen()));
	}

	private static void saveAll() {
		SessionEngine.save();
		Skills.save();
		DropTracker.save();
		Config.save();
	}

	private static void tick(Minecraft mc) {
		if (nextTick != null) {
			Runnable r = nextTick;
			nextTick = null;
			r.run();
		}
		while (openMenu.consumeClick()) openMenu(mc);
		while (nextWaypoint.consumeClick()) Nucleus.next();
		while (previousWaypoint.consumeClick()) Nucleus.previous();
		while (hidePlayers.consumeClick()) WorldCommands.hidePlayers();
		while (ownHand.consumeClick()) WorldCommands.ownHand();

		boolean down = Keys.isDown(mc, Config.get().swapKey);
		if (down && !swapWasDown && mc.gui.screen() == null && mc.player != null && Config.get().enabled) SwapHandler.start(mc);
		swapWasDown = down;
		SwapHandler.tick(mc);

		Zoom.tick(mc);
		ThirdPerson.tick(mc);
		Cosmetics.tick(mc);
		Music.tick(mc);
		Updates.tick(mc);
		Sky.tick(mc);
		Limits.tick(mc);
		Shapes.tick(mc);
		Menus.tick(mc);
		SessionEngine.tick(mc);
		if (!Sky.onSkyblock()) return;
		Prices.tick();
		Gains.tick(mc);
		DropTracker.tick();
		SlayerTracker.tick();
		DungeonTracker.tick();
		Skills.tick();
		MiningSpeed.tick(mc);
		Mineshafts.tick();
		Nucleus.tick(mc);
		Bal.tick(mc);
		PetWatch.tick();
		Safari.tick(mc);
		TrophyLog.tick(mc);
	}

	/** Every system message, and the action bar when {@code overlay} is set. */
	public static void onMessage(Component message, boolean overlay) {
		String raw = Txt.strip(message.getString());
		String text = Txt.clean(raw);
		if (overlay) {
			Skills.onActionBar(text);
			return;
		}
		Boards.onChat(text);
		Party.onChat(text);
		if (!Sky.onSkyblock()) return;
		Gains.onChat(message, text);
		SlayerTracker.onChat(text);
		DungeonTracker.onChat(text);
		Mineshafts.onChat(raw, text);
		Nucleus.onChat(raw, text);
		PetWatch.onChat(text);
		Safari.onChat(text);
		TrophyLog.onChat(text);
		if (!Diana.onChat(text)) DropTracker.onChat(text);
	}
}
