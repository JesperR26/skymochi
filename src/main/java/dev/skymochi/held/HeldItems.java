package dev.skymochi.held;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skymochi.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;

/** The size, place, rotation and swing of what you hold. Only how it looks, and only for yourself. */
public final class HeldItems {
	/** How the game does it, for when everything is switched off. Never changed. */
	private static final Config.Held GAME = new Config.Held();
	private static final float PI = (float) Math.PI;
	/** Where a swing is at its lowest, and stays when it should wait there. */
	private static final float LOWEST = 0.3F;
	private static float currentSize = 1;
	private static int lastSwing = -100;

	private HeldItems() {
	}

	/** The settings in use. */
	public static Config.Held c() {
		Config.Held h = Config.get().held;
		return h.on ? h : GAME;
	}

	private static boolean isMe(LivingEntity entity) {
		return entity == Minecraft.getInstance().player;
	}

	/** The look of an item: that of the hand it is in, with its own on top when it has one. */
	private static Config.HeldPose pose(ItemStack stack, InteractionHand hand) {
		Config.Held c = c();
		boolean apart = hand == InteractionHand.OFF_HAND && !c.offSame;
		Config.HeldPose rest = apart ? c.off : c.hand;
		Config.ItemLook own = c == GAME ? null : ItemKinds.look(stack);
		if (own == null) return rest;
		// An own look is mirrored in the other hand, see below. What that hand has for itself is not.
		return (apart ? rest.mirrored() : rest).with(own.pose);
	}

	/** The other hand shows the same thing the other way around, unless it has its own look. */
	private static boolean mirrored(ItemStack stack, InteractionHand hand) {
		Config.Held c = c();
		return hand == InteractionHand.OFF_HAND && (c.offSame || c != GAME && ItemKinds.look(stack) != null);
	}

	private static boolean resting(LivingEntity player, InteractionHand hand) {
		return c().restWhileUsing && player.isUsingItem() && player.getUsedItemHand() == hand;
	}

	// ---- first person, which is also the item in the corner in F5 ----

	public static boolean hidden(InteractionHand hand) {
		return hand == InteractionHand.OFF_HAND && c().hideOff;
	}

	/** Moves the item before the game swings it, so that it goes along the screen and not along the item. */
	public static void place(PoseStack pose, LivingEntity player, ItemStack stack, InteractionHand hand) {
		currentSize = 1;
		if (stack.has(DataComponents.MAP_ID)) return;
		if (stack.isEmpty()) {
			// The arm turns and grows around the corner it comes from.
			float x = player.getMainArm() == HumanoidArm.RIGHT ? 0.64F : -0.64F;
			Config.HeldPose p = c().empty;
			move(pose, p, false);
			pose.translate(x, -0.6F, -0.72F);
			turn(pose, p, false);
			pose.translate(-x, 0.6F, 0.72F);
			return;
		}
		if (resting(player, hand)) return;
		Config.HeldPose p = pose(stack, hand);
		currentSize = p.size / 100.0F;
		move(pose, p, mirrored(stack, hand));
	}

	/** Turns and sizes the item around its middle, so it stays where it is. The game draws most items this far from the hand. */
	public static void turn(PoseStack pose, LivingEntity player, ItemStack stack, InteractionHand hand) {
		if (resting(player, hand)) return;
		boolean left = hand == InteractionHand.OFF_HAND;
		float x = left ? -0.07F : 0.07F;
		pose.translate(x, 0.2F, 0.07F);
		turn(pose, pose(stack, hand), mirrored(stack, hand));
		pose.translate(-x, -0.2F, -0.07F);
	}

	/** Seen from the camera, a wider view makes your hands smaller and brings more of them on the screen. */
	public static void view(PoseStack pose) {
		int fov = c().fov;
		if (fov == GAME.fov) return;
		float k = (float) (Math.tan(Math.toRadians(GAME.fov / 2.0)) / Math.tan(Math.toRadians(fov / 2.0)));
		pose.scale(k, k, 1);
	}

	// ---- the hand of your character ----

	public static void inHand(PoseStack pose, ArmedEntityRenderState state, HumanoidArm arm) {
		Minecraft mc = Minecraft.getInstance();
		if (!(state instanceof AvatarRenderState me) || mc.player == null || me.id != mc.player.getId()) return;
		Config.Held c = c();
		InteractionHand hand = arm == state.mainArm ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
		boolean other = hand == InteractionHand.OFF_HAND;
		// The game draws a copy of the item, which would have to be read again every frame.
		ItemStack stack = mc.player.getItemInHand(hand);
		if (c.sameInHand) inHand(pose, c.body, pose(stack, hand), other, mirrored(stack, hand));
		else inHand(pose, c.body, c.body, other, other);
	}

