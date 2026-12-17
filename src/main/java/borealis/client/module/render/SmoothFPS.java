package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.util.Clock;
import net.lax1dude.eaglercraft.HString;
import net.minecraft.client.gui.ScaledResolution;

/**
 * Smoother frames, mostly for high refresh rate screens (120 / 144 / 240 Hz).
 *
 * A browser only shows a new picture when the screen refreshes. Drawing faster
 * than that (unlimited FPS) doesn't show more frames, it just makes the ones
 * you see land at uneven moments, which looks like stutter. "Match monitor"
 * draws exactly one frame per refresh, so motion is even at whatever your
 * screen runs at. Menus also run at full speed instead of 30 FPS.
 */
public class SmoothFPS extends Module {

	public static SmoothFPS INSTANCE;

	private final Setting pacing = addMode("Frame pacing", "Match monitor", "Match monitor", "Game settings");
	private final Setting menus = addCheck("Full FPS in menus", true);
	private final Setting graph = addCheck("Frame time graph", false);

	private static final int SAMPLES = 160;
	private final float[] frameMs = new float[SAMPLES];
	private int at, filled;
	private double lastFrame;

	public SmoothFPS() {
		super("SmoothFPS", "Even frame pacing for high refresh rate screens", Category.RENDER);
		INSTANCE = this;
		this.visible = false;
		setToggled(true);
	}

	/** One frame per screen refresh (the browser's vsync), whatever the game's FPS settings say. */
	public static boolean matchMonitor() {
		return INSTANCE != null && INSTANCE.isToggled() && INSTANCE.pacing.getValString().equals("Match monitor");
	}

	/** Menus outside a world normally run at 30 FPS; this lets them run at full speed. */
	public static boolean fullMenus() {
		return INSTANCE != null && INSTANCE.isToggled() && INSTANCE.menus.getValBoolean();
	}

	@Override
	public void onRender2D() {
		double now = Clock.ms();
		if (lastFrame > 0) {
			frameMs[at] = (float) Math.min(250, now - lastFrame);
			at = (at + 1) % SAMPLES;
			if (filled < SAMPLES) filled++;
		}
		lastFrame = now;
		if (!graph.getValBoolean() || filled < 10 || mc.gameSettings.showDebugInfo) return;

		// average FPS and the "1% low" (the slowest frames), which is what you feel as stutter
		float sum = 0, worst = 0;
		float[] sorted = new float[filled];
		for (int i = 0; i < filled; i++) {
			sum += frameMs[i];
			sorted[i] = frameMs[i];
		}
		java.util.Arrays.sort(sorted);
		worst = sorted[Math.max(0, filled - 1 - filled / 100)];
		float avg = sum / filled;

		ScaledResolution sr = new ScaledResolution(mc);
		float w = 110, h = 40, x = sr.getScaledWidth() - w - 6, y = sr.getScaledHeight() - h - 30;
		Render2D.roundedRect(x, y, w, h, 5, Render2D.alpha(Theme.PANEL, 0.85F));
		String top = HString.format("%d fps", (int) (1000 / Math.max(0.1F, avg))) + "   1% low "
				+ HString.format("%d", (int) (1000 / Math.max(0.1F, worst)));
		Render2D.textScaled(top, x + 5, y + 3, 0.62F, Theme.TEXT);
		// bars: taller = slower frame; the line marks the average
		float gx = x + 5, gy = y + 12, gw = w - 10, gh = h - 16;
		float scale = Math.max(avg * 2.5F, 8);
		float bw = gw / SAMPLES;
		for (int i = 0; i < filled; i++) {
			int idx = (at - filled + i + SAMPLES) % SAMPLES;
			float v = frameMs[idx], bh = Math.min(gh, v / scale * gh);
			int c = v > avg * 1.8F ? 0xFFEF4444 : v > avg * 1.3F ? 0xFFF5B942 : Theme.accent();
			Render2D.rect(gx + (SAMPLES - filled + i) * bw, gy + gh - bh, Math.max(0.6F, bw), bh, c);
		}
		float ay = gy + gh - Math.min(gh, avg / scale * gh);
		Render2D.rect(gx, ay, gw, 0.5F, 0x88FFFFFF);
	}
}
