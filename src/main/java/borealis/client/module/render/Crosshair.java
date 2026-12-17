package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.util.RenderUtil;
import net.minecraft.client.gui.ScaledResolution;

/** Your own crosshair: shape, size, gap, thickness, colour, outline, and one that opens up while you move. */
public class Crosshair extends Module {

	public static Crosshair INSTANCE;

	private final Setting style = addMode("Style", "Cross", "Cross", "Cross + dot", "Dot", "Circle", "Circle + dot", "T shape", "X");
	private final Setting size = addSlider("Size", 5, 1, 15, false);
	private final Setting gap = addSlider("Gap", 2, 0, 8, false);
	private final Setting thickness = addSlider("Thickness", 1, 0.5, 4, false);
	private final Setting color = addMode("Colour", "White", "White", "Accent", "Green", "Red", "Cyan", "Yellow", "Rainbow", "Custom");
	private final Setting customColor = addColor("Custom colour", 0xFFFFFF);
	private final Setting opacity = addSlider("Opacity", 100, 20, 100, true);
	private final Setting outline = addCheck("Outline", true);
	private final Setting dynamic = addCheck("Opens while moving", false);
	private final Setting targetColor = addCheck("Red on a mob", false);
	private final Setting cooldown = addCheck("Attack cooldown bar", true);

	public Crosshair() {
		super("Crosshair", "Custom crosshair: shape, size, gap and colour", Category.RENDER);
		INSTANCE = this;
	}

	/** Called by GuiIngame instead of the vanilla crosshair; returns true if it drew one. */
	public static boolean draw(ScaledResolution sr) {
		Crosshair c = INSTANCE;
		if (c == null || !c.isToggled() || mc.gameSettings.thirdPersonView != 0 || mc.player == null) return false;
		if (mc.gameSettings.showDebugInfo && !mc.gameSettings.hideGUI && !mc.player.hasReducedDebug()) return false;
		c.render(sr.getScaledWidth() / 2F, sr.getScaledHeight() / 2F);
		return true;
	}

	private int colour() {
		String s = color.getValString();
		int rgb = s.equals("Custom") ? customColor.color() : s.equals("Accent") ? Theme.accent() : s.equals("Green") ? 0x3BD16F : s.equals("Red") ? 0xEF4444 : s.equals("Cyan") ? 0x22E3FF
				: s.equals("Yellow") ? 0xFACC15 : s.equals("Rainbow") ? RenderUtil.rainbow(0) : 0xFFFFFF;
		if (targetColor.getValBoolean() && mc.pointedEntity != null) rgb = 0xEF4444;
		return ((int) (opacity.getValDouble() * 2.55) << 24) | (rgb & 0xFFFFFF);
	}

	private float spread;

	private void render(float cx, float cy) {
		float sz = (float) size.getValDouble(), t = (float) thickness.getValDouble();
		double speed = Math.sqrt(mc.player.motionX * mc.player.motionX + mc.player.motionZ * mc.player.motionZ);
		float want = dynamic.getValBoolean() ? (float) Math.min(6, speed * 18 + (mc.player.onGround ? 0 : 3)) : 0;
		spread += (want - spread) * 0.2F;
		float g = (float) gap.getValDouble() + spread;
		int col = colour();
		String st = style.getValString();
		boolean ol = outline.getValBoolean();
		if (st.equals("Cross") || st.equals("Cross + dot") || st.equals("T shape")) {
			bar(cx - t / 2, cy - g - sz, t, sz, col, ol, !st.equals("T shape")); // up
			bar(cx - t / 2, cy + g, t, sz, col, ol, true); // down
			bar(cx - g - sz, cy - t / 2, sz, t, col, ol, true); // left
			bar(cx + g, cy - t / 2, sz, t, col, ol, true); // right
		}
		if (st.equals("X")) {
			float d = g * 0.7F, e = (g + sz) * 0.7F;
			for (int i = 0; i < 4; i++) {
				float sx = (i & 1) == 0 ? -1 : 1, sy = (i & 2) == 0 ? -1 : 1;
				if (ol) Render2D.line(cx + sx * d, cy + sy * d, cx + sx * e, cy + sy * e, t + 1.2F, (col & 0xFF000000));
				Render2D.line(cx + sx * d, cy + sy * d, cx + sx * e, cy + sy * e, t, col);
			}
		}
		if (st.startsWith("Circle")) {
			float r = g + sz / 2;
			int n = 40;
			for (int i = 0; i < n; i++) {
				double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
				float x0 = cx + (float) Math.cos(a0) * r, y0 = cy + (float) Math.sin(a0) * r;
				float x1 = cx + (float) Math.cos(a1) * r, y1 = cy + (float) Math.sin(a1) * r;
				if (ol) Render2D.line(x0, y0, x1, y1, t + 1.2F, col & 0xFF000000);
				Render2D.line(x0, y0, x1, y1, t, col);
			}
		}
		if (st.equals("Dot") || st.endsWith("+ dot")) {
			float r = Math.max(0.8F, t * 0.9F);
			if (ol) Render2D.circle(cx, cy, r + 0.6F, col & 0xFF000000);
			Render2D.circle(cx, cy, r, col);
		}
		if (cooldown.getValBoolean()) {
			float f = mc.player.getCooledAttackStrength(0);
			if (f < 1) {
				float w = 16, y = cy + g + sz + 4;
				Render2D.rect(cx - w / 2, y, w, 1.5F, 0x80000000);
				Render2D.rect(cx - w / 2, y, w * f, 1.5F, col);
			}
		}
	}

	private static void bar(float x, float y, float w, float h, int col, boolean outline, boolean show) {
		if (!show) return;
		if (outline) Render2D.rect(x - 0.6F, y - 0.6F, w + 1.2F, h + 1.2F, col & 0xFF000000);
		Render2D.rect(x, y, w, h, col);
	}
}
