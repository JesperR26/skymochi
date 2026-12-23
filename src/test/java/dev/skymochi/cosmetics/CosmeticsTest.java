package dev.skymochi.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.HashSet;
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
		o.nameColor1 = 0xFF0000;
		o.nameColor2 = 0x0000FF;
		o.nameStyle = 2;
		assertEquals(0xFF0000, Names.color(o, 0, 5, 0));
		assertEquals(0x0000FF, Names.color(o, 4, 5, 0));
		o.nameStyle = 5;
		assertNotEquals(Names.color(o, 0, 5, 0), Names.color(o, 0, 5, 1000));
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
		Outfit o = new Gson().fromJson("{\"cape\":\"nope\",\"height\":9000,\"head\":-4,\"name\":null,\"badge\":\"<b>\",\"wings\":\"Angel\",\"nameStyle\":99,\"hatColor\":-1}", Outfit.class).clean();
		assertEquals("", o.cape);
		assertEquals(160, o.height);
		assertEquals(50, o.head);
		assertEquals("", o.name);
		assertEquals("", o.badge);
		assertEquals("Angel", o.wings);
		assertEquals(5, o.nameStyle);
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
