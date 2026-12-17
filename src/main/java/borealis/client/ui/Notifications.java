package borealis.client.ui;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

/** Small toasts in the bottom-right corner ("KillAura enabled"). */
public final class Notifications {

	private static long lifetime() {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		return g == null ? 2200L : (long) (g.toastTime.getValDouble() * 1000);
	}

	private static String position() {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		return g == null ? "Bottom right" : g.toastPosition.getValString();
	}
	private static final float W = 120.0F, H = 26.0F;

	private static final class Toast {
		final String title, body;
		final boolean on;
		final borealis.client.module.Module module;
		final long born = System.currentTimeMillis();
		final Anim y = new Anim(-1.0F, 0.25F);

		Toast(String title, String body, boolean on) {
			this.title = title;
			this.body = body;
			this.on = on;
			borealis.client.Borealis c = borealis.client.Borealis.instance;
			this.module = c != null && c.moduleManager != null ? c.moduleManager.getModule(title) : null;
		}
	}

	private static final List<Toast> toasts = new ArrayList<Toast>();

	private Notifications() {
	}

	public static void push(String title, String body, boolean on) {
		toasts.add(new Toast(title, body, on));
		if (toasts.size() > 5) toasts.remove(0);
	}

	public static void render() {
		if (toasts.isEmpty()) return;
		Minecraft mc = Minecraft.getMinecraft();
		ScaledResolution sr = new ScaledResolution(mc);
		long now = System.currentTimeMillis();

		for (Iterator<Toast> it = toasts.iterator(); it.hasNext();) {
			if (now - it.next().born > lifetime() + 300L) it.remove();
		}

		String pos = position();
		boolean top = pos.startsWith("Top"), left = pos.endsWith("left");
		float baseY = top ? 6.0F : sr.getScaledHeight() - 6.0F;
		for (int i = toasts.size() - 1, slot = 0; i >= 0; i--, slot++) {
			Toast t = toasts.get(i);
			long age = now - t.born;
			// slide in from the right, slide out at the end of its life
			float in = Anim.easeOut(age / 250.0F);
			float out = age > lifetime() ? Anim.easeOut((age - lifetime()) / 300.0F) : 0.0F;
			float slide = (1.0F - in) + out;
			float targetY = top ? baseY + slot * (H + 4.0F) : baseY - (slot + 1) * (H + 4.0F);
			if (t.y.get() < 0) t.y.set(targetY);
			float y = t.y.update(targetY);
			float x = left ? 6.0F - slide * (W + 12.0F) : sr.getScaledWidth() - W - 6.0F + slide * (W + 12.0F);
			float alpha = 1.0F - out;

			int accent = t.on ? Theme.accent() : 0xFFEF4444;
			Render2D.shadow(x, y, W, H, 5, (int) (60 * alpha));
			Render2D.roundedRect(x, y, W, H, 5, Render2D.alpha(Theme.PANEL, alpha));
			if (t.module != null) {
				int tile = Render2D.alpha(Render2D.lerpColor(0xFF20232C, accent, 0.85F), alpha);
				Render2D.roundedRect(x + 4, y + 5, 14, 14, 4, tile);
				ModuleIcons.draw(t.module, x + 11, y + 12, 9, Render2D.alpha(0xFFFFFFFF, alpha), tile);
			} else {
				Render2D.circle(x + 11, y + H / 2, 4.5F, Render2D.alpha(accent, alpha));
			}
			Render2D.text(t.title, x + 21, y + 5, Render2D.alpha(Theme.TEXT, alpha));
			Render2D.textScaled(t.body, x + 21, y + 15.5F, 0.75F, Render2D.alpha(Theme.TEXT_DIM, alpha));
			// time-left bar
			float life = 1.0F - Render2D.clamp01(age / (float) lifetime());
			Render2D.roundedRect(x + 4, y + H - 2.5F, (W - 8) * life, 1.5F, 0.75F, Render2D.alpha(accent, alpha));
		}
	}
}
