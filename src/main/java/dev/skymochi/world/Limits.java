package dev.skymochi.world;

import dev.skymochi.core.Sky;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * What Hypixel does not want. Its rules leave mods that change how others look alone as long as they give nobody an
 * edge, so there the mod holds itself back. Anywhere else everything goes.
 */
public final class Limits {
	public enum Place {
		FREE(""),
		SKYBLOCK("On Hypixel the camera stays within 4 blocks, and players don't get an outline"),
		DUNGEON("In Dungeons players can only get smaller, and everything else keeps its normal size"),
		MINIGAME("In Hypixel's minigames everyone but you keeps their normal size, and nobody is hidden");

		public final String note;

		Place(String note) {
			this.note = note;
		}
	}

	private static Place place = Place.FREE;
	/** For tests, which have no Hypixel. */
	private static Place pretend;

	private Limits() {
	}

	public static void tick(Minecraft mc) {
		place = pretend != null ? pretend : find(mc);
	}

	private static Place find(Minecraft mc) {
		if (mc.getConnection() == null || mc.hasSingleplayerServer()) return Place.FREE;
		ServerData server = mc.getCurrentServer();
		if (!isHypixel(server == null ? "" : server.ip, mc.getConnection().serverBrand())) return Place.FREE;
		if (!Sky.onSkyblock()) return Place.MINIGAME;
		return Sky.inArea("Catacombs") || Sky.location().startsWith("The Catacombs") ? Place.DUNGEON : Place.SKYBLOCK;
	}

	static boolean isHypixel(String address, String brand) {
		String a = address.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
		return a.equals("hypixel.net") || a.endsWith(".hypixel.net") || brand != null && brand.toLowerCase(Locale.ROOT).contains("hypixel");
	}

	public static Place place() {
		return place;
	}

	/** Whether this is the overlay of a pumpkin or powder snow, which stays in minigames. */
	public static boolean keepsOverlays() {
		return place == Place.MINIGAME;
	}

	public static boolean shortCamera() {
		return place != Place.FREE;
	}
}
