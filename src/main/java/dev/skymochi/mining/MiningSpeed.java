package dev.skymochi.mining;

import dev.skymochi.config.Config;
import dev.skymochi.core.Sky;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Your mining speed and the block you are working on. */
public final class MiningSpeed {
	private static MiningBlock last;
	private static long lastAt;

	private MiningSpeed() {
	}

	public static void tick(Minecraft mc) {
		if (!Sky.onMiningIsland() || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		MiningBlock b = MiningBlock.of(mc.level.getBlockState(hit.getBlockPos()), Sky.area());
		if (b != null) {
			last = b;
			lastAt = System.currentTimeMillis();
		}
	}

	/** The block under the crosshair, remembered for a few seconds so the panel does not flicker between blocks. */
	public static MiningBlock current() {
		return System.currentTimeMillis() - lastAt < 4000 ? last : null;
	}

	/** Whether the speed comes from the tab list rather than the setting. */
	public static boolean live() {
		return Config.get().mining.autoSpeed && Sky.stat("Mining Speed", -1) > 0;
	}

	public static double base() {
		Config.Mining c = Config.get().mining;
		return live() ? Sky.stat("Mining Speed", c.manualSpeed) : c.manualSpeed;
	}

	/** Speed on this kind of block, with the extras and boost from the settings. */
	public static double on(MiningBlock b) {
		Config.Mining c = Config.get().mining;
		double extra = switch (b.kind) {
			case GEM -> c.gemstoneSpeed;
			case METAL -> c.metalSpeed;
			case ORE -> c.oreSpeed;
			case BLOCK -> 0;
		};
		return (base() + extra) * (1 + c.boostPercent / 100.0);
	}
}
