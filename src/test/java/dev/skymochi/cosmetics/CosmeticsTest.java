package dev.skymochi.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.skymochi.config.Config;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CosmeticsTest {
	private static final UUID ID = UUID.fromString("11111111-2222-4333-8444-555555555555");

	@Test
	void everyCapeCanBePainted() {
		assertTrue(Capes.ids().size() >= 50, "capes " + Capes.ids().size());
		for (Capes.Cape c : Capes.in("")) {
			if (c.look() == Capes.Look.PICTURE) continue;
			Set<Integer> colors = new HashSet<>();
			for (int f = 0; f < c.frames(); f += 5) {
				for (int y = 0; y < CapeArt.H; y += 2) {
					for (int x = 0; x < CapeArt.W; x += 2) colors.add(CapeArt.pixel(c, x, y, f, 0xFF0000, 0x0000FF));
				}
			}
			assertTrue(colors.size() > 1, c.id());
			for (int color : colors) assertEquals(255, color >>> 24, c.id());
		}
	}

	@Test
	void namesAreFoundAsWholeWords() {
		Map<String, Outfit> known = Map.of("Mochi", new Outfit());
		assertEquals(new Names.Found(8, 13, "Mochi"), Names.next("§b[MVP] Mochi§f: hi", 0, known));
		assertEquals(2, Names.next("§bMochi joined", 0, known).from());
		assertNull(Names.next("Mochi_2 and xMochi", 0, known));
		assertNull(Names.next("mochi", 0, known));
	}

	@Test
	void formattingCodesCarryOn() {
		assertEquals("§b", Names.codes("§a[VIP] §b"));
		assertEquals("§c§l", Names.codes("§7x§c§lBoss "));
		assertEquals("", Names.codes("plain"));
	}

	@Test
	void editedNamesAreCleaned() {
		assertEquals("Sky", Outfit.cleanName("S§k\u200By\n"));
		assertEquals("ab", Outfit.cleanName("a\u202Eb"));
		assertEquals("", Outfit.cleanName("   "));
		assertEquals(Outfit.MAX_NAME, Outfit.cleanName("x".repeat(80)).length());
		assertEquals("Möchi ★", Outfit.cleanName("Möchi ★"));
	}

	@Test
	void colorsStayInRange() {
		Outfit o = new Outfit();
		o.nameColors = List.of(0xFF0000, 0x00FF00, 0x0000FF);
		assertEquals(0xFF0000, Names.color(o, 0, 5, 0));
		assertEquals(0x00FF00, Names.color(o, 2, 5, 0));
		assertEquals(0x0000FF, Names.color(o, 4, 5, 0));
		o.nameSteps = true;
		assertEquals(0xFF0000, Names.color(o, 1, 6, 0));
		assertEquals(0x00FF00, Names.color(o, 3, 6, 0));
		for (int motion = 1; motion < Outfit.MOTIONS.size(); motion++) {
			o.nameMotion = motion;
			Set<Integer> seen = new HashSet<>();
			for (long now = 0; now < 6000; now += 50) {
				for (int i = 0; i < 6; i++) {
					int c = Names.color(o, i, 6, now);
					assertEquals(0, c >>> 24, Outfit.MOTIONS.get(motion));
					if (i == 0) seen.add(c);
				}
			}
			assertTrue(seen.size() > 1, Outfit.MOTIONS.get(motion) + " does not move");
		}
	}

	@Test
	void singleLettersKeepTheirOwnColor() {
		Outfit o = new Outfit();
		o.nameColors = List.of(0xFF0000);
		o.letterColors = List.of(-1, 0x123456);
		assertEquals(0xFF0000, Names.color(o, 0, 3, 0));
		assertEquals(0x123456, Names.color(o, 1, 3, 0));
		assertEquals(0xFF0000, Names.color(o, 2, 3, 0));
	}

	@Test
	void aSlidingNameHasNoHardEdge() {
		Outfit o = new Outfit();
		Names.PRESETS.getFirst().apply(o);
		int old = Names.color(o, 0, 1, 0);
		for (long now = 10; now < 3100; now += 10) {
			int c = Names.color(o, 0, 1, now);
			for (int shift = 0; shift < 24; shift += 8) assertTrue(Math.abs((c >> shift & 255) - (old >> shift & 255)) < 12, "jump at " + now);
			old = c;
		}
	}

	@Test
	void everyPresetSurvivesCleaning() {
		for (Names.Preset p : Names.PRESETS) {
			Outfit o = new Outfit();
			p.apply(o);
			assertEquals(o.copy(), o.copy().clean(), p.name());
			assertTrue(o.changesName());
		}
	}

	@Test
	void otherAlphabets() {
		assertEquals('ᴍ', Names.letter('M', 1));
		assertEquals('ａ', Names.letter('a', 2));
		assertEquals('ⓩ', Names.letter('z', 3));
		assertEquals('_', Names.letter('_', 1));
	}

	@Test
	void oldNameColorsMoveOver() {
		JsonObject o = new Gson().fromJson("{\"cosmetics\":{\"own\":{\"nameStyle\":3,\"nameColor1\":255,\"cape\":\"lava\"}}}", JsonObject.class);
		Config.upgradeName(o);
		Outfit own = new Gson().fromJson(o.getAsJsonObject("cosmetics").get("own"), Outfit.class).clean();
		assertEquals(List.of(255, 0x7AD7FF), own.nameColors);
		assertEquals(1, own.nameMotion);
		assertEquals("lava", own.cape);
		Config.upgradeName(new JsonObject());
	}

	@Test
	void outfitsSurviveTheTrip() {
		Outfit o = new Outfit();
		assertEquals("", Sharing.write(o));
		o.cape = "portal";
		o.height = 80;
		String json = Sharing.write(o);
		assertEquals("{\"cape\":\"portal\",\"height\":80}", json);
		Map<UUID, Outfit> all = Sharing.read("{\"players\":{\"" + ID + "\":" + json + ",\"nonsense\":{},\"" + new UUID(1, 2) + "\":{\"height\":\"tall\"}}}");
		assertEquals(Set.of(ID), all.keySet());
		assertEquals(o, all.get(ID));
		assertEquals(o, o.copy());
	}

	@Test
	void strangeOutfitsAreRepaired() {
		Outfit o = new Gson().fromJson("{\"cape\":\"nope\",\"height\":9000,\"head\":-4,\"name\":null,\"badge\":\"<b>\",\"wings\":\"Angel\",\"nameMotion\":99,\"nameColors\":[-5,null,99999999],\"letterColors\":[-9,3,-1],\"picture\":\"../x\",\"hatColor\":-1}", Outfit.class).clean();
		assertEquals("", o.cape);
		assertEquals(160, o.height);
		assertEquals(50, o.head);
		assertEquals("", o.name);
		assertEquals("", o.badge);
		assertEquals("Angel", o.wings);
		assertEquals(Outfit.MOTIONS.size() - 1, o.nameMotion);
		assertEquals(List.of(0, 0, 0xFFFFFF), o.nameColors);
		assertEquals(List.of(-1, 3), o.letterColors);
		assertEquals("", o.picture);
		assertEquals(0xFFFFFF, o.hatColor);
		assertFalse(o.isEmpty());
	}

	@Test
	void onlySafeServers() {
		assertTrue(Sharing.allowed("https://skymochi.example.workers.dev"));
		assertFalse(Sharing.allowed("http://example.com"));
		assertFalse(Sharing.allowed("file:///etc/passwd"));
	}
}
