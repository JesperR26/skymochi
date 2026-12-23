package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.cosmetics.CapeArt;
import dev.skymochi.cosmetics.Capes;
import dev.skymochi.cosmetics.Extras;
import dev.skymochi.cosmetics.Names;
import dev.skymochi.cosmetics.Outfit;
import dev.skymochi.cosmetics.OwnCapes;
import dev.skymochi.cosmetics.Sharing;
import dev.skymochi.gui.ColorPicker;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.gui.Theme;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Capes, names and the player model, with yourself next to it. */
final class CosmeticTabs {
	private CosmeticTabs() {
	}

	static List<Tab> all() {
		return List.of(new CapePage(), new NamePage(), new ModelPage(), new SharePage());
	}

	private static Config.Cosmetics c() {
		return Config.get().cosmetics;
	}

	private static Outfit own() {
		return c().own;
	}

	private static List<String> orNone(List<String> all) {
		return all.stream().map(s -> s.isEmpty() ? "None" : s).toList();
	}

	private static Rows.Row choice(String label, String desc, List<String> all, Supplier<String> get, Consumer<String> set) {
		return new Rows.Dropdown(label, desc, () -> orNone(all), () -> Math.max(0, all.indexOf(get.get())), i -> set.accept(all.get(i)));
	}

	private static Rows.Row color(String label, IntSupplier get, IntConsumer set) {
		return Rows.Color.solid(label, get, set);
	}

	/** Keeps the player in view on the right of every page here. */
	private abstract static class Page extends Tab {
		private static float turn = 150;

		Page(String name, String subtitle) {
			super(name, subtitle);
		}

		@Override
		public int side() {
			return 112;
		}

		@Override
		public void dragSide(double dx) {
			turn += (float) dx * 1.6F;
		}

		@Override
		public void drawSide(GuiGraphicsExtractor g, int x, int y, int w, int h) {
			Theme.panel(g, x, y, w, h, Parts.l().card);
			Minecraft mc = Minecraft.getInstance();
			Component name = Names.styled(own(), mc.getUser().getName(), Style.EMPTY, "");
			int nw = mc.font.width(name);
			float fit = Math.min(1, (w - 10.0F) / Math.max(1, nw));
			g.pose().pushMatrix();
			g.pose().translate(x + w / 2.0F, y + 12);
			g.pose().scale(fit, fit);
			g.text(mc.font, name, -nw / 2, -4, 0xFFFFFFFF, true);
			g.pose().popMatrix();
			if (mc.player == null) {
				int yy = y + h / 2 - 12;
				for (String s : Theme.wrap("Join a world to see yourself here", w - 16)) {
					Theme.centered(g, s, x + w / 2, yy, Parts.l().muted);
					yy += 11;
				}
				return;
			}
			player(g, mc.player, x + 2, y + 20, x + w - 2, y + h - 14);
			Theme.centered(g, "Drag to turn", x + w / 2, y + h - 12, Parts.l().muted);
		}

