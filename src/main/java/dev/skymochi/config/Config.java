package dev.skymochi.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.skymochi.Skymochi;
import dev.skymochi.cosmetics.Outfit;
import dev.skymochi.cosmetics.OwnCapes;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.music.App;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/**
 * All settings. The loadout, armor HUD and tracker fields keep the names Loadout Swapper 1.1.0 used, which is what
 * lets the old loadoutswapper.json be read straight into this class.
 */
public class Config {
	public static final int MAX_LOADOUT = 12;
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();
	private static boolean showingDefaults;

	/** Which version wrote the file, so changed defaults can reach existing files once. */
	public int version = 0;

	// Loadout swap
	public boolean enabled = true;
	public String swapKey = "key.keyboard.unknown";
	public int setA = 1;
	public int setB = 2;
	public int ping = 150;
	public boolean hideMenu = true;
	public boolean closeAfterSwap = true;
	public boolean chatFeedback = true;
	public int timeout = 2500;

	// Armor HUD
	public int armorHudRotation = 0;
	public int armorHudAngle = 25;
	public boolean armorHudBackground = true;
	public boolean armorHudFlash = true;
	public boolean armorHudHideInScreens = true;

	/** Draws the held item on the screen in third person too. */
	public boolean heldItemInThirdPerson = true;

	// Overdue tracker
	public int trackerLines = 5;
	public int magicFind = 0;
	public boolean autoMagicFind = true;
	public Set<String> trackedDrops = null;
	/** 0 rarest first, 1 most overdue first. */
	public int trackerSort = 1;
	public boolean overdueAlert = true;
	public int overdueAlertPercent = 90;

	public Map<String, HudPos> hud = new LinkedHashMap<>();
	public Look look = new Look();
	public Session session = new Session();
	public Mining mining = new Mining();
	public Dungeons dungeons = new Dungeons();
	public Slayer slayer = new Slayer();
	public Rng rng = new Rng();
	public Pets pets = new Pets();
	public Goals goals = new Goals();
	public Safari safari = new Safari();
	public Fishing fishing = new Fishing();
	public Zoom zoom = new Zoom();
	public Held held = new Held();
	public Sizes sizes = new Sizes();
	public View view = new View();
	public Crimson crimson = new Crimson();
	public Boards boards = new Boards();
	public Cosmetics cosmetics = new Cosmetics();
	public Alerts alerts = new Alerts();
	public Prices prices = new Prices();
	public Music music = new Music();

	public static class Session {
		public boolean pauseWhenIdle = true;
		public int idleSeconds = 90;
		public boolean keepBetweenRestarts = true;
		public boolean showProfit = true;
		public boolean showKills = true;
		public boolean showXp = true;
		public boolean showGoal = true;
		public boolean showDrops = true;
		public boolean showOverdue = true;
		public boolean showItems = false;
		public int dropLines = 3;
		public int overdueLines = 3;
		public int itemLines = 4;
		/** Empty means pick the activity automatically. */
		public String pinned = "";
	}

	public static class Mining {
		public boolean ticksHud = true;
		public boolean autoSpeed = true;
		public int manualSpeed = 1500;
		public int gemstoneSpeed = 0;
		public int metalSpeed = 0;
		public int oreSpeed = 0;
		public int boostPercent = 0;
		public boolean shaftAlert = true;
		public boolean shaftSound = true;
		public Set<String> shaftTypes = new LinkedHashSet<>(List.of("Jasper", "Opal"));
		public Set<String> shaftCorpses = new LinkedHashSet<>(List.of("Vanguard", "Tungsten", "Umber"));
		public boolean crystalAlwaysWorth = true;
		public int minCorpses = 3;
		/** 0 any rule may match, 1 the gemstone and the corpses must both match. */
		public int shaftRule = 0;
		public boolean campfire = true;
		/** 0 Jasper and crystal shafts, 1 every shaft. */
		public int campfireScope = 0;
		/** 0 corpses you opened, 1 corpses in the shaft. */
		public int campfireCount = 0;
		public String campfire12 = "50";
		public String campfire3 = "40, 60";
		public String campfire4 = "30, 50, 70";
		public boolean nucleus = true;
		public boolean nucleusAlert = true;
		public int waypointReach = 5;
		public boolean waypointsLoop = true;
		public boolean bal = true;
	}

