package dev.skymochi.held;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.skymochi.config.Config;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemKindsTest {
	private static Config.ItemLook look(int by, String key) {
		Config.ItemLook l = new Config.ItemLook();
		l.by = by;
		l.key = key;
		return l;
	}

	@Test
	void readsTheKindFromTheLastLine() {
		assertEquals("SWORD", ItemKinds.fromLore(List.of("Damage: +260", "", "LEGENDARY DUNGEON SWORD")));
		assertEquals("SWORD", ItemKinds.fromLore(List.of("a MYTHIC DUNGEON LONGSWORD a")));
		assertEquals("FISHING ROD", ItemKinds.fromLore(List.of("EPIC FISHING ROD")));
		assertEquals("", ItemKinds.fromLore(List.of("RARE HATCESSORY")));
		assertEquals("", ItemKinds.fromLore(List.of()));
	}

	@Test
	void theMostExactLookCounts() {
		ItemKinds.About hyperion = new ItemKinds.About("HYPERION", "SWORD", "Heroic Hyperion", false);
		Config.ItemLook item = look(Config.ItemLook.ITEM, "HYPERION");
		Config.ItemLook name = look(Config.ItemLook.NAME, "heroic");
		Config.ItemLook kind = look(Config.ItemLook.KIND, "SWORD");
		assertSame(item, ItemKinds.find(List.of(kind, name, item), hyperion));
		assertSame(name, ItemKinds.find(List.of(kind, name), hyperion));
		item.on = false;
		assertSame(kind, ItemKinds.find(List.of(item, kind), hyperion));
		assertNull(ItemKinds.find(List.of(look(Config.ItemLook.KIND, "BOW")), hyperion));
	}
}
