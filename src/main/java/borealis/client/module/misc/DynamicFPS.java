package borealis.client.module.misc;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.lax1dude.eaglercraft.Display;
import net.minecraft.util.SoundCategory;

/**
 * Dynamic FPS: when you're not looking at the game it stops working so hard.
 *
 * Unfocused (you clicked another window): the frame rate drops to a few FPS.
 * Hidden tab / minimised: nothing is drawn at all. Idle (no key or mouse
 * input for a few minutes, e.g. AFK on a server): a lower frame rate.
 * The game itself keeps running at full speed in every case (packets, AFK
 * modules, the market study), only drawing is throttled. Optionally lowers
 * the volume while unfocused.
 */
public class DynamicFPS extends Module {

	public static DynamicFPS INSTANCE;

	private final Setting unfocusedFps = addSlider("Unfocused FPS", 10, 1, 60, true);
	private final Setting hidden = addCheck("Pause drawing in hidden tab", true);
	private final Setting idleMinutes = addSlider("Idle: after minutes (0 = off)", 5, 0, 30, true);
	private final Setting idleFps = addSlider("Idle: FPS", 20, 5, 60, true);
	private final Setting volume = addSlider("Unfocused volume %", 100, 0, 100, true);

	private static long lastInput = System.currentTimeMillis();
	private static float appliedVolume = 1.0F;
	private static String state = "";

	public DynamicFPS() {
		super("DynamicFPS", "Lower FPS when unfocused, hidden or idle (saves battery)", Category.MISC);
		INSTANCE = this;
		setToggled(true);
	}

	@Override
	public String getInfo() {
		return state;
	}

	private static boolean on() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	/** Minecraft / GuiScreen input loops: a key or mouse event happened. */
	public static void input() {
		lastInput = System.currentTimeMillis();
	}

	/** Minecraft.updateDisplay: the frame cap to use right now, or 0 for normal. */
	public static int cap() {
		syncVolume();
		if (!on()) {
			state = "";
			return 0;
		}
		DynamicFPS d = INSTANCE;
		if (!Display.isVisible()) {
			state = "Hidden";
			return 20; // only ticks run; nothing is drawn (see skipFrame)
		}
		if (!Display.isActive()) {
			state = "Unfocused";
			return (int) d.unfocusedFps.getValDouble();
		}
		int idle = (int) d.idleMinutes.getValDouble();
		if (idle > 0 && System.currentTimeMillis() - lastInput > idle * 60000L) {
			state = "Idle";
			return (int) d.idleFps.getValDouble();
		}
		state = "";
		return 0;
	}

	/** Minecraft.runGameLoop: true = skip drawing this frame (the tab is hidden). */
	public static boolean skipFrame() {
		return on() && INSTANCE.hidden.getValBoolean() && !Display.isVisible();
	}

	/** SoundManager.getVolume: multiplier for every sound. */
	public static float volume() {
		return appliedVolume;
	}

	/** Re-applies sound volumes when focus changes, so playing sounds change too. */
	private static void syncVolume() {
		float want = 1.0F;
		if (on() && (!Display.isActive() || !Display.isVisible())) {
			want = (float) INSTANCE.volume.getValDouble() / 100.0F;
		}
		if (want == appliedVolume) return;
		appliedVolume = want;
		if (mc.getSoundHandler() != null && mc.gameSettings != null) {
			mc.getSoundHandler().setSoundLevel(SoundCategory.MASTER, mc.gameSettings.getSoundLevel(SoundCategory.MASTER));
		}
	}
}
