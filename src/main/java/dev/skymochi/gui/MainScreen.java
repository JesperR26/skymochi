package dev.skymochi.gui;

import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.gui.tabs.Tabs;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import org.lwjgl.glfw.GLFW;

public class MainScreen extends Screen {
	private static final int SIDEBAR = 122;
	private static final int GROUP_H = 20;
	private static final int TAB_H = 15;
	private static final int HEAD = 38;
	/** Where the list of pages starts, under the name and the search box. */
	private static final int LIST = 50;
	private static final int MAX_FOUND = 40;
	private static int lastTab;

	private final Screen parent;
	private final List<Tabs.Group> groups = Tabs.groups();
	private final List<Tab> tabs = Tabs.all(groups);
	private final List<Rows.Row> rows = new ArrayList<>();
	private int tab;
	private Rows.Row active;
	/** What is in the search box. Anything in it replaces the page with matching settings. */
	private String query = "";
	private boolean searching;
	private float caret;
	private int found;
	/** Until when typed letters are ignored, because the key was meant for something else. */
	private long deafUntil = System.currentTimeMillis() + 100;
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
		if (t < 0 || t >= tabs.size() || t == tab && query.isEmpty()) return;
		tab = lastTab = t;
		query = "";
		searching = false;
		REMEMBERED.put(group(t).name(), t);
		scroll = scrollTarget = 0;
		tabs.get(tab).opened();
		buildTab();
	}

	/** Opens a page by its name. */
	public void open(String name) {
		for (int i = 0; i < tabs.size(); i++) {
			if (tabs.get(i).name.equals(name)) selectTab(i);
		}
	}

	/** Rebuilds the page after the current frame or click, keeping the scroll position. */
	public void refresh() {
		rebuild = true;
	}

	private void buildTab() {
		rebuild = false;
		rows.clear();
		if (query.isBlank()) {
			String page = "";
			boolean closed = false;
			for (Rows.Row r : build(tabs.get(tab))) {
				if (r instanceof Rows.Section s) {
					page = tabs.get(tab).name + "/" + s.label;
					closed = fold(s, page);
				} else if (closed) {
					continue;
				}
				rows.add(r);
			}
		} else {
			search();
		}
	}

	/** Fills in whether a section is closed, and what a click on it does. */
	private boolean fold(Rows.Section s, String key) {
		Set<String> flipped = Config.get().look.flippedSections;
		s.closed = s.startsClosed != flipped.contains(key);
		s.toggle = () -> {
			if (!flipped.remove(key)) flipped.add(key);
			refresh();
		};
		return s.closed;
	}

	/** The rows of a page. Building it a second time with a fresh config tells what every setting normally is. */
	private List<Rows.Row> build(Tab t) {
		List<Rows.Row> out = new ArrayList<>();
		t.build(out, this);
		Map<String, Object> normal = new HashMap<>();
		Config.withDefaults(() -> {
			List<Rows.Row> fresh = new ArrayList<>();
			t.build(fresh, this);
			keyed(fresh, (key, r) -> normal.put(key, r.setting()));
		});
		keyed(out, (key, r) -> r.standard(normal.get(key)));
		return out;
	}

	private static void keyed(List<Rows.Row> rows, java.util.function.BiConsumer<String, Rows.Row> use) {
		Set<String> seen = new HashSet<>();
		String section = "";
		for (Rows.Row r : rows) {
			if (r instanceof Rows.Section) section = r.label;
			String key = section + "/" + r.getClass().getSimpleName() + "/" + r.label;
			while (!seen.add(key)) key += "+";
			use.accept(key, r);
		}
	}

	/** Lists the settings of every page that contain all typed words, with the page they are on as heading. */
	private void search() {
		String[] words = query.toLowerCase(Locale.ROOT).trim().split(" +");
		found = 0;
		for (Tab t : tabs) {
			String path = group(tabs.indexOf(t)).name() + "  ›  " + t.name;
			boolean pageMatches = matches(t.name + " " + t.subtitle, words);
			List<Rows.Row> hits = new ArrayList<>();
			String section = "";
			for (Rows.Row r : build(t)) {
				if (r instanceof Rows.Section) section = r.label;
				if (r instanceof Rows.Section || r.label.isEmpty() || found >= MAX_FOUND) continue;
				if (matches(r.label + " " + (r.desc == null ? "" : r.desc.get()) + " " + section + " " + path, words) && !(pageMatches && hits.size() >= 6)) {
					hits.add(r);
					found++;
				}
			}
			if (hits.isEmpty() && !pageMatches) continue;
			Rows.Section head = new Rows.Section(path);
			head.link = true;
			head.toggle = () -> open(t.name);
			rows.add(head);
			rows.addAll(hits);
		}
		if (rows.isEmpty()) rows.add(new Rows.Note("Nothing found. Try another word, for example \"color\", \"panel\" or \"key\"."));
	}

	private static boolean matches(String text, String[] words) {
		String t = text.toLowerCase(Locale.ROOT);
		for (String w : words) {
			if (!t.contains(w)) return false;
		}
		return true;
	}

	private void type(String text) {
		query = text;
		searching = true;
		scroll = scrollTarget = 0;
		clearFocus(null);
		buildTab();
	}

	private int contentX() {
		return px + SIDEBAR + 12;
	}

	private int contentW() {
		return pw - SIDEBAR - 24 - side();
	}

	/** Room the column on the right takes, with the gap in front of it. */
	private int side() {
		int w = query.isBlank() ? tabs.get(tab).side() : 0;
		return w == 0 ? 0 : w + 8;
	}

	private int sideX() {
		return contentX() + contentW() + 8;
	}

	/** Height of what a page keeps in view above its settings. In a small window it leaves room for them. */
	private int stripH() {
		return query.isBlank() ? Math.min(tabs.get(tab).head(), ph / 3) : 0;
	}

	/** Where the settings start, under the title and that strip. */
	private int headH() {
		return stripH() == 0 ? HEAD : HEAD + stripH() + 6;
	}

	private int contentH() {
		return ph - headH() - 8;
	}

	private int tabsY() {
		return py + LIST;
	}

	private int tabsH() {
		return ph - LIST - 18;
	}

	/** Puts every row in its place, starting at {@code y}, and returns the height of them all. */
	private int place(int x, int y, int w) {
		int top = y;
		for (int i = 0; i < rows.size(); i++) {
			Rows.Row r = rows.get(i);
			boolean pair = w >= 300 && r.isHalf() && i + 1 < rows.size() && rows.get(i + 1).isHalf();
			if (pair) {
				Rows.Row next = rows.get(++i);
				int half = (w - 4) / 2;
				r.place(x, y, half);
				next.place(x + half + 4, y, w - half - 4);
				y += Math.max(r.height(), next.height());
			} else {
				r.place(x, y, w);
				y += r.height();
			}
		}
		return y - top;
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
		int total = place(cx, 0, cw - 6);
		int maxScroll = Math.max(0, total - contentH());
		scrollTarget = Math.clamp(scrollTarget, 0.0F, maxScroll);
		scroll = Theme.approach(scroll, scrollTarget, 16, dt);
		int lift = Math.round((1 - openAnim) * 10);
		int y0 = py + lift;

		if (minecraft.level != null && query.isBlank() && tabs.get(tab).showsGame() && active instanceof Rows.Slider s && s.isDragging()) {
			// Out of the way, at the top. Only going left and right counts while dragging.
			s.place(s.x, 8, s.w);
			s.draw(g, mouseX, mouseY, dt);
			return;
		}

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
		boolean results = !query.isBlank();
		Theme.text(g, results ? "Search" : path, cx, y0 + 10, results ? l.text : l.muted);
		if (!results) Theme.text(g, t.name, cx + Theme.width(path), y0 + 10, l.text);
		String under = !results ? t.subtitle : found == 1 ? "1 setting. You can change it right here" : found + (found >= MAX_FOUND ? " or more" : "") + " settings. You can change them right here";
		Theme.text(g, Theme.cut(under, dx - cx - 8), cx, y0 + 22, l.subtext);
		Theme.panel(g, dx, dy, dw, 16, overDone ? l.accent : l.control);
		Theme.centered(g, done, dx + dw / 2, dy + 4, overDone ? Theme.on(l.accent) : l.text);

		if (stripH() > 0) t.drawHead(g, cx, y0 + HEAD, cw, stripH());
		int top = y0 + headH();
		int bottom = top + contentH();
		g.enableScissor(cx - 2, top, cx + cw + 2, bottom);
		place(cx, top - Math.round(scroll), cw - 6);
		boolean inside = mouseY >= top && mouseY < bottom;
		for (Rows.Row r : rows) {
			if (r.y + r.height() >= top && r.y <= bottom) r.draw(g, inside ? mouseX : -1, inside ? mouseY : -1, dt);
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
		boolean image = l.background == 2 && Backgrounds.draw(g, l.image, px, y0, pw, ph, SIDEBAR, l.panel >>> 24);
		if (image) {
			g.fill(px, y0, px + pw, y0 + ph, Theme.withAlpha(l.panel, (int) (l.imageDim * 2.55F)));
			g.fill(px, y0, px + SIDEBAR, y0 + ph, Theme.withAlpha(l.sidebar, 170));
			g.fill(px + SIDEBAR, y0, px + pw, y0 + HEAD - 3, Theme.withAlpha(l.sidebar, 150));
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
		searchBox(g, l, y0, mouseX, mouseY, dt);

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

	private void searchBox(GuiGraphicsExtractor g, Look l, int y0, int mouseX, int mouseY, float dt) {
		int x = px + 8;
		int y = y0 + 27;
		int w = SIDEBAR - 16;
		boolean lit = searching || overSearch(mouseX, mouseY - (y0 - py));
		Theme.panel(g, x, y, w, 16, lit ? l.cardHover : l.control);
		if (searching) Theme.border(g, x, y, w, 16, l.accent);
		caret = searching ? caret + dt : 0;
		if (query.isEmpty() && !searching) {
			Theme.text(g, "Search settings", x + 6, y + 4, l.muted);
			return;
		}
		String shown = query;
		while (shown.length() > 1 && Theme.width(shown) > w - 24) shown = shown.substring(1);
		Theme.text(g, shown, x + 6, y + 4, l.text);
		if (searching && caret % 1.0F < 0.5F) g.fill(x + 6 + Theme.width(shown), y + 3, x + 7 + Theme.width(shown), y + 13, l.text);
		if (!query.isEmpty()) Theme.text(g, "×", x + w - 11, y + 4, l.subtext);
	}

	private boolean overSearch(double mx, double my) {
		return mx >= px + 8 && mx < px + SIDEBAR - 8 && my >= py + 27 && my < py + 43;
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
		searching = overSearch(mx, my);
		if (searching) {
			clearFocus(null);
			if (!query.isEmpty() && mx >= px + SIDEBAR - 22) type("");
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
		int top = py + headH();
		turning = side() > 0 && mx >= sideX() && my >= top && my < top + contentH();
		if (my >= top && my < top + contentH()) {
			for (Rows.Row r : new ArrayList<>(rows)) {
				if (r.isOver(mx, my)) {
					clearFocus(r);
					active = r;
					if (!r.clickReset(mx, my)) r.click(mx, my, button);
					else refresh();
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
			scrollTarget -= (float) scrollY * 32;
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
			if (r.key(event)) {
				if (r instanceof Rows.KeyBind) deafUntil = System.currentTimeMillis() + 100;
				return true;
			}
		}
		boolean ctrl = (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
		switch (event.key()) {
			case GLFW.GLFW_KEY_F -> {
				if (ctrl) searching = true;
			}
			case GLFW.GLFW_KEY_BACKSPACE -> {
				if (!query.isEmpty()) type(ctrl ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1)));
			}
			case GLFW.GLFW_KEY_ESCAPE -> {
				if (query.isEmpty()) return super.keyPressed(event);
				type("");
				searching = false;
			}
			case GLFW.GLFW_KEY_PAGE_DOWN -> scrollTarget += contentH() * 0.9F;
			case GLFW.GLFW_KEY_PAGE_UP -> scrollTarget -= contentH() * 0.9F;
			case GLFW.GLFW_KEY_HOME -> scrollTarget = 0;
			case GLFW.GLFW_KEY_END -> scrollTarget = Float.MAX_VALUE;
			default -> {
				return super.keyPressed(event);
			}
		}
		return true;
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
		// Typing anywhere starts a search.
		String c = event.codepointAsString();
		if (c.isBlank() && query.isEmpty() || query.length() >= 40 || System.currentTimeMillis() < deafUntil) return super.charTyped(event);
		type(query + c);
		return true;
	}

	/** What a dropped picture is for depends on the page. */
	@Override
	public void onFilesDrop(List<Path> files) {
		for (Path f : files) {
			if (tabs.get(tab).dropped(f)) {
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
