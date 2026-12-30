package dev.skymochi.world;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Who is in your party, from what Hypixel says in chat. */
public final class Party {
	private static final String NAME = "(?:\\[[^]]+] ?)?([A-Za-z0-9_]{2,16})";
	private static final List<Pattern> JOINED = List.of(
		Pattern.compile("^" + NAME + " joined the party\\.$"),
		Pattern.compile("^You have joined " + NAME + "'s? party!$"),
		Pattern.compile("^Party Finder > " + NAME + " joined the (?:dungeon )?group! \\(.*\\)$"),
		Pattern.compile("^Party > " + NAME + ": .*$"),
		Pattern.compile("^The party was transferred to " + NAME + "(?: by .+| because .+)$"));
	private static final List<Pattern> LEFT = List.of(
		Pattern.compile("^" + NAME + " has left the party\\.$"),
		Pattern.compile("^" + NAME + " has been removed from the party\\.$"),
		Pattern.compile("^" + NAME + " was removed from your party because they disconnected\\.?$"),
		Pattern.compile("^Kicked " + NAME + " because they were offline\\.$"),
		Pattern.compile("^The party was transferred to .+ because " + NAME + " left$"));
	private static final Pattern LIST = Pattern.compile("^(?:Party (?:Leader|Moderators|Members): |You'll be partying with: )(.+)$");
	private static final Pattern ONE = Pattern.compile(NAME);
	private static final List<String> GONE = List.of("You left the party.", "You are not currently in a party.", "You are not in a party.");
	private static final Set<String> MEMBERS = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

	private Party() {
	}

	/** Takes one line of chat, without colors and icons. */
	public static void onChat(String line) {
		if (GONE.contains(line) || line.startsWith("You have been kicked from the party") || line.startsWith("The party was disbanded")
			|| line.endsWith(" has disbanded the party!")) {
			clear();
			return;
		}
		if (line.startsWith("Party Members (")) {
			// The start of /party list, which names everyone.
			clear();
			return;
		}
		Matcher list = LIST.matcher(line);
		if (list.matches()) {
			for (String part : list.group(1).split("[,●]| {2,}|(?<=[A-Za-z0-9_]) (?=\\[|[A-Za-z0-9_])")) {
				Matcher m = ONE.matcher(part.strip());
				if (m.matches()) MEMBERS.add(m.group(1));
			}
			return;
		}
		for (Pattern p : JOINED) {
			Matcher m = p.matcher(line);
			if (m.matches()) {
				// Joining someone else means a new party.
				if (line.startsWith("You have joined ")) clear();
				MEMBERS.add(m.group(1));
			}
		}
		for (Pattern p : LEFT) {
			Matcher m = p.matcher(line);
			if (m.matches()) MEMBERS.remove(m.group(1));
		}
	}

	public static void clear() {
		MEMBERS.clear();
	}

	public static boolean has(String player) {
		return MEMBERS.contains(player);
	}

	public static Collection<String> members() {
		return List.copyOf(MEMBERS);
	}
}
