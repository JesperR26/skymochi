package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.cosmetics.CapeArt;
import dev.skymochi.cosmetics.Capes;
import dev.skymochi.cosmetics.Extras;
import dev.skymochi.cosmetics.Names;
import dev.skymochi.cosmetics.Outfit;
import dev.skymochi.cosmetics.Sharing;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.gui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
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
	private static String group = "";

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

	private static Rows.Row color(String label, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
		return new Rows.Color(label, () -> 0xFF000000 | get.getAsInt(), v -> set.accept(v & 0xFFFFFF)).solid();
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
		CapePage() {
			super("Capes", "Pick a cape, it moves with real cloth physics");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			List<String> groups = new ArrayList<>(List.of(""));
			groups.addAll(Capes.groups());
			rows.add(new Rows.Dropdown("Show", null, () -> groups.stream().map(s -> s.isEmpty() ? "All capes" : s).toList(), () -> Math.max(0, groups.indexOf(group)), i -> {
				group = groups.get(i);
				screen.refresh();
			}));
			Capes.Cape worn = Capes.get(own().cape);
			rows.add(new Rows.Button("Wearing: " + (worn == null ? "no SkyMochi cape" : worn.name()), null, "Take off", () -> {
				own().cape = "";
				screen.refresh();
			}));
			if (worn != null && worn.colors() > 0) rows.add(color("First color", () -> own().capeColor1, v -> own().capeColor1 = v));
			if (worn != null && worn.colors() > 1) rows.add(color("Second color", () -> own().capeColor2, v -> own().capeColor2 = v));
			for (String s : Capes.groups()) {
				if (!group.isEmpty() && !group.equals(s)) continue;
				rows.add(Parts.section(s));
				rows.add(new CapeGrid(Capes.in(s), cape -> {
					own().cape = cape.id();
					screen.refresh();
				}));
			}
			rows.add(Parts.section("Physics"));
			rows.add(new Rows.Slider("Weight", "Light capes fly up sooner", 20, 250, 5, () -> c().capeWeight, v -> c().capeWeight = v, v -> v + "%"));
			rows.add(new Rows.Slider("Wind", "How much it moves while you stand still", 0, 300, 5, () -> c().capeWind, v -> c().capeWind = v, v -> v + "%"));
		}
	}

	/** Every cape as a small picture. */
	private static final class CapeGrid extends Rows.Row {
		private static final int CW = 30;
		private static final int CH = 48;
		private static final int GAP = 6;
		private final List<Capes.Cape> capes;
		private final Consumer<Capes.Cape> pick;

		CapeGrid(List<Capes.Cape> capes, Consumer<Capes.Cape> pick) {
			super("", null);
			this.capes = capes;
			this.pick = pick;
		}

		private int columns() {
			return Math.max(1, (w - 4 + GAP) / (CW + GAP));
		}

		@Override
		public int height() {
			return (capes.size() + columns() - 1) / columns() * (CH + GAP) + 6;
		}

		private int left(int i) {
			int row = columns() * (CW + GAP) - GAP;
			return x + (w - row) / 2 + i % columns() * (CW + GAP);
		}

		private int top(int i) {
			return y + 4 + i / columns() * (CH + GAP);
		}

		private int at(double mx, double my) {
			for (int i = 0; i < capes.size(); i++) {
				if (mx >= left(i) && mx < left(i) + CW && my >= top(i) && my < top(i) + CH) return i;
			}
			return -1;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			int over = at(mx, my);
			for (int i = 0; i < capes.size(); i++) {
				Capes.Cape cape = capes.get(i);
				int px = left(i);
				int py = top(i);
				boolean on = cape.id().equals(own().cape);
				if (on || i == over) Theme.panel(g, px - 2, py - 2, CW + 4, CH + 4, on ? Parts.l().accent : Parts.l().muted);
				g.fill(px, py, px + CW, py + CH, Parts.l().control);
				CapeArt.Texture t = CapeArt.get(cape, own().capeColor1, own().capeColor2);
				if (t == null) continue;
				g.blit(RenderPipelines.GUI_TEXTURED, t.id(), px, py, 0, t.frame() * CapeArt.H, CW, CH, CapeArt.W, CapeArt.H, CapeArt.W, CapeArt.H * t.frames(), -1);
			}
			if (over >= 0) g.setTooltipForNextFrame(Theme.styled(capes.get(over).name()), mx, my);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			int i = at(mx, my);
			if (i >= 0) pick.accept(capes.get(i));
			return i >= 0;
		}
	}

	private static final class NamePage extends Page {
		NamePage() {
			super("Name", "Change your name and give it color");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Outfit o = own();
			rows.add(new Rows.Text("Name", "Empty for your own", Minecraft.getInstance().getUser().getName(), 110, () -> o.name, v -> o.name = Outfit.cleanName(v)));
			rows.add(new Rows.Dropdown("Color", null, () -> Outfit.NAME_STYLES, () -> o.nameStyle, i -> {
				o.nameStyle = i;
				screen.refresh();
			}));
			if (o.nameStyle >= 1 && o.nameStyle <= 3) rows.add(color(o.nameStyle == 1 ? "Name color" : "First color", () -> o.nameColor1, v -> o.nameColor1 = v));
			if (o.nameStyle == 2 || o.nameStyle == 3) rows.add(color("Second color", () -> o.nameColor2, v -> o.nameColor2 = v));
			rows.add(choice("Symbol", "In front of your name", Names.BADGES, () -> o.badge, v -> o.badge = v));
			rows.add(new Rows.Toggle("Bold", null, () -> o.bold, v -> o.bold = v));
			rows.add(new Rows.Toggle("Italic", null, () -> o.italic, v -> o.italic = v));
			rows.add(new Rows.Note("Your name changes above your head, in the player list and in chat, for you and for others with the mod. Commands, trades and everyone without the mod still use your real name. Others can hover over an edited name in chat to see the real one."));
			rows.add(new Rows.Button("Back to your real name", null, "Reset", () -> {
				o.name = o.badge = "";
				o.nameStyle = 0;
				o.bold = o.italic = false;
				screen.refresh();
			}));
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
			}));
		}
	}

	private static final class SharePage extends Page {
		SharePage() {
			super("Sharing", "Who sees what");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Cosmetics c = c();
			rows.add(new Rows.Toggle("Cosmetics", "The main switch for everything in this group", () -> c.enabled, v -> c.enabled = v));
			rows.add(Parts.section("Others"));
			rows.add(new Rows.Toggle("Show others", "What other SkyMochi players wear", () -> c.others, v -> c.others = v));
			rows.add(new Rows.Toggle("Their edited names", "Off shows their real names", () -> c.otherNames, v -> c.otherNames = v));
			rows.add(new Rows.Toggle("Changed sizes", "Off shows every player at normal size", () -> c.bodies, v -> c.bodies = v));
			rows.add(Parts.section("You"));
			rows.add(new Rows.Toggle("Share my look", "Off also removes it from the server", () -> c.share, v -> c.share = v));
			rows.add(new Rows.Info(() -> {
				List<Rows.InfoLine> lines = new ArrayList<>();
				lines.add(Parts.quiet(Sharing.status()));
				if (Sharing.players() > 0) lines.add(Parts.line("Players with a look", String.valueOf(Sharing.players())));
				if (!Sharing.sendStatus().isEmpty()) lines.add(Parts.quiet(Sharing.sendStatus()));
				return lines;
			}));
			rows.add(new Rows.Button("Load again", "Happens by itself every 10 minutes", "Load", Sharing::refresh));
			rows.add(new Rows.Text("Server", "Empty uses the SkyMochi server", "https://", 110, () -> c.server, v -> c.server = v.strip()));
			rows.add(new Rows.Note("Sharing sends your player id and the look you picked here, nothing else. Only people with SkyMochi can see it."));
		}
	}
}
