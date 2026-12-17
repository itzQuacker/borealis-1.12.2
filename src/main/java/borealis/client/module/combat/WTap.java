package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.CPacketEntityAction;

/**
 * W-tap: resets your sprint right after a hit so the next hit deals full
 * sprint knockback. "Packet" re-sends the sprint state instantly; "Legit"
 * lets go of W for a few ticks like a real W-tap.
 */
public class WTap extends Module {

	private final Setting mode = addMode("Mode", "Packet", "Packet", "Legit");
	private final Setting ticks = addSlider("Release ticks", 2, 1, 6, true);
	private final Setting chance = addSlider("Chance %", 100, 0, 100, true);
	private final Setting playersOnly = addCheck("Only on players", false);
	private final Setting onGround = addCheck("Only on the ground", false);

	private int releaseLeft;

	public WTap() {
		super("WTap", "Resets sprint after hits for extra knockback", Category.COMBAT);
	}

	@Override
	public void onAttack(Entity target) {
		if (!PlayerUtil.inGame() || !(target instanceof EntityLivingBase) || !mc.player.isSprinting()) return;
		if (playersOnly.getValBoolean() && !(target instanceof net.minecraft.entity.player.EntityPlayer)) return;
		if (onGround.getValBoolean() && !mc.player.onGround) return;
		if (Math.random() * 100 >= chance.getValDouble()) return;
		if (mode.getValString().equals("Packet")) {
			mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.STOP_SPRINTING));
			mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.START_SPRINTING));
		} else {
			releaseLeft = (int) ticks.getValDouble();
			KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
			mc.player.setSprinting(false);
		}
	}

	@Override
	public void onUpdate() {
		if (releaseLeft <= 0) return;
		int key = mc.gameSettings.keyBindForward.getKeyCode();
		if (--releaseLeft > 0) {
			KeyBinding.setKeyBindState(key, false);
		} else if (key > 0 && Keyboard.isKeyDown(key)) {
			KeyBinding.setKeyBindState(key, true); // still holding W: press it again
		}
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}
}
