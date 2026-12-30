package dev.skymochi.held;

import dev.skymochi.config.Config;
import dev.skymochi.core.Items;
import dev.skymochi.core.Txt;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** What kind of thing an item is. SkyBlock says so on the last line of the text under an item. */
public final class ItemKinds {
	public static final Map<String, String> TITLES = new LinkedHashMap<>();
	private static final Pattern RARITY = Pattern.compile("\\b(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)\\b((?: [A-Z]{2,})*)");
	/** A stack never changes what it is, so once per stack is enough. */
	private static final Map<ItemStack, About> KNOWN = new WeakHashMap<>();

	static {
		TITLES.put("SWORD", "Swords");
		TITLES.put("BOW", "Bows");
		TITLES.put("AXE", "Axes");
		TITLES.put("PICKAXE", "Pickaxes");
		TITLES.put("DRILL", "Drills");
		TITLES.put("GAUNTLET", "Gauntlets");
		TITLES.put("SHOVEL", "Shovels");
		TITLES.put("HOE", "Hoes");
		TITLES.put("FISHING ROD", "Fishing rods");
		TITLES.put("WAND", "Wands");
		TITLES.put("BLOCK", "Blocks and heads");
	}

	private ItemKinds() {
	}

	/** @param id the SkyBlock id, or the one of the game such as minecraft:stick */
	public record About(String id, String kind, String name, boolean shortbow) {
	}

	public static About of(ItemStack stack) {
		About a = KNOWN.get(stack);
		if (a == null) KNOWN.put(stack, a = read(stack));
		return a;
	}

	private static About read(ItemStack stack) {
		String id = Items.id(stack);
		if (id.isEmpty()) id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		List<String> lore = Items.lore(stack);
		String kind = fromLore(lore);
		if (kind.isEmpty()) kind = fromGame(stack);
		return new About(id, kind, Items.name(stack), lore.stream().anyMatch(l -> l.toLowerCase(Locale.ROOT).startsWith("shortbow")));
	}

	static String fromLore(List<String> lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			Matcher m = RARITY.matcher(Txt.clean(lore.get(i)));
			if (!m.find()) continue;
			String kind = m.group(1).replace(" DUNGEON", "").trim();
			return switch (kind) {
				case "LONGSWORD" -> "SWORD";
				case "SHORTBOW" -> "BOW";
				case "FISHING WEAPON" -> "FISHING ROD";
				default -> TITLES.containsKey(kind) ? kind : "";
			};
		}
		return "";
	}

	private static String fromGame(ItemStack stack) {
		if (stack.is(ItemTags.SWORDS)) return "SWORD";
		if (stack.is(ItemTags.PICKAXES)) return "PICKAXE";
		if (stack.is(ItemTags.AXES)) return "AXE";
		if (stack.is(ItemTags.SHOVELS)) return "SHOVEL";
		if (stack.is(ItemTags.HOES)) return "HOE";
		if (stack.is(net.minecraft.world.item.Items.BOW) || stack.is(net.minecraft.world.item.Items.CROSSBOW)) return "BOW";
		if (stack.is(net.minecraft.world.item.Items.FISHING_ROD)) return "FISHING ROD";
		return stack.getItem() instanceof BlockItem ? "BLOCK" : "";
	}

	/** The most exact look for an item: the item itself, then text in its name, then its kind. */
	static Config.ItemLook find(List<Config.ItemLook> looks, About a) {
		Config.ItemLook best = null;
		for (Config.ItemLook l : looks) {
			if (l.on && fits(l, a) && (best == null || rank(l) < rank(best))) best = l;
		}
		return best;
	}

	private static int rank(Config.ItemLook l) {
		return switch (l.by) {
			case Config.ItemLook.ITEM -> 0;
			case Config.ItemLook.NAME -> 1;
			default -> 2;
		};
	}

	private static boolean fits(Config.ItemLook l, About a) {
		return switch (l.by) {
			case Config.ItemLook.ITEM -> l.key.equals(a.id);
			case Config.ItemLook.NAME -> a.name.toLowerCase(Locale.ROOT).contains(l.key.toLowerCase(Locale.ROOT));
			default -> l.key.equals(a.kind);
		};
	}

	public static Config.ItemLook look(ItemStack stack) {
		List<Config.ItemLook> looks = Config.get().held.looks;
		return looks.isEmpty() || stack.isEmpty() ? null : find(looks, of(stack));
	}
}