	public static class Dungeons {
		public boolean chestProfit = true;
		public boolean includeEssence = true;
		/** Floor to calculate for, such as M7. Empty means the last one played. */
		public String floor = "";
	}

	public static class Slayer {
		public boolean countMagicFind = true;
		public boolean timers = true;
	}

	public static class Rng {
		/** Item to count with per meter: a name, "best", or nothing for the one selected in the game. */
		public Map<String, String> item = new LinkedHashMap<>();
		/** Profit list beside the RNG meter menu. */
		public boolean menu = true;
	}

	public static class Pets {
		/** Use the Pet Growth stat from the tab list when it is there. */
		public boolean autoGrowth = true;
		public int taming = 60;
		/** Beastmaster Crest bonus in hundredths of a percent, so 105 is +1.05%. */
		public int crest = 0;
		public int expBoost = 0;
		public int falcon = 0;
		public boolean diana = false;
		public int otherGrowth = 0;
		public int wisdom = 0;
		/** Empty follows the skill you train. */
		public String skill = "";
		public String plan = "GOLDEN_DRAGON";
		public String planRarity = "LEGENDARY";
		public int planLevel = 1;
		/** 0 for the highest level. */
		public int planTo = 0;
		public long planPaid = 0;
		public String onlyRarity = "";
		public Map<String, Integer> xpPerHour = new LinkedHashMap<>();
		public boolean useMeasuredXp = true;
		public boolean ruleCheck = true;
		public boolean learnFromAutopet = true;
		public Map<String, String> expected = new LinkedHashMap<>();
		public int minProfit = 0;
	}

	public static class Goals {
		public List<Goal> list = new ArrayList<>();
		public boolean countPurse = true;
		public long bank = 0;
		public int manualPerHour = 0;
	}

	public static class Goal {
		public String id;
		public String name;
		public int amount = 1;
		/** Used instead of the market price when above zero. */
		public double customPrice = 0;
	}

	public static class Safari {
		public boolean widget = true;
		public boolean checklist = true;
		public boolean alertGuaranteed = true;
		public boolean onlyMissing = false;
		public boolean allBiomes = false;
	}

	public static class Fishing {
		public Set<String> wantFish = new LinkedHashSet<>();
		public Set<String> wantFrogs = new LinkedHashSet<>();
		public Set<String> have = new LinkedHashSet<>();
		public int mana = 1200;
		public int minTier = 3;
		public boolean onlyMissing = false;
		public boolean goldenTimer = true;
		public boolean waypoints = true;
	}

	public static class Zoom {
		public boolean etherwarp = true;
		public int percent = 300;
		public boolean smooth = true;
		public boolean slowMouse = true;
		public boolean requireSneak = true;
		public String key = "key.keyboard.unknown";
	}

	/** What you hold. Everything starts as the game has it. */
	public static class Held {
		public static final int SWING_OWN = 0;
		public static final int SWING_HIT = 1;
		public static final int SWING_STAB = 2;
		public static final int AGAIN_NORMAL = 0;
		public static final int AGAIN_RESTART = 1;
		public static final int AGAIN_FINISH = 2;
		public static final int AGAIN_HOLD = 3;
		/** Off shows everything the way the game does, without losing the settings. */
		public boolean on = true;
		/** In first person, and in the corner of the screen in F5. */
		public HeldPose hand = new HeldPose();
		/** In the hand of your character. */
		public HeldPose body = new HeldPose();
		/** The character's hand takes the size and rotation of first person. */
		public boolean sameInHand = true;
		/** The other hand mirrors the first one. */
		public boolean offSame = true;
		public HeldPose off = new HeldPose();
		public boolean hideOff = false;
		public HeldPose empty = new HeldPose();
		public boolean hideEmpty = false;
		/** Eating, drinking and drawing a bow look the way the game has them. */
		public boolean restWhileUsing = false;

