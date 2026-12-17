package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.util.math.MathHelper;

/**
 * Raises your offhand shield when an enemy close by is facing you and you
 * can't hit back yet, and lowers it as soon as your own hit is charged.
 */
public class AutoShield extends Module {

	private final Setting range = addSlider("Range", 4.5, 2, 8, false);
	private final Setting facing = addSlider("Enemy facing you within (deg)", 60, 15, 180, true);
	private final Setting lowerToHit = addCheck("Lower it when your hit is ready", true);
	private final Setting arrows = addCheck("Block arrows coming at you", true);

	private boolean holding;

	public AutoShield() {
		super("AutoShield", "Blocks with your shield when an enemy is about to hit you", Category.COMBAT);
	}

	private boolean threat() {
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof EntityPlayer) {
				if (!CombatUtil.validTarget(e, true, true) || mc.player.getDistanceToEntity(e) > range.getValDouble()) continue;
				double dx = mc.player.posX - e.posX, dz = mc.player.posZ - e.posZ;
				float yawToMe = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
				if (Math.abs(MathHelper.wrapDegrees(yawToMe - e.rotationYaw)) <= facing.getValDouble() / 2) return true;
			} else if (arrows.getValBoolean() && e instanceof net.minecraft.entity.projectile.EntityArrow
					&& (Math.abs(e.motionX) + Math.abs(e.motionY) + Math.abs(e.motionZ) > 0.1) && mc.player.getDistanceToEntity(e) < 10) {
				// moving towards us?
				double dx = mc.player.posX - e.posX, dz = mc.player.posZ - e.posZ;
				if (dx * e.motionX + dz * e.motionZ > 0) return true;
			}
		}
		return false;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) {
			release();
			return;
		}
		boolean shield = mc.player.getHeldItemOffhand().getItem() == Items.SHIELD;
		boolean want = shield && threat();
		if (want && lowerToHit.getValBoolean() && mc.player.getCooledAttackStrength(0.5F) >= 0.95F
				&& mc.objectMouseOver != null && mc.objectMouseOver.entityHit != null) want = false;
		if (want && !holding) {
			KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), true);
			holding = true;
		} else if (!want && holding) {
			release();
		}
	}

	private void release() {
		if (!holding) return;
		holding = false;
		boolean really = borealis.client.settings.Setting.isDown(mc.gameSettings.keyBindUseItem.getKeyCode());
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), really);
	}

	@Override
	public void onDisable() {
		release();
	}
}
