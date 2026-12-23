package dev.skymochi.gui;

import dev.skymochi.config.Look;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** The list a dropdown opens. Long lists get a search box. */
public final class Popup {
	private static final int ROW = 14;
	private static final int SHOWN = 10;
	private static final int SEARCH_FROM = 9;

	private final List<String> options;
	private final int selected;
	private final IntUnaryOperator color;
	private final IntConsumer pick;
	private final boolean search;
	private final List<Integer> matches = new ArrayList<>();
	private String query = "";
	private int marked;
	private int scroll;
	private int x;
	private int y;
	/** The bottom edge when the list opens upwards, or 0. */
	private int bottom;
	private final int w;
	private float open;
	private float caret;
	private boolean dragging;

	/** @param color text color per option, or null for the normal one */
	public Popup(int ax, int ay, int aw, int ah, List<String> options, int selected, IntUnaryOperator color, IntConsumer pick, int screenW, int screenH) {
		this.options = List.copyOf(options);
		this.selected = selected;
		this.color = color;
		this.pick = pick;
		this.search = options.size() >= SEARCH_FROM;
		int widest = aw;
		for (String s : this.options) widest = Math.max(widest, Theme.width(s) + 22);
		w = Math.min(widest, Math.min(260, screenW - 8));
		filter();
		marked = Math.max(0, selected);
		scroll = clampScroll(marked - SHOWN / 2);
		x = Math.clamp(ax + aw - w, 4, Math.max(4, screenW - w - 4));
		int h = height();
		y = ay + ah + 1;
		if (y + h > screenH - 4) {
			bottom = Math.max(4 + h, ay - 1);
			y = bottom - h;
		}
	}

	private void filter() {
		matches.clear();
		matches.addAll(search(options, query));
		marked = 0;
		scroll = 0;
		if (bottom > 0) y = bottom - height();
	}

	/** Options that contain every typed word. Ones that start with the text come first. */
	static List<Integer> search(List<String> options, String query) {
		String q = query.toLowerCase(Locale.ROOT).trim();
		List<Integer> first = new ArrayList<>();
		List<Integer> rest = new ArrayList<>();
		for (int i = 0; i < options.size(); i++) {
			String o = options.get(i).toLowerCase(Locale.ROOT);
			boolean all = true;
			for (String word : q.split(" +")) all &= o.contains(word);
			if (all) (o.startsWith(q) ? first : rest).add(i);
		}
		first.addAll(rest);
		return first;
	}

	private int clampScroll(int v) {
		return Math.clamp(v, 0, Math.max(0, matches.size() - SHOWN));
	}

	private int head() {
		return search ? 18 : 3;
	}

	private int height() {
		return head() + Math.clamp(matches.size(), 1, SHOWN) * ROW + 3;
	}

	public boolean isOver(double mx, double my) {
		return mx >= x && mx < x + w && my >= y && my < y + height();
	}

	private int at(double mx, double my) {
		if (!isOver(mx, my) || my < y + head()) return -1;
		int i = scroll + (int) (my - y - head()) / ROW;
		return i < matches.size() && i < scroll + SHOWN ? i : -1;
	}

	private int maxScroll() {
		return Math.max(0, matches.size() - SHOWN);
	}

	public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
		Look l = Theme.look();
		open = Theme.approach(open, 1, 22, dt);
		caret += dt;
		int h = Math.round(height() * open);
		Theme.panel(g, x - 1, y - 1, w + 2, h + 2, l.accent);
		Theme.panel(g, x, y, w, h, l.sidebar | 0xFF000000);
		g.enableScissor(x, y, x + w, y + h);
		if (search) {
			Theme.panel(g, x + 3, y + 3, w - 6, 13, l.control);
			String shown = query;
			while (shown.length() > 1 && Theme.width(shown) > w - 20) shown = shown.substring(1);
			Theme.text(g, query.isEmpty() ? "Type to search" : shown, x + 7, y + 6, query.isEmpty() ? l.muted : l.text);
			if (caret % 1.0F < 0.5F) {
				int cx = x + 7 + (query.isEmpty() ? 0 : Theme.width(shown));
				g.fill(cx, y + 5, cx + 1, y + 14, l.text);
			}
		}
		int over = at(mx, my);
		if (over >= 0) marked = over;
		if (matches.isEmpty()) Theme.text(g, "Nothing found", x + 7, y + head() + 3, l.muted);
		for (int i = scroll; i < Math.min(matches.size(), scroll + SHOWN); i++) {
			int o = matches.get(i);
			int yy = y + head() + (i - scroll) * ROW;
			if (i == marked) g.fill(x + 2, yy, x + w - 2, yy + ROW, l.cardHover | 0xFF000000);
			if (o == selected) g.fill(x + 2, yy + 3, x + 4, yy + ROW - 3, l.accent);
			int c = color == null ? o == selected ? l.accent : l.text : color.applyAsInt(o);
			Theme.text(g, Theme.cut(options.get(o), w - 16), x + 8, yy + 3, c);
		}
		if (maxScroll() > 0) {
			int track = SHOWN * ROW;
			int thumb = Math.max(12, track * SHOWN / matches.size());
			int ty = y + head() + (track - thumb) * scroll / maxScroll();
			g.fill(x + w - 4, ty, x + w - 2, ty + thumb, l.accent);
		}
		g.disableScissor();
	}

	/** Returns true when the popup should close. */
	public boolean click(double mx, double my) {
		if (!isOver(mx, my)) return true;
		if (maxScroll() > 0 && mx >= x + w - 7 && my >= y + head()) {
			dragging = true;
			drag(my);
			return false;
		}
		int i = at(mx, my);
		if (i < 0) return false;
		pick.accept(matches.get(i));
		return true;
	}

	public void drag(double my) {
		if (dragging) scroll = clampScroll((int) Math.round((my - y - head()) / (SHOWN * ROW) * maxScroll()));
	}

	public void release() {
		dragging = false;
	}

	public void scrolled(double amount) {
		scroll = clampScroll(scroll - (int) Math.signum(amount) * 3);
	}

	/** Returns true when the popup should close. */
	public boolean key(KeyEvent e) {
		switch (e.key()) {
			case GLFW.GLFW_KEY_ESCAPE -> {
				return true;
			}
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				if (marked < matches.size()) pick.accept(matches.get(marked));
				return true;
			}
			case GLFW.GLFW_KEY_DOWN -> move(1);
			case GLFW.GLFW_KEY_UP -> move(-1);
			case GLFW.GLFW_KEY_BACKSPACE -> {
				if (query.isEmpty()) return false;
				query = (e.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1));
				filter();
			}
			default -> {
			}
		}
		return false;
	}

	private void move(int by) {
		if (matches.isEmpty()) return;
		marked = Math.floorMod(marked + by, matches.size());
		if (marked < scroll) scroll = marked;
		if (marked >= scroll + SHOWN) scroll = marked - SHOWN + 1;
	}

	public void chr(CharacterEvent e) {
		if (!search || query.length() >= 40) return;
		query += e.codepointAsString();
		filter();
	}
}
