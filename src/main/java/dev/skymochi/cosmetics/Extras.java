package dev.skymochi.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** Things on the head and on the back, built out of colored boxes and painted wings. Sizes are in model pixels. */
public final class Extras {
	public static final List<String> HATS = List.of("", "Halo", "Cat Ears", "Bunny Ears", "Devil Horns", "Crown", "Antlers", "Top Hat", "Wizard Hat", "Santa Hat", "Headphones",
		"Shades", "Propeller Cap");
	public static final List<String> WINGS = List.of("", "Angel", "Dragon", "Butterfly", "Fairy", "Bat", "Crystal");
	private static final int WING = 48;
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();

	private Extras() {
	}

	/** The color a hat has before the player picks one. */
	public static int hatColor(String hat) {
		return switch (hat) {
			case "Cat Ears", "Shades" -> 0x2B2530;
			case "Bunny Ears" -> 0xF7F0EC;
			case "Devil Horns", "Santa Hat" -> 0xC4202F;
			case "Antlers" -> 0x8A5F3C;
			case "Top Hat" -> 0x1C1A22;
			case "Wizard Hat" -> 0x4B3AA8;
			case "Headphones" -> 0xFF7AA8;
			case "Propeller Cap" -> 0xF2C230;
			default -> 0xFFD34D;
		};
	}

	public static int wingsColor(String wings) {
		return switch (wings) {
			case "Dragon" -> 0x8E2BD9;
			case "Bat" -> 0x4A3A55;
			case "Butterfly" -> 0x3FA2FF;
			case "Fairy" -> 0xA6F0FF;
			case "Crystal" -> 0xD48BFF;
			default -> 0xFFFFFF;
		};
	}

