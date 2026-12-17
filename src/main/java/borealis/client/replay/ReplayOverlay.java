package borealis.client.replay;

import java.util.List;

import borealis.client.module.misc.Replays;
import borealis.client.ui.Icons;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.ui.UiSound;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;

/**
 * The replay overlay at the top of the screen, laid out like the Java Replay Mod's: the first
 * row plays the replay (play / pause, speed slider, the replay's timeline with event markers),
 * the second one edits the camera path (position and time keyframe buttons, the keyframe
 * timeline with zoom, play path and render). It is always shown while watching; T (mouse
 * mode, {@link GuiReplayOverlay}) frees the mouse to click it.
 */
public final class ReplayOverlay {

	static final int GREEN = 0xFF3DD68C, BLUE = 0xFF4C8DFF, YELLOW = 0xFFF5C451, RED = 0xFFE5484D, TIMEC = 0xFFB98CFF;

	// layout of the last draw (scaled pixels)
	static float tlX, tlY, tlW, tlH; // replay timeline
	static float spX, spY, spW; // speed slider
	static float kX, kY, kW, kH; // keyframe timeline

	// the keyframe timeline's view
	static double kStart = 0, kSpan = 30000;
	static int lastW = 400;

	private ReplayOverlay() {
	}

	/** From Borealis.onRender2D: the overlay when no screen is open, "Jumping..." always. */
	public static void renderHud() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!ReplayController.active() && !ReplayController.jumping) return;
		ScaledResolution sr = new ScaledResolution(mc);
		int w = sr.getScaledWidth(), h = sr.getScaledHeight();
		if (ReplayController.jumping) {
			jumpBox(w, h);
			return;
		}
		if (mc.gameSettings.hideGUI || ReplayController.pathMode() == 2 || mc.currentScreen != null) return;
		if (Replays.timelineShown()) draw(w, h, -9999, -9999, null);
		extras(w, h, false);
	}

	static void jumpBox(int w, int h) {
		float bw = 140, bx = w / 2F - bw / 2, by = h / 2F - 16;
		Render2D.shadow(bx, by, bw, 32, 8, 4);
		Render2D.roundedRect(bx, by, bw, 32, 8, 0xE0101218);
		String s = "Jumping...";
		Render2D.text(s, w / 2F - Render2D.widthF(s) / 2, by + 6, Theme.TEXT);
		Render2D.roundedRect(bx + 10, by + 21, bw - 20, 4, 2, 0xFF2A2D38);
		float f = ReplayController.jumpProgress();
		if (f > 0) Render2D.roundedRect(bx + 10, by + 21, Math.max(4, (bw - 20) * f), 4, 2, Theme.accent());
	}

	/** Key hints, the toast and the status icons (lighting, path preview). */
	static void extras(int w, int h, boolean mouseMode) {
		Minecraft mc = Minecraft.getMinecraft();
		String t = ReplayController.toast();
		if (t != null) {
			float tw = Render2D.widthF(t) * 0.85F;
			Render2D.roundedRect(w / 2F - tw / 2 - 8, h - 72, tw + 16, 16, 6, 0xD0101218);
			Render2D.textScaled(t, w / 2F - tw / 2, h - 67, 0.85F, Theme.TEXT);
		}
		// status icons at the bottom right
		float ix = w - 14;
		if (ReplayController.light) {
			Render2D.roundedRect(ix - 8, h - 22, 16, 16, 5, 0xC0101218);
			Icons.spark(ix, h - 14, 10, YELLOW);
			ix -= 20;
		}
		if (ReplayController.preview && !ReplayController.path.pos.isEmpty()) {
			Render2D.roundedRect(ix - 8, h - 22, 16, 16, 5, 0xC0101218);
			Icons.eye(ix, h - 14, 10, RED, 0xFF101218);
			ix -= 20;
		}
		if (ReplayController.roll != 0) {
			String r = "Roll " + Math.round(ReplayController.roll);
			Render2D.textScaled(r, ix - Render2D.widthF(r) * 0.75F, h - 17, 0.75F, Theme.TEXT_DIM);
		}
		if (!Replays.hintsShown()) return;
		String hint;
		Entity view = mc.getRenderViewEntity();
		if (ReplayController.pathMode() == 1) hint = "Playing the camera path  -  P to stop";
		else if (mouseMode) hint = "Click the timelines  -  right click a keyframe to go to it  -  double click to edit  -  T or Esc to go back";
		else if (view != null && view != mc.player) hint = "Watching " + view.getName() + "  -  Shift to fly again  -  I spectator keyframe";
		else hint = "T mouse   P play   I / O keyframes   M marker   B players   X presets   Z light   Esc menu";
		Render2D.textScaled(hint, 6, h - 12, 0.65F, 0xFF9DA1B0);
	}

	// ------------------------------------------------------------------ drawing

	/**
	 * Draws both rows. With {@code hots} (mouse mode) the buttons are clickable and hovering
	 * highlights things.
	 */
	static void draw(int w, int h, int mx, int my, List<ReplayScreen.Hot> hots) {
		boolean live = hots != null;
		lastW = w;
		float x0 = 6, pw = w - 12;
		Render2D.roundedRect(x0 - 2, 4, pw + 4, 48, 7, live ? 0xE00E0F14 : 0xB00E0F14);

		// ---- row 1: play / pause, speed, replay timeline
		float y1 = 7;
		final boolean ctrlDown = ctrl();
		iconButton(x0 + 1, y1, 18, mx, my, hots, ReplayController.paused() ? 0 : 1, Theme.accent(), ReplayController::togglePause);
		spX = x0 + 24;
		spY = y1 + 4;
		spW = 62;
		speedSlider(mx, my, live);
		tlX = spX + spW + 8;
		tlY = y1;
		tlW = x0 + pw - tlX - 2;
		tlH = 18;
		replayTimeline(mx, my, live);

		// ---- row 2: keyframe buttons, keyframe timeline, zoom, play path, render
		float y2 = 29;
		boolean spect = Minecraft.getMinecraft().getRenderViewEntity() != Minecraft.getMinecraft().player;
		boolean posSel = ReplayController.path.selected instanceof PathModel.Pos;
		boolean timeSel = ReplayController.path.selected instanceof PathModel.Time;
		iconButton(x0 + 1, y2, 18, mx, my, hots, 2, posSel ? 0xFFFFFFFF : spect ? BLUE : GREEN, ReplayController::addPosKeyframe);
		iconButton(x0 + 21, y2, 18, mx, my, hots, 3, timeSel ? 0xFFFFFFFF : TIMEC, ReplayController::addTimeKeyframe);
		float right = x0 + pw - 2;
		float rb = right - 18;
		iconButton(rb, y2, 18, mx, my, hots, 4, RED, () -> Minecraft.getMinecraft().displayGuiScreen(new GuiRenderSettings(Minecraft.getMinecraft().currentScreen)));
		rb -= 20;
		iconButton(rb, y2, 18, mx, my, hots, ReplayController.pathMode() == 1 ? 1 : 5, Theme.accent(), () -> {
			if (ReplayController.pathMode() == 1) ReplayController.endPath();
			else ReplayController.playPath(ctrlDown);
		});
		rb -= 16;
		iconButton(rb, y2 + 1, 14, mx, my, hots, 6, Theme.TEXT, () -> zoom(0.5));
		rb -= 16;
		iconButton(rb, y2 + 1, 14, mx, my, hots, 7, Theme.TEXT, () -> zoom(2));
		kX = x0 + 43;
		kY = y2 - 1;
		kW = rb - 4 - kX;
		kH = 20;
		keyframeTimeline(mx, my, live);

		// tooltips for the buttons
		if (live) {
			String tip = null;
			if (in(mx, my, x0 + 1, y1, 18, 18)) tip = ReplayController.paused() ? "Play (P)" : "Pause (P)";
			else if (in(mx, my, x0 + 1, y2, 18, 18)) tip = spect ? "Spectator keyframe (I)" : "Position keyframe (I)";
			else if (in(mx, my, x0 + 21, y2, 18, 18)) tip = "Time keyframe (O)";
			else if (in(mx, my, right - 18, y2, 18, 18)) tip = "Render the camera path...";
			else if (in(mx, my, right - 38, y2, 18, 18)) tip = ReplayController.pathMode() == 1 ? "Stop the path (P)" : "Play the path (Ctrl+click: from the start)";
			else if (in(mx, my, right - 54, y2 + 1, 14, 14)) tip = "Zoom in";
			else if (in(mx, my, right - 70, y2 + 1, 14, 14)) tip = "Zoom out";
			if (tip != null) tooltip(tip, mx, my + 14, w);
		}
	}

	static void tooltip(String s, float mx, float my, int w) {
		float tw = Render2D.widthF(s) * 0.75F;
		float tx = Math.max(4, Math.min(w - tw - 12, mx - tw / 2 - 4));
		Render2D.roundedRect(tx, my, tw + 8, 12, 4, 0xF0202430);
		Render2D.textScaled(s, tx + 4, my + 3, 0.75F, Theme.TEXT);
	}

	/**
	 * A square icon button. Icons: 0 play, 1 pause, 2 diamond, 3 hourglass, 4 camera (render),
	 * 5 path play, 6 zoom in (+), 7 zoom out (-).
	 */
	private static void iconButton(float bx, float by, float s, int mx, int my, List<ReplayScreen.Hot> hots, int icon, int color, Runnable r) {
		boolean hov = hots != null && in(mx, my, bx, by, s, s);
		Render2D.roundedRect(bx, by, s, s, 4, hov ? 0xFF2F3240 : 0xFF1C1E27);
		float cx = bx + s / 2, cy = by + s / 2, u = s / 18F;
		switch (icon) {
		case 0:
			Render2D.triangle(cx - 3.5F * u, cy - 5 * u, cx - 3.5F * u, cy + 5 * u, cx + 5 * u, cy, color);
			break;
		case 1:
			Render2D.rect(cx - 4 * u, cy - 4.5F * u, 3 * u, 9 * u, color);
			Render2D.rect(cx + 1 * u, cy - 4.5F * u, 3 * u, 9 * u, color);
			break;
		case 2:
			diamond(cx, cy, 5 * u, color);
			break;
		case 3:
			hourglass(cx, cy, 5 * u, color);
			break;
		case 4: // a film camera
			Render2D.roundedRect(cx - 6 * u, cy - 3 * u, 8 * u, 7 * u, 1.5F, color);
			Render2D.triangle(cx + 2 * u, cy + 0.5F * u, cx + 6 * u, cy - 3 * u, cx + 6 * u, cy + 4 * u, color);
			Render2D.circle(cx - 4 * u, cy - 4.5F * u, 1.8F * u, color);
			Render2D.circle(cx, cy - 4.5F * u, 1.8F * u, color);
			break;
		case 5: // play with a curve under it (a path)
			Render2D.triangle(cx - 3 * u, cy - 5 * u, cx - 3 * u, cy + 3 * u, cx + 4 * u, cy - 1 * u, color);
			Render2D.rect(cx - 6 * u, cy + 4.5F * u, 12 * u, 1.2F * u, GREEN);
			break;
		case 6:
			Render2D.rect(cx - 3.5F * u, cy - 0.75F, 7 * u, 1.5F, color);
			Render2D.rect(cx - 0.75F, cy - 3.5F * u, 1.5F, 7 * u, color);
			break;
		case 7:
			Render2D.rect(cx - 3.5F * u, cy - 0.75F, 7 * u, 1.5F, color);
			break;
		default:
		}
		if (hots != null) hots.add(new ReplayScreen.Hot(bx, by, s, s, r));
	}

	static void diamond(float cx, float cy, float r, int color) {
		Render2D.quad(cx, cy - r, cx - r, cy, cx, cy + r, cx + r, cy, color);
	}

	static void hourglass(float cx, float cy, float r, int color) {
		Render2D.triangle(cx - r * 0.8F, cy - r, cx + r * 0.8F, cy - r, cx, cy, color);
		Render2D.triangle(cx, cy, cx - r * 0.8F, cy + r, cx + r * 0.8F, cy + r, color);
	}

	// speed slider: 0.1x .. 8x on a log scale, 1x in the middle-ish
	static float speedAt(float f) {
		f = Math.max(0, Math.min(1, f));
		float s = (float) (ReplayController.MIN_SPEED * Math.pow(ReplayController.MAX_SPEED / ReplayController.MIN_SPEED, f));
		if (Math.abs(s - 1F) < 0.06F) s = 1F; // snaps to 1x
		return Math.round(s * 100F) / 100F;
	}

	static float speedPos(float s) {
		return (float) (Math.log(s / ReplayController.MIN_SPEED) / Math.log(ReplayController.MAX_SPEED / ReplayController.MIN_SPEED));
	}

	private static void speedSlider(int mx, int my, boolean live) {
		boolean hov = live && in(mx, my, spX - 2, spY - 4, spW + 4, 18);
		float f = speedPos(ReplayController.speed());
		Render2D.roundedRect(spX, spY + 4, spW, 3, 1.5F, 0xFF2A2D38);
		Render2D.roundedRect(spX, spY + 4, Math.max(3, spW * f), 3, 1.5F, Theme.accent());
		float one = spX + spW * speedPos(1F);
		Render2D.rect(one - 0.5F, spY + 2, 1, 7, 0x80FFFFFF);
		Render2D.circle(spX + spW * f, spY + 5.5F, hov ? 4F : 3.4F, 0xFFFFFFFF);
		String s = ReplayController.speedText(ReplayController.speed());
		Render2D.textScaled(s, spX + spW / 2 - Render2D.widthF(s) * 0.3F, spY - 3.5F, 0.6F, Theme.TEXT_DIM);
	}

	private static void replayTimeline(int mx, int my, boolean live) {
		int dur = Math.max(1, ReplayController.durationMs());
		Render2D.roundedRect(tlX, tlY, tlW, tlH, 4, 0xFF15171E);
		double now = GuiReplayOverlay.scrubbing() ? GuiReplayOverlay.scrubMs() : ReplayController.clockNow();
		float f = (float) Math.max(0, Math.min(1, now / dur));
		if (f > 0) Render2D.roundedRect(tlX, tlY, Math.max(4, tlW * f), tlH, 4, Render2D.alpha(Theme.accent(), 0.35F));
		// event markers
		Marker hovM = null;
		for (Marker m : ReplayController.markers) {
			float mxp = tlX + (float) (tlW * Math.min(1, m.ms / dur));
			boolean sel = m == ReplayController.selectedMarker;
			boolean hv = live && Math.abs(mx - mxp) <= 3 && in(mx, my, tlX, tlY, tlW, tlH);
			if (hv) hovM = m;
			Render2D.rect(mxp - 0.5F, tlY + 2, 1, tlH - 4, sel ? 0xFFFFFFFF : 0xC0F5C451);
			Render2D.triangle(mxp, tlY + 2, mxp + 5, tlY + 4.5F, mxp, tlY + 7, sel || hv ? 0xFFFFFFFF : YELLOW);
		}
		float cx = tlX + tlW * f;
		Render2D.rect(cx - 0.75F, tlY - 1, 1.5F, tlH + 2, 0xFFFFFFFF);
		String tm = ReplayController.time(now) + " / " + ReplayController.time(dur);
		Render2D.textScaled(tm, tlX + tlW - 4 - Render2D.widthF(tm) * 0.7F, tlY + tlH - 8, 0.7F, Theme.TEXT);
		if (live && in(mx, my, tlX, tlY, tlW, tlH)) {
			String ht = hovM != null ? hovM.label() + "  (right click: go)" : ReplayController.time(msAtReplay(mx));
			tooltip(ht, mx, tlY + tlH + 3, lastW);
		}
	}

	static double msAtReplay(float mx) {
		float f = Math.max(0, Math.min(1, (mx - tlX) / tlW));
		return f * ReplayController.durationMs();
	}

	static Marker markerAt(float mx, float my) {
		if (!in(mx, my, tlX, tlY, tlW, tlH)) return null;
		int dur = Math.max(1, ReplayController.durationMs());
		Marker best = null;
		float bd = 4;
		for (Marker m : ReplayController.markers) {
			float d = Math.abs(mx - (tlX + (float) (tlW * Math.min(1, m.ms / dur))));
			if (d < bd) {
				bd = d;
				best = m;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ keyframe timeline

	static void clampView() {
		double max = Replays.timelineLengthMs();
		kSpan = Math.max(2000, Math.min(max, kSpan));
		kStart = Math.max(0, Math.min(max - kSpan, kStart));
	}

	static void zoom(double factor) {
		double c = ReplayController.cursor;
		boolean cursorIn = c >= kStart && c <= kStart + kSpan;
		double anchor = cursorIn ? c : kStart + kSpan / 2;
		double rel = (anchor - kStart) / kSpan;
		kSpan *= factor;
		clampView();
		kStart = anchor - rel * kSpan;
		clampView();
	}

	static void scroll(int dir) {
		kStart += dir * kSpan * 0.1;
		clampView();
	}

	static double msAtKey(float mx) {
		return kStart + Math.max(0, Math.min(1, (mx - kX) / kW)) * kSpan;
	}

	static float keyX(double t) {
		return kX + (float) ((t - kStart) / kSpan * kW);
	}

	/** Lanes: position keyframes in the upper one, time keyframes in the lower one. */
	static float posLane() {
		return kY + 10;
	}

	static float timeLane() {
		return kY + 16;
	}

	/** The keyframe under the mouse, or null. */
	static Object keyAt(float mx, float my) {
		if (!in(mx, my, kX - 4, kY, kW + 8, kH)) return null;
		Object best = null;
		float bd = 5;
		boolean upper = my < kY + 13.5F;
		if (upper) {
			for (PathModel.Pos p : ReplayController.path.pos) {
				float d = Math.abs(mx - keyX(p.t));
				if (d < bd) {
					bd = d;
					best = p;
				}
			}
		} else {
			for (PathModel.Time t : ReplayController.path.time) {
				float d = Math.abs(mx - keyX(t.t));
				if (d < bd) {
					bd = d;
					best = t;
				}
			}
		}
		return best;
	}

	private static void keyframeTimeline(int mx, int my, boolean live) {
		clampView();
		// keeps the cursor in view while a path plays
		if (ReplayController.pathMode() != 0 && (ReplayController.cursor < kStart || ReplayController.cursor > kStart + kSpan)) {
			kStart = ReplayController.cursor - kSpan * 0.1;
			clampView();
		}
		Render2D.roundedRect(kX, kY, kW, kH, 4, 0xFF15171E);
		// ticks with labels
		double[] steps = { 100, 250, 500, 1000, 2000, 5000, 10000, 15000, 30000, 60000, 120000, 300000, 600000 };
		double step = steps[steps.length - 1];
		for (double s : steps) if (s / kSpan * kW >= 34) {
			step = s;
			break;
		}
		double first = Math.ceil(kStart / step) * step;
		for (double t = first; t <= kStart + kSpan + 0.5; t += step) {
			float tx = keyX(t);
			Render2D.rect(tx, kY + 1, 0.6F, 3, 0x60FFFFFF);
			String lb = step < 1000 ? ReplayController.timeTenths(t) : ReplayController.time(t);
			if (tx + Render2D.widthF(lb) * 0.5F < kX + kW - 2) Render2D.textScaled(lb, tx + 1.5F, kY + 1.2F, 0.5F, 0xFF7C8090);
		}
		Render2D.rect(kX + 2, kY + 13.5F, kW - 4, 0.5F, 0x30FFFFFF);
		PathModel path = ReplayController.path;
		// spectator spans (blue line between two spectator keyframes of the same entity)
		for (int i = 0; i + 1 < path.pos.size(); i++) {
			PathModel.Pos a = path.pos.get(i), b = path.pos.get(i + 1);
			if (a.entity >= 0 && a.entity == b.entity) {
				float ax = Math.max(kX, keyX(a.t)), bx = Math.min(kX + kW, keyX(b.t));
				if (bx > ax) Render2D.rect(ax, posLane() - 1, bx - ax, 2, BLUE);
			}
		}
		// end of the path
		float lx = keyX(path.length());
		if (path.length() > 0 && lx > kX && lx < kX + kW) Render2D.rect(lx, kY + 5, 0.6F, kH - 6, 0x50FFFFFF);
		Object hov = live ? keyAt(mx, my) : null;
		for (PathModel.Pos p : path.pos) {
			float px = keyX(p.t);
			if (px < kX - 4 || px > kX + kW + 4) continue;
			boolean sel = p == path.selected;
			if (sel || p == hov) diamond(px, posLane(), 4.2F, 0xFFFFFFFF);
			diamond(px, posLane(), 3.2F, p.entity >= 0 ? BLUE : GREEN);
		}
		for (PathModel.Time t : path.time) {
			float px = keyX(t.t);
			if (px < kX - 4 || px > kX + kW + 4) continue;
			boolean sel = t == path.selected;
			if (sel || t == hov) Render2D.roundedRect(px - 3.5F, timeLane() - 3.5F, 7, 7, 1.5F, 0xFFFFFFFF);
			hourglass(px, timeLane(), 2.8F, TIMEC);
		}
		// cursor
		float cx = keyX(ReplayController.cursor);
		if (cx >= kX - 1 && cx <= kX + kW + 1) {
			Render2D.rect(cx - 0.6F, kY, 1.2F, kH, RED);
			Render2D.triangle(cx - 3, kY, cx + 3, kY, cx, kY + 4, RED);
		}
		if (live && in(mx, my, kX, kY, kW, kH)) {
			String tip;
			if (hov instanceof PathModel.Pos) {
				PathModel.Pos p = (PathModel.Pos) hov;
				tip = (p.entity >= 0 ? "Spectator keyframe" : "Position keyframe") + " at " + ReplayController.timeTenths(p.t);
			} else if (hov instanceof PathModel.Time) {
				PathModel.Time t = (PathModel.Time) hov;
				tip = "Time keyframe at " + ReplayController.timeTenths(t.t) + " = replay " + ReplayController.timeTenths(t.ms);
			} else tip = ReplayController.timeTenths(msAtKey(mx)) + "  (wheel: scroll, Ctrl+wheel: zoom)";
			tooltip(tip, mx, kY + kH + 3, lastW);
		}
	}

	// ------------------------------------------------------------------ util

	static boolean in(float mx, float my, float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	static boolean ctrl() {
		return Keyboard.isKeyDown(KeyboardConstants.KEY_LCONTROL) || Keyboard.isKeyDown(KeyboardConstants.KEY_RCONTROL)
				|| Keyboard.isKeyDown(KeyboardConstants.KEY_LMETA) || Keyboard.isKeyDown(KeyboardConstants.KEY_RMETA);
	}

	static void click() {
		UiSound.click();
	}
}
