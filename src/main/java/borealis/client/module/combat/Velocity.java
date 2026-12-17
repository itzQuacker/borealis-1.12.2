package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;

/** Cancels knockback, or scales it to a percentage (separately for sideways and up). */
public class Velocity extends Module {

	private final Setting mode = addMode("Mode", "Percent", "Percent", "Cancel");
	private final Setting horizontal = addSlider("Horizontal %", 0, 0, 100, true);
	private final Setting vertical = addSlider("Vertical %", 100, 0, 100, true);
	private final Setting explosions = addCheck("Explosions", true);

	public Velocity() {
		super("Velocity", "Reduces or cancels knockback", Category.COMBAT);
	}

	@Override
	public boolean onVelocity(int entityId) {
		return mode.getValString().equals("Cancel"); // drop the packet entirely
	}

	@Override
	public void onKnockback(double mx, double my, double mz, boolean explosion) {
		if (mc.player == null || mode.getValString().equals("Cancel") && !explosion) return;
		if (explosion && !explosions.getValBoolean()) return;
		double h = mode.getValString().equals("Cancel") ? 0 : horizontal.getValDouble() / 100.0;
		double v = mode.getValString().equals("Cancel") ? 0 : vertical.getValDouble() / 100.0;
		if (explosion) { // mx..mz were added on top of our motion: take back the unwanted part
			mc.player.motionX -= mx * (1 - h);
			mc.player.motionY -= my * (1 - v);
			mc.player.motionZ -= mz * (1 - h);
		} else { // mx..mz is our new motion
			mc.player.motionX = mx * h;
			mc.player.motionY = my * v;
			mc.player.motionZ = mz * h;
		}
	}

	@Override
	public String getInfo() {
		return mode.getValString().equals("Cancel") ? "Cancel" : (int) horizontal.getValDouble() + "% " + (int) vertical.getValDouble() + "%";
	}
}