	private static Identifier texture(String name) {
		return TEXTURES.computeIfAbsent(name, n -> {
			NativeImage img = new NativeImage(n.isEmpty() ? 4 : WING, n.isEmpty() ? 4 : WING, false);
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = 0; x < img.getWidth(); x++) img.setPixel(x, y, n.isEmpty() ? -1 : wing(n, (x + 0.5F) / WING, (y + 0.5F) / WING));
			}
			Identifier id = Identifier.fromNamespaceAndPath("skymochi", "extra/" + (n.isEmpty() ? "white" : n.toLowerCase(java.util.Locale.ROOT)));
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "SkyMochi " + n, img));
			return id;
		});
	}

	// Boxes

	private static final class Boxes {
		private final PoseStack pose;
		private final VertexConsumer out;
		private final int light;

		private Boxes(PoseStack pose, VertexConsumer out, int light) {
			this.pose = pose;
			this.out = out;
			this.light = light;
		}

		private void corner(float x, float y, float z, int color, float nx, float ny, float nz) {
			out.addVertex(pose.last(), x / 16, y / 16, z / 16).setColor(0xFF000000 | color).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pose.last(), nx, ny, nz);
		}

		/** A box from its lowest corner and its size. */
		void box(float x, float y, float z, float w, float h, float d, int c) {
			float x1 = x + w;
			float y1 = y + h;
			float z1 = z + d;
			quad(c, 0, 0, -1, x, y, z, x, y1, z, x1, y1, z, x1, y, z);
			quad(c, 0, 0, 1, x1, y, z1, x1, y1, z1, x, y1, z1, x, y, z1);
			quad(c, -1, 0, 0, x, y, z1, x, y1, z1, x, y1, z, x, y, z);
			quad(c, 1, 0, 0, x1, y, z, x1, y1, z, x1, y1, z1, x1, y, z1);
			quad(c, 0, -1, 0, x, y, z1, x, y, z, x1, y, z, x1, y, z1);
			quad(c, 0, 1, 0, x, y1, z, x, y1, z1, x1, y1, z1, x1, y1, z);
		}

		private void quad(int c, float nx, float ny, float nz, float... p) {
			for (int i = 0; i < 12; i += 3) corner(p[i], p[i + 1], p[i + 2], c, nx, ny, nz);
		}

		void turned(float x, float y, float z, float xRot, float yRot, float zRot, Consumer<Boxes> draw) {
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(Axis.ZP.rotationDegrees(zRot));
			pose.mulPose(Axis.YP.rotationDegrees(yRot));
			pose.mulPose(Axis.XP.rotationDegrees(xRot));
			draw.accept(this);
			pose.popPose();
		}
	}

	private static int dark(int c) {
		return Names.mix(0, c, 0.72F);
	}

	private static int light(int c) {
		return Names.mix(c, 0xFFFFFF, 0.45F);
	}

	/** Draws with the pose already on the head: down is positive, the face looks to negative z. */
	static void hat(String hat, int color, PoseStack pose, SubmitNodeCollector out, int light, float age, boolean helmet) {
		boolean glow = hat.equals("Halo");
		RenderType type = glow ? RenderTypes.entityTranslucentEmissive(texture("")) : RenderTypes.entityCutout(texture(""));
		float top = helmet ? -9.6F : -8.5F;
		out.submitCustomGeometry(pose, type, (at, buffer) -> {
			PoseStack own = new PoseStack();
			own.last().set(at);
			hat(hat, color, new Boxes(own, buffer, glow ? LightCoordsUtil.FULL_BRIGHT : light), top, age);
		});
	}

	private static void hat(String hat, int c, Boxes b, float top, float age) {
		float half = -top - 4.1F;
		switch (hat) {
			case "Halo" -> {
				float y = top - 3.4F + 0.35F * Mth.sin(age * 0.08F);
				for (int i = 0; i < 16; i++) b.turned(0, y, 0, 0, i * 22.5F, 0, q -> q.box(-0.95F, 0, -4.7F, 1.9F, 0.8F, 0.9F, light(c)));
			}
			case "Cat Ears" -> {
				for (int s = -1; s <= 1; s += 2) {
					int side = s;
					b.turned(s * 2.6F, top + 0.4F, -0.5F, 0, 0, s * 10, q -> {
						for (int i = 0; i < 4; i++) q.box(-1.8F + i * 0.45F, -1 - i, 0, 3.6F - i * 0.9F, 1, 1.2F, c);
						for (int i = 0; i < 3; i++) q.box(-1.1F + i * 0.4F, -1 - i, -0.15F, 2.2F - i * 0.8F, 1, 0.2F, 0xFFB3C7);
					});
				}
			}
			case "Bunny Ears" -> {
				for (int s = -1; s <= 1; s += 2) {
					int side = s;
					b.turned(s * 1.9F, top + 0.4F, 0, -6 + 3 * Mth.sin(age * 0.07F + s), 0, s * 7, q -> {
						q.box(-1.2F, -6, 0, 2.4F, 6, 1, c);
						q.box(-0.8F, -7, 0, 1.6F, 1, 1, c);
						q.box(-0.6F, -5.6F, -0.15F, 1.2F, 5, 0.2F, 0xFFB3C7);
						// One ear is folded over.
						if (side > 0) q.turned(0, -6.6F, 0.5F, -115, 0, 0, f -> f.box(-1.1F, -3, -0.5F, 2.2F, 3, 0.9F, dark(c)));
						else q.box(-1.1F, -9, 0, 2.2F, 2.4F, 1, c);
					});
				}
			}
			case "Devil Horns" -> {
				for (int s = -1; s <= 1; s += 2) {
					b.turned(s * 2.8F, top + 0.8F, -2.4F, 12, 0, s * 28, q -> {
						q.box(-1, -1.6F, -1, 2, 1.6F, 2, dark(c));
						q.box(-0.75F, -3, -0.75F, 1.5F, 1.4F, 1.5F, c);
					});
					b.turned(s * 4.2F, top - 1.7F, -2.9F, 14, 0, s * -4, q -> {
						q.box(-0.5F, -1.5F, -0.5F, 1, 1.7F, 1, c);
						q.box(-0.25F, -2.5F, -0.25F, 0.5F, 1, 0.5F, light(c));
					});
				}
			}
			case "Crown" -> {
				float r = half + 0.35F;
				float y = top - 1.2F;
				for (int side = 0; side < 4; side++) {
					b.turned(0, 0, 0, 0, side * 90, 0, q -> {
						q.box(-r, y, -r, 2 * r, 2, 0.8F, c);
						for (int i = 0; i < 4; i++) q.box(-r + i * (2 * r - 1.2F) / 3, y - (i % 3 == 0 ? 1.8F : 1.2F), -r, 1.2F, 1.8F, 0.8F, c);
						q.box(-0.6F, y + 0.4F, -r - 0.2F, 1.2F, 1.2F, 0.4F, 0xE8315B);
						q.box(-r + 1.2F, y + 0.6F, -r - 0.15F, 0.9F, 0.9F, 0.3F, 0x3FA9FF);
						q.box(r - 2.1F, y + 0.6F, -r - 0.15F, 0.9F, 0.9F, 0.3F, 0x3FA9FF);
					});
				}
			}
			case "Antlers" -> {
				for (int s = -1; s <= 1; s += 2) {
					b.turned(s * 2.2F, top + 0.4F, 0, 0, 0, s * 24, q -> {
						q.box(-0.55F, -6.5F, -0.55F, 1.1F, 6.5F, 1.1F, c);
						q.turned(0, -3, 0, 0, 0, 50, t -> t.box(-0.4F, -3, -0.4F, 0.8F, 3, 0.8F, c));
						q.turned(0, -4.6F, 0, 0, 0, -48, t -> t.box(-0.4F, -3.2F, -0.4F, 0.8F, 3.2F, 0.8F, c));
						q.turned(0, -6, 0, -35, 0, 20, t -> t.box(-0.35F, -2.4F, -0.35F, 0.7F, 2.4F, 0.7F, light(c)));
					});
				}
			}
			case "Top Hat" -> b.turned(0, top + 0.5F, 0, -5, 0, 3, q -> {
				q.box(-5.8F, -0.9F, -5.8F, 11.6F, 0.9F, 11.6F, c);
				q.box(-3.7F, -7.4F, -3.7F, 7.4F, 6.5F, 7.4F, c);
				q.box(-3.85F, -2.5F, -3.85F, 7.7F, 1.6F, 7.7F, 0xD8344F);
			});
			case "Wizard Hat" -> {
				b.box(-6.3F, top - 0.4F, -6.3F, 12.6F, 0.9F, 12.6F, dark(c));
				b.box(-4.2F, top - 2.6F, -4.2F, 8.4F, 2.4F, 8.4F, c);
				b.box(-4.35F, top - 1.3F, -4.35F, 8.7F, 0.9F, 8.7F, 0xFFD34D);
				b.turned(0, top - 2.5F, 0, -7, 0, 0, q -> {
					q.box(-3.1F, -2.2F, -3.1F, 6.2F, 2.3F, 6.2F, c);
					q.turned(0, -2.1F, 0, -13, 0, 6, r -> {
						r.box(-2, -2.3F, -2, 4, 2.4F, 4, c);
						r.turned(0, -2.2F, 0, -24, 0, 10, t -> {
							t.box(-1, -2.4F, -1, 2, 2.5F, 2, dark(c));
							t.box(-0.7F, -3.6F, -0.7F, 1.4F, 1.4F, 1.4F, 0xFFD34D);
						});
					});
				});
			}
			case "Santa Hat" -> {
				b.box(-half - 0.5F, top - 0.2F, -half - 0.5F, 2 * half + 1, 2, 2 * half + 1, 0xFFFFFF);
				b.box(-3.7F, top - 2.4F, -3.7F, 7.4F, 2.4F, 7.4F, c);
				b.turned(0, top - 2.2F, 0, 0, 0, 16, q -> {
					q.box(-2.7F, -2, -2.7F, 5.4F, 2.2F, 5.4F, c);
					q.turned(0, -1.8F, 0, 0, 0, 38, r -> {
						r.box(-1.7F, -2.4F, -1.7F, 3.4F, 2.6F, 3.4F, c);
						r.turned(0, -2.2F, 0, 0, 0, 45 + 4 * Mth.sin(age * 0.1F), t -> {
							t.box(-0.9F, -2, -0.9F, 1.8F, 2.1F, 1.8F, dark(c));
							t.box(-1.3F, -4.2F, -1.3F, 2.6F, 2.6F, 2.6F, 0xFFFFFF);
						});
					});
				});
			}
			case "Headphones" -> {
				b.box(-half - 0.6F, top - 0.7F, -0.9F, 2 * half + 1.2F, 1, 1.8F, dark(c));
				for (int s = -1; s <= 1; s += 2) {
					b.box(s > 0 ? half - 0.4F : -half - 0.6F, top, -0.9F, 1, 4, 1.8F, dark(c));
					b.box(s > 0 ? half : -half - 1.6F, top + 2.8F, -2, 1.6F, 4, 4, c);
					b.box(s > 0 ? half + 1.5F : -half - 1.9F, top + 3.8F, -1, 0.4F, 2, 2, light(c));
				}
			}
			case "Shades" -> {
				float f = -half - 0.55F;
				b.box(-half - 0.2F, top + 3.6F, f, 2 * half + 0.4F, 0.6F, 0.5F, c);
				for (int s = -1; s <= 1; s += 2) {
					b.box(s > 0 ? 0.6F : -3.7F, top + 4, f, 3.1F, 1.5F, 0.5F, 0x0D0D12);
					b.box(s > 0 ? 1 : -3.3F, top + 5.4F, f, 2.3F, 0.5F, 0.5F, 0x0D0D12);
					b.box(s > 0 ? 1.1F : -3.2F, top + 4.3F, f - 0.05F, 0.8F, 0.5F, 0.1F, 0xFFFFFF);
					b.box(s > 0 ? half : -half - 0.4F, top + 3.6F, f, 0.4F, 0.6F, half + 1.5F, c);
				}
			}
			case "Propeller Cap" -> {
				b.box(-half - 0.25F, top - 0.6F, -half - 0.25F, 2 * half + 0.5F, 2.2F, 2 * half + 0.5F, c);
				b.box(-half + 0.8F, top - 1.5F, -half + 0.8F, 2 * half - 1.6F, 1, 2 * half - 1.6F, light(c));
				b.box(-half, top + 0.8F, -half - 2.6F, 2 * half, 0.7F, 2.6F, dark(c));
				b.box(-0.35F, top - 3.4F, -0.35F, 0.7F, 2, 0.7F, 0xE8E8EE);
				b.turned(0, top - 3.6F, 0, 0, age * 22, 0, q -> {
					q.box(0.2F, 0, -0.6F, 3.8F, 0.35F, 1.2F, 0xFF4D5E);
					q.box(-4, 0, -0.6F, 3.8F, 0.35F, 1.2F, 0x3FA9FF);
				});
			}
			default -> {
			}
		}
	}

	// Wings

	private static int argb(int c, float light) {
		return 0xFF000000 | (light <= 1 ? Names.mix(0, c, light) : Names.mix(c, 0xFFFFFF, Math.min(1, light - 1)));
	}

	/** Paints the wing on one side. The hinge is on the left edge, a third of the way down. Grey so it can be tinted. */
	static int wing(String name, float x, float y) {
		float dx = x;
		float dy = y - 0.42F;
		switch (name) {
			case "Angel" -> {
				// Three rows of feathers that fan out from the arm of the wing.
				float arm = 0.42F - 0.38F * Mth.sin(Math.min(1, x * 1.15F) * 2.2F);
				for (int row = 0; row < 3; row++) {
					float length = (0.24F + row * 0.17F) * (0.65F + 0.7F * x) * (x > 0.86F ? 1 - (x - 0.86F) * 3 : 1);
					float wave = x * (13 - row * 2) + (y - arm) * 2;
					float tip = Math.abs(wave - (float) Math.floor(wave) - 0.5F);
					float bottom = arm + length - tip * 0.1F;
					if (y > arm && y < bottom) return argb(0xFFFFFF, (row == 0 ? 1 : 0.94F - row * 0.06F) * (tip > 0.43F ? 0.78F : 1) * (bottom - y < 0.035F ? 0.84F : 1));
				}
				return 0;
			}
			case "Dragon", "Bat" -> {
				boolean bat = name.equals("Bat");
				float arm = 0.42F - 0.36F * Mth.sin(x * (bat ? 2.6F : 1.9F));
				float bones = bat ? 3 : 4;
				float at = x * bones;
				float scallop = Mth.sin((at - (float) Math.floor(at)) * Mth.PI);
				float bottom = 0.95F - x * (bat ? 0.35F : 0.5F) - scallop * 0.13F;
				if (y < arm || y > bottom) return 0;
				if (y - arm < 0.055F) return argb(0xFFFFFF, 1);
				// Fingers run from the wrist to the points of the skin.
				for (int i = 0; i <= bones; i++) {
					float ex = i / bones;
					float along = (y - arm) / Math.max(0.05F, bottom - arm);
					if (Math.abs(x - (0.45F + (ex - 0.45F) * along)) < 0.016F) return argb(0xFFFFFF, 0.95F);
				}
				return argb(0xFFFFFF, 0.42F + 0.2F * (y - arm) + 0.1F * CapeArt.hash((int) (x * WING), (int) (y * WING), 3));
			}
			case "Butterfly" -> {
				float a = (float) Math.hypot((dx - 0.44F) / 0.5F, (dy + 0.12F + dx * 0.22F) / 0.27F);
				float b = (float) Math.hypot((dx - 0.3F) / 0.32F, (dy - 0.27F) / 0.26F);
				float r = Math.min(a, b);
				if (r > 1) return 0;
				if (r > 0.86F) return argb(0x15101C, 1);
				float vein = Math.abs(Mth.sin((float) Math.atan2(dy, dx + 0.02F) * 9));
				if (vein < 0.13F) return argb(0x241A2E, 1);
				if (Math.hypot(dx - 0.66F, dy + 0.27F) < 0.07F || Math.hypot(dx - 0.36F, dy - 0.3F) < 0.06F) return argb(0xFFFFFF, 1);
				return argb(0xFFFFFF, 0.95F - 0.35F * r);
			}
			case "Fairy" -> {
				float a = (float) Math.hypot((dx - 0.42F + dy * 0.5F) / 0.44F, (dy + 0.16F + dx * 0.35F) / 0.17F);
				float b = (float) Math.hypot((dx - 0.26F - dy * 0.2F) / 0.27F, (dy - 0.2F) / 0.2F);
				float r = Math.min(a, b);
				if (r > 1) return 0;
				float vein = Math.abs(Mth.sin((float) Math.atan2(dy, dx + 0.02F) * 12));
				int alpha = r > 0.85F || vein < 0.16F ? 235 : 120;
				return alpha << 24 | 0xFFFFFF;
			}
			case "Crystal" -> {
				for (int i = 0; i < 5; i++) {
					double angle = Math.toRadians(-62 + i * 30);
					float along = (float) (dx * Math.cos(angle) + dy * Math.sin(angle));
					float off = (float) Math.abs(-dx * Math.sin(angle) + dy * Math.cos(angle));
					float length = 0.52F - Math.abs(i - 1) * 0.07F;
					float half = Math.min(0.055F, Math.min((along - 0.1F) * 0.5F, (0.1F + length - along) * 0.35F));
					if (along > 0.1F && off < half) return (off > half - 0.014F ? 250 : 175) << 24 | (off < 0.012F ? 0xFFFFFF : 0xDDE6F2);
				}
				return 0;
			}
			default -> {
				return 0;
			}
		}
	}

	/** Draws with the pose already on the body. */
	static void wings(String name, int color, PoseStack pose, SubmitNodeCollector out, int light, float age, boolean flying, boolean cape) {
		boolean clear = name.equals("Fairy") || name.equals("Crystal");
		RenderType type = clear ? RenderTypes.entityTranslucentEmissive(texture(name)) : RenderTypes.entityCutout(texture(name));
		float speed = flying ? 0.55F : name.equals("Fairy") ? 0.35F : name.equals("Butterfly") ? 0.16F : 0.07F;
		float open = 38 + (flying ? 30 : 13) * Mth.sin(age * speed);
		float size = switch (name) {
			case "Angel", "Dragon" -> 20;
			case "Bat" -> 16;
			default -> 17;
		};
		out.submitCustomGeometry(pose, type, (at, buffer) -> {
			for (int s = -1; s <= 1; s += 2) {
				PoseStack own = new PoseStack();
				own.last().set(at);
				// With a cape on they come out from under its sides.
				own.translate(s * (cape ? 0.2F : 0.05F), 0.12F, cape ? 0.29F : 0.2F);
				own.mulPose(Axis.YP.rotationDegrees(-s * open));
				float top = -0.42F * size / 16;
				float side = s * size / 16;
				float[][] corners = {{0, top, 0, 0}, {0, top + size / 16, 0, 1}, {side, top + size / 16, 1, 1}, {side, top, 1, 0}};
				// The same way round on both sides, or one wing would be lit from below.
				for (int k = 0; k < 4; k++) {
					float[] c = corners[s > 0 ? k : 3 - k];
					buffer.addVertex(own.last(), c[0], c[1], 0).setColor(0xFF000000 | color).setUv(c[2], c[3]).setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(clear ? LightCoordsUtil.FULL_BRIGHT : light).setNormal(own.last(), 0, -1, 0);
				}
			}
		});
	}
}
