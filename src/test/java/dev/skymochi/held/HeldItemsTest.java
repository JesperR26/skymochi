package dev.skymochi.held;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.config.Config;
import java.util.function.Consumer;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class HeldItemsTest {
	private static void check(Vector3f point, float x, float y, float z, boolean mirror, Consumer<Config.HeldPose> change) {
		Config.HeldPose p = new Config.HeldPose();
		change.accept(p);
		PoseStack pose = new PoseStack();
		HeldItems.inHand(pose, p, p, mirror, mirror);
		Vector3f at = pose.last().pose().transformPosition(point, new Vector3f());
		assertEquals(x, at.x, 1e-4F);
		assertEquals(y, at.y, 1e-4F);
		assertEquals(z, at.z, 1e-4F);
	}

	@Test
	void aSwingTakesLongerWhenSlower() {
		assertEquals(6, HeldItems.ticks(6, 100));
		assertEquals(12, HeldItems.ticks(6, 50));
		assertEquals(3, HeldItems.ticks(6, 200));
		assertEquals(1, HeldItems.ticks(2, 300));
	}

	@Test
	void changesNothingByItself() {
		check(new Vector3f(1, 2, 3), 1, 2, 3, false, p -> {
		});
	}

	/** In the hand y points forward and z up. */
	@Test
	void movesTheWayYouLook() {
		Vector3f middle = new Vector3f();
		check(middle, 0.5F, 0, 0, false, p -> p.x = 50);
		check(middle, -0.5F, 0, 0, true, p -> p.x = 50);
		check(middle, 0, 0, 0.5F, false, p -> p.y = 50);
		check(middle, 0, -0.5F, 0, false, p -> p.z = 50);
	}

	@Test
	void turnsAndSizesAroundTheHand() {
		// Turning left brings what points forward to the left.
		check(new Vector3f(0, 1, 0), -1, 0, 0, false, p -> p.yaw = 90);
		check(new Vector3f(0, 1, 0), 1, 0, 0, true, p -> p.yaw = 90);
		// Tilting back brings it up.
		check(new Vector3f(0, 1, 0), 0, 0, 1, false, p -> p.pitch = 90);
		check(new Vector3f(1, 1, 1), 2, 2, 2, false, p -> p.size = 200);
	}

	private static Vector3f swing(float a, Consumer<Config.Held> change) {
		Config.Held h = new Config.Held();
		change.accept(h);
		PoseStack pose = new PoseStack();
		HeldItems.hit(pose, a, 1, h, 1);
		return pose.last().pose().transformPosition(new Vector3f(0, 0.5F, 0), new Vector3f());
	}

	@Test
	void aSwingStartsAndEndsWhereItWas() {
		Vector3f up = new Vector3f(0, 0.5F, 0);
		assertEquals(0, swing(0, h -> {
		}).distance(up), 1e-4F);
		assertEquals(0, swing(1, h -> {
		}).distance(up), 1e-3F);
		assertEquals(0, HeldItems.reach(0));
		assertEquals(1, HeldItems.reach(0.3F), 0.01F);
		assertEquals(0, HeldItems.reach(1));
	}

	@Test
	void everyDirectionCanBeLeftOut() {
		Vector3f up = new Vector3f(0, 0.5F, 0);
		assertEquals(0, swing(0.3F, h -> h.swingX = h.swingY = h.swingZ = h.swingYaw = h.swingPitch = h.swingRoll = 0).distance(up), 1e-4F);
		assertEquals(swing(0.3F, h -> h.swingYaw = h.swingPitch = h.swingRoll = 0).x, -swing(0.3F, h -> {
			h.swingYaw = h.swingPitch = h.swingRoll = 0;
			h.swingX = -100;
		}).x, 1e-4F);
	}
}
