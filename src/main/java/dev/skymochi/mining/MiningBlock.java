package dev.skymochi.mining;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** Everything minable with a known block strength. */
public enum MiningBlock {
	RUBY("Ruby", 2500, Kind.GEM),
	AMBER("Amber", 3000, Kind.GEM),
	AMETHYST("Amethyst", 3000, Kind.GEM),
	JADE("Jade", 3000, Kind.GEM),
	SAPPHIRE("Sapphire", 3000, Kind.GEM),
	OPAL("Opal", 3000, Kind.GEM),
	TOPAZ("Topaz", 3500, Kind.GEM),
	JASPER("Jasper", 4000, Kind.GEM),
	AQUAMARINE("Aquamarine", 4000, Kind.GEM),
	CITRINE("Citrine", 4000, Kind.GEM),
	ONYX("Onyx", 4000, Kind.GEM),
	PERIDOT("Peridot", 4000, Kind.GEM),
	MITHRIL_GRAY("Mithril (gray)", 500, Kind.METAL),
	MITHRIL_GREEN("Mithril (prismarine)", 800, Kind.METAL),
	MITHRIL_BLUE("Mithril (blue)", 1500, Kind.METAL),
	TITANIUM("Titanium", 2000, Kind.METAL),
	UMBER("Umber", 5600, Kind.METAL),
	TUNGSTEN("Tungsten", 5600, Kind.METAL),
	GLACITE("Glacite", 6000, Kind.METAL),
	PURE_ORE("Pure ore blocks", 600, Kind.ORE),
	ORE("Ordinary ores", 30, Kind.ORE),
	SULPHUR("Sulphur", 500, Kind.ORE),
	OBSIDIAN("Obsidian", 500, Kind.ORE),
	HARD_STONE("Hard Stone", 50, Kind.BLOCK),
	END_STONE("End Stone", 30, Kind.BLOCK),
	COBBLESTONE("Cobblestone", 20, Kind.BLOCK);

	public enum Kind {
		GEM, METAL, ORE, BLOCK
	}

	private static final Map<String, MiningBlock> BY_ID = new HashMap<>();

	static {
		glass("red", RUBY);
		glass("orange", AMBER);
		glass("purple", AMETHYST);
		glass("lime", JADE);
		glass("light_blue", SAPPHIRE);
		glass("white", OPAL);
		glass("yellow", TOPAZ);
		glass("magenta", JASPER);
		glass("blue", AQUAMARINE);
		glass("brown", CITRINE);
		glass("black", ONYX);
		glass("green", PERIDOT);
		put(MITHRIL_GRAY, "gray_wool", "cyan_terracotta");
		put(MITHRIL_GREEN, "prismarine", "prismarine_bricks", "dark_prismarine");
		put(MITHRIL_BLUE, "light_blue_wool");
		put(TITANIUM, "polished_diorite");
		put(UMBER, "terracotta", "brown_terracotta", "smooth_red_sandstone");
		put(GLACITE, "packed_ice");
		put(PURE_ORE, "coal_block", "iron_block", "gold_block", "lapis_block", "redstone_block", "emerald_block", "diamond_block", "quartz_block");
		put(ORE, "coal_ore", "iron_ore", "gold_ore", "lapis_ore", "redstone_ore", "emerald_ore", "diamond_ore", "nether_quartz_ore");
		put(SULPHUR, "sponge");
		put(OBSIDIAN, "obsidian");
		put(END_STONE, "end_stone");
	}

	public final String label;
	public final int strength;
	public final Kind kind;

	MiningBlock(String label, int strength, Kind kind) {
		this.label = label;
		this.strength = strength;
		this.kind = kind;
	}

	private static void glass(String color, MiningBlock b) {
		put(b, color + "_stained_glass", color + "_stained_glass_pane");
	}

	private static void put(MiningBlock b, String... ids) {
		for (String id : ids) BY_ID.put(id, b);
	}

	/** Plain blocks break instantly at half the relative speed of ores. */
	public boolean oreLike() {
		return kind != Kind.BLOCK;
	}

	/** @param area the current island, because the same block means different things in different places */
	public static MiningBlock of(BlockState state, String area) {
		return of(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), area);
	}

	static MiningBlock of(String id, String area) {
		boolean glacite = area.equals("Dwarven Mines") || area.equals("Mineshaft") || area.equals("Glacite Tunnels");
		switch (id) {
			case "clay" -> {
				return glacite ? TUNGSTEN : HARD_STONE;
			}
			case "infested_cobblestone", "cobblestone_slab", "cobblestone_stairs" -> {
				return glacite ? TUNGSTEN : null;
			}
			case "cobblestone" -> {
				return area.equals("Mineshaft") ? TUNGSTEN : COBBLESTONE;
			}
			case "stone", "stone_bricks", "infested_stone", "andesite", "granite", "diorite" -> {
				return glacite || area.equals("Crystal Hollows") ? HARD_STONE : null;
			}
			default -> {
				return BY_ID.get(id);
			}
		}
	}
}
