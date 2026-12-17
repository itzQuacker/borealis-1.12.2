package borealis.client.replay;

import java.io.IOException;

import borealis.client.ui.Render2D;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.Mouse;

/**
 * Mouse mode (T while watching): the cursor is free to click the overlay's buttons, scrub the
 * replay's timeline, and select, drag, edit and jump to keyframes and markers. The replay
 * keys still work; T or Esc goes back to flying.
 */
public class GuiReplayOverlay extends ReplayScreen {

	private static final int NONE = 0, SCRUB = 1, CURSOR = 2, KEY = 3, SPEED = 4;
	private static int drag = NONE;
	private static double scrubMs;
	private Object dragKey;
	private double dragOff;
	private boolean dragMoved;
	private int pressX;
	private long lastClick;
	private Object lastClickObj;

	static boolean scrubbing() {
		return drag == SCRUB;
	}

	static double scrubMs() {
		return scrubMs;
	}

	@Override
	public void initGui() {
		drag = NONE;
	}

	@Override
	public void onGuiClosed() {
		drag = NONE;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		if (!ReplayController.active()) {
			mc.displayGuiScreen(null);
			return;
		}
		if (ReplayController.jumping) {
			ReplayOverlay.jumpBox(width, height);
			return;
		}
		if (ReplayController.pathMode() == 2) return;
		updateDrag(mx, my);
		ReplayOverlay.draw(width, height, mx, my, hots);
		ReplayOverlay.extras(width, height, true);
	}

	private void updateDrag(int mx, int my) {
		switch (drag) {
		case SCRUB:
			scrubMs = ReplayOverlay.msAtReplay(mx);
			break;
		case CURSOR:
			ReplayController.cursor = ReplayOverlay.msAtKey(mx);
			edgeScroll(mx);
			break;
		case SPEED:
			ReplayController.setSpeed(ReplayOverlay.speedAt((mx - ReplayOverlay.spX) / ReplayOverlay.spW));
			break;
		case KEY:
			if (!dragMoved && Math.abs(mx - pressX) < 2) break;
			if (!dragMoved) {
				ReplayController.path.snapshot();
				dragMoved = true;
			}
			double t = Math.max(0, Math.round(ReplayOverlay.msAtKey(mx) - dragOff));
			if (dragKey instanceof PathModel.Pos) ((PathModel.Pos) dragKey).t = t;
			else if (dragKey instanceof PathModel.Time) ((PathModel.Time) dragKey).t = t;
			ReplayController.cursor = t;
			edgeScroll(mx);
			break;
		default:
		}
	}

