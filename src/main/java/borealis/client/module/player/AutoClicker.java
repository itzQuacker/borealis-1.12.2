package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.math.RayTraceResult;

/** Hold left click and it clicks for you at a random speed between the two CPS values. */
public class AutoClicker extends Module {

	private final Setting minCps = addSlider("Min CPS", 9, 1, 20, true);
	private final Setting maxCps = addSlider("Max CPS", 13, 1, 20, true);
	private final Setting weaponOnly = addCheck("Only holding a weapon", false);
	private final Setting charged = addCheck("Wait for full hit charge", false);
	private final Setting letMine = addCheck("Hold normally on blocks (mining)", true);

	private long next;

	public AutoClicker() {
		super("AutoClicker", "Clicks for you while you hold left click", Category.PLAYER);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null || !Setting.isDown(-1)) return;
		if (weaponOnly.getValBoolean() && !CombatUtil.holdingWeapon()) return;
		if (letMine.getValBoolean() && mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) return;
		if (charged.getValBoolean() && mc.player.getCooledAttackStrength(0.5F) < 0.95F) return;
		long now = System.currentTimeMillis();
		if (now < next) return;
		double lo = Math.min(minCps.getValDouble(), maxCps.getValDouble()), hi = Math.max(minCps.getValDouble(), maxCps.getValDouble());
		double cps = lo + Math.random() * (hi - lo);
		next = now + (long) (1000.0 / cps);
		KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode());
	}

	@Override
	public String getInfo() {
		return (int) minCps.getValDouble() + "-" + (int) maxCps.getValDouble();
	}
}
