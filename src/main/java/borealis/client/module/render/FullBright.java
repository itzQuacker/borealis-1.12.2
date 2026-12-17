package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;

/**
 * Makes everything bright. Gamma raises the brightness setting (adjustable,
 * fades in and out); Night vision gives you a client-side night vision effect,
 * which also lights up underwater.
 */
public class FullBright extends Module {

	private final Setting mode = addMode("Mode", "Gamma", "Gamma", "Night vision");
	private final Setting strength = addSlider("Brightness", 100, 10, 100, true);
	private final Setting fade = addCheck("Fade in / out", true);

	private float previousGamma, gamma;
	private boolean fadingOut, nightVision;

	public FullBright() {
		super("FullBright", "Increases client brightness", Category.RENDER);
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}

	private float target() {
		return (float) strength.getValDouble() * 10.0F; // 100 = gamma 1000, everything fully lit
	}

	@Override
	public void onEnable() {
		if (!fadingOut) previousGamma = mc.gameSettings.gammaSetting;
		fadingOut = false;
		gamma = mc.gameSettings.gammaSetting;
	}

	@Override
	public void onDisable() {
		removeNightVision();
		if (fade.getValBoolean() && mode.getValString().equals("Gamma")) {
			fadingOut = true; // finished in onTickAlways
		} else {
			mc.gameSettings.gammaSetting = previousGamma;
		}
	}

	@Override
	public void onTickAlways() {
		if (!fadingOut) return;
		gamma += (previousGamma - gamma) * 0.35F;
		if (Math.abs(gamma - previousGamma) < 0.05F) {
			gamma = previousGamma;
			fadingOut = false;
		}
		mc.gameSettings.gammaSetting = gamma;
	}

	@Override
	public void onUpdate() {
		if (mode.getValString().equals("Night vision")) {
			mc.gameSettings.gammaSetting = previousGamma;
			if (mc.player != null) {
				mc.player.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 400, 0, false, false));
				nightVision = true;
			}
			return;
		}
		removeNightVision();
		float t = target();
		gamma = fade.getValBoolean() ? gamma + (t - gamma) * 0.35F : t;
		if (Math.abs(gamma - t) < 0.5F) gamma = t;
		mc.gameSettings.gammaSetting = gamma;
	}

	private void removeNightVision() {
		if (nightVision && mc.player != null) mc.player.removePotionEffect(MobEffects.NIGHT_VISION);
		nightVision = false;
	}
}
