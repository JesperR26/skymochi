package dev.skymochi.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skymochi.config.Look;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** The building blocks of the settings menu. */
public final class Rows {
	private Rows() {
	}

	private static Look look() {
		return Theme.look();
	}

	public abstract static class Row {
		protected int x;
		protected int y;
		protected int w = 300;
		protected float hover;
		protected final String label;
		protected final Supplier<String> desc;

		protected Row(String label, Supplier<String> desc) {
			this.label = label;
			this.desc = desc;
		}

		public void place(int x, int y, int w) {
			this.x = x;
			this.y = y;
			this.w = w;
		}

		public int height() {
			return desc != null ? 32 : 24;
		}

		public boolean isOver(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + height();
		}

		protected void card(GuiGraphicsExtractor g, int mx, int my, float dt) {
			hover = Theme.approach(hover, isOver(mx, my) ? 1.0F : 0.0F, 14.0F, dt);
			Theme.panel(g, x, y, w, height() - 3, Theme.lerpColor(look().card, look().cardHover, hover));
		}

		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			card(g, mx, my, dt);
			int room = w - 24 - controlWidth();
			Theme.text(g, Theme.cut(label, room), x + 9, desc != null ? y + 6 : y + 7, look().text);
			if (desc != null) {
				String d = desc.get();
				String shown = Theme.cut(d, room);
				Theme.text(g, shown, x + 9, y + 17, look().subtext);
				if (!shown.equals(d) && mx >= x && mx < x + 9 + room && my >= y && my < y + height() - 3) {
					g.setTooltipForNextFrame(Theme.styled(d), mx, my);
				}
			}
			drawControl(g, mx, my, dt);
		}

