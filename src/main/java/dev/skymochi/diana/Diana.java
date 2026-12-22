package dev.skymochi.diana;

import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mythological Ritual events for the session engine. */
public final class Diana {
	private static final Pattern MOB = Pattern.compile("^(?:Oh|Uh oh|Yikes|Oi|Good Grief|Danger|Woah)! You dug out (?:an? )?([\\w\\s]+)!$");
	private static final Pattern COINS = Pattern.compile("^Wow! You dug out ([\\d,]+) coins!$");
	private static final Pattern DROP = Pattern.compile("^RARE DROP! You dug out an? (.+)!$");
	private static int sinceRare;

	private Diana() {
	}

	/** Returns true when the message was about Diana. */
	public static boolean onChat(String text) {
		if (text.startsWith("You dug out a Griffin Burrow!") || text.startsWith("You finished the Griffin burrow chain!")) {
			SessionEngine.noteDiana();
			SessionEngine.touch();
			return true;
		}
		Matcher m = COINS.matcher(text);
		if (m.matches()) {
			// The purse goes up as well, and that is what gets counted.
			SessionEngine.noteDiana();
			SessionEngine.touch();
			return true;
		}
		m = DROP.matcher(text);
		if (m.matches()) {
			SessionEngine.noteDiana();
			SessionEngine.addDrop(Activity.DIANA, m.group(1), Prices.sell(ItemNames.id(m.group(1))), -1);
			return true;
		}
		m = MOB.matcher(text);
		if (!m.matches()) return false;
		SessionEngine.noteDiana();
		SessionEngine.addKills(Activity.DIANA, 1);
		String mob = Txt.clean(m.group(1));
		if (mob.equals("Minos Inquisitor") || mob.equals("Sphinx") || mob.equals("Manticore") || mob.equals("King Minos")) {
			SessionEngine.addDrop(Activity.DIANA, mob, 0, sinceRare);
			sinceRare = 0;
		} else {
			sinceRare++;
		}
		return true;
	}
}
