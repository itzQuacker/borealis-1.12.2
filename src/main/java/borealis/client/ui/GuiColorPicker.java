package borealis.client.ui;

import borealis.client.Borealis;
import borealis.client.settings.Setting;
import net.minecraft.client.gui.GuiScreen;

/**
 * Pick a colour for a module setting (ESP, Tracers, Block outline...) on a colour
 * wheel, and optionally animate it: Gradient blends two colours back and forth,
 * Pulse breathes the colour brighter and darker, Rainbow runs through every hue.
 * Changes show live, so with the game behind you can watch your ESP change.
 */
public class GuiColorPicker extends GuiScreen {

	private static final float W = 312, H = 214, R = 52;
	private static final int[] PRESETS = { 0xFFFFFF, 0xEF4444, 0xF97316, 0xFACC15, 0x22C55E, 0x06B6D4, 0x3B82F6, 0x8B5CF6, 0xEC4899, 0x111111 };

	private final GuiScreen parent;
	private final Setting setting;
	/** false = editing colour 1, true = colour 2 (Gradient only). */
	private boolean second;
	private float h, s, v = 1;
	/** 0 none, 1 wheel, 2 brightness bar, 3 speed slider. */
	private int drag;
	private float x, y, wcx, wcy, barX, barY, spX, spY, spW;

	public GuiColorPicker(GuiScreen parent, Setting setting) {
		this.parent = parent;
		this.setting = setting;
		load();
	}

	/** Read the colour being edited into hue / saturation / brightness. */
	private void load() {
		float[] hsv = Setting.toHsv(second ? setting.getColor2() : setting.getColor1());
		h = hsv[0];
		s = hsv[1];
		v = hsv[2];
	}

	private void store() {
		int c = borealis.client.util.RenderUtil.hsb(h, s, v) & 0xFFFFFF;
		if (second) setting.setColor2(c);
		else setting.setColor1(c);
	}

	private boolean gradient() {
		return setting.getAnim().equals("Gradient");
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, mc.world == null ? 0x99000000 : 0x55000000); // game stays visible: live preview
		x = width / 2F - W / 2;
		y = height / 2F - H / 2;
		Render2D.shadow(x, y, W, H, 8, 90);
		Render2D.roundedRect(x, y, W, H, 8, Theme.PANEL);
		Render2D.textBig("Colour", x + 14, y + 11, 1.2F, Theme.TEXT);
		Render2D.textScaled(setting.getParentMod().getName() + " - " + setting.getName(), x + 14, y + 27, 0.7F, Theme.TEXT_DIM);
		boolean hd = in(mx, my, x + W - 54, y + 10, 42, 14);
		Render2D.roundedRect(x + W - 54, y + 10, 42, 14, 4, hd ? Theme.CARD_HOVER : Theme.CARD);
		Render2D.textScaled("Done", x + W - 43, y + 13.5F, 0.8F, Theme.TEXT);
		Render2D.rect(x + 12, y + 39, W - 24, 1, Theme.BORDER);

		// animation
		float lx = x + 14, cy = y + 48;
		Render2D.textScaled("ANIMATION", lx, cy, 0.62F, Theme.TEXT_FAINT);
		float cx = lx;
		for (String a : Setting.ANIMS) {
			chip(cx, cy + 9, a, setting.getAnim().equals(a), mx, my);
			cx += chipW(a) + 4;
		}
		if (!gradient()) second = false;

		// which colour (gradient: two)
		cy += 32;
		Render2D.textScaled(gradient() ? "EDITING" : "COLOUR", lx, cy, 0.62F, Theme.TEXT_FAINT);
		if (gradient()) {
			chipSwatch(lx, cy + 9, "Colour 1", !second, setting.getColor1(), mx, my);
			chipSwatch(lx + chipW("Colour 1") + 16, cy + 9, "Colour 2", second, setting.getColor2(), mx, my);
		} else {
			Render2D.textScaled("Pick it on the wheel", lx, cy + 12, 0.75F, Theme.TEXT_DIM);
		}

		// live preview
		cy += 32;
		Render2D.textScaled("PREVIEW", lx, cy, 0.62F, Theme.TEXT_FAINT);
		int now = setting.color();
		if (gradient()) Render2D.roundedGradientH(lx, cy + 9, 96, 8, 4, 0xFF000000 | setting.getColor1(), 0xFF000000 | setting.getColor2());
		Render2D.roundedRect(lx, cy + (gradient() ? 20 : 9), 96, gradient() ? 10 : 21, 5, now);
		Render2D.textScaled(net.lax1dude.eaglercraft.HString.format("#%06X", now & 0xFFFFFF), lx + 102, cy + 16, 0.75F, Theme.TEXT_DIM);

		// speed
		cy += 38;
		boolean animated = !setting.getAnim().equals("Static");
		Render2D.textScaled("SPEED", lx, cy, 0.62F, animated ? Theme.TEXT_FAINT : 0x40FFFFFF);
		spX = lx;
		spY = cy + 12;
		spW = 110;
		float t = (float) ((setting.getAnimSpeed() - 1) / 9.0);
		Render2D.roundedRect(spX, spY, spW, 4, 2, Theme.FIELD);
		if (animated) {
			Render2D.roundedRect(spX, spY, spW * t, 4, 2, Theme.accent());
			Render2D.circle(spX + spW * t, spY + 2, 4, 0xFFFFFFFF);
			Render2D.textScaled(String.valueOf((int) setting.getAnimSpeed()), spX + spW + 8, spY - 2, 0.75F, Theme.TEXT_DIM);
		}

