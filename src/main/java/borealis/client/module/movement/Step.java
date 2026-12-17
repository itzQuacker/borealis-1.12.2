package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.util.math.AxisAlignedBB;

/** Walk up blocks without jumping, and (optionally) drop down ledges straight away. */
public class Step extends Module {

	private final Setting height = addSlider("Height", 1.0, 0.6, 2.5, false);
	private final Setting reverse = addCheck("Reverse step (snap down ledges)", false);
	private final Setting reverseHeight = addSlider("Reverse step height", 1.0, 0.6, 3, false);
	private final Setting sneaking = addCheck("Also while sneaking", false);
	private final Setting liquids = addCheck("Also in water / lava", false);

	private boolean wasOnGround;

	public Step() {
		super("Step", "Walk up full blocks without jumping", Category.MOVEMENT);
	}

	@Override
	public String getInfo() {
		return net.lax1dude.eaglercraft.HString.format("%.1f", height.getValDouble());
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		boolean off = (!sneaking.getValBoolean() && mc.player.isSneaking())
				|| (!liquids.getValBoolean() && (mc.player.isInWater() || mc.player.isInLava()));
		mc.player.stepHeight = off ? 0.6F : (float) height.getValDouble();
		// reverse step: walked off a ledge (not jumped): pull straight down if the ground is close
		if (reverse.getValBoolean() && !off && wasOnGround && !mc.player.onGround && mc.player.motionY <= 0
				&& !mc.player.movementInput.jump && mc.player.fallDistance < 0.5F) {
			AxisAlignedBB below = mc.player.getEntityBoundingBox().offset(0, -reverseHeight.getValDouble(), 0);
			if (!mc.world.getCollisionBoxes(mc.player, below).isEmpty()) mc.player.motionY = -1.0;
		}
		wasOnGround = mc.player.onGround;
	}

	@Override
	public void onDisable() {
		if (PlayerUtil.inGame()) mc.player.stepHeight = 0.6F;
	}
}
