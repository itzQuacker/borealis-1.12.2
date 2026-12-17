package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.settings.KeyBinding;

/** Tap your sprint or sneak key once to keep sprinting / sneaking; tap again to stop. */
public class ToggleSprintSneak extends Module {

	public static ToggleSprintSneak INSTANCE;

	private final Setting sprint = addCheck("Toggle sprint", true);
	private final Setting sneak = addCheck("Toggle sneak", true);
	private final Setting stopSprint = addCheck("Sprint off when you stop", false);
	private final Setting jumpUnsneak = addCheck("Sneak off when you jump", false);
	private final Setting hud = addCheck("Show on HUD", true);

	public boolean sprinting, sneaking;
	private boolean sprintDown, sneakDown;

	public ToggleSprintSneak() {
		super("ToggleSprintSneak", "Tap sprint or sneak once to keep it on", Category.MOVEMENT);
		INSTANCE = this;
	}

	@Override
	public void onUpdate() {
		if (mc.player == null) return;
		int sprintKey = mc.gameSettings.keyBindSprint.getKeyCode(), sneakKey = mc.gameSettings.keyBindSneak.getKeyCode();
		boolean inGui = mc.currentScreen != null;
		boolean sp = !inGui && sprintKey > 0 && Keyboard.isKeyDown(sprintKey);
		boolean sn = !inGui && sneakKey > 0 && Keyboard.isKeyDown(sneakKey);
		if (sprint.getValBoolean() && sp && !sprintDown) sprinting = !sprinting;
		if (sneak.getValBoolean() && sn && !sneakDown) sneaking = !sneaking;
		sprintDown = sp;
		sneakDown = sn;
		if (stopSprint.getValBoolean() && sprinting && !inGui && mc.player.movementInput.field_192832_b <= 0) sprinting = false;
		if (jumpUnsneak.getValBoolean() && sneaking && !inGui && mc.gameSettings.keyBindJump.isKeyDown()) {
			sneaking = false;
			KeyBinding.setKeyBindState(sneakKey, false);
		}
		if (!sprint.getValBoolean()) sprinting = false;
		if (!sneak.getValBoolean()) sneaking = false;
		if (inGui) return;
		if (sprinting) KeyBinding.setKeyBindState(sprintKey, true);
		if (sneaking) KeyBinding.setKeyBindState(sneakKey, true);
	}

	@Override
	public void onDisable() {
		if (sprinting) KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), false);
		if (sneaking) KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), false);
		sprinting = sneaking = false;
	}

	/** Text for the HUD, or null. */
	public String status() {
		if (!isToggled() || !hud.getValBoolean()) return null;
		if (sneaking) return "Sneaking (toggled)";
		if (sprinting) return "Sprinting (toggled)";
		return null;
	}

	@Override
	public String getInfo() {
		return sneaking ? "Sneak" : sprinting ? "Sprint" : null;
	}
}