		private static <E extends LivingEntity> void player(GuiGraphicsExtractor g, E player, int x0, int y0, int x1, int y1) {
			EntityRenderer<? super E, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
			EntityRenderState state = renderer.createRenderState(player, 1);
			state.shadowPieces.clear();
			state.outlineColor = 0;
			state.nameTag = null;
			state.scoreText = null;
			state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
			if (state instanceof LivingEntityRenderState s) {
				s.bodyRot = 180 + turn + (own().spin && c().bodies ? System.currentTimeMillis() % 2000 * 0.18F : 0);
				s.yRot = 0;
				s.xRot = 0;
				s.boundingBoxHeight /= s.scale;
				s.boundingBoxWidth /= s.scale;
				s.scale = 1;
			}
			float tall = c().bodies ? Math.max(1, own().height / 100.0F * (1 + (own().head / 100.0F - 1) * 0.25F)) : 1;
			// Room for ears and hats above, and for wide wings beside.
			int size = (int) Math.min((y1 - y0) / (2.35F * tall), (x1 - x0) / 1.7F);
			Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-8));
			g.entity(state, size, new Vector3f(0, state.boundingBoxHeight * tall / 2 + 0.12F, 0), rotation, null, x0, y0, x1, y1);
		}
	}

	private static final class CapePage extends Page {
		private MainScreen screen;
		private boolean capeFile;

		CapePage() {
			super("Capes", "Pick a cape, or make one from your own picture");
		}

		@Override
		public boolean dropped(Path file) {
			return OwnCapes.add(file);
		}

		@Override
		public void drawSide(GuiGraphicsExtractor g, int x, int y, int w, int h) {
			super.drawSide(g, x, y, w, h);
			// Whether it is a cape file shows only after reading it, and then there is one more switch.
			if (OwnCapes.isCapeFile(c().picture) != capeFile) screen.refresh();
		}

		private static void wear(String cape, MainScreen screen) {
			own().cape = cape;
			screen.refresh();
		}

		private static Rows.Tile tile(Capes.Cape cape, MainScreen screen) {
			return new Rows.Tile(cape.name(), () -> cape.id().equals(own().cape), (g, x, y, w, h) -> draw(g, CapeArt.get(cape, own().capeColor1, own().capeColor2), x, y, w, h),
				b -> wear(cape.id(), screen));
		}

		private static void draw(GuiGraphicsExtractor g, CapeArt.Texture t, int x, int y, int w, int h) {
			if (t != null) g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, 0, t.frame() * CapeArt.H, w, h, CapeArt.W, CapeArt.H, CapeArt.W, CapeArt.H * t.frames(), -1);
		}

		private static Rows.Row tiles(List<Rows.Tile> tiles) {
			return new Rows.Tiles(30, 48, false, tiles);
		}

		private void ownPictures(List<Rows.Row> rows) {
			rows.add(Parts.section("Your own"));
			List<Rows.Tile> tiles = new ArrayList<>();
			for (String name : OwnCapes.list()) {
				tiles.add(new Rows.Tile(name, () -> own().cape.equals(OwnCapes.ID) && c().picture.equals(name), (g, x, y, w, h) -> draw(g, OwnCapes.texture(name), x, y, w, h), b -> {
					OwnCapes.wear(name);
					screen.refresh();
				}));
			}
			tiles.add(new Rows.Tile("Add a picture", () -> false, null, b -> Pictures.choose("Choose a picture for your cape", f -> {
				if (OwnCapes.add(f)) screen.refresh();
			})));
			rows.add(tiles(tiles));
			if (tiles.size() == 1) rows.add(new Rows.Note("Click the plus or drop a picture on this window. PNG, JPG, GIF and BMP work, and cape files made for Minecraft too."));
		}

		private void fit(List<Rows.Row> rows) {
			String name = c().picture;
			OwnCapes.Fit f = OwnCapes.fit(name);
			capeFile = OwnCapes.isCapeFile(name);
			if (capeFile) rows.add(new Rows.Toggle("Minecraft cape file", "Shows only the back of the cape in it", () -> f.capeFile, v -> f.capeFile = v));
			rows.add(new Rows.Dropdown("Fit", null, () -> List.of("Fill the cape", "Whole picture", "Stretch"), () -> f.mode, v -> {
				f.mode = v;
				screen.refresh();
			}));
			rows.add(new Rows.Slider("Zoom", null, 50, 500, 5, () -> f.zoom, v -> f.zoom = v, v -> v + "%"));
			rows.add(new Rows.Slider("Left to right", null, 0, 100, 1, () -> f.x, v -> f.x = v, v -> v + "%"));
			rows.add(new Rows.Slider("Up and down", null, 0, 100, 1, () -> f.y, v -> f.y = v, v -> v + "%"));
			rows.add(Rows.Color.solid("Around it", () -> f.around, v -> f.around = v));
			rows.add(new Rows.Button("Remove this picture", null, "Remove", () -> {
				OwnCapes.remove(name);
				screen.refresh();
			}).confirm());
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			this.screen = screen;
			boolean picture = own().cape.equals(OwnCapes.ID);
			Capes.Cape worn = Capes.get(own().cape);
			if (picture || worn != null) rows.add(new Rows.Button(picture ? "Your picture" : worn.name(), "You wear this now", "Take off", () -> wear("", screen)));
			if (picture) fit(rows);
			if (worn != null && worn.colors() > 0) rows.add(color("First color", () -> own().capeColor1, v -> own().capeColor1 = v));
			if (worn != null && worn.colors() > 1) rows.add(color("Second color", () -> own().capeColor2, v -> own().capeColor2 = v));
			ownPictures(rows);
			for (String s : Capes.groups()) {
				rows.add(Parts.section(s));
				rows.add(tiles(Capes.in(s).stream().map(cape -> tile(cape, screen)).toList()));
			}
			rows.add(Parts.section("Movement"));
			rows.add(new Rows.Slider("Leaning", "How far it swings out while you move", 0, 200, 5, () -> c().capeMovement, v -> c().capeMovement = v, v -> v + "%"));
			rows.add(new Rows.Slider("Breeze", "How much it moves while you stand still", 0, 300, 5, () -> c().capeWind, v -> c().capeWind = v, v -> v + "%"));
		}
	}

	private static final class NamePage extends Page {
		NamePage() {
			super("Name", "Your name in any color, letter by letter");
		}

		private static String shown() {
			return own().name.isEmpty() ? Minecraft.getInstance().getUser().getName() : own().name;
		}

		private static Rows.Row presets(MainScreen screen) {
			List<Rows.Tile> tiles = new ArrayList<>();
			for (Names.Preset p : Names.PRESETS) {
				Outfit look = new Outfit();
				look.name = p.name();
				p.apply(look);
				tiles.add(new Rows.Tile(null, () -> own().nameColors.equals(look.nameColors) && own().nameMotion == look.nameMotion, (g, x, y, w, h) -> {
					Component text = Names.styled(look, "", Style.EMPTY, "");
					g.text(Theme.font(), text, x + (w - Theme.font().width(text)) / 2, y + 5, -1, true);
				}, b -> {
					p.apply(own());
					screen.refresh();
				}));
			}
			return new Rows.Tiles(56, 18, false, tiles);
		}

		private static void movement(List<Rows.Row> rows, MainScreen screen) {
			Outfit o = own();
			rows.add(Parts.section("Movement"));
			rows.add(new Rows.Dropdown("Movement", null, () -> Outfit.MOTIONS, () -> o.nameMotion, i -> {
				o.nameMotion = i;
				screen.refresh();
			}));
			if (o.nameMotion == 0) return;
			rows.add(new Rows.Slider("Speed", null, 10, 400, 10, () -> o.nameSpeed, v -> o.nameSpeed = v, v -> v + "%"));
			boolean travels = o.nameMotion == 1 || o.nameMotion == 5;
			if (travels) rows.add(new Rows.Slider("Colors at once", "Low stretches them, high repeats them", 25, 400, 25, () -> o.nameSpread, v -> o.nameSpread = v, v -> v + "%"));
			if (travels || o.nameMotion == 3) rows.add(new Rows.Toggle("Other way around", null, () -> o.nameReverse, v -> o.nameReverse = v));
		}

		private static void style(List<Rows.Row> rows, MainScreen screen) {
			Outfit o = own();
			rows.add(Parts.section("Style"));
			rows.add(new Rows.Toggle("Bold", null, () -> o.bold, v -> o.bold = v));
			rows.add(new Rows.Toggle("Italic", null, () -> o.italic, v -> o.italic = v));
			rows.add(new Rows.Toggle("Underline", null, () -> o.underline, v -> o.underline = v));
			rows.add(new Rows.Toggle("Strikethrough", null, () -> o.strike, v -> o.strike = v));
			rows.add(new Rows.Toggle("Scrambled", null, () -> o.magic, v -> o.magic = v));
			rows.add(new Rows.Dropdown("Letters", null, () -> Outfit.LETTERS, () -> o.nameLetters, i -> o.nameLetters = i));
			rows.add(new Rows.Dropdown("Shadow", null, () -> List.of("Normal", "None", "Own color"), () -> o.nameShadow >= 0 ? 2 : -1 - o.nameShadow, i -> {
				o.nameShadow = i == 2 ? 0x3A1030 : -1 - i;
				screen.refresh();
			}));
			if (o.nameShadow >= 0) rows.add(color("Shadow color", () -> Math.max(0, o.nameShadow), v -> o.nameShadow = v));
		}

		private static void symbols(List<Rows.Row> rows, MainScreen screen) {
			Outfit o = own();
			rows.add(Parts.section("Symbols"));
			rows.add(choice("In front", null, Names.BADGES, () -> o.badge, v -> o.badge = v));
			rows.add(choice("Behind", null, Names.BADGES, () -> o.badgeAfter, v -> o.badgeAfter = v));
			rows.add(new Rows.Toggle("Own color for symbols", null, () -> o.badgeColor >= 0, v -> {
				o.badgeColor = v ? 0xFFD34D : -1;
				screen.refresh();
			}));
			if (o.badgeColor >= 0) rows.add(color("Symbol color", () -> Math.max(0, o.badgeColor), v -> o.badgeColor = v));
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Outfit o = own();
			Config.Cosmetics c = c();
			rows.add(new Rows.Text("Name", "Empty for your own", Minecraft.getInstance().getUser().getName(), 110, () -> o.name, v -> o.name = Outfit.cleanName(v)));
			rows.add(Parts.section("Ready-made"));
			rows.add(presets(screen));
			rows.add(Parts.section("Colors"));
			rows.add(new Rows.Colors("Colors", "From the first letter to the last", Outfit.MAX_COLORS, () -> o.nameColors, l -> {
				boolean count = l.size() != o.nameColors.size();
				o.nameColors = l;
				if (count) screen.refresh();
			}));
			if (o.nameColors.size() > 1) rows.add(new Rows.Toggle("Blend the colors", "Off gives every color its own part", () -> !o.nameSteps, v -> o.nameSteps = !v));
			rows.add(new LetterColors());
			movement(rows, screen);
			style(rows, screen);
			symbols(rows, screen);
			rows.add(Parts.section("Where it shows"));
			rows.add(new Rows.Toggle("Above heads", null, () -> c.nameAboveHead, v -> c.nameAboveHead = v));
			rows.add(new Rows.Toggle("In the player list", null, () -> c.nameInList, v -> c.nameInList = v));
			rows.add(new Rows.Toggle("In chat", null, () -> c.nameInChat, v -> c.nameInChat = v));
			rows.add(new Rows.Note("Only people with SkyMochi see this, and in chat they can point at your name to see the real one. Commands and trades keep using your real name."));
			rows.add(new Rows.Button("Back to your real name", null, "Reset", () -> {
				Outfit plain = new Outfit();
				o.name = o.badge = o.badgeAfter = "";
				o.nameColors = plain.nameColors;
				o.letterColors = plain.letterColors;
				o.bold = o.italic = o.underline = o.strike = o.magic = o.nameSteps = o.nameReverse = false;
				o.nameMotion = o.nameLetters = 0;
				o.nameSpeed = o.nameSpread = 100;
				o.nameShadow = o.badgeColor = -1;
				screen.refresh();
			}).confirm());
		}
	}

	/** Every letter of the name, to give single ones their own color. */
	private static final class LetterColors extends Rows.Row {
		private static final int CELL = 15;
		private static final int GAP = 2;
		private static final int HEAD = 30;
		private int from = -1;
		private int to = -1;
		private boolean picking;
		private boolean selecting;
		private final ColorPicker picker = new ColorPicker(this::current, this::paint, false);

		LetterColors() {
			super("Single letters", () -> "Click one or drag over a few");
		}

		private static int[] letters() {
			return NamePage.shown().codePoints().limit(Outfit.MAX_NAME).toArray();
		}

		private static int own(int i) {
			List<Integer> l = CosmeticTabs.own().letterColors;
			return i < l.size() ? l.get(i) : -1;
		}

		private boolean open() {
			return from >= 0 && from < letters().length;
		}

		private int current() {
			int i = Math.min(from, to);
			if (own(i) >= 0) return 0xFF000000 | own(i);
			return 0xFF000000 | Names.color(CosmeticTabs.own(), i, letters().length, 0);
		}

		private void paint(int color) {
			change(color & 0xFFFFFF);
		}

		private void change(int color) {
			List<Integer> l = new ArrayList<>(CosmeticTabs.own().letterColors);
			while (l.size() < letters().length) l.add(-1);
			for (int i = Math.min(from, to); i <= Math.min(Math.max(from, to), letters().length - 1); i++) l.set(i, color);
			while (!l.isEmpty() && l.getLast() < 0) l.removeLast();
			CosmeticTabs.own().letterColors = l;
		}

		private int columns() {
			return Math.max(1, (w - 18 + GAP) / (CELL + GAP));
		}

		private int bodyY() {
			return y + HEAD + (letters().length + columns() - 1) / columns() * (CELL + GAP);
		}

		@Override
		public int height() {
			return bodyY() - y + 6 + (open() ? 17 + ColorPicker.height(false) : 0);
		}

		private int at(double mx, double my) {
			int n = letters().length;
			for (int i = 0; i < n; i++) {
				int cx = x + 9 + i % columns() * (CELL + GAP);
				int cy = y + HEAD + i / columns() * (CELL + GAP);
				if (mx >= cx && mx < cx + CELL + GAP && my >= cy && my < cy + CELL + GAP) return i;
			}
			return -1;
		}

		private boolean overLink(double mx, double my) {
			return open() && mx >= x + w - 12 - Theme.width("follow the rest") && my >= bodyY() && my < bodyY() + 13;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			card(g, mx, my, dt);
			Theme.text(g, label, x + 9, y + 6, Parts.l().text);
			Theme.text(g, Theme.cut(desc.get(), w - 18), x + 9, y + 17, Parts.l().subtext);
			int[] all = letters();
			long now = System.currentTimeMillis();
			for (int i = 0; i < all.length; i++) {
				int cx = x + 9 + i % columns() * (CELL + GAP);
				int cy = y + HEAD + i / columns() * (CELL + GAP);
				boolean on = open() && i >= Math.min(from, to) && i <= Math.max(from, to);
				Theme.panel(g, cx, cy, CELL, CELL, on ? Parts.l().accent : i == at(mx, my) ? Parts.l().muted : Parts.l().control);
				Theme.panel(g, cx + 1, cy + 1, CELL - 2, CELL - 2, 0xFF14111C);
				boolean colored = CosmeticTabs.own().colorsName();
				Theme.centered(g, Character.toString(all[i]), cx + CELL / 2 + 1, cy + 4, colored ? 0xFF000000 | Names.color(CosmeticTabs.own(), i, all.length, now) : -1);
				if (own(i) >= 0) g.fill(cx + 3, cy + CELL - 3, cx + CELL - 3, cy + CELL - 2, 0xFF000000 | own(i));
			}
			if (!open()) return;
			int ty = bodyY() + 3;
			Theme.text(g, from == to ? "Letter " + (from + 1) : "Letters " + (Math.min(from, to) + 1) + " to " + (Math.max(from, to) + 1), x + 9, ty, Parts.l().subtext);
			Theme.text(g, "follow the rest", x + w - 9 - Theme.width("follow the rest"), ty, overLink(mx, my) ? Parts.l().accent : Parts.l().muted);
			picker.draw(g, x + 9, ty + 13, w - 18);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			int i = at(mx, my);
			if (i >= 0) {
				boolean again = from == i && to == i;
				from = to = again ? -1 : i;
				selecting = !again;
			} else if (overLink(mx, my)) {
				change(-1);
			} else if (open() && my >= bodyY() + 15) {
				picking = true;
				picker.click(mx, my);
			}
			return true;
		}

		@Override
		public void drag(double mx, double my) {
			if (picking) picker.drag(mx, my);
			else if (selecting && at(mx, my) >= 0) to = at(mx, my);
		}

		@Override
		public void release() {
			picking = selecting = false;
			picker.release();
		}
	}

	private static final class ModelPage extends Page {
		ModelPage() {
			super("Player Model", "Size, hats, wings and silly things");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Outfit o = own();
			rows.add(Parts.section("Size"));
			rows.add(new Rows.Slider("Height", null, 40, 160, 5, () -> o.height, v -> o.height = v, v -> v + "%"));
			rows.add(new Rows.Slider("Width", null, 40, 160, 5, () -> o.width, v -> o.width = v, v -> v + "%"));
			rows.add(new Rows.Slider("Head", null, 50, 200, 5, () -> o.head, v -> o.head = v, v -> v + "%"));
			rows.add(Parts.section("Extras"));
			rows.add(choice("Hat", null, Extras.HATS, () -> o.hat, v -> {
				o.hat = v;
				o.hatColor = Extras.hatColor(v);
				screen.refresh();
			}));
			if (!o.hat.isEmpty()) rows.add(color("Hat color", () -> o.hatColor, v -> o.hatColor = v));
			rows.add(choice("Wings", null, Extras.WINGS, () -> o.wings, v -> {
				o.wings = v;
				o.wingsColor = Extras.wingsColor(v);
				screen.refresh();
			}));
			if (!o.wings.isEmpty()) rows.add(color("Wing color", () -> o.wingsColor, v -> o.wingsColor = v));
			rows.add(Parts.section("Silly"));
			rows.add(new Rows.Toggle("Upside down", null, () -> o.upsideDown, v -> o.upsideDown = v));
			rows.add(new Rows.Toggle("Spinning", null, () -> o.spin, v -> o.spin = v));
			rows.add(new Rows.Note("Only the way you look changes. Your hitbox, reach and speed stay the same."));
			rows.add(new Rows.Button("Back to normal", null, "Reset", () -> {
				o.height = o.width = o.head = 100;
				o.hat = o.wings = "";
				o.upsideDown = o.spin = false;
				screen.refresh();
			}).confirm());
		}
	}

	private static final class SharePage extends Page {
		SharePage() {
			super("Sharing", "Who sees what");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Cosmetics c = c();
			rows.add(new Rows.Toggle("Cosmetics", "The main switch for capes, names, hats and sizes", () -> c.enabled, v -> c.enabled = v));
			rows.add(Parts.section("Others"));
			rows.add(new Rows.Toggle("Show others", "What other SkyMochi players wear", () -> c.others, v -> c.others = v));
			rows.add(new Rows.Toggle("Their edited names", "Off shows their real names", () -> c.otherNames, v -> c.otherNames = v));
			rows.add(new Rows.Toggle("Capes from their pictures", "The server only passes on approved ones", () -> c.otherPictures, v -> c.otherPictures = v));
			rows.add(new Rows.Toggle("Changed sizes", "Off shows every player at normal size", () -> c.bodies, v -> c.bodies = v));
			rows.add(Parts.section("You"));
			rows.add(new Rows.Toggle("Share my look", "Off also removes it from the server", () -> c.share, v -> c.share = v));
			rows.add(new Rows.Info(() -> {
				List<Rows.InfoLine> lines = new ArrayList<>();
				lines.add(Parts.quiet(Sharing.status()));
				if (Sharing.players() > 0) lines.add(Parts.line("Players with a look", String.valueOf(Sharing.players())));
				if (!Sharing.sendStatus().isEmpty()) lines.add(Parts.quiet(Sharing.sendStatus()));
				if (!Sharing.pictureStatus().isEmpty()) lines.add(Parts.quiet(Sharing.pictureStatus()));
				return lines;
			}));
			rows.add(new Rows.Button("Load again", "Happens by itself every 10 minutes", "Load", Sharing::refresh));
			rows.add(new Rows.Text("Server", "Empty uses the SkyMochi server", "https://", 110, () -> c.server, v -> c.server = v.strip()));
			rows.add(new Rows.Note("Sharing sends your player id and the look you picked here, with the picture if you made your own cape. Nothing else. Only people with SkyMochi can see it."));
		}
	}
}
