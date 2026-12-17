package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;

/** FOV stays the same (or changes less) when sprinting, flying or with speed effects. */
public class NoDynamicFOV extends Module {

	public static NoDynamicFOV INSTANCE;

	private final Setting keep = addSlider("Keep FOV change %", 0, 0, 100, true);
	private final Setting flying = addCheck("Also when flying", true);
	private final Setting bowZoom = addCheck("Keep bow zoom", true);

	public NoDynamicFOV() {
		super("NoDynamicFOV", "FOV stays the same when sprinting or with speed effects", Category.RENDER);
		INSTANCE = this;
	}

	public static boolean active() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	public static boolean keepBowZoom() {
		return INSTANCE != null && INSTANCE.bowZoom.getValBoolean();
	}

	/** AbstractClientPlayer.getFovModifier: scales the speed/fly part of the FOV change. */
	public static float scale(float f, boolean isFlying) {
		if (!active()) return f;
		if (isFlying && !INSTANCE.flying.getValBoolean()) return f;
		return 1.0F + (f - 1.0F) * (float) (INSTANCE.keep.getValDouble() / 100.0);
	}
}
