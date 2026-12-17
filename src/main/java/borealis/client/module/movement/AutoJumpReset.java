package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.util.math.MathHelper;

/**
 * Jumps the moment you get hit, the legit trick that cuts the knockback you take.
 *
 * The jump happens while the hit is being handled, in the same tick, while you are
 * still on the ground: the jump's lift replaces the knockback's and a sprint jump
 * pushes you back toward the attacker. A tick later you are already in the air and
 * the jump can't happen, which is why waiting for the next update never worked.
 */
public class AutoJumpReset extends Module {

	private final Setting chance = addSlider("Chance %", 100, 10, 100, true);
	private final Setting onlyMoving = addCheck("Only while moving forward", false);
	private final Setting onlyHelps = addCheck("Only when it helps", true);

	private int jumps;

	public AutoJumpReset() {
		super("AutoJumpReset", "Jumps when you're hit to take less knockback", Category.MOVEMENT);
	}

	@Override
	public void onKnockback(double mx, double my, double mz, boolean explosion) {
		if (explosion || mc.player == null || mc.world == null) return;
		if (!mc.player.onGround || mc.player.isInWater() || mc.player.isInLava() || mc.player.isOnLadder()) return;
		if (mc.player.isRiding() || mc.player.capabilities.isFlying || mc.currentScreen != null) return;
		if (onlyMoving.getValBoolean() && mc.player.movementInput.field_192832_b <= 0) return;
		if (onlyHelps.getValBoolean() && !helps()) return;
		if (Math.random() * 100 >= chance.getValDouble()) return;
		mc.player.jump();
		jumps++;
	}

	/**
	 * A jump only cuts knockback when you sprint toward the one who hit you: the sprint
	 * jump's push goes where you face, so hit from behind it would add to the knockback.
	 */
	private boolean helps() {
		if (!mc.player.isSprinting()) return false;
		double kx = mc.player.motionX, kz = mc.player.motionZ; // after Velocity, if that's on
		double h = Math.sqrt(kx * kx + kz * kz);
		if (h < 0.1) return false; // not pushed sideways: a launch pad, wind charge or Velocity
		float yaw = mc.player.rotationYaw * 0.017453292F;
		double lookX = -MathHelper.sin(yaw), lookZ = MathHelper.cos(yaw);
		return (kx * lookX + kz * lookZ) / h < -0.2; // pushed backwards: they're in front of you
	}

	@Override
	public String getInfo() {
		return jumps > 0 ? String.valueOf(jumps) : null;
	}

	@Override
	public void onWorldChange() {
		jumps = 0;
	}
}
