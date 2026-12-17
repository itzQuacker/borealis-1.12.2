package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.math.BlockPos;

/**
 * Legit speed bridging: walk backwards holding blocks and it crouches for you
 * right at the edge, so you never fall off, and stands up again once the
 * next block is down.
 */
public class FastBridge extends Module {

	private final Setting pitch = addSlider("Only looking down past (deg)", 60, 0, 90, true);
	private final Setting holdTicks = addSlider("Stay crouched ticks", 1, 0, 6, true);
	private final Setting blocksOnly = addCheck("Only holding blocks", true);

	private boolean sneaking;
	private int stayFor;

	public FastBridge() {
		super("FastBridge", "Crouches for you at the edge while you bridge backwards", Category.MOVEMENT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) {
			release();
			return;
		}
		boolean bridging = mc.player.movementInput.field_192832_b < 0 && mc.player.rotationPitch >= pitch.getValDouble()
				&& (!blocksOnly.getValBoolean() || mc.player.getHeldItemMainhand().getItem() instanceof ItemBlock);
		if (!bridging) {
			release();
			return;
		}
		boolean edge = mc.player.onGround && mc.world.isAirBlock(new BlockPos(mc.player.posX, mc.player.posY - 0.5, mc.player.posZ));
		if (edge) {
			stayFor = (int) holdTicks.getValDouble();
			set(true);
		} else if (stayFor > 0) {
			stayFor--;
		} else {
			release();
		}
	}

	private void set(boolean down) {
		sneaking = down;
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), down);
	}

	private void release() {
		if (!sneaking) return;
		set(Setting.isDown(mc.gameSettings.keyBindSneak.getKeyCode()));
		sneaking = false;
	}

	@Override
	public void onDisable() {
		release();
	}
}
