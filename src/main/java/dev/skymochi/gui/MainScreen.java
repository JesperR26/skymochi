package dev.skymochi.gui;

import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.gui.tabs.Tabs;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class MainScreen extends Screen {
	private static final int SIDEBAR = 122;
	private static final int GROUP_H = 20;
	private static final int TAB_H = 15;
	private static final int HEAD = 38;
	private static int lastTab;

	private final Screen parent;
	private final List<Tabs.Group> groups = Tabs.groups();
	private final List<Tab> tabs = Tabs.all(groups);
	private final List<Rows.Row> rows = new ArrayList<>();
	private int tab;
	private Rows.Row active;
	private float scroll;
	private float scrollTarget;
	private float tabScroll;
	private float tabScrollTarget;
	private float tabBar = -1;
	private Popup popup;
	/** The page last open in each group, so going back to a group returns there. */
	private static final Map<String, Integer> REMEMBERED = new HashMap<>();
	private float openAnim;
	private long lastFrame = System.nanoTime();
	private boolean rebuild;
	/** The mouse went down in the column on the right. */
	private boolean turning;
	private int px;
	private int py;
	private int pw;
	private int ph;

	public MainScreen(Screen parent) {
		super(Component.literal("SkyMochi"));
		this.parent = parent;
		this.tab = Math.clamp(lastTab, 0, tabs.size() - 1);
	}

	public MainScreen(Screen parent, String tabName) {
		this(parent);
		for (int i = 0; i < tabs.size(); i++) {
			if (tabs.get(i).name.equalsIgnoreCase(tabName)) tab = lastTab = i;
		}
	}

	private void layout() {
		Look l = Theme.look();
		pw = Math.min(width - 16, l.menuWidth);
		ph = Math.min(height - 16, l.menuHeight);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
	}

	@Override
	protected void init() {
		layout();
		tabs.get(tab).opened();
		buildTab();
		int barTop = entryY(tab);
		if (barTop + TAB_H > tabsH()) tabScroll = tabScrollTarget = barTop + TAB_H - tabsH();
	}

	public void selectTab(int t) {
		if (t == tab || t < 0 || t >= tabs.size()) return;
		tab = lastTab = t;
		REMEMBERED.put(group(t).name(), t);
		scroll = scrollTarget = 0;
		tabs.get(tab).opened();
		buildTab();
	}

	/** Rebuilds the page after the current frame or click, keeping the scroll position. */
	public void refresh() {
		rebuild = true;
	}

	private void buildTab() {
		rebuild = false;
		rows.clear();
		tabs.get(tab).build(rows, this);
	}

	private int contentX() {
		return px + SIDEBAR + 12;
	}

	private int contentW() {
		return pw - SIDEBAR - 24 - side();
	}

	/** Room the column on the right takes, with the gap in front of it. */
	private int side() {
		int w = tabs.get(tab).side();
		return w == 0 ? 0 : w + 8;
	}

	private int sideX() {
		return contentX() + contentW() + 8;
	}

	private int contentH() {
		return ph - HEAD - 8;
	}

	private int tabsY() {
		return py + 32;
	}

	private int tabsH() {
		return ph - 32 - 18;
	}

	private int totalHeight() {
		int h = 0;
		for (Rows.Row r : rows) h += r.height();
		return h;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (rebuild) buildTab();
		layout();
		Look l = Theme.look();
		long now = System.nanoTime();
		float dt = Math.min(0.1F, (now - lastFrame) / 1.0E9F);
		lastFrame = now;
		openAnim = Theme.approach(openAnim, 1, 10, dt);

		int cx = contentX();
		int cw = contentW();
		for (Rows.Row r : rows) r.w = cw - 6;
		int total = totalHeight();
		int maxScroll = Math.max(0, total - contentH());
		scrollTarget = Math.clamp(scrollTarget, 0.0F, maxScroll);
		scroll = Theme.approach(scroll, scrollTarget, 16, dt);
		int lift = Math.round((1 - openAnim) * 10);
		int y0 = py + lift;

		g.fill(0, 0, width, height, Theme.withAlpha(0xFF08070C, (int) (l.backdrop * 2.55F * openAnim)));
		if (l.menuBorder) Theme.panel(g, px - 1, y0 - 1, pw + 2, ph + 2, l.line);
		drawBackground(g, l, y0);

		drawSidebar(g, l, y0, mouseX, mouseY, dt);

		Tab t = tabs.get(tab);
		String done = "Done";
		int dw = Theme.width(done) + 16;
		int dx = px + pw - dw - 10;
		int dy = y0 + 10;
		int realX = mouseX;
		int realY = mouseY;
		if (popup != null) mouseX = mouseY = -1000;
		boolean overDone = mouseX >= dx && mouseX < dx + dw && mouseY >= dy && mouseY < dy + 16;
		String path = group(tab).name() + "  ›  ";
		Theme.text(g, path, cx, y0 + 10, l.muted);
		Theme.text(g, t.name, cx + Theme.width(path), y0 + 10, l.text);
		Theme.text(g, Theme.cut(t.subtitle, dx - cx - 8), cx, y0 + 22, l.subtext);
		Theme.panel(g, dx, dy, dw, 16, overDone ? l.accent : l.control);
		Theme.centered(g, done, dx + dw / 2, dy + 4, overDone ? Theme.on(l.accent) : l.text);

		int top = y0 + HEAD;
		int bottom = top + contentH();
		g.enableScissor(cx - 2, top, cx + cw + 2, bottom);
		int yy = top - Math.round(scroll);
		boolean inside = mouseY >= top && mouseY < bottom;
		for (Rows.Row r : rows) {
			r.place(cx, yy, cw - 6);
			int h = r.height();
			if (yy + h >= top && yy <= bottom) r.draw(g, inside ? mouseX : -1, inside ? mouseY : -1, dt);
			yy += h;
		}
		g.disableScissor();
		if (maxScroll > 0) {
			int thumbH = Math.max(20, contentH() * contentH() / total);
			int thumbY = top + Math.round((contentH() - thumbH) * (scroll / maxScroll));
			g.fill(cx + cw - 2, top, cx + cw, bottom, Theme.withAlpha(l.line, 160));
			g.fill(cx + cw - 2, thumbY, cx + cw, thumbY + thumbH, l.accent);
		}
		if (side() > 0) t.drawSide(g, sideX(), top, t.side(), contentH());
		if (popup != null) {
			g.nextStratum();
			popup.draw(g, realX, realY, dt);
		}
	}

	/** Opens a list next to the control at the given box. */
	static void popup(int x, int y, int w, int h, List<String> options, int selected, IntUnaryOperator color, IntConsumer pick) {
		if (Minecraft.getInstance().gui.screen() instanceof MainScreen s) s.popup = new Popup(x, y, w, h, options, selected, color, pick, s.width, s.height);
	}

	private void drawBackground(GuiGraphicsExtractor g, Look l, int y0) {
		boolean image = l.background == 2 && Backgrounds.draw(g, l.image, px, y0, pw, ph, l.panel >>> 24);
		if (image) {
			g.fill(px, y0, px + pw, y0 + ph, Theme.withAlpha(l.panel, (int) (l.imageDim * 2.55F)));
			g.fill(px, y0, px + SIDEBAR, y0 + ph, Theme.withAlpha(l.sidebar, 150));
		} else if (l.background == 1) {
			int c = l.corners;
			// Keep the corners cut by drawing the gradient in the same steps a flat panel uses.
			Theme.panel(g, px, y0, pw, Math.max(4, c * 2), l.gradientTop);
			Theme.panel(g, px, y0 + ph - Math.max(4, c * 2), pw, Math.max(4, c * 2), l.gradientBottom);
			clearGradient(g, l, y0, c);
		} else {
			Theme.panel(g, px, y0, pw, ph, l.panel);
			g.fill(px + 2, y0, px + SIDEBAR, y0 + ph, l.sidebar);
		}
		g.fill(px + SIDEBAR, y0 + 6, px + SIDEBAR + 1, y0 + ph - 6, l.line);
	}

	private void clearGradient(GuiGraphicsExtractor g, Look l, int y0, int c) {
		int cap = Math.max(4, c * 2);
		g.fillGradient(px, y0 + cap, px + pw, y0 + ph - cap, l.gradientTop, l.gradientBottom);
	}

	private void drawSidebar(GuiGraphicsExtractor g, Look l, int y0, int mouseX, int mouseY, float dt) {
		Theme.text(g, "Sky", px + 12, y0 + 11, l.text);
		Theme.text(g, "Mochi", px + 12 + Theme.width("Sky"), y0 + 11, l.accent);
		g.fill(px + 12, y0 + 23, px + 40, y0 + 24, l.accent2);

		int all = groups.size() * GROUP_H + group(tab).tabs().size() * TAB_H + 4;
		int maxTabScroll = Math.max(0, all - tabsH());
		tabScrollTarget = Math.clamp(tabScrollTarget, 0.0F, maxTabScroll);
		tabScroll = Theme.approach(tabScroll, tabScrollTarget, 16, dt);
		if (tabBar < 0) tabBar = entryY(tab);
		tabBar = Theme.approach(tabBar, entryY(tab), 18, dt);

		int top = tabsY() + y0 - py;
		int base = top - Math.round(tabScroll);
		g.enableScissor(px, top, px + SIDEBAR, top + tabsH());
		int barY = base + Math.round(tabBar);
		Theme.panel(g, px + 20, barY, SIDEBAR - 26, TAB_H - 1, l.cardHover);
		g.fill(px + 20, barY + 3, px + 22, barY + TAB_H - 4, l.accent);
		int over = entryAt(mouseX, mouseY - (y0 - py));
		int yy = base;
		for (int i = 0; i < groups.size(); i++) {
			Tabs.Group group = groups.get(i);
			boolean open = group == group(tab);
			boolean lit = open || over == -2 - i;
			icon(g, group.icon(), yy, open ? l.accent : l.muted);
			Theme.text(g, group.name(), px + 29, yy + 6, lit ? l.text : l.subtext);
			yy += GROUP_H;
			if (!open) continue;
			for (Tab t : group.tabs()) {
				int n = tabs.indexOf(t);
				Theme.text(g, Theme.cut(t.name, SIDEBAR - 40), px + 29, yy + 3, n == tab ? l.accent : over == n ? l.text : l.subtext);
				yy += TAB_H;
			}
			yy += 4;
		}
		g.disableScissor();
		if (maxTabScroll > 0) {
			int thumb = Math.max(16, tabsH() * tabsH() / all);
			int thumbY = top + Math.round((tabsH() - thumb) * (tabScroll / maxTabScroll));
			g.fill(px + SIDEBAR - 3, thumbY, px + SIDEBAR - 2, thumbY + thumb, l.muted);
		}
		Theme.text(g, "v" + Skymochi.version(), px + 12, y0 + ph - 13, l.muted);
	}

	private void icon(GuiGraphicsExtractor g, Item icon, int y, int fallback) {
		// Items have no models or names until a world is joined, so the title screen gets a plain marker.
		if (BuiltInRegistries.ITEM.wrapAsHolder(icon).areComponentsBound()) {
			g.pose().pushMatrix();
			g.pose().translate(px + 12, y + 4);
			g.pose().scale(0.75F, 0.75F);
			g.item(new ItemStack(icon), 0, 0);
			g.pose().popMatrix();
		} else {
			Theme.panel(g, px + 15, y + 7, 6, 6, fallback);
		}
	}

	private Tabs.Group group(int t) {
		for (Tabs.Group g : groups) {
			if (g.tabs().contains(tabs.get(t))) return g;
		}
		return groups.getFirst();
	}

	/** Where page {@code t} sits in the sidebar when its group is open. */
	private int entryY(int t) {
		int y = 0;
		for (Tabs.Group g : groups) {
			y += GROUP_H;
			int i = g.tabs().indexOf(tabs.get(t));
			if (i >= 0) return y + i * TAB_H;
		}
		return 0;
	}

	/** The page under the mouse, -2 minus the index for a group, or -1 for nothing. */
	private int entryAt(double mx, double my) {
		if (mx < px + 6 || mx >= px + SIDEBAR - 6 || my < tabsY() || my >= tabsY() + tabsH()) return -1;
		int y = tabsY() - Math.round(tabScroll);
		for (int i = 0; i < groups.size(); i++) {
			if (my >= y && my < y + GROUP_H) return -2 - i;
			y += GROUP_H;
			if (groups.get(i) != group(tab)) continue;
			for (Tab t : groups.get(i).tabs()) {
				if (my >= y && my < y + TAB_H) return tabs.indexOf(t);
				y += TAB_H;
			}
			y += 4;
		}
		return -1;
	}

	private void clearFocus(Rows.Row except) {
		for (Rows.Row r : rows) {
			if (r != except) r.unfocus();
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		int button = event.button();
		if (popup != null) {
			Popup p = popup;
			if (p.click(mx, my) && popup == p) popup = null;
			return true;
		}
		for (Rows.Row r : rows) {
			if (r instanceof Rows.KeyBind k && k.listening) {
				k.click(mx, my, button);
				return true;
			}
		}
		int dw = Theme.width("Done") + 16;
		int dx = px + pw - dw - 10;
		if (mx >= dx && mx < dx + dw && my >= py + 10 && my < py + 26) {
			onClose();
			return true;
		}
		int entry = entryAt(mx, my);
		if (entry != -1) {
			clearFocus(null);
			if (entry >= 0) {
				selectTab(entry);
			} else if (groups.get(-2 - entry) != group(tab)) {
				Tabs.Group g = groups.get(-2 - entry);
				selectTab(REMEMBERED.getOrDefault(g.name(), tabs.indexOf(g.tabs().getFirst())));
			}
			return true;
		}
		int top = py + HEAD;
		turning = side() > 0 && mx >= sideX() && my >= top && my < top + contentH();
		if (my >= top && my < top + contentH()) {
			for (Rows.Row r : new ArrayList<>(rows)) {
				if (r.isOver(mx, my)) {
					clearFocus(r);
					active = r;
					r.click(mx, my, button);
					return true;
				}
			}
		}
		clearFocus(null);
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (popup != null) {
			popup.drag(event.y());
			return true;
		}
		if (turning) tabs.get(tab).dragSide(dx);
		if (active == null) return super.mouseDragged(event, dx, dy);
		active.drag(event.x(), event.y());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (popup != null) popup.release();
		turning = false;
		if (active != null) {
			active.release();
			active = null;
			Config.save();
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (popup != null) {
			popup.scrolled(scrollY);
		} else if (mx < px + SIDEBAR) {
			tabScrollTarget -= (float) scrollY * TAB_H;
		} else {
			scrollTarget -= (float) scrollY * 24;
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (popup != null) {
			if (popup.key(event)) popup = null;
			return true;
		}
		for (Rows.Row r : new ArrayList<>(rows)) {
			if (r.key(event)) return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (popup != null) {
			popup.chr(event);
			return true;
		}
		for (Rows.Row r : new ArrayList<>(rows)) {
			if (r.chr(event)) return true;
		}
		return super.charTyped(event);
	}

	/** Dropping a picture on the menu makes it the background. */
	@Override
	public void onFilesDrop(List<Path> files) {
		for (Path f : files) {
			if (Backgrounds.use(f)) {
				refresh();
				return;
			}
		}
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
