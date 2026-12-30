package dev.skymochi.update;

import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.gui.Theme;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Tells that there is a newer version, what is new in it, and how to get it. */
public final class UpdateScreen extends Screen {
	private static final int LINE = 11;
	/** Everything around the list: title, versions, buttons and the line under them. */
	private static final int AROUND = 96;
	/** What the line under the buttons takes of that. */
	private static final int SKIP = 12;

	private record Line(String text, boolean first) {
	}

	private record Button(String text, int x, int y, int w, int h, Runnable click) {
		boolean isOver(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final Screen parent;
	private final Updates.Release release;
	private final List<Line> lines = new ArrayList<>();
	private final List<Button> buttons = new ArrayList<>();
	private boolean downloaded;
	private int px;
	private int py;
	private int pw;
	private int ph;
	private float openAnim;
	private long lastFrame = System.nanoTime();

	public UpdateScreen(Screen parent, Updates.Release release) {
		super(Component.literal("Update available"));
		this.parent = parent;
		this.release = release;
	}

	/** Where this mod's own file is, or null when it does not come from one. */
	private static Path jar() {
		return FabricLoader.getInstance().getModContainer(Skymochi.MOD_ID).map(m -> m.getOrigin()).filter(o -> o.getKind() == ModOrigin.Kind.PATH)
			.map(o -> o.getPaths().getFirst()).filter(p -> p.toString().endsWith(".jar")).orElse(null);
	}

	private static void openMods() {
		Path jar = jar();
		Util.getPlatform().openPath(jar == null ? FabricLoader.getInstance().getGameDir().resolve("mods") : jar.getParent());
	}

	private List<String> points() {
		if (!downloaded) return release.news();
		Path jar = jar();
		return List.of("Your browser downloads the new file.", "Close the game.", "Remove " + (jar == null ? "the old SkyMochi file" : jar.getFileName()) + " from your mods folder.",
			"Put the new file there, and start the game again.");
	}

	@Override
	protected void init() {
		pw = Math.min(width - 16, 300);
		lines.clear();
		for (String s : points()) {
			boolean first = true;
			for (String part : Theme.wrap(s, pw - 40)) {
				lines.add(new Line(part, first));
				first = false;
			}
		}
		int around = downloaded ? AROUND - SKIP : AROUND;
		int room = Math.max(1, Math.min(12, (height - 16 - around) / LINE));
		if (lines.size() > room) {
			while (lines.size() >= room) lines.removeLast();
			lines.add(new Line("And more, see GitHub", true));
		}
		ph = around + lines.size() * LINE;
		px = (width - pw) / 2;
		py = (height - ph) / 2;

		buttons.clear();
		int gap = 4;
		int bw = (pw - 24 - 2 * gap) / 3;
		int by = py + ph - (downloaded ? 40 - SKIP : 40);
		buttons.add(downloaded ? new Button("Mods folder", px + 12, by, bw, 18, UpdateScreen::openMods) : new Button("Download", px + 12, by, bw, 18, this::download));
		buttons.add(new Button("See on GitHub", px + 12 + bw + gap, by, bw, 18, () -> Util.getPlatform().openUri(release.page())));
		buttons.add(new Button(downloaded ? "Done" : "Later", px + pw - 12 - bw, by, bw, 18, this::onClose));
		String skip = "Don't tell me about this one again";
		int sw = Theme.width(skip);
		if (!downloaded) buttons.add(new Button(skip, px + (pw - sw) / 2, py + ph - 17, sw, 12, this::skip));
	}

	private void download() {
		Util.getPlatform().openUri(release.file());
		downloaded = true;
		init();
	}

	private void skip() {
		Config.get().alerts.skippedUpdate = release.version();
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		Look l = Theme.look();
		long now = System.nanoTime();
		openAnim = Theme.approach(openAnim, 1, 10, Math.min(0.1F, (now - lastFrame) / 1.0E9F));
		lastFrame = now;

		g.pose().pushMatrix();
		g.pose().translate(0, (1 - openAnim) * 10);
		Theme.panel(g, px - 1, py - 1, pw + 2, ph + 2, l.accent);
		Theme.panel(g, px, py, pw, ph, l.sidebar | 0xFF000000);
		g.pose().pushMatrix();
		g.pose().translate(px + 12, py + 11);
		g.pose().scale(1.5F, 1.5F);
		Theme.text(g, downloaded ? "Almost there" : "Update available", 0, 0, l.accent);
		g.pose().popMatrix();
		Theme.text(g, Theme.cut("SkyMochi " + release.version() + " is out. You have " + Skymochi.version() + ".", pw - 24), px + 12, py + 30, l.text);
		int y = py + 47;
		int number = 0;
		for (Line line : lines) {
			if (line.first) Theme.text(g, downloaded ? ++number + "." : "•", px + 13, y, l.accent);
			Theme.text(g, line.text, px + 26, y, l.subtext);
			y += LINE;
		}
		for (int i = 0; i < buttons.size(); i++) {
			Button b = buttons.get(i);
			boolean over = b.isOver(mouseX, mouseY);
			if (i == 3) {
				Theme.text(g, b.text, b.x, b.y + 2, over ? l.text : l.muted);
				continue;
			}
			int color = i == 0 ? Theme.lerpColor(l.accent, l.accent2, over ? 0.6F : 0) : over ? l.cardHover : l.control;
			Theme.panel(g, b.x, b.y, b.w, b.h, color);
			Theme.centered(g, Theme.cut(b.text, b.w - 6), b.x + b.w / 2, b.y + 5, i == 0 ? Theme.on(color) : l.text);
		}
		g.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		for (Button b : buttons) {
			if (b.isOver(event.x(), event.y())) {
				b.click.run();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		Config.save();
		minecraft.gui.setScreen(parent);
	}
}
