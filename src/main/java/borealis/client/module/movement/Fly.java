package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;

public class Fly extends Module {

	private final Setting mode = addMode("Mode", "Vanilla", "Vanilla", "Motion");
	private final Setting speed = addSlider("Speed", 1.0, 0.1, 5.0, false);
	private final Setting vertical = addSlider("Up / down speed", 0.5, 0.1, 3.0, false);
	private final Setting glide = addSlider("Glide (sink) speed", 0, 0, 0.5, false);
	private final Setting antiKick = addCheck("Anti-kick (dip every 2s)", true);
	private final Setting stopOnDisable = addCheck("Stop moving when turned off", true);

	private int kickTicks;

	public Fly() {
		super("Fly", "Lets you fly in survival", Category.MOVEMENT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (mode.getValString().equalsIgnoreCase("Vanilla")) {
			mc.player.capabilities.allowFlying = true;
			mc.player.capabilities.isFlying = true;
			mc.player.capabilities.setFlySpeed((float) (0.05D * speed.getValDouble()));
			return;
		}

		// Motion: direct velocity control, hover when no keys are held.
		double s = speed.getValDouble();
		double v = vertical.getValDouble();
		mc.player.motionY = mc.player.movementInput.jump ? v : mc.player.movementInput.sneak ? -v : -glide.getValDouble();
		if (antiKick.getValBoolean() && ++kickTicks >= 40) { // servers kick for hovering; drop a hair now and then
			kickTicks = 0;
			mc.player.motionY = -0.04D;
		}
		if (PlayerUtil.isMoving()) {
			float forward = mc.player.movementInput.field_192832_b;
			float strafe = mc.player.movementInput.moveStrafe;
			double yaw = Math.toRadians(mc.player.rotationYaw);
			double len = Math.sqrt(forward * forward + strafe * strafe);
			forward /= len;
			strafe /= len;
			mc.player.motionX = (-Math.sin(yaw) * forward + Math.cos(yaw) * strafe) * s;
			mc.player.motionZ = (Math.cos(yaw) * forward + Math.sin(yaw) * strafe) * s;
		} else {
			mc.player.motionX = 0.0D;
			mc.player.motionZ = 0.0D;
		}
		mc.player.fallDistance = 0.0F;
	}

	@Override
	public void onDisable() {
		if (!PlayerUtil.inGame()) return;
		boolean creative = mc.player.capabilities.isCreativeMode || mc.player.isSpectator();
		mc.player.capabilities.isFlying = creative && mc.player.capabilities.isFlying;
		mc.player.capabilities.allowFlying = creative;
		mc.player.capabilities.setFlySpeed(0.05F);
		if (stopOnDisable.getValBoolean() && mode.getValString().equals("Motion")) {
			mc.player.motionX = 0;
			mc.player.motionY = 0;
			mc.player.motionZ = 0;
		}
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}
}
