package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;

/** Sprints for you. */
public class Sprint extends Module {

	private final Setting mode = addMode("Mode", "Forward", "Forward", "All directions");
	private final Setting hunger = addCheck("Respect hunger", true);
	private final Setting walls = addCheck("Stop when hitting a wall", true);
	private final Setting usingItems = addCheck("Keep while using items", false);
	private final Setting water = addCheck("Sprint in water", true);

	public Sprint() {
		super("Sprint", "Sprints while moving", Category.MOVEMENT);
	}

	@Override
	public String getInfo() {
		return mode.getValString().equals("Forward") ? "" : "Omni";
	}

	@Override
	public void onUpdate() {
		if (mc.player == null) return;
		boolean moving = mode.getValString().equals("Forward") ? mc.player.movementInput.forwardKeyDown
				: mc.player.movementInput.field_192832_b != 0 || mc.player.movementInput.moveStrafe != 0;
		boolean ok = moving && !mc.player.isSneaking();
		if (hunger.getValBoolean() && mc.player.getFoodStats().getFoodLevel() <= 6 && !mc.player.capabilities.allowFlying) ok = false;
		if (walls.getValBoolean() && mc.player.isCollidedHorizontally) ok = false;
		if (!usingItems.getValBoolean() && mc.player.isHandActive()) ok = false;
		if (!water.getValBoolean() && mc.player.isInWater()) ok = false;
		mc.player.setSprinting(ok);
	}

	@Override
	public void onDisable() {
		if (mc.player != null) {
			mc.player.setSprinting(false);
		}
	}
}
