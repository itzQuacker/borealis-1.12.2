package borealis.client.module.combat;

import borealis.client.settings.Setting;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.util.PlayerUtil;

/** Removes the short cooldown between jumps while holding space. */
public class NoJumpDelay extends Module {

	private final Setting delay = addSlider("Jump delay ticks", 0, 0, 10, true);
	private final Setting movingOnly = addCheck("Only while moving", false);
	private final Setting notInWater = addCheck("Not in water / lava", true);

	public NoJumpDelay() {
		super("NoJumpDelay", "Removes (or shortens) the delay between jumps", Category.MOVEMENT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (movingOnly.getValBoolean() && !PlayerUtil.isMoving()) return;
		if (notInWater.getValBoolean() && (mc.player.isInWater() || mc.player.isInLava())) return;
		mc.player.bcCapJumpTicks((int) delay.getValDouble());
	}
}
