package borealis.client.module.combat;

import borealis.client.settings.Setting;
import borealis.client.module.Category;
import borealis.client.module.Module;

/**
 * Missing a swing normally resets your attack cooldown and blocks clicks for
 * half a second. With this on, misses cost nothing (see Minecraft.clickMouse).
 */
public class NoMissDelay extends Module {

	public static NoMissDelay INSTANCE;

	private final Setting clickDelay = addCheck("Skip click delay", true);
	private final Setting cooldown = addCheck("Keep attack charge", true);
	private final Setting weaponOnly = addCheck("Only holding a weapon", false);

	public NoMissDelay() {
		super("NoMissDelay", "No cooldown penalty when you miss a swing", Category.COMBAT);
		INSTANCE = this;
	}

	private static boolean on() {
		NoMissDelay m = INSTANCE;
		if (m == null || !m.isToggled()) return false;
		return !m.weaponOnly.getValBoolean() || borealis.client.util.CombatUtil.holdingWeapon();
	}

	/** Minecraft.clickMouse on a miss: skip the 10-tick click delay. */
	public static boolean skipClickDelay() {
		return on() && INSTANCE.clickDelay.getValBoolean();
	}

	/** Minecraft.clickMouse on a miss: don't reset the attack charge. */
	public static boolean skipCooldownReset() {
		return on() && INSTANCE.cooldown.getValBoolean();
	}
}
