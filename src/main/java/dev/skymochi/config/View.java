package dev.skymochi.config;

/** The camera in F5 and what the game lays over your screen. Everything starts as the game has it. */
public class View {
	public static final int CROSSHAIR_NORMAL = 0;
	public static final int CROSSHAIR_BEHIND = 1;
	public static final int CROSSHAIR_ALWAYS = 2;
	public static final int CROSSHAIR_NEVER = 3;
	/** In tenths of a block. */
	public static final int NEAR = 10;
	public static final int NORMAL = 40;
	public static final int FAR = 200;

	public int distance = NORMAL;
	/** Scrolling with the key held moves the camera in F5. */
	public boolean scroll = true;
	public String scrollKey = "key.keyboard.left.alt";
	public boolean skipBehind = false;
	public boolean skipFront = false;
	public int crosshair = CROSSHAIR_NORMAL;

	/** How much of each is left, in percent. */
	public int pumpkin = 100;
	public int snow = 100;
	public int portal = 100;
	public int water = 100;
	public int spyglass = 100;
	public int fire = 100;
	public int fireHeight = 100;

	/** The item that pops up when a totem saves you, in percent. */
	public int totemSize = 100;
	public int totemTime = 100;
	/** Up or down. 50 is the edge of the screen. */
	public int totemHeight = 0;

	public void clamp() {
		distance = Math.clamp(distance, NEAR, FAR);
		if (scrollKey == null) scrollKey = "key.keyboard.left.alt";
		if (skipBehind && skipFront) skipFront = false;
		crosshair = Math.clamp(crosshair, 0, 3);
		pumpkin = Math.clamp(pumpkin, 0, 100);
		snow = Math.clamp(snow, 0, 100);
		portal = Math.clamp(portal, 0, 100);
		water = Math.clamp(water, 0, 100);
		spyglass = Math.clamp(spyglass, 0, 100);
		fire = Math.clamp(fire, 0, 100);
		fireHeight = Math.clamp(fireHeight, 0, 100);
		totemSize = Math.clamp(totemSize, 0, 200);
		totemTime = Math.clamp(totemTime, 0, 200);
		totemHeight = Math.clamp(totemHeight, -50, 50);
	}
}
