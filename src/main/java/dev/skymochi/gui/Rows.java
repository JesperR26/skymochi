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
		private static final int RESET_W = 7;
		protected int x;
		protected int y;
		protected int w = 300;
		protected float hover;
		protected final String label;
		protected final Supplier<String> desc;
		private boolean half;
		private boolean input;
		/** What this setting is on a fresh install, or null when there is no such thing. */
		private Object standard;
		private String wrapped;
		private int wrappedW;
		private List<String> descLines = List.of();

		protected Row(String label, Supplier<String> desc) {
			this.label = label;
			this.desc = desc;
		}

		/** Shares its line with the row next to it when that is a half one too. */
		public Row half() {
			half = true;
			return this;
		}

		/** For what you fill in to calculate something. That is not a setting, so it has no normal value. */
		public Row input() {
			input = true;
			return this;
		}

		boolean isHalf() {
			return half;
		}

		public void place(int x, int y, int w) {
			this.x = x;
			this.y = y;
			this.w = w;
		}

		/** The setting behind this row, or null when it has none. */
		protected Object setting() {
			return null;
		}

		protected void restore(Object value) {
		}

		void standard(Object value) {
			standard = input ? null : value;
		}

		private boolean changed() {
			return standard != null && !standard.equals(setting());
		}

		private boolean overReset(double mx, double my) {
			int rx = x + 12 + Theme.width(label);
			return my >= y && my < y + 18 && mx >= rx - 2 && mx < rx + RESET_W + 3 && changed();
		}

		/** The little arrow behind a changed setting was clicked. */
		boolean clickReset(double mx, double my) {
			if (!overReset(mx, my)) return false;
			restore(standard);
			return true;
		}

		private int room() {
			return w - 24 - controlWidth();
		}

		/** The description on as many lines as it needs, at most two. */
		private List<String> descLines() {
			String d = desc.get();
			int room = room();
			if (!d.equals(wrapped) || room != wrappedW) {
				wrapped = d;
				wrappedW = room;
				descLines = Theme.wrap(d, Math.max(40, room));
				if (descLines.size() > 2) descLines = List.of(descLines.get(0), Theme.cut(String.join(" ", descLines.subList(1, descLines.size())), room));
			}
			return descLines;
		}

		public int height() {
			return desc == null ? 24 : descLines().size() > 1 ? 42 : 32;
		}

		public boolean isOver(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + height();
		}

		protected void card(GuiGraphicsExtractor g, int mx, int my, float dt) {
			hover = Theme.approach(hover, isOver(mx, my) ? 1.0F : 0.0F, 14.0F, dt);
			Theme.panel(g, x, y, w, height() - 3, Theme.card(Theme.lerpColor(look().card, look().cardHover, hover)));
		}

		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			card(g, mx, my, dt);
			label(g, mx, my, desc != null ? y + 6 : y + 7, room());
			if (desc != null) {
				int yy = y + 17;
				for (String s : descLines()) {
					Theme.text(g, s, x + 9, yy, look().subtext);
					yy += 10;
				}
				boolean cut = descLines().size() > 1 && descLines().get(1).endsWith("…");
				if (cut && mx >= x && mx < x + 9 + room() && my >= y + 16 && my < y + height() - 3) g.setTooltipForNextFrame(Theme.styled(desc.get()), mx, my);
			}
			drawControl(g, mx, my, dt);
		}

		protected void label(GuiGraphicsExtractor g, int mx, int my, int ty, int room) {
			Theme.text(g, Theme.cut(label, room), x + 9, ty, look().text);
			if (!changed()) return;
			boolean over = overReset(mx, my);
			back(g, x + 13 + Theme.width(label), ty, over ? look().accent : look().muted);
			if (over) g.setTooltipForNextFrame(Theme.styled("Changed. Click to put it back to normal"), mx, my);
		}

		/** A round arrow that points back. Not every font has one. */
		private static void back(GuiGraphicsExtractor g, int x, int y, int color) {
			g.fill(x + 2, y, x + 5, y + 1, color);
			g.fill(x + 5, y + 1, x + 6, y + 2, color);
			g.fill(x + 6, y + 2, x + 7, y + 5, color);
			g.fill(x + 5, y + 5, x + 6, y + 6, color);
			g.fill(x + 2, y + 6, x + 5, y + 7, color);
			g.fill(x + 1, y + 5, x + 2, y + 6, color);
			g.fill(x, y, x + 1, y + 4, color);
			g.fill(x + 1, y + 1, x + 2, y + 4, color);
			g.fill(x + 2, y + 2, x + 3, y + 4, color);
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

	/** A heading. A click folds away everything under it. */
	public static class Section extends Row {
		final boolean startsClosed;
		boolean closed;
		/** Leads to a page instead of folding. */
		boolean link;
		Runnable toggle = () -> {
		};

		public Section(String title) {
			this(title, false);
		}

		/** @param startsClosed for settings most people never need */
		public Section(String title, boolean startsClosed) {
			super(title.toUpperCase(Locale.ROOT), null);
			this.startsClosed = startsClosed;
		}

		@Override
		public int height() {
			return 19;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			hover = Theme.approach(hover, isOver(mx, my) ? 1.0F : 0.0F, 14.0F, dt);
			int color = Theme.lerpColor(look().accent, look().text, hover);
			if (look().background == 2) Theme.panel(g, x - 1, y + 2, Theme.width(label) + 16, 14, Theme.card(look().card));
			// A small triangle that points right when closed and down when open.
			for (int i = 0; i < 3; i++) {
				if (closed || link) g.fill(x + 3 + i, y + 6 + i, x + 4 + i, y + 11 - i, color);
				else g.fill(x + 2 + i, y + 7 + i, x + 7 - i, y + 8 + i, color);
			}
			Theme.text(g, label, x + 11, y + 5, color);
			g.fill(x + Theme.width(label) + 17, y + 9, x + w, y + 10, look().line);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			toggle.run();
			return true;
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
			if (look().background == 2) Theme.panel(g, x - 1, y - 1, w + 2, height() - 2, Theme.card(look().card));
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
		protected Object setting() {
			return get.getAsBoolean();
		}

		@Override
		protected void restore(Object value) {
			set.accept((Boolean) value);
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
		private BooleanSupplier canReset = () -> true;

		public DropRow(String label, Supplier<String> desc, BooleanSupplier get, Consumer<Boolean> set, Runnable reset) {
			super(label, desc, get, set);
			this.reset = reset;
		}

		/** Leaves the link out while there is nothing to reset. */
		public DropRow onlyWhen(BooleanSupplier canReset) {
			this.canReset = canReset;
			return this;
		}

		@Override
		protected int controlWidth() {
			return 40 + Theme.width("reset");
		}

		private int resetX() {
			return x + w - 43 - Theme.width("reset");
		}

		private boolean overReset(double mx, double my) {
			return canReset.getAsBoolean() && mx >= resetX() - 2 && mx < resetX() + Theme.width("reset") + 2 && my >= y && my < y + height();
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			super.drawControl(g, mx, my, dt);
			if (canReset.getAsBoolean()) Theme.text(g, "reset", resetX(), midY() - 4, overReset(mx, my) ? look().bad : look().muted);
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
		private final int min;
		private final int max;
		private final int step;
		private final IntSupplier get;
		private final IntConsumer set;
		private final IntFunction<String> fmt;
		private boolean dragging;
		private float shown = Float.NaN;
		private String valueFor;
		private int valueWidth;

		public Slider(String label, String desc, int min, int max, int step, IntSupplier get, IntConsumer set, IntFunction<String> fmt) {
			super(label, fixed(desc));
			this.min = min;
			this.max = max;
			this.step = Math.max(1, step);
			this.get = get;
			this.set = set;
			this.fmt = fmt;
		}

		boolean isDragging() {
			return dragging;
		}

		@Override
		protected Object setting() {
			return get.getAsInt();
		}

		@Override
		protected void restore(Object value) {
			set.accept((Integer) value);
		}

		/** Room for the widest value, so the text beside it does not jump around while dragging. */
		private int valueWidth() {
			if (!look().font.equals(valueFor)) {
				valueFor = look().font;
				valueWidth = Math.max(Theme.width(fmt.apply(min)), Theme.width(fmt.apply(max)));
			}
			return valueWidth = Math.max(valueWidth, Theme.width(fmt.apply(get.getAsInt())));
		}

		private int track() {
			return Math.clamp(w / 3, 60, 100);
		}

		@Override
		protected int controlWidth() {
			return track() + 14 + valueWidth();
		}

		private int trackX() {
			return x + w - 9 - track();
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int v = get.getAsInt();
			float t = Math.clamp((float) (v - min) / (max - min), 0.0F, 1.0F);
			if (Float.isNaN(shown)) shown = t;
			shown = dragging ? t : Theme.approach(shown, t, 18, dt);
			int tx = trackX();
			int track = track();
			int ty = midY();
			int kx = tx + Math.round(track * shown);
			g.fill(tx, ty - 1, tx + track, ty + 1, look().control);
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
			double t = Math.clamp((mx - trackX()) / track(), 0.0, 1.0);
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
			this(fixed(desc), label, options, get, set);
		}

		/** For a description that changes. It comes first, so that null can only mean no description. */
		public Dropdown(Supplier<String> desc, String label, Supplier<List<String>> options, IntSupplier get, IntConsumer set) {
			super(label, desc);
			this.options = options;
			this.get = get;
			this.set = set;
		}

		/** Gives every option its own text color. */
		public Dropdown colors(IntUnaryOperator color) {
			this.color = color;
			return this;
		}

		@Override
		protected Object setting() {
			return get.getAsInt();
		}

		@Override
		protected void restore(Object value) {
			set.accept((Integer) value);
		}

		private int index(List<String> o) {
			return Math.clamp(get.getAsInt(), 0, Math.max(0, o.size() - 1));
		}

		private String current() {
			List<String> o = options.get();
			return o.isEmpty() ? "-" : o.get(index(o));
		}

		private int boxWidth() {
			return Math.min(w / 2, Math.max(Math.min(90, w / 3), Theme.width(current()) + 26));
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
		private boolean confirm;
		private long askedAt;

		public Button(String label, String desc, String text, Runnable action) {
			this(label, fixed(desc), () -> text, action);
		}

		public Button(String label, Supplier<String> desc, Supplier<String> text, Runnable action) {
			super(label, desc);
			this.text = text;
			this.action = action;
		}

		/** Asks for a second click, for things that cannot be undone. */
		public Button confirm() {
			confirm = true;
			return this;
		}

		private boolean asking() {
			return System.currentTimeMillis() - askedAt < 3000;
		}

		private int bw() {
			return Math.max(Theme.width(text.get()), confirm ? Theme.width("Sure?") : 0) + 20;
		}

		@Override
		protected int controlWidth() {
			return bw() + 6;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			press = Theme.approach(press, 0, 8, dt);
			String s = asking() ? "Sure?" : text.get();
			int bw = bw();
			int bx = x + w - bw - 9;
			int by = midY() - 8;
			int calm = Theme.lerpColor(look().control, look().bad, hover * 0.5F);
			int base = asking() ? look().bad : confirm ? calm : Theme.lerpColor(look().accent, look().accent2, hover * 0.6F);
			int color = Theme.lerpColor(base, 0xFFFFFFFF, press * 0.5F);
			Theme.panel(g, bx, by, bw, 16, color);
			Theme.centered(g, s, bx + bw / 2, by + 4, Theme.on(color));
		}

		@Override
		public boolean click(double mx, double my, int button) {
			press = 1;
			if (confirm && !asking()) {
				askedAt = System.currentTimeMillis();
				return true;
			}
			askedAt = 0;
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

		/** The value the way it is shown while nobody types. */
		protected String display() {
			return value();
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
			String s = focused ? buffer : display();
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
		protected String display() {
			double v = get.getAsDouble();
			return v >= 1000 && v == Math.rint(v) ? dev.skymochi.core.Txt.commas(v) : value();
		}

		@Override
		protected Object setting() {
			return get.getAsDouble();
		}

		@Override
		protected void restore(Object value) {
			set.accept((Double) value);
		}

		@Override
		protected boolean accepts(String c) {
			return "0123456789.,kKmMbB".contains(c);
		}

		@Override
		protected void commit(String s) {
			double v = s.isEmpty() ? 0 : dev.skymochi.core.Txt.num(s.replace(",", ""), Double.NaN);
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
		protected Object setting() {
			return get.get();
		}

		@Override
		protected void restore(Object value) {
			set.accept((String) value);
			unfocus();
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
		protected Object setting() {
			return get.get();
		}

		@Override
		protected void restore(Object value) {
			set.accept((String) value);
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

	/** A color with a hex code. Click the swatch to open the picker. */
	public static class Color extends Field {
		private final IntSupplier get;
		private final IntConsumer set;
		private final boolean alpha;
		private final ColorPicker picker;
		private boolean open;
		private boolean picking;

		public Color(String label, IntSupplier get, IntConsumer set) {
			this(label, true, get, set);
		}

		private Color(String label, boolean alpha, IntSupplier get, IntConsumer set) {
			super(label, null, 70, "#FFFFFF");
			this.alpha = alpha;
			this.get = get;
			this.set = set;
			picker = new ColorPicker(get, set, alpha);
		}

		/** A color without transparency, as a plain RRGGBB number. */
		public static Color solid(String label, IntSupplier get, IntConsumer set) {
			return new Color(label, false, () -> 0xFF000000 | get.getAsInt(), v -> set.accept(v & 0xFFFFFF));
		}

		@Override
		protected Object setting() {
			return get.getAsInt();
		}

		@Override
		protected void restore(Object value) {
			set.accept((Integer) value);
		}

		@Override
		public int height() {
			return open ? 24 + ColorPicker.height(alpha) : 24;
		}

		@Override
		protected int midY() {
			return y + 10;
		}

		@Override
		protected int controlWidth() {
			return super.controlWidth() + 26;
		}

		@Override
		protected void drawControl(GuiGraphicsExtractor g, int mx, int my, float dt) {
			super.drawControl(g, mx, my, dt);
			int sx = x + w - 9 - 70 - 24;
			Theme.panel(g, sx - 1, y + 3, 20, 14, look().line);
			Theme.panel(g, sx, y + 4, 18, 12, get.getAsInt() | 0xFF000000);
			if (open) picker.draw(g, x + 9, y + 24, w - 18);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			if (my < y + 24) {
				if (mx >= x + w - 9 - 70) return super.click(mx, my, button);
				open = !open;
				return true;
			}
			picking = true;
			picker.click(mx, my);
			return true;
		}

		@Override
		public void drag(double mx, double my) {
			if (picking) picker.drag(mx, my);
		}

		@Override
		public void release() {
			picking = false;
			picker.release();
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

	/** Any number of colors in a row. Click one to change it, or the plus to add one. */
	public static class Colors extends Row {
		private static final int CELL = 18;
		private static final int GAP = 4;
		private final Supplier<List<Integer>> get;
		private final Consumer<List<Integer>> set;
		private final int max;
		private final ColorPicker picker;
		private int selected = -1;
		private boolean picking;

		/** Works on a list of RRGGBB numbers and always hands over a new one. */
		public Colors(String label, String desc, int max, Supplier<List<Integer>> get, Consumer<List<Integer>> set) {
			super(label, fixed(desc));
			this.max = max;
			this.get = get;
			this.set = set;
			picker = new ColorPicker(() -> selected >= 0 && selected < get.get().size() ? 0xFF000000 | get.get().get(selected) : 0xFFFFFFFF, v -> change(l -> l.set(selected, v & 0xFFFFFF)), false);
		}

		private void change(Consumer<List<Integer>> edit) {
			List<Integer> l = new ArrayList<>(get.get());
			edit.accept(l);
			set.accept(l);
		}

		private int head() {
			return desc != null ? 30 : 20;
		}

		private int columns() {
			return Math.max(1, (w - 18 + GAP) / (CELL + GAP));
		}

		private int cells() {
			return Math.min(max, get.get().size() + 1);
		}

		private int bodyY() {
			return y + head() + (cells() + columns() - 1) / columns() * (CELL + GAP);
		}

		@Override
		public int height() {
			return bodyY() - y + 3 + (open() ? 17 + ColorPicker.height(false) : 0);
		}

		private boolean open() {
			return selected >= 0 && selected < get.get().size();
		}

		private int cellX(int i) {
			return x + 9 + i % columns() * (CELL + GAP);
		}

		private int cellY(int i) {
			return y + head() + i / columns() * (CELL + GAP);
		}

		private int cellAt(double mx, double my) {
			for (int i = 0; i < cells(); i++) {
				if (mx >= cellX(i) && mx < cellX(i) + CELL && my >= cellY(i) && my < cellY(i) + CELL) return i;
			}
			return -1;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			card(g, mx, my, dt);
			Theme.text(g, label, x + 9, y + 6, look().text);
			if (desc != null) Theme.text(g, Theme.cut(desc.get(), w - 18), x + 9, y + 17, look().subtext);
			List<Integer> all = get.get();
			int over = cellAt(mx, my);
			for (int i = 0; i < cells(); i++) {
				boolean lit = i == selected && i < all.size() || i == over;
				Theme.panel(g, cellX(i) - 1, cellY(i) - 1, CELL + 2, CELL + 2, i == selected ? look().text : lit ? look().accent : look().line);
				Theme.panel(g, cellX(i), cellY(i), CELL, CELL, i < all.size() ? 0xFF000000 | all.get(i) : look().control);
				if (i < all.size()) continue;
				g.fill(cellX(i) + 5, cellY(i) + 8, cellX(i) + 13, cellY(i) + 10, look().text);
				g.fill(cellX(i) + 8, cellY(i) + 5, cellX(i) + 10, cellY(i) + 13, look().text);
			}
			if (over >= 0) g.setTooltipForNextFrame(Theme.styled(over < all.size() ? "Click to change, right click to remove" : "Add a color"), mx, my);
			if (!open()) return;
			int ty = bodyY() + 2;
			Theme.text(g, "Color " + (selected + 1), x + 9, ty, look().subtext);
			int right = x + w - 9;
			for (String s : LINKS) {
				right -= Theme.width(s);
				Theme.text(g, s, right, ty, overLink(s, mx, my) ? look().accent : look().muted);
				right -= 10;
			}
			picker.draw(g, x + 9, ty + 13, w - 18);
		}

		private static final List<String> LINKS = List.of("remove", "later", "earlier");

		private boolean overLink(String link, double mx, double my) {
			int right = x + w - 9;
			for (String s : LINKS) {
				int left = right - Theme.width(s);
				if (s.equals(link)) return mx >= left - 3 && mx < right + 3 && my >= bodyY() && my < bodyY() + 12;
				right = left - 10;
			}
			return false;
		}

		private void remove(int i) {
			change(l -> l.remove(i));
			if (selected >= i) selected--;
		}

		@Override
		public boolean click(double mx, double my, int button) {
			int size = get.get().size();
			int i = cellAt(mx, my);
			if (i >= 0 && i < size) {
				if (button == 1) remove(i);
				else selected = selected == i ? -1 : i;
			} else if (i == size) {
				int next = size == 0 ? 0xFF7AA8 : get.get().get(size - 1);
				change(l -> l.add(next));
				selected = size;
			} else if (open()) {
				if (overLink("remove", mx, my)) {
					remove(selected);
				} else if (overLink("later", mx, my) || overLink("earlier", mx, my)) {
					int to = Math.clamp(selected + (overLink("later", mx, my) ? 1 : -1), 0, size - 1);
					change(l -> java.util.Collections.swap(l, selected, to));
					selected = to;
				} else if (my >= bodyY() + 14) {
					picking = true;
					picker.click(mx, my);
				}
			}
			return true;
		}

		@Override
		public void drag(double mx, double my) {
			if (picking) picker.drag(mx, my);
		}

		@Override
		public void release() {
			picking = false;
			picker.release();
		}
	}

	public interface Painter {
		void draw(GuiGraphicsExtractor g, int x, int y, int w, int h);
	}

	/** One thing to pick. The name shows next to the mouse, unless it is null. Without a painter it is a plus. {@code click} gets the mouse button. */
	public record Tile(String name, BooleanSupplier on, Painter paint, IntConsumer click) {
	}

	/** Things to pick from that say more as a picture than as a word. */
	public static class Tiles extends Row {
		private static final int GAP = 6;
		private final int tw;
		private final int th;
		private final boolean captions;
		private final List<Tile> tiles;

		/** @param captions writes the name under every tile instead of only next to the mouse */
		public Tiles(int tw, int th, boolean captions, List<Tile> tiles) {
			super("", null);
			this.tw = tw;
			this.th = th;
			this.captions = captions;
			this.tiles = tiles;
		}

		private int stepY() {
			return th + GAP + (captions ? 11 : 0);
		}

		private int columns() {
			return Math.max(1, (w - 4 + GAP) / (tw + GAP));
		}

		@Override
		public int height() {
			return (tiles.size() + columns() - 1) / columns() * stepY() + 6;
		}

		private int left(int i) {
			// Few tiles start on the left, a full row stands in the middle.
			int row = columns() * (tw + GAP) - GAP;
			return x + (w - row) / 2 + i % columns() * (tw + GAP);
		}

		private int top(int i) {
			return y + 4 + i / columns() * stepY();
		}

		private int at(double mx, double my) {
			for (int i = 0; i < tiles.size(); i++) {
				if (mx >= left(i) && mx < left(i) + tw && my >= top(i) && my < top(i) + th) return i;
			}
			return -1;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			if (look().background == 2) Theme.panel(g, x, y, w, height() - 2, Theme.card(look().card));
			int over = at(mx, my);
			for (int i = 0; i < tiles.size(); i++) {
				Tile t = tiles.get(i);
				int tx = left(i);
				int ty = top(i);
				boolean on = t.on.getAsBoolean();
				if (on || i == over) Theme.panel(g, tx - 2, ty - 2, tw + 4, th + 4, on ? look().accent : look().muted);
				g.fill(tx, ty, tx + tw, ty + th, look().control);
				if (t.paint != null) {
					t.paint.draw(g, tx, ty, tw, th);
				} else {
					g.fill(tx + tw / 2 - 5, ty + th / 2 - 1, tx + tw / 2 + 5, ty + th / 2 + 1, look().text);
					g.fill(tx + tw / 2 - 1, ty + th / 2 - 5, tx + tw / 2 + 1, ty + th / 2 + 5, look().text);
				}
				if (captions) Theme.centered(g, Theme.cut(t.name, tw + GAP - 2), tx + tw / 2, ty + th + 3, on ? look().accent : look().subtext);
			}
			if (over >= 0 && !captions && tiles.get(over).name != null) g.setTooltipForNextFrame(Theme.styled(tiles.get(over).name), mx, my);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			int i = at(mx, my);
			if (i >= 0) tiles.get(i).click.accept(button);
			return i >= 0;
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
		private int cachedW;

		public Info(Supplier<List<InfoLine>> lines) {
			super("", null);
			this.lines = lines;
		}

		private List<InfoLine> get() {
			long now = System.currentTimeMillis();
			if (cached == null || now - cachedAt > 200 || cachedW != w) {
				cached = new ArrayList<>();
				for (InfoLine l : lines.get()) wrap(l);
				cachedAt = now;
				cachedW = w;
			}
			return cached;
		}

		/** Sentences go on to a next line. Lines with a value on the right stay as they are. */
		private void wrap(InfoLine l) {
			if (!l.right.isEmpty() || l.click != null || l.icon != null || Theme.width(l.left) <= w - 18) {
				cached.add(l);
				return;
			}
			String indent = l.left.substring(0, l.left.length() - l.left.stripLeading().length());
			for (String s : Theme.wrap(l.left.strip(), w - 18 - Theme.width(indent))) cached.add(InfoLine.of(indent + s, l.leftColor));
		}

		@Override
		public int height() {
			// With nothing to say it takes no room at all.
			return get().isEmpty() ? 0 : get().size() * LINE + 13;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			if (get().isEmpty()) return;
			Theme.panel(g, x, y, w, height() - 3, Theme.card(look().card));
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
