package dev.skymochi.swap;

import dev.skymochi.config.Config;
import dev.skymochi.core.Chat;
import dev.skymochi.hud.ArmorHud;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Opens the Loadouts menu, clicks the other loadout of the pair and closes it again. */
public final class SwapHandler {
	private static final Pattern TITLE = Pattern.compile("\\((\\d+)/(\\d+)\\) Loadouts");
	private static final Pattern LOADOUT_NAME = Pattern.compile("^Loadout (\\d+)\\b");
	private static final Pattern LOCKED_NAME = Pattern.compile("^Loadout \\d+ Locked$");
	/** Where the loadouts are in the menu, in order. Every page has the next twelve. */
	private static final int[] PLACES = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};
	private static State state = State.IDLE;
	private static long stateSince;
	private static long readyAt;
	private static int previousContainerId = -1;
	private static int previousPage = -1;
	private static int pageTurns;
	private static int lastEquipped = -1;
	private static int target = -1;
	private static AbstractContainerMenu hiddenMenu;
	private static String hiddenTitle;

	private SwapHandler() {
	}

	public static boolean isActive() {
		return state != State.IDLE;
	}

	public static boolean isLoadoutsTitle(String title) {
		return TITLE.matcher(ChatFormatting.stripFormatting(title)).find();
	}

	public static void onHiddenMenuOpened(String title, AbstractContainerMenu menu) {
		hiddenTitle = title;
		hiddenMenu = menu;
	}

	public static void start(Minecraft mc) {
		if (state == State.IDLE && mc.player != null) {
			Config cfg = Config.get();
			if (cfg.setA == cfg.setB) {
				message(mc, "Set 1 and Set 2 are the same loadout (" + cfg.setA + "). Change one in /skymochi.");
			} else {
				target = -1;
				pageTurns = 0;
				previousContainerId = -1;
				previousPage = -1;
				hiddenMenu = null;
				hiddenTitle = null;
				mc.player.connection.sendCommand("loadouts");
				setState(State.WAIT_MENU);
			}
		}
	}

	public static void pump() {
		if (state != State.IDLE) {
			tick(Minecraft.getInstance());
		}
	}

	public static void tick(Minecraft mc) {
		if (state != State.IDLE) {
			if (mc.player == null) {
				reset();
			} else {
				Config cfg = Config.get();
				long now = System.currentTimeMillis();
				if (now - stateSince > cfg.timeout + cfg.ping * 2L) {
					message(mc, "Loadouts menu didn't respond, swap cancelled.");
					closeMenu(mc);
				} else {
					MenuView view = currentMenu(mc);
					switch (state) {
						case WAIT_MENU:
							if (view == null) {
								return;
							}

							if (view.menu.containerId == previousContainerId && view.page == previousPage) {
								return;
							}

							if (findLoadouts(view).isEmpty()) {
								return;
							}

							readyAt = now + cfg.ping;
							setState(State.WAIT_CLICK);
							break;
						case WAIT_CLICK:
							if (view == null) {
								reset();
								return;
							}

							if (now < readyAt) {
								return;
							}

							handleMenu(mc, view);
							break;
						case WAIT_CLOSE:
							if (now < readyAt) {
								return;
							}

							if (!cfg.closeAfterSwap && !cfg.hideMenu) {
								reset();
							} else {
								closeMenu(mc);
							}
					}
				}
			}
		}
	}

	private static void handleMenu(Minecraft mc, MenuView view) {
		Config cfg = Config.get();
		Map<Integer, LoadoutSlot> loadouts = findLoadouts(view);
		int equipped = -1;

		for (LoadoutSlot ls : loadouts.values()) {
			if (ls.equipped) {
				equipped = ls.number;
			}
		}

		if (equipped != -1) {
			lastEquipped = equipped;
		}

		if (target == -1) {
			int current = equipped != -1 ? equipped : lastEquipped;
			target = current == cfg.setA ? cfg.setB : cfg.setA;
		}

		LoadoutSlot slot = loadouts.get(target);
		if (slot == null) {
			turnPageOrFail(mc, view, loadouts);
		} else if (slot.locked) {
			message(mc, "Loadout " + target + " is locked.");
			closeMenu(mc);
		} else if (slot.unused) {
			message(mc, "Loadout " + target + " hasn't been set up yet.");
			closeMenu(mc);
		} else {
			if (slot.equipped) {
				target = target == cfg.setA ? cfg.setB : cfg.setA;
				lastEquipped = slot.number;
				LoadoutSlot other = loadouts.get(target);
				if (other == null) {
					turnPageOrFail(mc, view, loadouts);
					return;
				}

				slot = other;
			}

			click(mc, view.menu, slot.slotIndex);
			lastEquipped = target;
			ArmorHud.onSwap(target);
			if (cfg.chatFeedback) {
				message(mc, "Equipped loadout " + target + ".");
			}

			readyAt = System.currentTimeMillis() + cfg.ping;
			setState(State.WAIT_CLOSE);
		}
	}

	private static void turnPageOrFail(Minecraft mc, MenuView view, Map<Integer, LoadoutSlot> loadouts) {
		int min = loadouts.keySet().stream().min(Integer::compare).orElse(Integer.MAX_VALUE);
		String arrow = target < min ? "Previous Page" : "Next Page";
		int arrowSlot = findNamedSlot(view, arrow);
		if (arrowSlot != -1 && pageTurns < 4) {
			pageTurns++;
			previousContainerId = view.menu.containerId;
			previousPage = view.page;
			click(mc, view.menu, arrowSlot);
			setState(State.WAIT_MENU);
		} else {
			message(mc, "Couldn't find loadout " + target + " in the menu.");
			closeMenu(mc);
		}
	}

	private static void click(Minecraft mc, AbstractContainerMenu menu, int slotIndex) {
		if (mc.gameMode != null && mc.player != null) {
			mc.gameMode.handleContainerInput(menu.containerId, slotIndex, 0, ContainerInput.PICKUP, mc.player);
		}
	}

	private static void closeMenu(Minecraft mc) {
		if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) {
			mc.player.closeContainer();
		}

		reset();
	}

	private static void reset() {
		state = State.IDLE;
		hiddenMenu = null;
		hiddenTitle = null;
		target = -1;
	}

	private static void setState(State s) {
		state = s;
		stateSince = System.currentTimeMillis();
	}

	private static void message(Minecraft mc, String text) {
		Chat.say(text);
	}

	private static MenuView currentMenu(Minecraft mc) {
		String title;
		AbstractContainerMenu menu;
		if (mc.gui.screen() instanceof AbstractContainerScreen<?> screen) {
			title = screen.getTitle().getString();
			menu = screen.getMenu();
		} else {
			if (hiddenMenu == null || mc.player == null || mc.player.containerMenu != hiddenMenu) {
				return null;
			}

			title = hiddenTitle;
			menu = hiddenMenu;
		}

		Matcher m = TITLE.matcher(ChatFormatting.stripFormatting(title));
		return !m.find() ? null : new MenuView(menu, Integer.parseInt(m.group(1)));
	}

	private static int containerSlotCount(AbstractContainerMenu menu) {
		return Math.max(0, menu.slots.size() - 36);
	}

	/** Goes by place, because players can give a loadout any name. */
	private static Map<Integer, LoadoutSlot> findLoadouts(MenuView view) {
		Map<Integer, LoadoutSlot> result = new HashMap<>();
		int count = containerSlotCount(view.menu);

		for (int p = 0; p < PLACES.length && PLACES[p] < count; p++) {
			ItemStack stack = view.menu.slots.get(PLACES[p]).getItem();
			if (!stack.isEmpty() && !isFiller(stack)) {
				int number = (view.page - 1) * PLACES.length + p + 1;
				result.put(number, loadout(number, PLACES[p], stack));
			}
		}

		return result.isEmpty() ? findLoadoutsByName(view) : result;
	}

	/** In case Hypixel moves the loadouts to other places: the ones that still have their first name can be found. */
	private static Map<Integer, LoadoutSlot> findLoadoutsByName(MenuView view) {
		Map<Integer, LoadoutSlot> result = new HashMap<>();
		int count = containerSlotCount(view.menu);

		for (int i = 0; i < count; i++) {
			ItemStack stack = view.menu.slots.get(i).getItem();
			Matcher m = LOADOUT_NAME.matcher(clean(stack.getHoverName().getString()));
			if (!stack.isEmpty() && m.find()) {
				int number = Integer.parseInt(m.group(1));
				result.putIfAbsent(number, loadout(number, i, stack));
			}
		}

		return result;
	}

	private static LoadoutSlot loadout(int number, int slotIndex, ItemStack stack) {
		String lore = loreText(stack);
		boolean canEquip = lore.contains("Left-click to equip") || lore.contains("Click to equip");
		boolean locked = !canEquip && LOCKED_NAME.matcher(clean(stack.getHoverName().getString())).find();
		boolean unused = lore.contains("You must customize this loadout");
		boolean equipped = !locked && !unused && !canEquip;
		return new LoadoutSlot(number, slotIndex, equipped, locked, unused);
	}

	private static boolean isFiller(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("glass_pane");
	}

	private static int findNamedSlot(MenuView view, String name) {
		int count = containerSlotCount(view.menu);

		for (int i = 0; i < count; i++) {
			ItemStack stack = view.menu.slots.get(i).getItem();
			if (!stack.isEmpty() && clean(stack.getHoverName().getString()).contains(name)) {
				return i;
			}
		}

		return -1;
	}

	private static String loreText(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) {
			return "";
		}

		StringBuilder sb = new StringBuilder();

		for (Component line : lore.lines()) {
			sb.append(clean(line.getString())).append('\n');
		}

		return sb.toString();
	}

	private static String clean(String s) {
		String stripped = ChatFormatting.stripFormatting(s);
		return stripped == null ? "" : stripped.trim();
	}

	private record LoadoutSlot(int number, int slotIndex, boolean equipped, boolean locked, boolean unused) {
	}

	private record MenuView(AbstractContainerMenu menu, int page) {
	}

	private enum State {
		IDLE,
		WAIT_MENU,
		WAIT_CLICK,
		WAIT_CLOSE
	}
}
