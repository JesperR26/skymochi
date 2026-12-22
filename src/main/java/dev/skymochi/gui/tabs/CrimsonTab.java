package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Items;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.crimson.CrimsonCalc;
import dev.skymochi.goals.Goals;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

final class CrimsonTab extends Tab {
	/** Any other starrable item picked from the hand, or empty for the armor sets. */
	private static String heldId = "";
	private static String message = "";

	CrimsonTab() {
		super("Crimson Gear", "Materials for starring and levelling Kuudra gear", net.minecraft.world.item.Items.BLAZE_POWDER);
	}

	private static Config.Crimson c() {
		return Config.get().crimson;
	}

	private static CrimsonCalc.Materials needed() {
		if (!heldId.isEmpty()) return CrimsonCalc.starring(heldId, c().fromStars, c().toStars);
		return CrimsonCalc.upgradeAll(CrimsonCalc.SETS.get(c().set), CrimsonCalc.PIECES.get(c().piece), c().fromTier, c().fromStars, c().toTier, c().toStars, c().fieryFee,
			c().infernalFee);
	}

	private static List<InfoLine> lines() {
		CrimsonCalc.Materials m = needed();
		List<InfoLine> out = new ArrayList<>();
		double total = 0;
		boolean unpriced = false;
		for (Map.Entry<String, Long> e : m.items.entrySet()) {
			boolean coins = e.getKey().equals("SKYBLOCK_COIN");
			double price = coins ? 1 : Prices.get(e.getKey());
			total += price * e.getValue();
			unpriced |= price <= 0;
			out.add(Parts.line(coins ? "Coins" : ItemNames.name(e.getKey()), Txt.commas(e.getValue()) + (coins || price <= 0 ? "" : "  (" + Txt.compact(price * e.getValue()) + ")")));
		}
		if (out.isEmpty()) return List.of(Parts.quiet("Nothing needed. Pick a higher star or tier"));
		out.add(InfoLine.of("Total" + (unpriced ? " (some have no price)" : ""), Parts.l().text, Txt.compact(total), Parts.l().accent));
		if (Goals.perHour() > 0) out.add(Parts.line("At your income", Txt.duration(total / Goals.perHour() * 3600)));
		if (heldId.isEmpty() && m.feeUnknown) out.add(InfoLine.of("Without the coin fee for Fiery or Infernal, fill it in below", Parts.l().warn));
		return out;
	}

	private static void read(MainScreen screen) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		ItemStack s = mc.player.getMainHandItem();
		String id = Items.id(s);
		int stars = Items.data(s).getIntOr("upgrade_level", 0);
		int[] split = CrimsonCalc.split(id);
		if (split != null) {
			heldId = "";
			c().set = split[0];
			c().piece = split[1];
			c().fromTier = split[2];
			c().fromStars = stars;
			c().toTier = Math.max(c().toTier, split[2]);
			message = "Read your " + Items.name(s);
		} else if (CrimsonCalc.known(id)) {
			heldId = id;
			c().fromStars = stars;
			c().toStars = CrimsonCalc.maxStars(id);
			message = "Read your " + Items.name(s);
		} else {
			message = "Hold a piece of Crimson Isle gear first";
		}
		fix();
		screen.refresh();
	}

	private static int maxTo() {
		if (!heldId.isEmpty()) return CrimsonCalc.maxStars(heldId);
		String piece = CrimsonCalc.PIECES.get(Math.min(3, c().piece));
		return CrimsonCalc.maxStars(CrimsonCalc.id(c().toTier, CrimsonCalc.SETS.get(c().set), piece));
	}

	private static void fix() {
		c().toTier = Math.max(c().toTier, c().fromTier);
		c().toStars = Math.min(c().toStars, maxTo());
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Button("Item in your hand", () -> message.isEmpty() ? "Fills in the piece, tier and stars" : message, () -> "Read", () -> read(screen)));
		if (heldId.isEmpty()) {
			rows.add(new Rows.Cycle("Set", null, () -> CrimsonCalc.SETS, () -> c().set, v -> c().set = v));
			rows.add(new Rows.Cycle("Piece", null, () -> CrimsonCalc.PIECES, () -> c().piece, v -> c().piece = v));
			rows.add(new Rows.Cycle("From tier", null, () -> CrimsonCalc.TIERS, () -> c().fromTier, v -> {
				c().fromTier = v;
				fix();
			}));
		} else {
			rows.add(new Rows.Button(ItemNames.name(heldId), "Only stars for this item", "Back to armor", () -> {
				heldId = "";
				fix();
				screen.refresh();
			}));
		}
		rows.add(new Rows.Slider("From stars", null, 0, 15, 1, () -> c().fromStars, v -> c().fromStars = v, v -> "" + v));
		if (heldId.isEmpty()) {
			rows.add(new Rows.Cycle("To tier", null, () -> CrimsonCalc.TIERS, () -> c().toTier, v -> {
				c().toTier = v;
				c().fromTier = Math.min(c().fromTier, v);
				fix();
			}));
		}
		rows.add(new Rows.Slider("To stars", null, 0, 15, 1, () -> c().toStars, v -> c().toStars = Math.min(v, maxTo()), v -> "" + v));
		rows.add(Parts.section("You need"));
		rows.add(new Rows.Info(CrimsonTab::lines));
		rows.add(Parts.prices());
		rows.add(Parts.section("Coin fees"));
		rows.add(new Rows.Note("A piece needs 10 stars before it can go up a tier, and starts at 0 stars again after that. Essence and teeth for every tier are filled in. "
			+ "The coin fees for Fiery and Infernal are not confirmed, so type what the game shows you."));
		rows.add(new Rows.Number("Burning to Fiery", "Per piece", "coins", () -> c().fieryFee, v -> c().fieryFee = (long) v));
		rows.add(new Rows.Number("Fiery to Infernal", "Per piece", "coins", () -> c().infernalFee, v -> c().infernalFee = (long) v));
	}
}
