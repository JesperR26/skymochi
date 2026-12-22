package dev.skymochi.core;

import com.google.gson.reflect.TypeToken;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns names seen in chat and menus into ids that have a price, and back. */
public final class ItemNames {
	private static final Pattern PET = Pattern.compile("^\\[Lvl (\\d+)] (.+)$");
	private static Map<String, String> byName;
	private static Map<String, String> byId;

	private ItemNames() {
	}

	private static void load() {
		if (byName != null) return;
		Map<String, String> raw = Resources.load("item_names.json", new TypeToken<Map<String, String>>() {
		});
		Map<String, String> names = new HashMap<>(raw.size() * 2);
		Map<String, String> ids = new HashMap<>(raw.size() * 2);
		raw.forEach((name, id) -> {
			names.put(name.toLowerCase(Locale.ROOT), id);
			ids.merge(id, name, (a, b) -> a.length() <= b.length() ? a : b);
		});
		byName = names;
		byId = ids;
	}

	/** Returns an empty string when the name is unknown. */
	public static String id(String name) {
		load();
		String n = Txt.clean(name).toLowerCase(Locale.ROOT);
		String id = byName.get(n);
		if (id != null) return id;
		// "Chimera I" on its own means the book.
		id = byName.get("enchanted book (" + n + ")");
		if (id != null) return id;
		Matcher m = PET.matcher(Txt.clean(name));
		if (m.matches()) return "LVL_1_LEGENDARY_" + m.group(2).toUpperCase(Locale.ROOT).replace(' ', '_');
		return "";
	}

	public static String name(String id) {
		load();
		String n = byId.get(id);
		if (n != null) return n;
		return Txt.title(id.replace("ENCHANTMENT_", "").replace("ATTRIBUTE_SHARD_", ""));
	}

	/** Items whose name contains every word typed, best matches first. */
	public static List<String> search(String query, int limit) {
		load();
		String q = query.toLowerCase(Locale.ROOT).trim();
		if (q.isEmpty()) return List.of();
		String[] words = q.split("\\s+");
		List<String> hits = new ArrayList<>();
		for (Map.Entry<String, String> e : byId.entrySet()) {
			String n = e.getValue().toLowerCase(Locale.ROOT);
			boolean all = true;
			for (String w : words) all &= n.contains(w);
			if (all) hits.add(e.getKey());
		}
		hits.sort((a, b) -> {
			String na = byId.get(a).toLowerCase(Locale.ROOT);
			String nb = byId.get(b).toLowerCase(Locale.ROOT);
			int c = Boolean.compare(nb.startsWith(q), na.startsWith(q));
			if (c != 0) return c;
			c = Integer.compare(na.length(), nb.length());
			return c != 0 ? c : na.compareTo(nb);
		});
		return hits.subList(0, Math.min(limit, hits.size()));
	}
}