	/**
	 * In a hand the item points forward, with its top up. Turning that upright first makes every slider do the same as
	 * in first person when you look over your character's shoulder. It turns around the hand, so the handle stays in it.
	 */
	static void inHand(PoseStack pose, Config.HeldPose place, Config.HeldPose turn, boolean mirrorPlace, boolean mirrorTurn) {
		pose.mulPose(Axis.XP.rotationDegrees(90));
		move(pose, place, mirrorPlace);
		turn(pose, turn, mirrorTurn);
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
		// Bows like the Terminator shoot on a left click.
		return !stack.isEmpty() && (c.noSwing || ItemKinds.of(stack).shortbow());
	}

	public static SwingAnimationType style(SwingAnimationType own) {
		return switch (c().swingStyle) {
			case Config.Held.SWING_HIT -> SwingAnimationType.WHACK;
			case Config.Held.SWING_STAB -> SwingAnimationType.STAB;
			default -> own;
		};
	}

	/** How much of the last swing has to be over before a new one starts, as the length the game halves for it. */
	public static int again(LivingEntity entity, int duration) {
		if (!isMe(entity)) return duration;
		// While you mine the game swings every tick. Starting over each time would never get anywhere.
		boolean held = entity.tickCount - lastSwing <= 1;
		return switch (c().swingAgain) {
			case Config.Held.AGAIN_RESTART -> held ? duration : 0;
			case Config.Held.AGAIN_FINISH, Config.Held.AGAIN_HOLD -> Integer.MAX_VALUE;
			default -> duration;
		};
	}

	public static void swung(LivingEntity entity) {
		if (isMe(entity)) lastSwing = entity.tickCount;
	}

	/** Without this the game would run through the rest of the last swing first. */
	public static boolean startsOver(LivingEntity entity) {
		return c().swingAgain == Config.Held.AGAIN_RESTART && isMe(entity);
	}

	/** The place where a swing waits while you keep clicking or mining, or -1 to go on. */
	public static float waits(LivingEntity entity, int swingTime, int duration) {
		if (c().swingAgain != Config.Held.AGAIN_HOLD || !isMe(entity) || entity.tickCount - lastSwing > 4) return -1;
		return swingTime + 1 >= duration * LOWEST ? LOWEST : -1;
	}

	private static float strength() {
		Config.Held c = c();
		return c.swingStrength / 100.0F * (c.swingFollowsSize ? currentSize : 1);
	}

	/** Whether the swing is not the one of the game. */
	private static boolean changed() {
		Config.Held c = c();
		return strength() != 1 || c.swingX != 100 || c.swingY != 100 || c.swingZ != 100 || c.swingYaw != 100 || c.swingPitch != 100 || c.swingRoll != 100;
	}

	/**
	 * A swing with its own strength in every direction. Returns false when the game can do it.
	 *
	 * @param a how far the swing is, from 0 to 1
	 * @param side 1 for the right arm and -1 for the left
	 */
	public static boolean hit(PoseStack pose, float a, int side) {
		if (!changed()) return false;
		hit(pose, a, side, c(), strength());
		return true;
	}

	static void hit(PoseStack pose, float a, int side, Config.Held c, float strength) {
		float fast = Mth.sqrt(a) * PI;
		float k = strength / 100.0F;
		pose.translate(side * -0.4F * Mth.sin(fast) * c.swingX * k, 0.2F * Mth.sin(fast * 2) * c.swingY * k, -0.2F * Mth.sin(a * PI) * c.swingZ * k);
		// Items are held turned by 45 degrees, and swing around that.
		pose.mulPose(Axis.YP.rotationDegrees(side * (45 - 20 * Mth.sin(a * a * PI) * c.swingYaw * k)));
		pose.mulPose(Axis.ZP.rotationDegrees(side * -20 * Mth.sin(fast) * c.swingRoll * k));
		pose.mulPose(Axis.XP.rotationDegrees(-80 * Mth.sin(fast) * c.swingPitch * k));
		pose.mulPose(Axis.YP.rotationDegrees(side * -45));
	}

	/** While you block the sword only moves a little, so it stays on the screen like it did in 1.8. */
	public static void blockHit(PoseStack pose, float a, int side) {
		hit(pose, a, side, c(), strength() * 0.45F);
	}

	/** A quick thrust forward that comes back slowly. Spears keep the one of the game while nothing is changed. */
	public static boolean stab(PoseStack pose, float a, int side) {
		Config.Held c = c();
		if (c.swingStyle != Config.Held.SWING_STAB && !changed()) return false;
		float k = strength() / 100.0F * reach(a);
		pose.translate(side * -0.18F * c.swingX * k, 0.12F * c.swingY * k, -0.55F * c.swingZ * k);
		pose.mulPose(Axis.YP.rotationDegrees(side * 8 * c.swingYaw * k));
		pose.mulPose(Axis.XP.rotationDegrees(-62 * c.swingPitch * k));
		pose.mulPose(Axis.ZP.rotationDegrees(side * 6 * c.swingRoll * k));
		return true;
	}

	static float reach(float a) {
		if (a <= 0 || a >= 1) return 0;
		float out = Mth.clamp(a / 0.25F, 0, 1);
		float back = Mth.clamp((a - 0.45F) / 0.55F, 0, 1);
		return (1 - (1 - out) * (1 - out)) * (1 - back * back * (3 - 2 * back));
	}
}
