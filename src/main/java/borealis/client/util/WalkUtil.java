package borealis.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.math.MathHelper;

/**
 * Very simple "walk toward a point" helper for automation modules: faces the
 * target, holds W, and jumps when blocked. It is not a full pathfinder, so it
 * works best on open, fairly flat ground.
 */
public final class WalkUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static boolean walking;

	private WalkUtil() {
	}

	/** @return true once within {@code stopDistance} (horizontally) of the target. */
	public static boolean walkTowards(double x, double z, double stopDistance) {
		double dx = x - mc.player.posX, dz = z - mc.player.posZ;
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist <= stopDistance) {
			stop();
			return true;
		}
		// turn toward the target smoothly (like moving the mouse), only walk once roughly facing it
		float want = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		float diff = MathHelper.wrapDegrees(want - mc.player.rotationYaw);
		float step = Math.min(Math.abs(diff), 20.0F);
		mc.player.rotationYaw += Math.signum(diff) * step;
		mc.player.rotationPitch += (12.0F - mc.player.rotationPitch) * 0.15F; // look ahead, slightly down
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), Math.abs(diff) < 50);
		boolean blocked = mc.player.isCollidedHorizontally && mc.player.onGround;
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), blocked);
		walking = true;
		return false;
	}

	public static void stop() {
		if (!walking) return;
		walking = false;
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), false);
	}
}