		/** The field of view of just your hands. */
		public int fov = 70;
		public int sway = 100;
		public int bob = 100;
		/** How far items go down when you switch, in percent. */
		public int dip = 100;
		public boolean noHitDip = false;

		/** In percent of the normal speed. */
		public int swingSpeed = 100;
		public boolean ignoreHaste = false;
		public boolean noSwing = false;
		public boolean noBowSwing = false;
		public boolean noSwitch = false;
		public int swingStyle = SWING_OWN;
		/** What a new click does while the last swing still goes. */
		public int swingAgain = AGAIN_NORMAL;
		public int swingStrength = 100;
		public boolean swingFollowsSize = false;
		/** Every direction of a swing, in percent of normal. */
		public int swingX = 100;
		public int swingY = 100;
		public int swingZ = 100;
		public int swingYaw = 100;
		public int swingPitch = 100;
		public int swingRoll = 100;

		/** Holding right click blocks with a sword, like in 1.8. Only how it looks. */
		public boolean block = false;
		public boolean blockSwing = true;

		/** Looks for one item or a kind of items. The most exact one counts. */
		public List<ItemLook> looks = new ArrayList<>();
		/** Hands the player kept to go back to. */
		public List<KeptHand> kept = new ArrayList<>();

		void clamp() {
			if (hand == null) hand = new HeldPose();
			if (body == null) body = new HeldPose();
			if (off == null) off = new HeldPose();
			if (empty == null) empty = new HeldPose();
			hand.clamp();
			body.clamp();
			off.clamp();
			empty.clamp();
			fov = Math.clamp(fov, 30, 120);
			sway = Math.clamp(sway, 0, 300);
			bob = Math.clamp(bob, 0, 300);
			dip = Math.clamp(dip, 0, 100);
			swingSpeed = Math.clamp(swingSpeed, 25, 300);
			swingStyle = Math.clamp(swingStyle, 0, 2);
			swingAgain = Math.clamp(swingAgain, 0, 3);
			swingStrength = Math.clamp(swingStrength, 0, 200);
			swingX = Math.clamp(swingX, -200, 200);
			swingY = Math.clamp(swingY, -200, 200);
			swingZ = Math.clamp(swingZ, -200, 200);
			swingYaw = Math.clamp(swingYaw, -200, 200);
			swingPitch = Math.clamp(swingPitch, -200, 200);
			swingRoll = Math.clamp(swingRoll, -200, 200);
			if (looks == null) looks = new ArrayList<>();
			looks.removeIf(l -> l == null || l.key == null || l.key.isBlank());
			if (looks.size() > 200) looks = new ArrayList<>(looks.subList(0, 200));
			looks.forEach(ItemLook::clamp);
			if (kept == null) kept = new ArrayList<>();
			kept.removeIf(k -> k == null || k.name == null || k.held == null);
			for (KeptHand k : kept) {
				// A kept hand never holds others, which would nest without end.
				k.held.looks = new ArrayList<>();
				k.held.kept = new ArrayList<>();
				k.held.clamp();
			}
		}

		/**
		 * Before version 24 the look of an item replaced the one for every item, so a look that was never changed kept
		 * that item normal whatever you did. The small ready-made hands also left out the hand of your character.
		 */
		void upgrade() {
			clamp();
			for (ItemLook l : looks) {
				if (!l.pose.normal()) l.pose = l.pose.from(hand);
			}
			everywhere();
			kept.forEach(k -> k.held.everywhere());
		}

		private void everywhere() {
			if (body.size == 100 && !body.turned()) sameInHand = true;
		}
	}

	/** How one item, or every item of a kind, looks in your hand. This comes on top of the look for every item. */
	public static class ItemLook {
		/** The SkyBlock id, or the one of the game when it has none. */
		public static final int ITEM = 0;
		/** SWORD, BOW and so on, see {@link dev.skymochi.held.ItemKinds}. */
		public static final int KIND = 1;
		public static final int NAME = 2;
		public static final int BLOCK_LIKE_THE_REST = 0;
		public static final int BLOCK_ALWAYS = 1;
		public static final int BLOCK_NEVER = 2;
		public boolean on = true;
		public int by = ITEM;
		public String key = "";
		/** What the menu calls it. */
		public String name = "";
		public HeldPose pose = new HeldPose();
		public int block = BLOCK_LIKE_THE_REST;

