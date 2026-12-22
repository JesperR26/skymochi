package dev.skymochi.test;

import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Server side of the tests: menus and items that look like the ones on SkyBlock. */
public class FakeSkyblock implements ModInitializer {
	public static volatile int equipped = 1;

	/** A menu nobody can take items from. */
	private static class Fake extends ChestMenu {
		private final java.util.function.IntConsumer clicked;

		Fake(int id, Inventory inv, SimpleContainer items, java.util.function.IntConsumer clicked) {
			super(MenuType.GENERIC_9x6, id, inv, items, 6);
			this.clicked = clicked;
		}

		@Override
		public void clicked(int slot, int button, ContainerInput input, Player player) {
			clicked.accept(slot);
		}
	}

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((d, access, env) -> d.register(Commands.literal("loadouts").executes(c -> {
			loadouts(c.getSource().getPlayerOrException());
			return 1;
		})));
	}

	public static ItemStack item(Item item, String name, String... lore) {
		ItemStack s = new ItemStack(item);
		s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		s.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore).<Component>map(Component::literal).toList()));
		return s;
	}

	public static ItemStack skyblock(Item item, String name, String id, java.util.function.Consumer<CompoundTag> extra) {
		ItemStack s = item(item, name);
		CompoundTag t = new CompoundTag();
		t.putString("id", id);
		extra.accept(t);
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		return s;
	}

	public static void open(ServerPlayer p, String title, List<ItemStack> items, java.util.function.IntConsumer clicked) {
		SimpleContainer box = new SimpleContainer(54);
		for (int i = 0; i < items.size(); i++) box.setItem(10 + i, items.get(i));
		p.openMenu(new SimpleMenuProvider((id, inv, player) -> new Fake(id, inv, box, clicked), Component.literal(title)));
	}

	private static void loadouts(ServerPlayer p) {
		List<ItemStack> l = new java.util.ArrayList<>();
		for (int i = 1; i <= 3; i++) l.add(item(Items.IRON_CHESTPLATE, "§aLoadout " + i, i == equipped ? "§aEquipped" : "§eLeft-click to equip!"));
		open(p, "(1/2) Loadouts", l, slot -> {
			if (slot >= 10 && slot <= 12) equipped = slot - 9;
		});
	}
}
