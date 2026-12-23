package dev.skymochi.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skymochi.config.Config;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;

/** Draws the cape, hat and wings of a player. */
public class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final float THICK = 0.6F / 16;
	private static final int C = Cloth.COLS;
	private static final int R = Cloth.ROWS;

	public CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	/** Whether our cape takes the place of the normal one. */
	public static boolean hasCape(AvatarRenderState state) {
		Cosmetics.Worn w = Cosmetics.worn(state);
		return w != null && w.cape() != null;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		Cosmetics.Worn worn = Cosmetics.worn(state);
		if (worn == null || state.isInvisible) return;
		Outfit o = worn.outfit();
		// Both sit on the back, and the glider wins because it means something.
		if (worn.cape() != null && !state.chestEquipment.has(DataComponents.GLIDER)) cape(pose, out, light, o, worn.cape());
		if (!o.hat.isEmpty()) {
			pose.pushPose();
			getParentModel().root().translateAndRotate(pose);
			getParentModel().head.translateAndRotate(pose);
			Extras.hat(o.hat, o.hatColor, pose, out, light, state.ageInTicks, !state.headEquipment.isEmpty() || !state.headItem.isEmpty() || state.wornHeadType != null);
			pose.popPose();
		}
		if (!o.wings.isEmpty()) {
			pose.pushPose();
			getParentModel().root().translateAndRotate(pose);
			getParentModel().body.translateAndRotate(pose);
			Extras.wings(o.wings, o.wingsColor, pose, out, light, state.ageInTicks, worn.flying(), worn.cape() != null);
			pose.popPose();
		}
	}

	private static void cape(PoseStack pose, SubmitNodeCollector out, int light, Outfit o, float[] p) {
		Capes.Look look = o.cape.equals(OwnCapes.ID) ? Capes.Look.PICTURE : Capes.get(o.cape).look();
		CapeArt.Texture art = CapeArt.of(o, o == Config.get().cosmetics.own);
		float[] n = normals(p);
		if (look == Capes.Look.PORTAL || look == Capes.Look.GATEWAY) {
			out.submitCustomGeometry(pose, look == Capes.Look.PORTAL ? RenderTypes.endPortal() : RenderTypes.endGateway(), (at, buffer) -> new Sheet(at, buffer, p, n, null, 0, true).draw());
			return;
		}
		if (art == null) return;
		boolean glow = look == Capes.Look.GLOWING;
		RenderType type = RenderTypes.entityCutout(art.id());
		out.submitCustomGeometry(pose, type, (at, buffer) -> new Sheet(at, buffer, p, n, art, glow ? LightCoordsUtil.FULL_BRIGHT : light, false).draw());
	}

	private static void point(float[] p, int i, Vector3f out) {
		out.set(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]);
	}

	/** The direction away from the back at every point. */
	private static float[] normals(float[] p) {
		float[] n = new float[p.length];
		Vector3f a = new Vector3f();
		Vector3f b = new Vector3f();
		Vector3f across = new Vector3f();
		Vector3f down = new Vector3f();
		for (int r = 0; r < R; r++) {
			for (int c = 0; c < C; c++) {
				point(p, r * C + Math.max(0, c - 1), a);
				point(p, r * C + Math.min(C - 1, c + 1), b);
				b.sub(a, across);
				point(p, Math.max(0, r - 1) * C + c, a);
				point(p, Math.min(R - 1, r + 1) * C + c, b);
				b.sub(a, down);
				// Columns run towards negative x and rows down, so this points to positive z.
				down.cross(across, a);
				if (a.lengthSquared() < 1.0E-12F) a.set(0, 0, 1);
				a.normalize();
				int i = (r * C + c) * 3;
				n[i] = a.x;
				n[i + 1] = a.y;
				n[i + 2] = a.z;
			}
		}
		return n;
	}

	/** One cape on its way to the graphics card. The portal effect only wants positions, and needs both sides drawn. */
	private record Sheet(PoseStack.Pose at, VertexConsumer out, float[] p, float[] n, CapeArt.Texture art, int light, boolean plain) {
		private void vertex(int i, boolean outside, float shade, float u, float v, float nx, float ny, float nz) {
			float lift = outside ? THICK : 0;
			VertexConsumer b = out.addVertex(at, p[i * 3] + n[i * 3] * lift, p[i * 3 + 1] + n[i * 3 + 1] * lift, p[i * 3 + 2] + n[i * 3 + 2] * lift);
			if (plain) return;
			int s = Math.round(255 * shade);
			b.setColor(s, s, s, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
		}

		private void face(int i, boolean outside, float shade) {
			int c = i % C;
			int r = i / C;
			float u = Math.clamp((float) c / (C - 1), 0.01F, 0.99F);
			float v = plain ? 0 : (art.frame() + Math.clamp((float) r / (R - 1), 0.007F, 0.993F)) / art.frames();
			float side = outside ? 1 : -1;
			vertex(i, outside, shade, u, v, n[i * 3] * side, n[i * 3 + 1] * side, n[i * 3 + 2] * side);
		}

		private void edge(int a, int b, float nx, float ny) {
			int[] order = {a, a, b, b};
			boolean[] outside = {true, false, false, true};
			for (int pass = 0; pass < (plain ? 2 : 1); pass++) {
				for (int k = 0; k < 4; k++) {
					int q = pass == 0 ? k : 3 - k;
					int i = order[q];
					float u = Math.clamp((float) (i % C) / (C - 1), 0.02F, 0.98F);
					float v = plain ? 0 : (art.frame() + Math.clamp((float) (i / C) / (R - 1), 0.007F, 0.993F)) / art.frames();
					vertex(i, outside[q], 0.8F, u, v, nx, ny, 0);
				}
			}
		}

		void draw() {
			for (int r = 0; r + 1 < R; r++) {
				for (int c = 0; c + 1 < C; c++) {
					int i = r * C + c;
					int[] quad = {i, i + C, i + C + 1, i + 1};
					for (int k = 0; k < 4; k++) face(quad[k], true, 1);
					for (int k = 3; k >= 0; k--) face(quad[k], false, 0.45F);
				}
				edge(r * C, (r + 1) * C, 1, 0);
				edge((r + 1) * C + C - 1, r * C + C - 1, -1, 0);
			}
			for (int c = 0; c + 1 < C; c++) {
				edge(c + 1, c, 0, -1);
				edge((R - 1) * C + c, (R - 1) * C + c + 1, 0, 1);
			}
		}
	}
}
