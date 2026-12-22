package dev.skymochi.goals;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.session.SessionEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** "Can I afford it?" in hours at your current income. */
public final class Goals {
	public record Status(Config.Goal goal, double cost, double saved, double hours) {
		public boolean affordable() {
			return cost > 0 && saved >= cost;
		}

		public double fraction() {
			return cost <= 0 ? 0 : Math.min(1, saved / cost);
		}
	}

	private Goals() {
	}

	/** Coins go to the first goal, then whatever is left to the next, so later goals count from when the earlier ones are done. */
	static List<Status> solve(List<Config.Goal> goals, double money, double perHour, ToDoubleFunction<Config.Goal> cost) {
		List<Status> out = new ArrayList<>();
		double left = Math.max(0, money);
		double owed = 0;
		for (Config.Goal g : goals) {
			double c = cost.applyAsDouble(g);
			double saved = Math.min(left, c);
			left -= saved;
			owed += c - saved;
			double hours = owed <= 0 ? 0 : perHour > 0 ? owed / perHour : Double.POSITIVE_INFINITY;
			out.add(new Status(g, c, saved, c <= 0 ? Double.NaN : hours));
		}
		return out;
	}

	public static double cost(Config.Goal g) {
		return (g.customPrice > 0 ? g.customPrice : Prices.get(g.id)) * Math.max(1, g.amount);
	}

	public static double money() {
		Config.Goals c = Config.get().goals;
		return (c.countPurse ? Math.max(0, Sky.purse()) : 0) + c.bank;
	}

	public static double perHour() {
		Config.Goals c = Config.get().goals;
		return c.manualPerHour > 0 ? c.manualPerHour : Math.max(0, SessionEngine.steadyPerHour());
	}

	public static List<Status> statuses() {
		return solve(Config.get().goals.list, money(), perHour(), Goals::cost);
	}
}
