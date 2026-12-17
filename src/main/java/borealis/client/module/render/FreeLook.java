package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.HoldKeys;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * Hold Left Alt to look around your character in third person without
 * changing where you face or walk; let go and the view snaps back.
 */
public class FreeLook extends Module {

	public static FreeLook INSTANCE;

	private final Setting key = addBind("Key", net.lax1dude.eaglercraft.KeyboardConstants.KEY_LMENU);
	private final Setting toggleMode = addCheck("Toggle instead of hold", false);
	private final Setting sensitivity = addSlider("Sensitivity %", 100, 20, 300, true);
	private final Setting invert = addCheck("Invert up / down", false);
	private final Setting view = addMode("Camera", "Behind", "Behind", "In front");

	private boolean active, wasDown, toggled;
	private float camYaw, camPitch;
	private int savedView;
	// saved player angles while the camera is drawn
	private float sYaw, sPrevYaw, sPitch, sPrevPitch;
	private boolean swapped;

	public FreeLook() {
		super("FreeLook", "Hold Left Alt to look around without turning", Category.RENDER);
		INSTANCE = this;
		this.visible = false;
		setToggled(true);
	}

	/** The free-look key (or mouse button, below 0), or 0 when free look is off. */
	public int keyCode() {
		return isToggled() ? key.getKey() : 0;
	}

	/** From the keybind list. */
	public void setKeyCode(int k) {
		key.setKey(k);
	}

	private void updateState() {
		int k = keyCode();
		boolean down = k != 0 && mc.currentScreen == null && mc.player != null && Setting.isDown(k);
		boolean want;
		if (toggleMode.getValBoolean()) {
			if (down && !wasDown) toggled = !toggled;
			want = toggled && mc.player != null;
		} else {
			want = down;
		}
		wasDown = down;
		if (want && !active) {
			active = true;
			camYaw = mc.player.rotationYaw;
			camPitch = mc.player.rotationPitch;
			savedView = mc.gameSettings.thirdPersonView;
			if (savedView == 0) mc.gameSettings.thirdPersonView = view.getValString().equals("In front") ? 2 : 1;
		} else if (!want && active) {
			active = false;
			mc.gameSettings.thirdPersonView = savedView;
		}
	}

	/** Mouse movement: turns the free camera instead of you while active. */
	public static boolean onTurn(Entity e, float yaw, float pitch) {
		FreeLook f = INSTANCE;
		if (f == null || !f.active || e != f.mc.player) return false;
		float sens = 0.15F * (float) (f.sensitivity.getValDouble() / 100.0);
		f.camYaw += yaw * sens;
		f.camPitch = MathHelper.clamp(f.camPitch - pitch * sens * (f.invert.getValBoolean() ? -1 : 1), -90.0F, 90.0F);
		return true;
	}

	/** Around the camera setup: point the camera with the free-look angles. */
	public static void beginCamera() {
		FreeLook f = INSTANCE;
		if (f == null || f.mc.player == null) return;
		f.updateState();
		if (!f.active) return;
		Entity p = f.mc.player;
		f.sYaw = p.rotationYaw;
		f.sPrevYaw = p.prevRotationYaw;
		f.sPitch = p.rotationPitch;
		f.sPrevPitch = p.prevRotationPitch;
		p.rotationYaw = p.prevRotationYaw = f.camYaw;
		p.rotationPitch = p.prevRotationPitch = f.camPitch;
		f.swapped = true;
	}

	public static void endCamera() {
		FreeLook f = INSTANCE;
		if (f == null || !f.swapped) return;
		Entity p = f.mc.player;
		p.rotationYaw = f.sYaw;
		p.prevRotationYaw = f.sPrevYaw;
		p.rotationPitch = f.sPitch;
		p.prevRotationPitch = f.sPrevPitch;
		f.swapped = false;
	}

	@Override
	public void onDisable() {
		if (active) {
			active = false;
			mc.gameSettings.thirdPersonView = savedView;
		}
		toggled = false;
	}
}
