package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.fishing.TrophySpots;
import dev.skymochi.gui.Theme;
import dev.skymochi.mining.Nucleus;
import dev.skymochi.mining.Route;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Draws waypoint labels over the world. They are plain HUD text placed by the camera, so nothing in the world is drawn or changed. */
public final class Waypoints {
	/** How many stops after the next one are shown, faded. */
	private static final int AHEAD = 3;

	private Waypoints() {
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		Camera cam = mc.gameRenderer.mainCamera();
		if (!cam.isInitialized()) return;
		Matrix4f matrix = cam.getViewRotationProjectionMatrix(new Matrix4f());
		List<Route.Point> fishing = TrophySpots.shown();
		for (int i = fishing.size() - 1; i >= 0; i--) {
			draw(g, mc, cam, matrix, fishing.get(i), fishing.get(i).name(), i == 0 ? Theme.look().accent : Theme.withAlpha(Theme.look().hudText, 170), i == 0);
		}
		boolean here = Nucleus.here();
		if (!Config.get().mining.nucleus || !here && !Nucleus.customRoute()) return;
		Look l = Theme.look();
		List<Route.Point> route = Nucleus.route();
		for (int i = Math.min(AHEAD, route.size() - 1); i >= 0; i--) {
			int n = Nucleus.index() + i;
			if (n >= route.size()) {
				if (!Config.get().mining.waypointsLoop) continue;
				n -= route.size();
			}
			int color = i == 0 ? l.accent : Theme.withAlpha(l.hudText, 190 - i * 40);
			draw(g, mc, cam, matrix, route.get(n), (n + 1) + ". " + route.get(n).name(), color, i == 0);
		}
		if (here) {
			for (Route.Point p : Nucleus.places().values()) draw(g, mc, cam, matrix, p, p.name(), Theme.withAlpha(l.accent2, 220), false);
			if (Nucleus.missing().isEmpty()) draw(g, mc, cam, matrix, Nucleus.CENTRE, Nucleus.CENTRE.name(), l.good, true);
		}
	}

	/** Screen position in GUI pixels, or null when the point is behind the camera. */
	public static float[] project(Matrix4f matrix, double dx, double dy, double dz, int sw, int sh) {
		Vector4f v = matrix.transform(new Vector4f((float) dx, (float) dy, (float) dz, 1));
		if (v.w <= 0.05F) return null;
		return new float[]{(v.x / v.w + 1) / 2 * sw, (1 - v.y / v.w) / 2 * sh};
	}

	private static void draw(GuiGraphicsExtractor g, Minecraft mc, Camera cam, Matrix4f matrix, Route.Point p, String name, int color, boolean main) {
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		Vec3 at = cam.position();
		float[] s = project(matrix, p.x() - at.x, p.y() + 1 - at.y, p.z() - at.z, sw, sh);
		if (s == null) return;
		int x = Math.round(s[0]);
		int y = Math.round(s[1]);
		if (main) {
			// The next stop stays on the edge of the screen when you look away.
			x = Math.clamp(x, 20, sw - 20);
			y = Math.clamp(y, 20, sh - 40);
		} else if (x < -50 || x > sw + 50 || y < -20 || y > sh + 20) {
			return;
		}
		int r = main ? 4 : 2;
		for (int i = -r; i <= r; i++) g.fill(x - (r - Math.abs(i)), y + i, x + (r - Math.abs(i)) + 1, y + i + 1, color);
		String dist = Math.round(p.distance(mc.player.getX(), mc.player.getY(), mc.player.getZ())) + "m";
		Theme.hudText(g, name, x - Theme.width(name) / 2, y + r + 3, color);
		Theme.hudText(g, dist, x - Theme.width(dist) / 2, y + r + 13, Theme.withAlpha(Theme.look().hudText, 200));
	}
}