		void clamp() {
			by = Math.clamp(by, 0, 2);
			block = Math.clamp(block, 0, 2);
			if (name == null || name.isBlank()) name = key;
			if (name.length() > 60) name = name.substring(0, 60);
			if (key.length() > 100) key = key.substring(0, 100);
			if (pose == null) pose = new HeldPose();
			pose.clamp();
		}
	}

	public static class KeptHand {
		public String name = "";
		public Held held = new Held();
	}

	public static class HeldPose {
		public static final int BIGGEST = 300;
		public static final int FAR = 150;
		public int size = 100;
		/** In hundredths of a block: to the right, up, and towards you. */
		public int x = 0;
		public int y = 0;
		public int z = 0;
		public int yaw = 0;
		public int pitch = 0;
		public int roll = 0;

		public HeldPose copy() {
			HeldPose p = new HeldPose();
			p.size = size;
			p.x = x;
			p.y = y;
			p.z = z;
			p.yaw = yaw;
			p.pitch = pitch;
			p.roll = roll;
			return p;
		}

		/** Whether this changes nothing. */
		public boolean normal() {
			return size == 100 && x == 0 && y == 0 && z == 0 && !turned();
		}

		private boolean turned() {
			return yaw != 0 || pitch != 0 || roll != 0;
		}

		/** This one with another on top. */
		public HeldPose with(HeldPose more) {
			HeldPose p = new HeldPose();
			p.size = Math.max(1, Math.round(size * more.size / 100.0F));
			p.x = x + more.x;
			p.y = y + more.y;
			p.z = z + more.z;
			p.yaw = yaw + more.yaw;
			p.pitch = pitch + more.pitch;
			p.roll = roll + more.roll;
			return p;
		}

		/** What has to come on top of another one to end up with this one. */
		private HeldPose from(HeldPose rest) {
			HeldPose p = new HeldPose();
			p.size = Math.round(size * 100.0F / rest.size);
			p.x = x - rest.x;
			p.y = y - rest.y;
			p.z = z - rest.z;
			p.yaw = Math.floorMod(yaw - rest.yaw + 180, 360) - 180;
			p.pitch = Math.floorMod(pitch - rest.pitch + 180, 360) - 180;
			p.roll = Math.floorMod(roll - rest.roll + 180, 360) - 180;
			p.clamp();
			return p;
		}

		/** The same for the other hand. */
		public HeldPose mirrored() {
			HeldPose p = copy();
			p.x = -x;
			p.yaw = -yaw;
			p.roll = -roll;
			return p;
		}

		void clamp() {
			size = Math.clamp(size, 10, BIGGEST);
			x = Math.clamp(x, -FAR, FAR);
			y = Math.clamp(y, -FAR, FAR);
			z = Math.clamp(z, -FAR, FAR);
			yaw = Math.clamp(yaw, -180, 180);
			pitch = Math.clamp(pitch, -180, 180);
			roll = Math.clamp(roll, -180, 180);
		}
	}

	public static class Crimson {
		public int set = 0;
		public int piece = 0;
		public int fromTier = 0;
		public int fromStars = 0;
		public int toTier = 1;
		public int toStars = 5;
		/** Also count buying the piece you start from. */
		public boolean buyPiece = false;
	}

	public static class Boards {
		/** Off until the player switches it on, because Elite asks public projects for permission first. */
		public boolean elite = false;
		public boolean showOwnRank = true;
		public String last = "networth-normal";
		public String profileId = "";
	}