		protected int controlWidth() {
			return 0;
		}

		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
		}

		public boolean click(double mx, double my, int button) {
			return false;
		}

		public void drag(double mx, double my) {
		}

		public void release() {
		}

		public boolean key(KeyEvent e) {
			return false;
		}

		public boolean chr(CharacterEvent e) {
			return false;
		}

		public void unfocus() {
		}

		protected int midY() {
			return y + (height() - 3) / 2;
		}
	}

	private static Supplier<String> fixed(String s) {
		return s == null ? null : () -> s;
	}

	public static class Section extends Row {
		public Section(String title) {
			super(title.toUpperCase(Locale.ROOT), null);
		}

		@Override
		public int height() {
			return 18;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			Theme.text(g, label, x + 2, y + 6, look().accent);
			g.fill(x + Theme.width(label) + 8, y + 10, x + w, y + 11, look().line);
		}
	}

	/** A wrapped paragraph. */
	public static class Note extends Row {
		private final Supplier<String> text;
		private String wrappedFor;
		private int wrappedW;
		private List<String> lines = List.of();

		public Note(String text) {
			this(() -> text);
		}

		public Note(Supplier<String> text) {
			super("", null);
			this.text = text;
		}

		private List<String> lines() {
			String t = text.get() + look().font;
			if (!t.equals(wrappedFor) || wrappedW != w) {
				wrappedFor = t;
				wrappedW = w;
				lines = Theme.wrap(text.get(), w - 8);
			}
			return lines;
		}

		@Override
		public int height() {
			return lines().size() * 11 + 6;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int yy = y + 2;
			for (String s : lines()) {
				Theme.text(g, s, x + 3, yy, look().subtext);
				yy += 11;
			}
		}
	}

	public static class Toggle extends Row {
		private final BooleanSupplier get;
		private final Consumer<Boolean> set;
		private float knob = -1.0F;

		public Toggle(String label, String desc, BooleanSupplier get, Consumer<Boolean> set) {
			super(label, fixed(desc));
			this.get = get;
			this.set = set;
		}

		protected Toggle(String label, Supplier<String> desc, BooleanSupplier get, Consumer<Boolean> set) {
			super(label, desc);
			this.get = get;
			this.set = set;
		}

		@Override
		protected int controlWidth() {
			return 30;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			boolean on = get.getAsBoolean();
			if (knob < 0) knob = on ? 1 : 0;
			knob = Theme.approach(knob, on ? 1 : 0, 16, dt);
			int sx = x + w - 33;
			int sy = midY() - 6;
			Theme.panel(g, sx, sy, 24, 12, Theme.lerpColor(look().control, look().accent, knob));
			// White, unless the accent itself is close to white.
			int dot = Theme.luminance(look().accent) > 0.8 ? Theme.lerpColor(0xFFFFFFFF, Theme.on(look().accent), knob) : 0xFFFFFFFF;
			Theme.panel(g, sx + 2 + Math.round(knob * 12), sy + 2, 8, 8, dot);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			set.accept(!get.getAsBoolean());
			return true;
		}
	}

	/** A drop in the overdue list: a toggle with its own reset link. */
	public static class DropRow extends Toggle {
		private final Runnable reset;

		public DropRow(String label, Supplier<String> desc, BooleanSupplier get, Consumer<Boolean> set, Runnable reset) {
			super(label, desc, get, set);
			this.reset = reset;
		}

		@Override
		protected int controlWidth() {
			return 40 + Theme.width("reset");
		}

		private int resetX() {
			return x + w - 43 - Theme.width("reset");
		}

		private boolean overReset(double mx, double my) {
			return mx >= resetX() - 2 && mx < resetX() + Theme.width("reset") + 2 && my >= y && my < y + height();
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			super.drawControl(g, mx, my, dt);
			Theme.text(g, "reset", resetX(), midY() - 4, overReset(mx, my) ? look().bad : look().muted);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			if (overReset(mx, my)) {
				reset.run();
				return true;
			}
			return super.click(mx, my, button);
		}
	}

	public static class Slider extends Row {
		private static final int TRACK = 100;
		private final int min;
		private final int max;
		private final int step;
		private final IntSupplier get;
		private final IntConsumer set;
		private final IntFunction<String> fmt;
		private boolean dragging;
		private float shown = Float.NaN;

		public Slider(String label, String desc, int min, int max, int step, IntSupplier get, IntConsumer set, IntFunction<String> fmt) {
			super(label, fixed(desc));
			this.min = min;
			this.max = max;
			this.step = Math.max(1, step);
			this.get = get;
			this.set = set;
			this.fmt = fmt;
		}

		@Override
		protected int controlWidth() {
			return TRACK + 14 + Theme.width(fmt.apply(get.getAsInt()));
		}

		private int trackX() {
			return x + w - 9 - TRACK;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int v = get.getAsInt();
			float t = Math.clamp((float) (v - min) / (max - min), 0.0F, 1.0F);
			if (Float.isNaN(shown)) shown = t;
			shown = dragging ? t : Theme.approach(shown, t, 18, dt);
			int tx = trackX();
			int ty = midY();
			int kx = tx + Math.round(TRACK * shown);
			g.fill(tx, ty - 1, tx + TRACK, ty + 1, look().control);
			g.fill(tx, ty - 1, kx, ty + 1, look().accent);
			Theme.panel(g, kx - 3, ty - 5, 7, 10, dragging || hover > 0.5F ? 0xFFFFFFFF : 0xFFD8DEE8);
			String s = fmt.apply(v);
			Theme.text(g, s, tx - 8 - Theme.width(s), ty - 4, look().text);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			if (mx >= trackX() - 6) {
				dragging = true;
				drag(mx, my);
			}
			return true;
		}

		@Override
		public void drag(double mx, double my) {
			if (!dragging) return;
			double t = Math.clamp((mx - trackX()) / TRACK, 0.0, 1.0);
			int v = min + (int) Math.round(t * (max - min) / step) * step;
			set.accept(Math.clamp(v, min, max));
		}

		@Override
		public void release() {
			dragging = false;
		}

		/** Arrow keys nudge the slider under the mouse, for exact values. */
		@Override
		public boolean key(KeyEvent e) {
			if (hover < 0.5F) return false;
			if (e.key() == GLFW.GLFW_KEY_LEFT) {
				set.accept(Math.max(min, get.getAsInt() - step));
				return true;
			}
			if (e.key() == GLFW.GLFW_KEY_RIGHT) {
				set.accept(Math.min(max, get.getAsInt() + step));
				return true;
			}
			return false;
		}
	}

	/** One choice out of a list. A click opens the list, with a search box when it is long. */
	public static class Dropdown extends Row {
		private final Supplier<List<String>> options;
		private final IntSupplier get;
		private final IntConsumer set;
		private IntUnaryOperator color;

		public Dropdown(String label, String desc, Supplier<List<String>> options, IntSupplier get, IntConsumer set) {
			super(label, fixed(desc));
			this.options = options;
			this.get = get;
			this.set = set;
		}

		/** Gives every option its own text color. */
		public Dropdown colors(IntUnaryOperator color) {
			this.color = color;
			return this;
		}

		private int index(List<String> o) {
			return Math.clamp(get.getAsInt(), 0, Math.max(0, o.size() - 1));
		}

		private String current() {
			List<String> o = options.get();
			return o.isEmpty() ? "-" : o.get(index(o));
		}

		private int boxWidth() {
			return Math.min(w / 2, Math.max(90, Theme.width(current()) + 26));
		}

		@Override
		protected int controlWidth() {
			return boxWidth();
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int bw = boxWidth();
			int bx = x + w - bw - 9;
			int by = midY() - 7;
			List<String> o = options.get();
			Theme.panel(g, bx, by, bw, 14, Theme.lerpColor(look().control, look().accent, hover * 0.25F));
			Theme.text(g, Theme.cut(current(), bw - 22), bx + 6, by + 3, color == null || o.isEmpty() ? look().text : color.applyAsInt(index(o)));
			for (int i = 0; i < 3; i++) g.fill(bx + bw - 13 + i, by + 5 + i, bx + bw - 6 - i, by + 6 + i, look().subtext);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			List<String> o = options.get();
			if (o.isEmpty()) return true;
			int bw = boxWidth();
			MainScreen.popup(x + w - bw - 9, midY() - 7, bw, 14, o, index(o), color, set);
			return true;
		}
	}

	public static class Button extends Row {
		private final Supplier<String> text;
		private final Runnable action;
		private float press;

		public Button(String label, String desc, String text, Runnable action) {
			this(label, fixed(desc), () -> text, action);
		}

		public Button(String label, Supplier<String> desc, Supplier<String> text, Runnable action) {
			super(label, desc);
			this.text = text;
			this.action = action;
		}

		@Override
		protected int controlWidth() {
			return Theme.width(text.get()) + 26;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			press = Theme.approach(press, 0, 8, dt);
			String s = text.get();
			int bw = Theme.width(s) + 20;
			int bx = x + w - bw - 9;
			int by = midY() - 8;
			int base = Theme.lerpColor(look().accent, look().accent2, hover * 0.6F);
			int color = Theme.lerpColor(base, 0xFFFFFFFF, press * 0.5F);
			Theme.panel(g, bx, by, bw, 16, color);
			Theme.centered(g, s, bx + bw / 2, by + 4, Theme.on(color));
		}

		@Override
		public boolean click(double mx, double my, int button) {
			press = 1;
			action.run();
			return true;
		}
	}

	public record Action(String text, Runnable run) {
	}

	/** Several small buttons next to each other. */
	public static class Buttons extends Row {
		private final List<Action> actions;

		public Buttons(String label, Supplier<String> desc, List<Action> actions) {
			super(label, desc);
			this.actions = actions;
		}

		@Override
		protected int controlWidth() {
			int sum = 0;
			for (Action a : actions) sum += Theme.width(a.text) + 18;
			return sum;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int bx = x + w - 5 - controlWidth();
			for (Action a : actions) {
				int bw = Theme.width(a.text) + 14;
				boolean over = mx >= bx && mx < bx + bw && my >= midY() - 8 && my < midY() + 8;
				Theme.panel(g, bx, midY() - 8, bw, 16, over ? look().accent : look().control);
				Theme.centered(g, a.text, bx + bw / 2, midY() - 4, over ? Theme.on(look().accent) : look().text);
				bx += bw + 4;
			}
		}

		@Override
		public boolean click(double mx, double my, int button) {
			int bx = x + w - 5 - controlWidth();
			for (Action a : actions) {
				int bw = Theme.width(a.text) + 14;
				if (mx >= bx && mx < bx + bw) {
					a.run.run();
					return true;
				}
				bx += bw + 4;
			}
			return false;
		}
	}

	/** A box you can type in. Number and text fields share it. */
	public abstract static class Field extends Row {
		protected String buffer = "";
		public boolean focused;
		private float caret;
		private final int boxWidth;
		private final String placeholder;

		protected Field(String label, String desc, int boxWidth, String placeholder) {
			super(label, fixed(desc));
			this.boxWidth = boxWidth;
			this.placeholder = placeholder;
		}

		protected abstract String value();

		protected abstract boolean accepts(String c);

		protected abstract void commit(String s);

		protected String suffix() {
			return "";
		}

		/** Enter was pressed. */
		protected void entered() {
		}

		private int bw() {
			return Math.min(boxWidth, w - 60);
		}

		@Override
		protected int controlWidth() {
			return bw() + 4;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			caret += dt;
			String s = focused ? buffer : value();
			int bw = bw();
			int bx = x + w - bw - 9;
			int by = midY() - 7;
			Theme.panel(g, bx, by, bw, 14, focused ? Theme.lerpColor(look().control, look().accent, 0.18F) : look().control);
			if (focused) Theme.border(g, bx, by, bw, 14, look().accent);
			int room = bw - 10 - (suffix().isEmpty() ? 0 : Theme.width(suffix()) + 4);
			if (s.isEmpty() && !focused) {
				Theme.text(g, Theme.cut(placeholder, room), bx + 5, by + 3, look().muted);
			} else {
				// Keep the end of long text in view while typing.
				String shown = s;
				while (focused && shown.length() > 1 && Theme.width(shown) > room) shown = shown.substring(1);
				Theme.text(g, focused ? shown : Theme.cut(s, room), bx + 5, by + 3, look().text);
				if (focused && caret % 1.0F < 0.5F) {
					int cx = bx + 5 + Theme.width(shown);
					g.fill(cx, by + 2, cx + 1, by + 12, look().text);
				}
			}
			if (!suffix().isEmpty()) Theme.text(g, suffix(), bx + bw - 4 - Theme.width(suffix()), by + 3, look().muted);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			focused = true;
			buffer = button == 1 ? "" : value();
			if (button == 1) commit(buffer);
			caret = 0;
			return true;
		}

		@Override
		public void unfocus() {
			focused = false;
		}

		@Override
		public boolean key(KeyEvent e) {
			if (!focused) return false;
			switch (e.key()) {
				case GLFW.GLFW_KEY_BACKSPACE -> {
					if (!buffer.isEmpty()) {
						buffer = (e.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 ? "" : buffer.substring(0, buffer.offsetByCodePoints(buffer.length(), -1));
						commit(buffer);
					}
				}
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
					focused = false;
					entered();
				}
				case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_TAB -> focused = false;
				default -> {
					if (e.key() == GLFW.GLFW_KEY_V && (e.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
						type(net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard());
					}
				}
			}
			// While typing, no key may reach the screen, or "e" would close things.
			return true;
		}

		private void type(String s) {
			s.codePoints().forEach(cp -> {
				String c = Character.toString(cp);
				if (accepts(c) && buffer.length() < 64) buffer += c;
			});
			commit(buffer);
		}

		@Override
		public boolean chr(CharacterEvent e) {
			if (!focused) return false;
			type(e.codepointAsString());
			return true;
		}
	}

	public static class Number extends Field {
		private final DoubleSupplier get;
		private final DoubleConsumer set;
		private final String suffix;

		public Number(String label, String desc, String suffix, DoubleSupplier get, DoubleConsumer set) {
			super(label, desc, 90, "0");
			this.get = get;
			this.set = set;
			this.suffix = suffix;
		}

		@Override
		protected String value() {
			double v = get.getAsDouble();
			return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
		}

		@Override
		protected boolean accepts(String c) {
			return "0123456789.kKmMbB".contains(c);
		}

		@Override
		protected void commit(String s) {
			double v = s.isEmpty() ? 0 : dev.skymochi.core.Txt.num(s, Double.NaN);
			if (!Double.isNaN(v)) set.accept(v);
		}

		@Override
		protected String suffix() {
			return suffix;
		}
	}

	public static class Text extends Field {
		private final Supplier<String> get;
		private final Consumer<String> set;
		private Runnable onEnter;

		public Text(String label, String desc, String placeholder, int width, Supplier<String> get, Consumer<String> set) {
			super(label, desc, width, placeholder);
			this.get = get;
			this.set = set;
		}

		public Text onEnter(Runnable r) {
			onEnter = r;
			return this;
		}

		@Override
		protected void entered() {
			if (onEnter != null) onEnter.run();
		}

		@Override
		protected String value() {
			return get.get();
		}

		@Override
		protected boolean accepts(String c) {
			return c.codePointAt(0) >= 32;
		}

		@Override
		protected void commit(String s) {
			set.accept(s);
		}
	}

	public static class KeyBind extends Row {
		private final Supplier<String> get;
		private final Consumer<String> set;
		public boolean listening;

		public KeyBind(String label, String desc, Supplier<String> get, Consumer<String> set) {
			super(label, fixed(desc));
			this.get = get;
			this.set = set;
		}

		@Override
		protected int controlWidth() {
			return 100;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int color = look().text;
			String s;
			if (listening) {
				s = "> press a key <";
				color = look().warn;
			} else {
				InputConstants.Key k;
				try {
					k = InputConstants.getKey(get.get());
				} catch (Exception e) {
					k = InputConstants.UNKNOWN;
				}
				boolean none = k == InputConstants.UNKNOWN;
				s = none ? "Not bound" : k.getDisplayName().getString();
				if (none) color = look().muted;
			}
			int bw = Math.max(64, Theme.width(s) + 16);
			int bx = x + w - bw - 9;
			int by = midY() - 7;
			Theme.panel(g, bx, by, bw, 14, listening ? Theme.withAlpha(look().warn, 60) : look().control);
			Theme.centered(g, s, bx + bw / 2, by + 3, color);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			if (listening) set.accept(InputConstants.Type.MOUSE.getOrCreate(button).getName());
			listening = !listening;
			return true;
		}

		@Override
		public void unfocus() {
			listening = false;
		}

		@Override
		public boolean key(KeyEvent e) {
			if (!listening) return false;
			set.accept(e.key() == GLFW.GLFW_KEY_ESCAPE ? InputConstants.UNKNOWN.getName() : InputConstants.Type.KEYSYM.getOrCreate(e.key()).getName());
			listening = false;
			return true;
		}
	}

	/** A color with a hex code. Click the swatch to open hue, shade and opacity controls. */
	public static class Color extends Field {
		private static final int BOX_H = 44;
		private final IntSupplier get;
		private final IntConsumer set;
		private boolean open;
		private int part;
		private float hue;
		private float sat;
		private float val;
		private boolean solid;

		/** Leaves out the bar for how see-through the color is. */
		public Color solid() {
			solid = true;
			return this;
		}

		public Color(String label, IntSupplier get, IntConsumer set) {
			super(label, null, 70, "#FFFFFF");
			this.get = get;
			this.set = set;
		}

		@Override
		public int height() {
			return open ? 24 + BOX_H + (solid ? 13 : 22) : 24;
		}

		@Override
		protected int midY() {
			return y + 10;
		}

		@Override
		protected int controlWidth() {
			return super.controlWidth() + 26;
		}

		private int swatchX() {
			return x + w - 9 - 70 - 24;
		}

		private int areaX() {
			return x + 9;
		}

		private int areaW() {
			return w - 18;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			super.drawControl(g, mx, my, dt);
			int c = get.getAsInt();
			int sx = swatchX();
			Theme.panel(g, sx - 1, y + 3, 20, 14, look().line);
			Theme.panel(g, sx, y + 4, 18, 12, c | 0xFF000000);
			if (!open) return;
			if (part == 0) readHsv(c);
			int ax = areaX();
			int aw = areaW();
			int ay = y + 24;
			int columns = 48;
			for (int i = 0; i < columns; i++) {
				int x0 = ax + aw * i / columns;
				int x1 = ax + aw * (i + 1) / columns;
				g.fillGradient(x0, ay, x1, ay + BOX_H, hsv(hue, (i + 0.5F) / columns, 1), 0xFF000000);
			}
			int px = ax + Math.round(sat * (aw - 1));
			int py = ay + Math.round((1 - val) * (BOX_H - 1));
			g.fill(px - 3, py, px + 4, py + 1, 0xFFFFFFFF);
			g.fill(px, py - 3, px + 1, py + 4, 0xFFFFFFFF);
			int hy = ay + BOX_H + 3;
			for (int i = 0; i < 60; i++) g.fill(ax + aw * i / 60, hy, ax + aw * (i + 1) / 60, hy + 6, hsv((i + 0.5F) / 60, 1, 1));
			int hx = ax + Math.round(hue * (aw - 1));
			g.fill(hx - 1, hy - 1, hx + 2, hy + 7, 0xFFFFFFFF);
			if (solid) return;
			int oy = hy + 9;
			int alpha = c >>> 24;
			for (int i = 0; i < 60; i++) {
				int x0 = ax + aw * i / 60;
				int x1 = ax + aw * (i + 1) / 60;
				g.fill(x0, oy, x1, oy + 6, (i & 1) == 0 ? 0xFF8A8A8A : 0xFF5E5E5E);
				g.fill(x0, oy, x1, oy + 6, Theme.withAlpha(c, 255 * i / 59));
			}
			int ox = ax + Math.round(alpha / 255.0F * (aw - 1));
			g.fill(ox - 1, oy - 1, ox + 2, oy + 7, 0xFFFFFFFF);
		}

		private void readHsv(int c) {
			float r = (c >> 16 & 255) / 255.0F;
			float gr = (c >> 8 & 255) / 255.0F;
			float b = (c & 255) / 255.0F;
			float max = Math.max(r, Math.max(gr, b));
			float min = Math.min(r, Math.min(gr, b));
			float d = max - min;
			val = max;
			sat = max == 0 ? 0 : d / max;
			// Greys have no hue of their own, so the slider keeps its last position.
			if (d == 0) return;
			float h = max == r ? (gr - b) / d : max == gr ? 2 + (b - r) / d : 4 + (r - gr) / d;
			hue = ((h / 6) % 1 + 1) % 1;
		}

		static int hsv(float h, float s, float v) {
			float i = h * 6;
			int k = (int) i % 6;
			float f = i - (int) i;
			float p = v * (1 - s);
			float q = v * (1 - s * f);
			float t = v * (1 - s * (1 - f));
			float[] c = switch (k) {
				case 0 -> new float[]{v, t, p};
				case 1 -> new float[]{q, v, p};
				case 2 -> new float[]{p, v, t};
				case 3 -> new float[]{p, q, v};
				case 4 -> new float[]{t, p, v};
				default -> new float[]{v, p, q};
			};
			return 0xFF000000 | Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			if (my < y + 24) {
				if (mx >= x + w - 9 - 70) return super.click(mx, my, button);
				open = !open;
				if (open) readHsv(get.getAsInt());
				return true;
			}
			int ay = y + 24;
			part = my < ay + BOX_H + 2 ? 1 : solid || my < ay + BOX_H + 11 ? 2 : 3;
			drag(mx, my);
			return true;
		}

		@Override
		public void drag(double mx, double my) {
			if (part == 0) return;
			float t = (float) Math.clamp((mx - areaX()) / (areaW() - 1), 0.0, 1.0);
			int alpha = get.getAsInt() >>> 24;
			if (part == 1) {
				sat = t;
				val = 1 - (float) Math.clamp((my - y - 24) / (BOX_H - 1), 0.0, 1.0);
			} else if (part == 2) {
				hue = Math.min(t, 0.9999F);
			} else {
				set.accept(Theme.withAlpha(get.getAsInt(), Math.round(t * 255)));
				return;
			}
			set.accept(Theme.withAlpha(hsv(hue, sat, val), alpha));
		}

		@Override
		public void release() {
			part = 0;
		}

		@Override
		protected String value() {
			int c = get.getAsInt();
			return c >>> 24 == 255 ? String.format("#%06X", c & 0xFFFFFF) : String.format("#%08X", c);
		}

		@Override
		protected boolean accepts(String c) {
			return "#0123456789abcdefABCDEF".contains(c) && buffer.length() < 9;
		}

		@Override
		protected void commit(String s) {
			String h = s.replace("#", "");
			if (h.length() != 6 && h.length() != 8) return;
			int v = Integer.parseUnsignedInt(h, 16);
			set.accept(h.length() == 6 ? Theme.withAlpha(v, get.getAsInt() >>> 24) : v);
		}
	}

	/** Checkbox chips for picking any number of things. */
	public static class Chips extends Row {
		private final List<String> keys;
		private final java.util.function.UnaryOperator<String> name;
		private final Collection<String> chosen;
		private final Runnable changed;

		public Chips(String label, String desc, List<String> keys, java.util.function.UnaryOperator<String> name, Collection<String> chosen, Runnable changed) {
			super(label, fixed(desc));
			this.keys = keys;
			this.name = name;
			this.chosen = chosen;
			this.changed = changed;
		}

		private int head() {
			return desc != null ? 29 : label.isEmpty() ? 6 : 19;
		}

		private int chipWidth(String key) {
			return Theme.width(name.apply(key)) + 22;
		}

		private interface Visitor {
			boolean visit(String key, int cx, int cy, int cw);
		}

		private int each(Visitor v) {
			int cx = x + 8;
			int cy = y + head();
			for (String k : keys) {
				int cw = chipWidth(k);
				if (cx + cw > x + w - 6 && cx > x + 8) {
					cx = x + 8;
					cy += 17;
				}
				if (v.visit(k, cx, cy, cw)) return cy;
				cx += cw + 4;
			}
			return cy;
		}

		@Override
		public int height() {
			return each((k, a, b, c) -> false) - y + 17 + 6;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			card(g, mx, my, dt);
			if (!label.isEmpty()) Theme.text(g, label, x + 9, y + 6, look().text);
			if (desc != null) Theme.text(g, Theme.cut(desc.get(), w - 18), x + 9, y + 17, look().subtext);
			each((k, cx, cy, cw) -> {
				boolean on = chosen.contains(k);
				boolean over = mx >= cx && mx < cx + cw && my >= cy && my < cy + 15;
				Theme.panel(g, cx, cy, cw, 15, over ? Theme.lerpColor(look().control, look().accent, 0.25F) : look().control);
				Theme.panel(g, cx + 4, cy + 3, 9, 9, on ? look().accent : look().card);
				if (on) {
					int tick = Theme.on(look().accent);
					g.fill(cx + 6, cy + 7, cx + 7, cy + 9, tick);
					g.fill(cx + 7, cy + 8, cx + 8, cy + 10, tick);
					g.fill(cx + 8, cy + 7, cx + 9, cy + 9, tick);
					g.fill(cx + 9, cy + 6, cx + 10, cy + 8, tick);
					g.fill(cx + 10, cy + 5, cx + 11, cy + 7, tick);
				}
				Theme.text(g, name.apply(k), cx + 17, cy + 4, on ? look().text : look().subtext);
				return false;
			});
		}

		@Override
		public boolean click(double mx, double my, int button) {
			each((k, cx, cy, cw) -> {
				if (mx < cx || mx >= cx + cw || my < cy || my >= cy + 15) return false;
				if (!chosen.remove(k)) chosen.add(k);
				changed.run();
				return true;
			});
			return true;
		}
	}

	public record InfoLine(ItemStack icon, String left, int leftColor, String right, int rightColor, Runnable click) {
		public static InfoLine of(String text, int color) {
			return new InfoLine(null, text, color, "", 0, null);
		}

		public static InfoLine of(String left, String right) {
			return new InfoLine(null, left, look().subtext, right, look().text, null);
		}

		public static InfoLine of(String left, int leftColor, String right, int rightColor) {
			return new InfoLine(null, left, leftColor, right, rightColor, null);
		}
	}

	/** Read-only lines, optionally clickable. */
	public static class Info extends Row {
		private static final int LINE = 12;
		private final Supplier<List<InfoLine>> lines;
		private List<InfoLine> cached;
		private long cachedAt;

		public Info(Supplier<List<InfoLine>> lines) {
			super("", null);
			this.lines = lines;
		}

		private List<InfoLine> get() {
			long now = System.currentTimeMillis();
			if (cached == null || now - cachedAt > 200) {
				cached = new ArrayList<>(lines.get());
				cachedAt = now;
			}
			return cached;
		}

		@Override
		public int height() {
			return Math.max(1, get().size()) * LINE + 13;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			Theme.panel(g, x, y, w, height() - 3, look().card);
			int yy = y + 6;
			for (InfoLine l : get()) {
				boolean over = l.click != null && mx >= x && mx < x + w && my >= yy - 2 && my < yy + LINE - 2;
				if (over) g.fill(x + 4, yy - 2, x + w - 4, yy + LINE - 2, look().cardHover);
				int lx = x + 9;
				if (l.icon != null) {
					g.pose().pushMatrix();
					g.pose().translate(lx, yy - 1);
					g.pose().scale(0.6F, 0.6F);
					g.item(l.icon, 0, 0);
					g.pose().popMatrix();
					lx += 13;
				}
				int rw = l.right.isEmpty() ? 0 : Theme.width(l.right);
				String cut = Theme.cut(l.left, x + w - 9 - rw - (rw > 0 ? 8 : 0) - lx);
				Theme.text(g, cut, lx, yy, over ? look().accent : l.leftColor);
				if (rw > 0) Theme.text(g, l.right, x + w - 9 - rw, yy, l.rightColor);
				if (!cut.equals(l.left) && mx >= x && mx < x + w && my >= yy - 2 && my < yy + LINE - 2) {
					g.setTooltipForNextFrame(Theme.styled(l.left), mx, my);
				}
				yy += LINE;
			}
		}

		@Override
		public boolean click(double mx, double my, int button) {
			int i = (int) Math.floor((my - (y + 4)) / LINE);
			List<InfoLine> l = get();
			if (i < 0 || i >= l.size() || l.get(i).click == null) return false;
			l.get(i).click.run();
			cached = null;
			return true;
		}
	}
}
