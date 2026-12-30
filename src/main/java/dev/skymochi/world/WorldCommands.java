package dev.skymochi.world;

import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Sizes.Hiding;
import dev.skymochi.config.Sizes.Rule;
import dev.skymochi.config.Undo;
import dev.skymochi.core.Chat;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.held.HandLooks;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** What the keys and commands for hands, sizes and codes do. */
public final class WorldCommands {
	private WorldCommands() {
	}

	/** Hides everyone, or shows them again. */
	public static void hidePlayers() {
		Sizes s = Config.get().sizes;
		boolean hidden = s.on && s.hiding.who != Hiding.NOBODY;
		if (hidden) {
			s.hiding.last = s.hiding.who;
			s.hiding.who = Hiding.NOBODY;
		} else {
			s.on = true;
			s.hiding.who = s.hiding.last;
		}
		Config.save();
		if (hidden) Chat.say("Other players are back.");
		else if (Limits.place() == Limits.Place.MINIGAME) Chat.say("Other players are hidden everywhere but in minigames.");
		else Chat.say(s.hiding.who == Hiding.CLOSE ? "Players close to you are hidden." : "Other players are hidden.");
	}

	public static void ownHand() {
		Config.Held h = Config.get().held;
		h.on = !h.on;
		Config.save();
		Chat.say(h.on ? "Your own hand is on." : "Your hand looks like the game has it.");
	}

	public static void hand(String name) {
		Config.Held look = HandLooks.find(name);
		if (look == null) {
			Chat.say("There is no hand called " + name + ". Try one of these: " + String.join(", ", HandLooks.names()) + ".");
			return;
		}
		HandLooks.use(look);
		Config.save();
		Chat.say("Your hand is now \"" + name + "\". /skymochi undo goes back.");
	}

	/** @param part one part, or an empty text for everything */
	public static void share(String part) {
		Share.Part one = Share.named(part);
		if (one == null && !part.isEmpty()) {
			Chat.say("You can share these: " + String.join(", ", List.of(Share.Part.values()).stream().map(p -> p.id).toList()) + ".");
			return;
		}
		Set<Share.Part> parts = one == null ? EnumSet.allOf(Share.Part.class) : EnumSet.of(one);
		String code = Share.code(Config.get(), parts);
		if (code == null) {
			Chat.say("There is nothing to share yet. Change something first.");
			return;
		}
		Minecraft.getInstance().keyboardHandler.setClipboard(code);
		Chat.say("Copied your code. Send it to a friend, who copies it and types /skymochi paste.");
	}

	/** Opens the page that shows what is in the copied code before anything changes. */
	public static void paste() {
		Minecraft.getInstance().gui.setScreen(new MainScreen(null, "Share"));
	}

	public static void undo() {
		String what = Undo.next();
		if (!Undo.back()) {
			Chat.say("There is nothing to undo.");
			return;
		}
		Config.save();
		Chat.say("Went back to before " + what + ".");
	}

	/** @param player a name, or an empty text for whoever you look at */
	public static void rule(String player) {
		Rule r;
		if (player.isEmpty()) {
			Entity e = Aim.at(Minecraft.getInstance());
			if (e == null) {
				Chat.say("Look at someone first, or type a name behind it.");
				return;
			}
			r = Aim.rule(e);
		} else {
			r = new Rule(Rule.PLAYER, player);
			r.size = Config.get().sizes.of(Sizes.Group.PLAYERS).copy();
		}
		Rules.add(r);
		Minecraft.getInstance().gui.setScreen(new MainScreen(null, "Rules"));
	}
}
