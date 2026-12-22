package dev.skymochi.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Tells features what is inside a server menu once its items have arrived, and again when they change. */
public final class Menus {
	public record Entry(int slot, ItemStack stack, String name, List<String> lore) {
	}

	public record View(String title, List<Entry> items) {
		public Entry named(String part) {
			for (Entry e : items) {
				if (e.name.contains(part)) return e;
			}
			return null;
		}
	}

	private static final List<Consumer<View>> LISTENERS = new ArrayList<>();
	private static Screen last;
	private static int lastHash;
	private static int sentHash;
	private static int stable;
	private static View view;
	private static long closedAt;
	private static String closedTitle = "";

	private Menus() {
	}

	public static void listen(Consumer<View> l) {
		LISTENERS.add(l);
	}

	/** The open server menu, or null. */
	public static View current() {
		return view;
	}

	public static boolean closedWithin(long ms) {
		return System.currentTimeMillis() - closedAt < ms;
	}

	public static String lastTitle() {
		return closedTitle;
	}

	public static void tick(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof InventoryScreen) {
			if (view != null || last != null) closedAt = System.currentTimeMillis();
			last = null;
			view = null;
			sentHash = 0;
			return;
		}
		AbstractContainerMenu menu = container.getMenu();
		closedTitle = Txt.strip(screen.getTitle().getString());
		int count = Math.max(0, menu.slots.size() - 36);
		int hash = 1;
		boolean any = false;
		for (int i = 0; i < count; i++) {
			ItemStack s = menu.slots.get(i).getItem();
			hash = hash * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s) * 31 + s.getCount());
			any |= !s.isEmpty();
		}
		if (screen != last || hash != lastHash) {
			last = screen;
			lastHash = hash;
			stable = 0;
			return;
		}
		// Items trickle in over a few packets; wait until two ticks pass without a change.
		if (++stable < 2 || !any || sentHash == hash) return;
		sentHash = hash;
		List<Entry> items = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			ItemStack s = menu.slots.get(i).getItem();
			if (!s.isEmpty()) items.add(new Entry(i, s, Items.name(s), Items.lore(s)));
		}
		view = new View(closedTitle, items);
		for (Consumer<View> l : LISTENERS) l.accept(view);
	}
}
