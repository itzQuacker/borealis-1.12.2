package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RotationManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;

/**
 * Aims at the best target server-side only: your camera does not move, but
 * the server sees you looking at the target. With "Hit on click", clicking
 * while a target is locked hits it even if your crosshair is off it.
 */
public class SilentAim extends Module {

	private final Setting range = addSlider("Range", 4.0, 2.5, 6.0, false);
	private final Setting fov = addSlider("FOV", 90, 10, 360, true);
	private final Setting players = addCheck("Players only", true);
	private final Setting weapon = addCheck("Weapon only", true);
	private final Setting hitOnClick = addCheck("Hit on click", true);

	private EntityLivingBase target;
	private boolean wasClicking;

	public SilentAim() {
		super("SilentAim", "Aims server-side without moving your camera", Category.COMBAT);
	}

	@Override
	public void onUpdate() {
		target = null;
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (weapon.getValBoolean() && !CombatUtil.holdingWeapon()) return;
		target = CombatUtil.target(range.getValDouble(), (float) fov.getValDouble(), players.getValBoolean(), false);
		boolean clicking = mc.gameSettings.keyBindAttack.isKeyDown();
		if (target != null) {
			float[] rot = PlayerUtil.rotationsTo(target);
			RotationManager.set(rot[0], rot[1], 10);
			if (hitOnClick.getValBoolean() && clicking && !wasClicking && mc.player.getDistanceToEntity(target) <= 3.6) {
				mc.playerController.attackEntity(mc.player, target);
				mc.player.swingArm(EnumHand.MAIN_HAND);
			}
		}
		wasClicking = clicking;
	}

	@Override
	public String getInfo() {
		return target != null ? target.getName() : null;
	}
}
