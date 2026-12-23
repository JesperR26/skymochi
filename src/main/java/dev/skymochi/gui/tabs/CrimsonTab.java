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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

final class CrimsonTab extends Tab {
	/** Any other starrable item picked from the hand, or empty for the armor sets. */
	private static String heldId = "";
	private static String message = "";
	private static final List<String> MATERIALS = List.of("ESSENCE_CRIMSON", "KUUDRA_TEETH", "HEAVY_PEARL", "SKYBLOCK_COIN");

	CrimsonTab() {
		super("Crimson Gear", "Materials for starring and levelling Kuudra gear");
	}

	private static Config.Crimson c() {
		return Config.get().crimson;
	}

	private static CrimsonCalc.Materials needed() {
		if (!heldId.isEmpty()) return CrimsonCalc.starring(heldId, c().fromStars, c().toStars);
		return CrimsonCalc.upgradeAll(set(), piece(), c().fromTier, c().fromStars, c().toTier, c().toStars);
	}

	private static String set() {
		return CrimsonCalc.SETS.get(c().set);
	}

	private static String piece() {
		return CrimsonCalc.PIECES.get(c().piece);
	}

	private static double price(String id) {
		return id.equals("SKYBLOCK_COIN") ? 1 : Prices.get(id);
	}

	private static String name(String id) {
		return id.equals("SKYBLOCK_COIN") ? "Coins" : ItemNames.name(id);
	}

	private static double value(CrimsonCalc.Materials m) {
		return m.items.entrySet().stream().mapToDouble(e -> price(e.getKey()) * e.getValue()).sum();
	}

	/** Every material, also the ones this step does not need, so nothing looks forgotten. */
	private static List<InfoLine> lines() {
		CrimsonCalc.Materials m = needed();
		if (m.items.isEmpty()) return List.of(Parts.quiet("Nothing needed. Pick a higher star or tier"));
		List<InfoLine> out = new ArrayList<>();
		Set<String> ids = new LinkedHashSet<>(heldId.isEmpty() ? MATERIALS : List.of());
		ids.addAll(m.items.keySet());
		boolean unpriced = false;
		for (String id : ids) {
			long n = m.get(id);
			unpriced |= n > 0 && price(id) <= 0;
			String worth = id.equals("SKYBLOCK_COIN") || n == 0 ? "" : price(id) > 0 ? "  (" + Txt.compact(price(id) * n) + ")" : "  (no price)";
			out.add(InfoLine.of(name(id), n == 0 ? Parts.l().muted : Parts.l().text, n == 0 ? "none" : Txt.commas(n) + worth, n == 0 ? Parts.l().muted : Parts.l().text));
		}
		double total = value(m);
		if (c().buyPiece && heldId.isEmpty()) {
			for (String p : CrimsonCalc.pieces(piece())) {
				String id = CrimsonCalc.id(c().fromTier, set(), p);
				unpriced |= Prices.get(id) <= 0;
				total += Prices.get(id);
				out.add(InfoLine.of(ItemNames.name(id), Parts.l().text, "1" + (Prices.get(id) > 0 ? "  (" + Txt.compact(Prices.get(id)) + ")" : "  (no price)"), Parts.l().text));
			}
		}
		out.add(InfoLine.of("Total" + (unpriced ? " (some have no price)" : ""), Parts.l().accent, Txt.compact(total), Parts.l().accent));
		if (Goals.perHour() > 0) out.add(Parts.line("At your income", Txt.duration(total / Goals.perHour() * 3600)));
		return out;
	}

	private static List<InfoLine> steps() {
		List<InfoLine> out = new ArrayList<>();
		String p = CrimsonCalc.pieces(piece()).getFirst();
		for (CrimsonCalc.Step s : CrimsonCalc.steps(set(), p, c().fromTier, c().fromStars, c().toTier, c().toStars)) {
			out.add(InfoLine.of(s.name(), Parts.l().accent2, Txt.compact(value(s.cost())), Parts.l().text));
			List<String> parts = new ArrayList<>();
			s.cost().items.forEach((id, n) -> parts.add((n >= 100_000 ? Txt.compact(n) : Txt.commas(n)) + " " + name(id)));
			out.add(Parts.quiet("    " + String.join(", ", parts)));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Nothing needed"));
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
			rows.add(new Rows.Dropdown("Set", null, () -> CrimsonCalc.SETS, () -> c().set, v -> c().set = v).half().input());
			rows.add(new Rows.Dropdown("Piece", null, () -> CrimsonCalc.PIECES, () -> c().piece, v -> c().piece = v).half().input());
			rows.add(new Rows.Dropdown("From tier", null, () -> CrimsonCalc.TIERS, () -> c().fromTier, v -> {
				c().fromTier = v;
				fix();
			}).half().input());
		} else {
			rows.add(new Rows.Button(ItemNames.name(heldId), "Only stars for this item", "Back to armor", () -> {
				heldId = "";
				fix();
				screen.refresh();
			}));
		}
		if (heldId.isEmpty()) {
			rows.add(new Rows.Dropdown("To tier", null, () -> CrimsonCalc.TIERS, () -> c().toTier, v -> {
				c().toTier = v;
				c().fromTier = Math.min(c().fromTier, v);
				fix();
			}).half().input());
		}
		rows.add(new Rows.Slider("From stars", null, 0, 15, 1, () -> c().fromStars, v -> c().fromStars = v, v -> "" + v).half().input());
		rows.add(new Rows.Slider("To stars", null, 0, 15, 1, () -> c().toStars, v -> c().toStars = Math.min(v, maxTo()), v -> "" + v).half().input());
		rows.add(Parts.section("You need"));
		rows.add(new Rows.Info(CrimsonTab::lines));
		if (heldId.isEmpty()) {
			rows.add(new Rows.Toggle("Add the armor itself", "Counts the lowest price of the piece you start from", () -> c().buyPiece, v -> c().buyPiece = v));
			rows.add(Parts.section("Step by step, per piece"));
			rows.add(new Rows.Info(CrimsonTab::steps));
			rows.add(new Rows.Note("A piece needs 10 stars before it can go up a tier, and starts at 0 stars again after that."));
		}
		rows.add(Parts.priceWarning());
	}
}