	private static void edgeScroll(int mx) {
		if (mx < ReplayOverlay.kX) ReplayOverlay.scroll(-1);
		else if (mx > ReplayOverlay.kX + ReplayOverlay.kW) ReplayOverlay.scroll(1);
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (ReplayController.jumping || ReplayController.pathMode() == 2) return;
		boolean dbl = false;
		long now = System.currentTimeMillis();
		if (button == 0) {
			for (Hot h : hots) if (inside(mx, my, h.x, h.y, h.w, h.h)) {
				super.mouseClicked(mx, my, button);
				return;
			}
		}
		// event markers on the replay timeline
		Marker m = ReplayOverlay.markerAt(mx, my);
		if (m != null) {
			dbl = button == 0 && m == lastClickObj && now - lastClick < 350;
			lastClick = now;
			lastClickObj = m;
			ReplayController.selectedMarker = m;
			ReplayController.path.selected = null;
			if (button == 1) ReplayController.seek(m.ms);
			else if (dbl) renameMarker(m);
			ReplayOverlay.click();
			return;
		}
		if (button == 0 && inside(mx, my, ReplayOverlay.tlX, ReplayOverlay.tlY, ReplayOverlay.tlW, ReplayOverlay.tlH)) {
			drag = SCRUB;
			scrubMs = ReplayOverlay.msAtReplay(mx);
			return;
		}
		if (button == 0 && inside(mx, my, ReplayOverlay.spX - 3, ReplayOverlay.spY - 5, ReplayOverlay.spW + 6, 18)) {
			drag = SPEED;
			return;
		}
		// keyframes
		if (inside(mx, my, ReplayOverlay.kX - 4, ReplayOverlay.kY, ReplayOverlay.kW + 8, ReplayOverlay.kH)) {
			Object k = ReplayOverlay.keyAt(mx, my);
			if (k != null) {
				dbl = button == 0 && k == lastClickObj && now - lastClick < 350;
				lastClick = now;
				lastClickObj = k;
				ReplayController.path.selected = k;
				ReplayController.selectedMarker = null;
				if (button == 1) {
					ReplayController.goTo(k);
					ReplayOverlay.click();
				} else if (dbl) {
					drag = NONE;
					mc.displayGuiScreen(new GuiKeyframeEdit(this, k));
				} else {
					drag = KEY;
					dragKey = k;
					dragMoved = false;
					pressX = mx;
					double kt = k instanceof PathModel.Pos ? ((PathModel.Pos) k).t : ((PathModel.Time) k).t;
					dragOff = ReplayOverlay.msAtKey(mx) - kt;
					ReplayController.cursor = kt;
				}
				return;
			}
			if (button == 0) {
				ReplayController.path.selected = null;
				ReplayController.selectedMarker = null;
				drag = CURSOR;
				ReplayController.cursor = ReplayOverlay.msAtKey(mx);
			}
		}
	}

	private void renameMarker(final Marker m) {
		mc.displayGuiScreen(new GuiTextPrompt(this, "Marker name", m.name, s -> {
			m.name = s.trim();
			ReplayController.markDirty();
		}));
	}

	@Override
	protected void mouseReleased(int mx, int my, int state) {
		int d = drag;
		drag = NONE;
		if (d == SCRUB) ReplayController.seek(ReplayOverlay.msAtReplay(mx));
		else if (d == KEY && dragMoved) {
			ReplayController.path.sort();
			ReplayController.markDirty();
		}
		super.mouseReleased(mx, my, state);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0) return;
		int mx = Mouse.getEventX() * width / mc.displayWidth;
		int my = height - Mouse.getEventY() * height / mc.displayHeight - 1;
		if (inside(mx, my, ReplayOverlay.kX, ReplayOverlay.kY, ReplayOverlay.kW, ReplayOverlay.kH)) {
			if (ReplayOverlay.ctrl()) ReplayOverlay.zoom(wheel > 0 ? 0.5 : 2);
			else ReplayOverlay.scroll(wheel > 0 ? -1 : 1);
		} else if (inside(mx, my, ReplayOverlay.spX - 3, ReplayOverlay.spY - 5, ReplayOverlay.spW + 6, 18)) {
			ReplayController.faster(wheel > 0 ? 1 : -1);
		} else ReplayController.onScroll(wheel);
	}

	@Override
	protected void keyTyped(char ch, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE || key == mc.gameSettings.keyBindChat.getKeyCode()) {
			mc.displayGuiScreen(null);
			return;
		}
		if (key == KeyboardConstants.KEY_EQUALS || key == KeyboardConstants.KEY_ADD) {
			ReplayOverlay.zoom(0.5);
			return;
		}
		if (key == KeyboardConstants.KEY_MINUS || key == KeyboardConstants.KEY_SUBTRACT) {
			ReplayOverlay.zoom(2);
			return;
		}
		ReplayController.onKey(key);
	}

	/** J / L roll while the mouse is free too. */
	@Override
	public void updateScreen() {
		if (ReplayController.pathMode() == 0 && !ReplayController.jumping) {
			float rs = ReplayOverlay.ctrl() ? 0.4F : 2F;
			if (Keyboard.isKeyDown(KeyboardConstants.KEY_L)) ReplayController.roll += rs;
			if (Keyboard.isKeyDown(KeyboardConstants.KEY_J)) ReplayController.roll -= rs;
		}
	}
}
