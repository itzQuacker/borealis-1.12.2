package borealis.client.replay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.ui.UiSound;
import net.minecraft.client.gui.GuiScreen;

/** Buttons and click areas shared by the replay screens (Borealis style). */
abstract class ReplayScreen extends GuiScreen {

	/** A clickable area, laid out while drawing and checked on click. */
	static final class Hot {
		final float x, y, w, h;
		final Runnable action;

		Hot(float x, float y, float w, float h, Runnable action) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.action = action;
		}
	}

	protected final List<Hot> hots = new ArrayList<Hot>();

	protected void button(String s, float bx, float by, float bw, float bh, boolean accent, boolean enabled, int mx, int my, Runnable r) {
		boolean hov = enabled && inside(mx, my, bx, by, bw, bh);
		if (!enabled) Render2D.roundedRect(bx, by, bw, bh, 5, 0xFF1F2129);
		else if (accent) {
			if (hov) Render2D.accentRect(bx, by, bw, bh, 5);
			else Render2D.roundedRect(bx, by, bw, bh, 5, Render2D.lerpColor(0xFF1B1D25, Theme.accent(), 0.7F));
		} else Render2D.roundedRect(bx, by, bw, bh, 5, hov ? 0xFF2F3240 : 0xFF23252F);
		float tw = Render2D.widthF(s) * 0.8F;
		Render2D.textScaled(s, bx + bw / 2 - tw / 2, by + bh / 2 - 3.2F, 0.8F, enabled ? 0xFFFFFFFF : 0xFF5A5F6C);
		if (enabled) hots.add(new Hot(bx, by, bw, bh, r));
	}

	protected void pill(String s, boolean on, float px, float py, float pw, int mx, int my, Runnable r) {
		boolean hov = inside(mx, my, px, py, pw, 14);
		if (on) Render2D.accentRect(px, py, pw, 14, 7);
		else Render2D.roundedRect(px, py, pw, 14, 7, hov ? 0xFF2F3240 : 0xFF23252F);
		Render2D.textScaled(s, px + pw / 2 - Render2D.widthF(s) * 0.35F, py + 4, 0.7F, 0xFFFFFFFF);
		hots.add(new Hot(px, py, pw, 14, r));
	}

	protected void toggleSwitch(boolean on, float sx, float sy, int mx, int my, Runnable r) {
		boolean hov = inside(mx, my, sx, sy, 30, 14);
		if (on) Render2D.accentRect(sx, sy, 30, 14, 7);
		else Render2D.roundedRect(sx, sy, 30, 14, 7, hov ? 0xFF3A3D4A : Theme.SWITCH_OFF);
		Render2D.roundedRect(on ? sx + 18 : sx + 2, sy + 2, 10, 10, 5, 0xFFFFFFFF);
		hots.add(new Hot(sx, sy, 30, 14, r));
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (button != 0) return;
		for (Hot hh : new ArrayList<Hot>(hots)) {
			if (inside(mx, my, hh.x, hh.y, hh.w, hh.h)) {
				UiSound.click();
				hh.action.run();
				return;
			}
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	static boolean inside(double mx, double my, double bx, double by, double bw, double bh) {
		return mx >= bx && mx < bx + bw && my >= by && my < by + bh;
	}
}