		// quick colours
		cy += 26;
		Render2D.textScaled("QUICK", lx, cy, 0.62F, Theme.TEXT_FAINT);
		for (int i = 0; i < PRESETS.length; i++) {
			float px = lx + i * 15, py = cy + 9;
			if (in(mx, my, px, py, 12, 12)) Render2D.roundedRect(px - 1.5F, py - 1.5F, 15, 15, 4, 0xA0FFFFFF);
			Render2D.roundedRect(px - 0.5F, py - 0.5F, 13, 13, 3.5F, 0x40FFFFFF);
			Render2D.roundedRect(px, py, 12, 12, 3, 0xFF000000 | PRESETS[i]);
		}

		// wheel and brightness bar
		wcx = x + W - 34 - R - 8;
		wcy = y + 48 + R + 26;
		ColorWheel.draw(wcx, wcy, R, v);
		float kx = ColorWheel.markerX(wcx, R, h, s), ky = ColorWheel.markerY(wcy, R, h, s);
		int cur = 0xFF000000 | (second ? setting.getColor2() : setting.getColor1());
		Render2D.circle(kx, ky, 5, 0xFF000000);
		Render2D.circle(kx, ky, 4, 0xFFFFFFFF);
		Render2D.circle(kx, ky, 3, cur);
		barX = x + W - 26;
		barY = wcy - R;
		Render2D.roundedRect(barX - 1, barY - 1, 10, R * 2 + 2, 4, 0x50FFFFFF);
		Render2D.gradient(barX, barY, 8, R * 2, ColorWheel.hsv(h, s, 1), 0xFF000000);
		float by = barY + (1 - v) * R * 2;
		Render2D.roundedRect(barX - 2, by - 2, 12, 4, 2, 0xFFFFFFFF);

		if (drag != 0) {
			if (!net.lax1dude.eaglercraft.Mouse.isButtonDown(0)) drag = 0;
			else applyDrag(mx, my);
		}
		super.drawScreen(mx, my, pt);
	}

	private static float chipW(String t) {
		return Render2D.width(t) * 0.8F + 14;
	}

	private void chip(float cx, float cy, String t, boolean on, int mx, int my) {
		float w = chipW(t);
		if (on) Render2D.accentRect(cx, cy, w, 15, 7.5F);
		else Render2D.roundedRect(cx, cy, w, 15, 7.5F, in(mx, my, cx, cy, w, 15) ? Theme.CARD_HOVER : Theme.FIELD);
		Render2D.textScaled(t, cx + 7, cy + 4, 0.8F, on ? 0xFFFFFFFF : Theme.TEXT_DIM);
	}

	private void chipSwatch(float cx, float cy, String t, boolean on, int rgb, int mx, int my) {
		chip(cx, cy, t, on, mx, my);
		Render2D.roundedRect(cx + chipW(t) + 3, cy + 2, 11, 11, 3, 0xFF000000 | rgb);
	}

	private static boolean in(int mx, int my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws java.io.IOException {
		if (button != 0) return;
		if (in(mx, my, x + W - 54, y + 10, 42, 14) || !in(mx, my, x, y, W, H)) {
			close();
			return;
		}
		float lx = x + 14, cy = y + 48;
		float cx = lx;
		for (String a : Setting.ANIMS) {
			if (in(mx, my, cx, cy + 9, chipW(a), 15)) {
				setting.setAnim(a);
				if (!gradient() && second) {
					second = false;
					load();
				}
				return;
			}
			cx += chipW(a) + 4;
		}
		cy += 32;
		if (gradient()) {
			if (in(mx, my, lx, cy + 9, chipW("Colour 1") + 14, 15)) {
				second = false;
				load();
				return;
			}
			if (in(mx, my, lx + chipW("Colour 1") + 16, cy + 9, chipW("Colour 2") + 14, 15)) {
				second = true;
				load();
				return;
			}
		}
		if (!setting.getAnim().equals("Static") && in(mx, my, spX - 4, spY - 5, spW + 8, 14)) {
			drag = 3;
			applyDrag(mx, my);
			return;
		}
		float qy = y + 48 + 32 + 32 + 38 + 26 + 9;
		for (int i = 0; i < PRESETS.length; i++) {
			if (in(mx, my, lx + i * 15, qy, 12, 12)) {
				if (second) setting.setColor2(PRESETS[i]);
				else setting.setColor1(PRESETS[i]);
				load();
				return;
			}
		}
		float dx = mx - wcx, dy = my - wcy;
		if (dx * dx + dy * dy <= (R + 4) * (R + 4)) {
			drag = 1;
			applyDrag(mx, my);
			return;
		}
		if (in(mx, my, barX - 4, barY - 4, 16, R * 2 + 8)) {
			drag = 2;
			applyDrag(mx, my);
		}
	}

	private void applyDrag(int mx, int my) {
		if (drag == 1) {
			float[] hs = ColorWheel.pick(wcx, wcy, R, mx, my);
			h = hs[0];
			s = hs[1];
			if (v < 0.05F) v = 1; // picking from a black wheel: make it visible
			store();
		} else if (drag == 2) {
			v = Math.max(0, Math.min(1, 1 - (my - barY) / (R * 2)));
			store();
		} else if (drag == 3) {
			float t = Math.max(0, Math.min(1, (mx - spX) / spW));
			setting.setAnimSpeed(Math.round(1 + t * 9));
		}
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) close();
	}

	private void close() {
		Borealis.instance.config.saveIfChanged();
		mc.displayGuiScreen(parent);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}
}
