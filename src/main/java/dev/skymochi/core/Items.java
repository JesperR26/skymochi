package dev.skymochi.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Reads SkyBlock data off items. */
public final class Items {
	private Items() {
	}

	public static CompoundTag data(ItemStack stack) {
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		return d == null ? new CompoundTag() : d.copyTag();
	}

	/** The raw SkyBlock id, or an empty string for ordinary Minecraft items. */
	public static String id(ItemStack stack) {
		return stack.isEmpty() ? "" : data(stack).getStringOr("id", "");
	}

	/** The id prices use, which spells out pets, books, runes and shards. */
	public static String priceId(ItemStack stack) {
		if (stack.isEmpty()) return "";
		CompoundTag d = data(stack);
		String id = d.getStringOr("id", "");
		switch (id) {
			case "ENCHANTED_BOOK" -> {
				CompoundTag e = d.getCompoundOrEmpty("enchantments");
				if (e.keySet().size() == 1) {
					String k = e.keySet().iterator().next();
					return "ENCHANTMENT_" + k.toUpperCase(Locale.ROOT) + "_" + e.getIntOr(k, 1);
				}
			}
			case "PET" -> {
				String type = field(d.getStringOr("petInfo", ""), "type");
				String tier = field(d.getStringOr("petInfo", ""), "tier");
				if (!type.isEmpty()) return "LVL_1_" + tier + "_" + type;
			}
			case "RUNE", "UNIQUE_RUNE" -> {
				CompoundTag r = d.getCompoundOrEmpty("runes");
				if (!r.keySet().isEmpty()) {
					String k = r.keySet().iterator().next();
					return "RUNE_" + k + "_" + r.getIntOr(k, 1);
				}
			}
			case "ATTRIBUTE_SHARD" -> {
				CompoundTag a = d.getCompoundOrEmpty("attributes");
				if (!a.keySet().isEmpty()) return "ATTRIBUTE_SHARD_" + a.keySet().iterator().next().toUpperCase(Locale.ROOT);
			}
			default -> {
			}
		}
		return id;
	}

	private static String field(String json, String key) {
		int i = json.indexOf("\"" + key + "\"");
		if (i < 0) return "";
		int a = json.indexOf('"', json.indexOf(':', i) + 1);
		int b = json.indexOf('"', a + 1);
		return a < 0 || b < 0 ? "" : json.substring(a + 1, b);
	}

	public static String name(ItemStack stack) {
		return Txt.strip(stack.getHoverName().getString());
	}

	public static List<String> lore(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) return List.of();
		List<String> out = new ArrayList<>(lore.lines().size());
		for (Component c : lore.lines()) out.add(Txt.strip(c.getString()));
		return out;
	}
}
