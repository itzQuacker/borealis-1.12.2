package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.HoldKeys;
import net.lax1dude.eaglercraft.Keyboard;

/** Hold the zoom key (C by default) to zoom in smoothly; aiming slows down to match. */
public class Zoom extends Module {

	public static Zoom INSTANCE;

	private final Setting key = addBind("Key", net.lax1dude.eaglercraft.KeyboardConstants.KEY_C);
	private final Setting amount = addSlider("Zoom", 4.0, 1.5, 10.0, false);
	private final Setting smoothCam = addCheck("Cinematic camera", false);
	private final Setting scroll = addCheck("Scroll to change zoom", true);
	private final Setting smooth = addCheck("Smooth zoom", true);
	private final Setting toggle = addCheck("Toggle instead of hold", false);
	private final Setting slowMouse = addCheck("Slower mouse while zoomed", true);

	private float scrollZoom = -1; // zoom picked with the wheel this time, or -1
	private boolean toggled, keyWasDown;

	private float current = 1.0F;
	private double lastFramePrecise = borealis.client.util.Clock.ms();
	private boolean changedSmooth;

	public Zoom() {
		super("Zoom", "Hold C to zoom in (key and amount in settings)", Category.RENDER);
		INSTANCE = this;
		this.visible = false;
		setToggled(true);
	}

	/** The key (or mouse button, below 0) you hold to zoom, or 0 when zoom is off. */
	public int keyCode() {
		return isToggled() ? key.getKey() : 0;
	}

	/** From the keybind list. */
	public void setKeyCode(int k) {
		key.setKey(k);
	}

	private boolean held() {
		int k = keyCode();
		boolean down = k != 0 && mc.currentScreen == null && mc.player != null && Setting.isDown(k);
		if (!toggle.getValBoolean()) {
			toggled = false;
			return down;
		}
		if (down && !keyWasDown) toggled = !toggled;
		keyWasDown = down;
		if (mc.player == null) toggled = false;
		return toggled;
	}

	/** Mouse wheel while zooming: zoom in / out instead of changing the hotbar slot. */
	public static boolean onScroll(int wheel) {
		Zoom z = INSTANCE;
		if (z == null || !z.scroll.getValBoolean() || !z.held()) return false;
		float base = z.scrollZoom > 0 ? z.scrollZoom : (float) z.amount.getValDouble();
		z.scrollZoom = Math.max(1.2F, Math.min(30.0F, base * (wheel > 0 ? 1.25F : 0.8F)));
		return true;
	}

	/** Called by the renderer every frame: how much to divide the FOV by. */
	public static float fovDivisor(float partialTicks) {
		Zoom z = INSTANCE;
		if (z == null) return 1.0F;
		double now = borealis.client.util.Clock.ms();
		float dt = (float) Math.max(0, Math.min(0.1, (now - z.lastFramePrecise) / 1000.0));
		z.lastFramePrecise = now;
		boolean held = z.held();
		if (!held) z.scrollZoom = -1;
		float target = held ? (z.scrollZoom > 0 ? z.scrollZoom : (float) z.amount.getValDouble()) : 1.0F;
		z.current += (target - z.current) * (z.smooth.getValBoolean() ? Math.min(1.0F, dt * 14.0F) : 1.0F);
		if (Math.abs(z.current - target) < 0.002F) z.current = target;
		// optional cinematic camera while zoomed
		if (held && z.smoothCam.getValBoolean() && !z.mc().gameSettings.smoothCamera) {
			z.mc().gameSettings.smoothCamera = true;
			z.changedSmooth = true;
		} else if (!held && z.changedSmooth) {
			z.mc().gameSettings.smoothCamera = false;
			z.changedSmooth = false;
		}
		return z.current;
	}

	/** Mouse turns slower while zoomed so aiming feels the same. */
	public static float sensitivityDivisor() {
		return INSTANCE == null || !INSTANCE.slowMouse.getValBoolean() ? 1.0F : Math.max(1.0F, INSTANCE.current);
	}

	private net.minecraft.client.Minecraft mc() {
		return mc;
	}
}
