package dev.skymochi.session;

import dev.skymochi.core.Items;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Watches the inventory, sacks, purse and kill counter for anything gained. */
public final class Gains {
	private static final Pattern SACK = Pattern.compile("^\\s*([+-][\\d,]+) (.+) \\((.+)\\)$");
	/** Ticks to wait after a menu closes or a world loads before comparing again. */
	private static final int SETTLE = 10;

	private static Map<String, Integer> before;
	private static int settle = 40;
	private static double lastPurse = -1;
	private static long lastKills = -1;
	private static String lastWeapon = "";
	private static Object lastLevel;

	private Gains() {
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null || !Sky.onSkyblock()) {
			before = null;
			lastPurse = -1;
			return;
		}
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			settle = 60;
			before = null;
			lastPurse = -1;
		}
		boolean menuOpen = mc.player.containerMenu != mc.player.inventoryMenu || mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>;
		if (menuOpen) settle = SETTLE;
		if (settle > 0) {
			settle--;
			before = null;
			lastPurse = -1;
			return;
		}
		inventory(mc);
		purse();
		kills(mc);
	}

	private static Map<String, Integer> snapshot(Inventory inv) {
		Map<String, Integer> now = new HashMap<>();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack s = inv.getItem(i);
			String id = Items.priceId(s);
			if (!id.isEmpty() && !id.equals("SKYBLOCK_MENU")) now.merge(id, s.getCount(), Integer::sum);
		}
		return now;
	}

	private static void inventory(Minecraft mc) {
		Map<String, Integer> now = snapshot(mc.player.getInventory());
		Map<String, Integer> old = before;
		before = now;
		// Dungeon and Kuudra pickups are not loot; their chests are counted when opened.
		if (old == null || SessionEngine.activity() == Activity.DUNGEON || SessionEngine.activity() == Activity.KUUDRA) return;
		diff(old, now).forEach((id, n) -> {
			// Losing something only counts when it was gained this session, so using up old stock is not a loss.
			if (n > 0 || SessionEngine.session().items.getOrDefault(id, 0) > 0) SessionEngine.addItem(id, n);
		});
	}

	static Map<String, Integer> diff(Map<String, Integer> old, Map<String, Integer> now) {
		Map<String, Integer> out = new HashMap<>();
		Set<String> ids = new HashSet<>(old.keySet());
		ids.addAll(now.keySet());
		for (String id : ids) {
			int d = now.getOrDefault(id, 0) - old.getOrDefault(id, 0);
			if (d != 0) out.put(id, d);
		}
		return out;
	}

	private static void purse() {
		double p = Sky.purse();
		if (p >= 0 && lastPurse >= 0 && p > lastPurse) SessionEngine.addCoins(p - lastPurse);
		lastPurse = p;
	}

	/** Weapons with Book of Stats count their kills; that covers mobs that say nothing in chat. */
	private static void kills(Minecraft mc) {
		ItemStack held = mc.player.getMainHandItem();
		var data = Items.data(held);
		String weapon = data.getStringOr("uuid", data.getStringOr("id", ""));
		long k = data.getLongOr("stats_book", data.getIntOr("stats_book", -1));
		if (k >= 0 && weapon.equals(lastWeapon) && lastKills >= 0 && k > lastKills) {
			SessionEngine.noteCombat();
			Activity a = SessionEngine.activity();
			if (a != Activity.SLAYER && a != Activity.DUNGEON && a != Activity.DIANA && a != Activity.KUUDRA && a != Activity.SAFARI && a != Activity.FISHING) {
				SessionEngine.addKills(a, (int) (k - lastKills));
			}
		}
		lastKills = k;
		lastWeapon = weapon;
	}

	/** Coins changed for a reason that is already accounted for, such as paying for a slayer. */
	public static void forgetPurse() {
		lastPurse = -1;
	}

	/** Reads the hover text of "[Sacks] +1,234 items". */
	public static void onChat(Component message, String text) {
		if (!text.startsWith("[Sacks]")) return;
		// Items moved into sacks by hand were already in the inventory.
		if (Menus.closedWithin(12_000) && Menus.lastTitle().contains("Sack")) return;
		if (SessionEngine.activity() == Activity.DUNGEON || SessionEngine.activity() == Activity.KUUDRA) return;
		Set<String> hovers = new HashSet<>();
		collect(message, hovers);
		for (String h : hovers) {
			for (String line : h.split("\n")) {
				Matcher m = SACK.matcher(Txt.clean(line));
				if (!m.matches()) continue;
				String id = ItemNames.id(m.group(2));
				int n = (int) Txt.num(m.group(1).substring(1)) * (m.group(1).startsWith("-") ? -1 : 1);
				if (id.isEmpty() || n == 0) continue;
				if (n > 0 || SessionEngine.session().items.getOrDefault(id, 0) > 0) SessionEngine.addItem(id, n);
			}
		}
	}

	private static void collect(Component c, Set<String> out) {
		if (c.getStyle().getHoverEvent() instanceof HoverEvent.ShowText show) out.add(show.value().getString());
		for (Component s : c.getSiblings()) collect(s, out);
	}
}
