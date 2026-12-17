package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.util.PlayerUtil;

/** Jumps for you at the very edge of a block, for the longest possible jump. */
public class Parkour extends Module {

	public Parkour() {
		super("Parkour", "Jumps at the edge of blocks by itself", Category.MOVEMENT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || !mc.player.onGround || mc.player.isSneaking() || !PlayerUtil.isMoving()) return;
		if (mc.gameSettings.keyBindJump.isKeyDown()) return;
		if (mc.world.getCollisionBoxes(mc.player, mc.player.getEntityBoundingBox().offset(mc.player.motionX, -0.5, mc.player.motionZ)
				.expand(-0.001, 0, -0.001)).isEmpty()) {
			mc.player.jump();
		}
	}
}
