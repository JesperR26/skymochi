package dev.skymochi.mining;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A list of spots, the order to visit them in, and reading them from the clipboard. */
public final class Route {
	private static final Pattern COORDS = Pattern.compile("(-?\\d+)[,\\s]+(-?\\d+)[,\\s]+(-?\\d+)(?:[,\\s]+(\\S.*))?");

	public record Point(double x, double y, double z, String name) {
		public double distance(Point o) {
			return distance(o.x, o.y, o.z);
		}

		public double distance(double ox, double oy, double oz) {
			return Math.sqrt((x - ox) * (x - ox) + (y - oy) * (y - oy) + (z - oz) * (z - oz));
		}
	}

	private Route() {
	}

	/**
	 * Shortest-looking order from a starting point: nearest neighbour, then crossing legs are untangled. Good enough for a few dozen spots and
	 * instant.
	 */
	public static List<Point> order(List<Point> points, Point from) {
		List<Point> left = new ArrayList<>(points);
		List<Point> out = new ArrayList<>();
		Point at = from;
		while (!left.isEmpty()) {
			Point best = left.getFirst();
			for (Point p : left) {
				if (p.distance(at) < best.distance(at)) best = p;
			}
			left.remove(best);
			out.add(best);
			at = best;
		}
		boolean better = true;
		for (int pass = 0; better && pass < 20; pass++) {
			better = false;
			for (int i = 0; i < out.size() - 1; i++) {
				for (int j = i + 1; j < out.size(); j++) {
					Point a = i == 0 ? from : out.get(i - 1);
					double before = a.distance(out.get(i)) + (j + 1 < out.size() ? out.get(j).distance(out.get(j + 1)) : 0);
					double after = a.distance(out.get(j)) + (j + 1 < out.size() ? out.get(i).distance(out.get(j + 1)) : 0);
					if (after + 1e-6 < before) {
						java.util.Collections.reverse(out.subList(i, j + 1));
						better = true;
					}
				}
			}
		}
		return out;
	}

	public static double length(List<Point> points, Point from) {
		double sum = 0;
		Point at = from;
		for (Point p : points) {
			sum += at.distance(p);
			at = p;
		}
		return sum;
	}

	/** Accepts the common ordered-waypoint JSON or plain lines like "123 64 -20 Name". */
	public static List<Point> parse(String text) {
		List<Point> out = new ArrayList<>();
		String t = text == null ? "" : text.trim();
		if (t.startsWith("[")) {
			try {
				JsonArray a = new Gson().fromJson(t, JsonArray.class);
				for (JsonElement e : a) {
					JsonObject o = e.getAsJsonObject();
					if (!o.has("x") || !o.has("y") || !o.has("z")) continue;
					String name = "";
					if (o.has("options") && o.getAsJsonObject("options").has("name")) name = o.getAsJsonObject("options").get("name").getAsString();
					else if (o.has("name")) name = o.get("name").getAsString();
					out.add(new Point(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble(), name.isEmpty() ? "" + (out.size() + 1) : name));
				}
			} catch (RuntimeException e) {
				return new ArrayList<>();
			}
			return out;
		}
		for (String line : t.split("\\R")) {
			Matcher m = COORDS.matcher(line);
			if (!m.find()) continue;
			out.add(new Point(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
				m.group(4) == null ? "" + (out.size() + 1) : m.group(4).trim()));
		}
		return out;
	}

	public static String export(List<Point> points) {
		JsonArray a = new JsonArray();
		for (Point p : points) {
			JsonObject o = new JsonObject();
			o.addProperty("x", (int) Math.floor(p.x));
			o.addProperty("y", (int) Math.floor(p.y));
			o.addProperty("z", (int) Math.floor(p.z));
			JsonObject n = new JsonObject();
			n.addProperty("name", p.name);
			o.add("options", n);
			a.add(o);
		}
		return a.toString();
	}
}