	public static class Cosmetics {
		public boolean enabled = true;
		public Outfit own = new Outfit();
		/** Show what other players wear. */
		public boolean others = true;
		public boolean otherNames = true;
		/** Capes others made from their own pictures. */
		public boolean otherPictures = true;
		public boolean nameAboveHead = true;
		public boolean nameInList = true;
		public boolean nameInChat = true;
		/** Sizes and poses, for yourself and others. */
		public boolean bodies = true;
		public boolean share = true;
		/** How far the cape leans when you move, in percent. */
		public int capeMovement = 100;
		public int capeWind = 100;
		/** The picture in use as cape, and how every picture is laid on it. */
		public String picture = "";
		public Map<String, OwnCapes.Fit> pictures = new LinkedHashMap<>();
		/** Another sharing server, or empty for the normal one. */
		public String server = "";
		/** What the server has, so it only hears about changes. */
		public String sent = "";
		public String sentPicture = "";
	}

	public static class Alerts {
		public boolean onScreen = true;
		public boolean sound = true;
		public boolean chat = true;
		public int seconds = 4;
		/** Say so when there is a newer version of the mod. */
		public boolean updates = true;
		/** The version the player does not want to hear about any more. */
		public String skippedUpdate = "";
	}

	public static class Prices {
		public boolean online = true;
		public int refreshMinutes = 10;
		public int taxTenths = 13;
	}

	public static class Music {
		public static final int SHOW_ALWAYS = 0;
		public static final int SHOW_PLAYING = 1;
		public static final int SHOW_NEW_SONG = 2;
		/** The number of an {@link App}. */
		public int app = 0;
		public int show = SHOW_ALWAYS;
		public boolean lyrics = true;
		/** How much sooner the words come, in milliseconds. */
		public int lyricShift = 0;
		/** Follow other apps when the chosen one is not there. */
		public boolean otherApps = false;
		public PlayerLook look = new PlayerLook();
		/** Looks the player kept to go back to. */
		public List<PlayerLook> kept = new ArrayList<>();
	}

	public static Config get() {
		return instance;
	}

	/** Whether this is inside {@link #withDefaults}, for settings that are kept somewhere else. */
	public static boolean showingDefaults() {
		return showingDefaults;
	}

	/** Lets the menu look at what everything is on a fresh install. Only for reading, on the game thread. */
	public static void withDefaults(Runnable look) {
		Config real = instance;
		instance = new Config();
		instance.clamp();
		showingDefaults = true;
		try {
			look.run();
		} finally {
			showingDefaults = false;
			instance = real;
		}
	}

