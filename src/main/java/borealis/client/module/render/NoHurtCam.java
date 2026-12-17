package borealis.client.module.render;

import borealis.client.settings.Setting;
import borealis.client.module.Category;
import borealis.client.module.Module;

/** Stops the screen shaking and tilting when you take damage. */
public class NoHurtCam extends Module {

	public static NoHurtCam INSTANCE;

	private final Setting strength = addSlider("Shake strength %", 0, 0, 100, true);
	private final Setting deathTilt = addCheck("Keep death tilt", false);

	public NoHurtCam() {
		super("NoHurtCam", "Less (or no) screen shake when you get hit", Category.RENDER);
		INSTANCE = this;
	}

	public static boolean active() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	/** How much of the hurt shake to keep, 0..1 (1 when off). */
	public static float shake() {
		return active() ? (float) (INSTANCE.strength.getValDouble() / 100.0) : 1;
	}

	public static boolean deathTilt() {
		return !active() || INSTANCE.deathTilt.getValBoolean();
	}
}
