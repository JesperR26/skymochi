package dev.skymochi.session;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Totals for one activity. Plain data plus arithmetic, so it can be tested without the game. */
public class Session {
	private static final int MAX_DROPS = 50;

	public static class Drop {
		public String name;
		public double value;
		/** Kills or runs since the previous one, or -1 when that is not tracked. */
		public int after = -1;
		public long at;

		public Drop() {
		}

		public Drop(String name, double value, int after, long at) {
			this.name = name;
			this.value = value;
			this.after = after;
			this.at = at;
		}
	}

	public long activeMs;
	public int kills;
	public double coins;
	public double costs;
	/** Chest keys and Kismet Feathers used, already part of {@link #costs}. */
	public int keys;
	public int kismets;
	public Map<String, Integer> items = new LinkedHashMap<>();
	public Map<String, Double> xp = new LinkedHashMap<>();
	public List<Drop> drops = new ArrayList<>();
	/** Average value of the rare drops the kills so far should have given. */
	public double averageLuck;
	/** Ids counted in {@link #averageLuck}, which must not be counted twice. */
	public java.util.Set<String> luckItems = new java.util.LinkedHashSet<>();

	public double hours() {
		return activeMs / 3_600_000.0;
	}

	/** Rates in the first minute jump around wildly, so they are measured over at least one minute. */
	private double rateHours() {
		return Math.max(activeMs, 60_000) / 3_600_000.0;
	}

	public double perHour(double total) {
		return activeMs <= 0 ? 0 : total / rateHours();
	}

	public void addItem(String id, int n) {
		int now = items.getOrDefault(id, 0) + n;
		if (now == 0) {
			items.remove(id);
		} else {
			items.put(id, now);
		}
	}

	public double itemValue(ToDoubleFunction<String> price) {
		double v = 0;
		for (Map.Entry<String, Integer> e : items.entrySet()) v += Math.max(0, e.getValue()) * price.applyAsDouble(e.getKey());
		return v;
	}

	/** What was really earned. */
	public double profit(ToDoubleFunction<String> price) {
		return itemValue(price) + coins - costs;
	}

	/** What this would be with average luck: common loot as it fell, rare drops at their long-term average. */
	public double averageProfit(ToDoubleFunction<String> price) {
		double v = 0;
		for (Map.Entry<String, Integer> e : items.entrySet()) {
			if (!luckItems.contains(e.getKey())) v += Math.max(0, e.getValue()) * price.applyAsDouble(e.getKey());
		}
		return v + coins - costs + averageLuck;
	}

	public void addDrop(Drop d) {
		drops.add(d);
		if (drops.size() > MAX_DROPS) drops.removeFirst();
	}

	public boolean isEmpty() {
		return activeMs < 1000 && items.isEmpty() && kills == 0 && xp.isEmpty() && coins == 0;
	}

	/** Repairs fields a hand-edited or older file may lack. */
	public void fix() {
		if (items == null) items = new LinkedHashMap<>();
		if (xp == null) xp = new LinkedHashMap<>();
		if (drops == null) drops = new ArrayList<>();
		if (luckItems == null) luckItems = new java.util.LinkedHashSet<>();
		drops.removeIf(d -> d == null || d.name == null);
	}
}
