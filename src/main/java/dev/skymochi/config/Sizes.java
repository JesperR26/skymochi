package dev.skymochi.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** How big everyone and everything looks, to you alone. Everything starts as the game has it. */
public class Sizes {
	public enum Group {
		YOU("You"),
		PLAYERS("Other players"),
		NPCS("NPCs"),
		MONSTERS("Monsters"),
		NEUTRAL("Neutral mobs"),
		ANIMALS("Animals"),
		BOSSES("Bosses"),
		STANDS("Armor stands and floating text"),
		DROPS("Dropped items"),
		OTHERS("Everything else");

		public final String title;

		Group(String title) {
			this.title = title;
		}
	}

	/** All in percent of normal. */
	public static class Size {
		public static final int SMALLEST = 10;
		public static final int BIGGEST = 300;
		public static final int BIGGEST_NAME = 500;
		public int height = 100;
		public int width = 100;
		/** The name above it. */
		public int name = 100;
		/** What it holds. */
		public int held = 100;

		public Size copy() {
			Size s = new Size();
			s.height = height;
			s.width = width;
			s.name = name;
			s.held = held;
			return s;
		}

		public boolean normal() {
			return height == 100 && width == 100 && name == 100 && held == 100;
		}

		void clamp() {
			height = Math.clamp(height, SMALLEST, BIGGEST);
			width = Math.clamp(width, SMALLEST, BIGGEST);
			name = Math.clamp(name, SMALLEST, BIGGEST_NAME);
			held = Math.clamp(held, SMALLEST, BIGGEST);
		}
	}

	/** One player, kind of mob or name that gets its own look. */
	public static class Rule {
		public static final int PLAYER = 0;
		public static final int KIND = 1;
		public static final int NAME = 2;
		/** Stands for everyone in your party. */
		public static final String PARTY = "@party";
		public static final int SHOW_LIKE_THE_REST = 0;
		public static final int SHOW_ALWAYS = 1;
		public static final int SHOW_NEVER = 2;
		public boolean on = true;
		public int by = PLAYER;
		/** A player name, the id of a kind of mob, or text in a name. Text between slashes is a regular expression. */
		public String who = "";
		public Size size = new Size();
		public int show = SHOW_LIKE_THE_REST;
		public boolean glow = false;
		public int color = 0xFFB84D;

		public Rule() {
		}

		public Rule(int by, String who) {
			this.by = by;
			this.who = who;
		}

		void clamp() {
			by = Math.clamp(by, 0, 2);
			show = Math.clamp(show, 0, 2);
			color &= 0xFFFFFF;
			if (who.length() > 100) who = who.substring(0, 100);
			if (size == null) size = new Size();
			size.clamp();
		}
	}

	/** How names look. */
	public static class Names {
		public static final int NORMAL = 0;
		public static final int NONE = 1;
		public static final int OWN = 2;
		public static final int FAR = 64;
		/** Names grow and shrink with whoever is under them. */
		public boolean follow = false;
		/** Your own name in F5. */
		public boolean own = false;
		public int background = NORMAL;
		public int color = 0x80000000;
		public boolean shadow = false;
		public boolean throughWalls = true;
		/** In blocks. The game stops at 64 itself. */
		public int distance = FAR;
		/** Names further away than this many blocks stay as big as they are there. */
		public boolean readable = false;
		public int readableFrom = 10;

		void clamp() {
			background = Math.clamp(background, 0, 2);
			distance = Math.clamp(distance, 4, FAR);
			readableFrom = Math.clamp(readableFrom, 3, 40);
		}
	}

	/** Other players out of the way. */
	public static class Hiding {
		public static final int NOBODY = 0;
		public static final int EVERYONE = 1;
		public static final int CLOSE = 2;
		public int who = NOBODY;
		/** What the key switches back on. */
		public int last = EVERYONE;
		public int radius = 5;
		/** See-through instead of gone. */
		public boolean ghost = false;
		public boolean party = true;
		/** Only on these islands. Empty means everywhere. */
		public Set<String> islands = new LinkedHashSet<>();

		void clamp() {
			who = Math.clamp(who, 0, 2);
			last = Math.clamp(last, 1, 2);
			if (who != NOBODY) last = who;
			radius = Math.clamp(radius, 1, 32);
			if (islands == null) islands = new LinkedHashSet<>();
			islands.removeIf(i -> i == null);
		}
	}

	public boolean on = true;
	public Map<Group, Size> groups = new LinkedHashMap<>();
	public List<Rule> rules = new ArrayList<>();
	public Names names = new Names();
	public Hiding hiding = new Hiding();
	/** Dropped items, in percent of what the game does. */
	public int spin = 100;
	public int bob = 100;
	/** Dropped items lie on the ground. */
	public boolean flat = false;

	public Size of(Group g) {
		return groups.computeIfAbsent(g, x -> new Size());
	}

	public void clamp() {
		if (groups == null) groups = new LinkedHashMap<>();
		Map<Group, Size> sorted = new LinkedHashMap<>();
		for (Group g : Group.values()) {
			Size s = groups.get(g);
			if (s == null) s = new Size();
			s.clamp();
			sorted.put(g, s);
		}
		groups = sorted;
		if (rules == null) rules = new ArrayList<>();
		rules.removeIf(r -> r == null || r.who == null || r.who.isBlank());
		if (rules.size() > 200) rules = new ArrayList<>(rules.subList(0, 200));
		rules.forEach(Rule::clamp);
		if (names == null) names = new Names();
		names.clamp();
		if (hiding == null) hiding = new Hiding();
		hiding.clamp();
		spin = Math.clamp(spin, 0, 400);
		bob = Math.clamp(bob, 0, 300);
	}
}