	public static Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve("skymochi");
	}

	public static void load() {
		Path file = dir().resolve("config.json");
		Path old = FabricLoader.getInstance().getConfigDir().resolve("loadoutswapper.json");
		if (Files.exists(file)) {
			Config loaded = read(file);
			if (loaded != null) {
				instance = loaded;
			} else {
				backup(file);
			}
		} else if (Files.exists(old)) {
			Config migrated = read(old);
			if (migrated != null) {
				instance = migrated;
				instance.adoptOldHud(old);
				Skymochi.LOGGER.info("Imported settings from {}", old.getFileName());
			}
		}
		instance.migrate();
		instance.clamp();
		save();
	}

	private void migrate() {
		if (version < 21) {
			if (look != null && "Skymochi".equals(look.prefix)) look.prefix = "SkyMochi";
			if (pets != null && "Combat".equals(pets.skill)) pets.skill = "";
		}
		if (version < 24 && held != null) held.upgrade();
		version = 24;
	}

	/** Names had one of six styles with two colors before version 22. */
	public static void upgradeName(JsonObject config) {
		if (config == null || !config.has("cosmetics") || !config.get("cosmetics").isJsonObject()) return;
		if (!(config.getAsJsonObject("cosmetics").get("own") instanceof JsonObject own) || !own.has("nameStyle")) return;
		int style = own.get("nameStyle").getAsInt();
		int first = own.has("nameColor1") ? own.get("nameColor1").getAsInt() : 0xFF7AA8;
		int second = own.has("nameColor2") ? own.get("nameColor2").getAsInt() : 0x7AD7FF;
		List<Integer> colors = switch (style) {
			case 1 -> List.of(first);
			case 2, 3 -> List.of(first, second);
			case 4, 5 -> List.of(0xFF5A5A, 0xFFB03A, 0xFFF05A, 0x5AF078, 0x5AC8FF, 0xA97AFF);
			default -> List.of();
		};
		own.add("nameColors", GSON.toJsonTree(colors));
		own.addProperty("nameMotion", style == 3 || style == 5 ? 1 : 0);
		own.remove("nameStyle");
	}

	/** The music player had just a few looks before version 23. What was changed about those stays, the rest is new. */
	public static void upgradeMusic(JsonObject config) {
		if (config == null || !(config.get("music") instanceof JsonObject music) || music.has("look")) return;
		JsonObject look = new JsonObject();
		keep(music, "cover", look, "cover", new JsonPrimitive(true));
		keep(music, "coverSize", look, "coverSize", new JsonPrimitive(40));
		keep(music, "width", look, "width", new JsonPrimitive(200));
		keep(music, "time", look, "bar", new JsonPrimitive(true));
		keep(music, "lyricLines", look, "lyricLines", new JsonPrimitive(3));
		keep(music, "lyricMotion", look, "lyricMotion", new JsonPrimitive(0));
		music.add("look", look);
		if (music.remove("hideWhenPaused") instanceof JsonPrimitive p && p.getAsBoolean()) music.addProperty("show", Music.SHOW_PLAYING);
	}

	private static void keep(JsonObject from, String name, JsonObject to, String newName, JsonPrimitive normal) {
		JsonElement e = from.remove(name);
		if (e != null && !e.equals(normal)) to.add(newName, e);
	}

	private static Config read(Path file) {
		try (Reader r = Files.newBufferedReader(file)) {
			JsonObject o = GSON.fromJson(r, JsonObject.class);
			upgradeName(o);
			upgradeMusic(o);
			return GSON.fromJson(o, Config.class);
		} catch (Exception e) {
			Skymochi.LOGGER.warn("Could not read {}, using defaults", file, e);
			return null;
		}
	}

	/** Keeps an unreadable file so a typo never costs anyone their settings. */
	static void backup(Path file) {
		try {
			Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not back up {}", file, e);
		}
	}

	private void adoptOldHud(Path old) {
		try (Reader r = Files.newBufferedReader(old)) {
			JsonObject o = GSON.fromJson(r, JsonObject.class);
			adopt(o, "armor", "armorHud", "armorHud");
			// The old tracker is now part of the session panel, so that takes over its spot.
			adopt(o, "session", "dropTracker", "tracker");
		} catch (Exception e) {
			Skymochi.LOGGER.warn("Could not import the old HUD layout", e);
		}
	}

	private void adopt(JsonObject o, String id, String onKey, String prefix) {
		if (!o.has(prefix + "X") || !o.has(prefix + "Y")) return;
		HudPos p = new HudPos(!o.has(onKey) || o.get(onKey).getAsBoolean(), o.get(prefix + "X").getAsFloat(), o.get(prefix + "Y").getAsFloat());
		if (o.has(prefix + "Scale")) p.scale = o.get(prefix + "Scale").getAsFloat();
		hud.put(id, p);
	}

	public static void save() {
		instance.clamp();
		write(dir().resolve("config.json"), instance);
	}

	/** Writes to a temporary file first, so a crash mid-save cannot leave half a file. */
	public static void write(Path file, Object value) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer w = Files.newBufferedWriter(tmp)) {
				GSON.toJson(value, w);
			}
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not save {}", file, e);
		}
	}

	/** Reads a data file, or returns null when it is missing or broken. */
	public static <T> T readData(String name, Class<T> type) {
		Path file = dir().resolve(name);
		if (!Files.exists(file)) return null;
		try (Reader r = Files.newBufferedReader(file)) {
			return GSON.fromJson(r, type);
		} catch (Exception e) {
			Skymochi.LOGGER.warn("Could not read {}", file, e);
			backup(file);
			return null;
		}
	}

	public Set<String> trackedDropsOrDefault() {
		if (trackedDrops == null) trackedDrops = new LinkedHashSet<>(SlayerData.defaultTracked());
		return trackedDrops;
	}

	public void clamp() {
		setA = Math.clamp(setA, 1, MAX_LOADOUT);
		setB = Math.clamp(setB, 1, MAX_LOADOUT);
		ping = Math.clamp(ping, 0, 1000);
		timeout = Math.clamp(timeout, 500, 10000);
		if (swapKey == null || swapKey.isBlank()) swapKey = "key.keyboard.unknown";
		armorHudRotation = Math.clamp(armorHudRotation, 0, 2);
		armorHudAngle = Math.clamp(armorHudAngle, -180, 180);
		trackerLines = Math.clamp(trackerLines, 1, 12);
		trackerSort = Math.clamp(trackerSort, 0, 1);
		overdueAlertPercent = Math.clamp(overdueAlertPercent, 50, 99);
		magicFind = Math.clamp(magicFind, 0, 2000);
		if (hud == null) hud = new LinkedHashMap<>();
		hud.values().removeIf(p -> p == null);
		hud.values().forEach(HudPos::clamp);
		if (look == null) look = new Look();
		look.clamp();
		if (session == null) session = new Session();
		if (mining == null) mining = new Mining();
		if (dungeons == null) dungeons = new Dungeons();
		if (slayer == null) slayer = new Slayer();
		if (dungeons.floor == null) dungeons.floor = "";
		if (rng == null) rng = new Rng();
		if (rng.item == null) rng.item = new LinkedHashMap<>();
		if (pets == null) pets = new Pets();
		if (pets.xpPerHour == null) pets.xpPerHour = new LinkedHashMap<>();
		if (pets.skill == null) pets.skill = "";
		if (pets.onlyRarity == null) pets.onlyRarity = "";
		if (pets.expected == null) pets.expected = new LinkedHashMap<>();
		if (goals == null) goals = new Goals();
		if (goals.list == null) goals.list = new ArrayList<>();
		goals.list.removeIf(g -> g == null || g.id == null);
		if (safari == null) safari = new Safari();
		if (fishing == null) fishing = new Fishing();
		if (zoom == null) zoom = new Zoom();
		if (held == null) held = new Held();
		held.clamp();
		if (sizes == null) sizes = new Sizes();
		sizes.clamp();
		if (view == null) view = new View();
		view.clamp();
		if (crimson == null) crimson = new Crimson();
		if (boards == null) boards = new Boards();
		if (cosmetics == null) cosmetics = new Cosmetics();
		if (cosmetics.own == null) cosmetics.own = new Outfit();
		cosmetics.own.clean();
		if (cosmetics.server == null) cosmetics.server = "";
		if (cosmetics.sent == null) cosmetics.sent = "";
		if (cosmetics.sentPicture == null) cosmetics.sentPicture = "";
		if (cosmetics.picture == null) cosmetics.picture = "";
		if (cosmetics.pictures == null) cosmetics.pictures = new LinkedHashMap<>();
		cosmetics.pictures.values().removeIf(f -> f == null);
		cosmetics.pictures.values().forEach(OwnCapes.Fit::clamp);
		cosmetics.capeMovement = Math.clamp(cosmetics.capeMovement, 0, 200);
		cosmetics.capeWind = Math.clamp(cosmetics.capeWind, 0, 300);
		if (alerts == null) alerts = new Alerts();
		if (alerts.skippedUpdate == null) alerts.skippedUpdate = "";
		if (prices == null) prices = new Prices();
		if (music == null) music = new Music();
		music.app = Math.clamp(music.app, 0, App.values().length - 1);
		music.show = Math.clamp(music.show, 0, 2);
		music.lyricShift = Math.clamp(music.lyricShift, -3000, 3000);
		if (music.look == null) music.look = new PlayerLook();
		music.look.clamp();
		if (music.kept == null) music.kept = new ArrayList<>();
		music.kept.removeIf(l -> l == null);
		music.kept.forEach(PlayerLook::clamp);
		session.idleSeconds = Math.clamp(session.idleSeconds, 15, 600);
		zoom.percent = Math.clamp(zoom.percent, 110, 1000);
		if (zoom.key == null) zoom.key = "key.keyboard.unknown";
		alerts.seconds = Math.clamp(alerts.seconds, 1, 15);
		prices.refreshMinutes = Math.clamp(prices.refreshMinutes, 5, 120);
		prices.taxTenths = Math.clamp(prices.taxTenths, 0, 100);
	}
}
