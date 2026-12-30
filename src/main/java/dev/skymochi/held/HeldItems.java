package dev.skymochi.held;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skymochi.config.Config;
import dev.skymochi.core.Items;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The size, place, rotation and swing of what you hold. Only how it looks, and only for yourself. */
public final class HeldItems {
	private static ItemStack bowFor = ItemStack.EMPTY;
	private static boolean bow;

	private HeldItems() {
	}

	private static Config.Held c() {
		return Config.get().held;
	}

	private static boolean isMe(LivingEntity entity) {
		return entity == Minecraft.getInstance().player;
	}

	// ---- first person, which is also the item in the corner in F5 ----

	/** Moves the item before the game swings it, so that it goes along the screen and not along the item. */
	public static void place(PoseStack pose, ItemStack stack, InteractionHand hand) {
		if (!stack.isEmpty() && !stack.has(DataComponents.MAP_ID)) move(pose, c().hand, hand == InteractionHand.OFF_HAND);
	}

	/** Turns and sizes the item around its middle, so it stays where it is. The game draws most items this far from the hand. */
	public static void turn(PoseStack pose, InteractionHand hand) {
		boolean mirror = hand == InteractionHand.OFF_HAND;
		float x = mirror ? -0.07F : 0.07F;
		pose.translate(x, 0.2F, 0.07F);
		turn(pose, c().hand, mirror);
		pose.translate(-x, -0.2F, -0.07F);
	}

	// ---- the hand of your character ----

	public static void inHand(PoseStack pose, ArmedEntityRenderState state, HumanoidArm arm) {
		Minecraft mc = Minecraft.getInstance();
		if (!(state instanceof AvatarRenderState me) || mc.player == null || me.id != mc.player.getId()) return;
		Config.Held c = c();
		inHand(pose, c.body, c.sameInHand ? c.hand : c.body, arm != state.mainArm);
	}

	/**
	 * In a hand the item points forward, with its top up. Turning that upright first makes every slider do the same as
	 * in first person when you look over your character's shoulder. It turns around the hand, so the handle stays in it.
	 */
	static void inHand(PoseStack pose, Config.HeldPose place, Config.HeldPose turn, boolean mirror) {
		pose.mulPose(Axis.XP.rotationDegrees(90));
		move(pose, place, mirror);
		turn(pose, turn, mirror);
		pose.mulPose(Axis.XP.rotationDegrees(-90));
	}

	private static void move(PoseStack pose, Config.HeldPose p, boolean mirror) {
		pose.translate((mirror ? -p.x : p.x) / 100.0F, p.y / 100.0F, p.z / 100.0F);
	}

	private static void turn(PoseStack pose, Config.HeldPose p, boolean mirror) {
		if (p.yaw != 0) pose.mulPose(Axis.YP.rotationDegrees(mirror ? -p.yaw : p.yaw));
		if (p.pitch != 0) pose.mulPose(Axis.XP.rotationDegrees(p.pitch));
		if (p.roll != 0) pose.mulPose(Axis.ZP.rotationDegrees(mirror ? -p.roll : p.roll));
		float size = p.size / 100.0F;
		pose.scale(size, size, size);
	}

	// ---- swinging ----

	/** How many ticks a swing takes. Hits and clicks do not wait for it. */
	public static int swingTicks(LivingEntity entity, int ticks) {
		return isMe(entity) ? ticks(ticks, c().swingSpeed) : ticks;
	}

	static int ticks(int normal, int percent) {
		return Math.max(1, Math.round(normal * 100.0F / percent));
	}

	/** Whether Haste and Mining Fatigue leave the swing alone. */
	public static boolean steady(LivingEntity entity) {
		return c().ignoreHaste && isMe(entity);
	}

	/** An empty hand keeps swinging. */
	public static boolean still(LivingEntity entity) {
		Config.Held c = c();
		if (!c.noSwing && !c.noBowSwing || !isMe(entity)) return false;
		ItemStack stack = entity.getItemInHand(entity.swingingArm == null ? InteractionHand.MAIN_HAND : entity.swingingArm);
		return !stack.isEmpty() && (c.noSwing || shortbow(stack));
	}

	/** Bows like the Terminator, which shoot on a left click. */
	private static boolean shortbow(ItemStack stack) {
		if (stack != bowFor) {
			bowFor = stack;
			bow = Items.lore(stack).stream().anyMatch(l -> l.toLowerCase(Locale.ROOT).startsWith("shortbow"));
		}
		return bow;
	}
}
