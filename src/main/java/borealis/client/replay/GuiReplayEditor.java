package borealis.client.replay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;

import borealis.client.ui.Notifications;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;

/**
 * The Replay Editor, like the Java Replay Mod's: put the cursor on the timeline (it snaps to
 * event markers), then Insert split, or Insert cut and End cut. Apply saves the result as
 * new replays and keeps the original.
 */
public class GuiReplayEditor extends ReplayScreen {

	private final GuiReplays list;
	private final JSONObject info;
	private final double id;
	private final List<Marker> markers;
	private final List<double[]> cuts = new ArrayList<double[]>();
	private final List<Double> splits = new ArrayList<Double>();
	/** Undo order: what was added last (a double[] cut or a Double split). */
	private final List<Object> history = new ArrayList<Object>();
	private double cursor, cutFrom = -1;
	private final double dur;
	private float barX, barY, barW;
	private boolean dragging, asked, applying;
	private String error;

	public GuiReplayEditor(GuiReplays list, JSONObject info) {
		this.list = list;
		this.info = info;
		this.id = info.optDouble("id");
		this.markers = Marker.read(info);
		this.dur = Math.max(1, info.optDouble("dur"));
	}

	@Override
	public void updateScreen() {
		if (!applying) return;
		if (!asked) {
			asked = true;
			PlatformRuntime.bcRmLoad(id);
			PlatformRuntime.bcRmThumbForget();
			PlatformRuntime.bcRmThumbLoad(id);
			return;
		}
		int ds = PlatformRuntime.bcRmLoadState(id), ts = PlatformRuntime.bcRmThumbState(id);
		if (ds == -1 || ds == 2) {
			error = "Couldn't read this replay";
			applying = false;
			return;
		}
		if (ds != 1 || ts == 0) return;
		byte[] data = PlatformRuntime.bcRmTake(id);
		byte[] thumb = ts == 1 ? PlatformRuntime.bcRmThumbTake(id) : null;
		applying = false;
		asked = false;
		if (data == null) {
			error = "Couldn't read this replay";
			return;
		}
		save(data, thumb);
	}

	private void save(byte[] data, byte[] thumb) {
		List<double[]> cs = sortedCuts();
		List<Double> ss = new ArrayList<Double>(splits);
		java.util.Collections.sort(ss);
		List<byte[]> parts = ReplayEdit.apply(data, cs, ss);
		String name = info.optString("name", "Replay");
		long base = System.currentTimeMillis();
		int saved = 0;
		for (int i = 0; i < parts.size(); i++) {
			byte[] p = parts.get(i);
			if (ReplayEdit.duration(p) <= 0) continue;
			double start = i == 0 ? 0 : ss.get(i - 1), end = i < ss.size() ? ss.get(i) : Double.MAX_VALUE;
			String n = parts.size() > 1 ? name + " (part " + (i + 1) + ")" : name + " (edited)";
			JSONObject m = ReplayEdit.meta(info, base + i, n, p, ReplayEdit.markers(markers, start, end, cs));
			PlatformRuntime.bcRmSaveNew(m.toString(), p, thumb);
			saved++;
		}
		Notifications.push("Replay Editor", "Saved " + saved + (saved == 1 ? " new replay" : " new replays") + " (the original is kept)", true);
		mc.displayGuiScreen(list);
	}

	private List<double[]> sortedCuts() {
		List<double[]> cs = new ArrayList<double[]>(cuts);
		java.util.Collections.sort(cs, (a, b) -> Double.compare(a[0], b[0]));
		return cs;
	}

	private double removed() {
		double r = 0;
		for (double[] c : cuts) r += c[1] - c[0];
		return r;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		Render2D.rect(0, 0, width, height, 0xCC0B0D12);
		float pw = Math.min(440, width - 16), ph = 176, px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		Render2D.text("Replay Editor", px + 12, py + 10, Theme.TEXT);
		String name = info.optString("name", "Replay");
		Render2D.textScaled(Render2D.trim(name, pw - 120, 0.75F), px + 96, py + 12, 0.75F, Theme.TEXT_DIM);

		// timeline
		barX = px + 14;
		barY = py + 40;
		barW = pw - 28;
		if (dragging) cursor = snap(mx);
		Render2D.roundedRect(barX, barY, barW, 16, 4, 0xFF15171E);
		for (double[] c : cuts) {
			float a = x(c[0]), b = x(c[1]);
			Render2D.rect(a, barY, Math.max(1, b - a), 16, 0xB0E5484D);
		}
		if (cutFrom >= 0) {
			float a = x(Math.min(cutFrom, cursor)), b = x(Math.max(cutFrom, cursor));
			Render2D.rect(a, barY, Math.max(1, b - a), 16, 0x60E5484D);
		}
		for (Marker m : markers) {
			float mxp = x(m.ms);
			Render2D.rect(mxp - 0.5F, barY + 2, 1, 12, 0xC0F5C451);
			Render2D.triangle(mxp, barY + 2, mxp + 5, barY + 4.5F, mxp, barY + 7, 0xFFF5C451);
		}
		for (double s : splits) Render2D.rect(x(s) - 1, barY - 3, 2, 22, 0xFFFFFFFF);
		float cx = x(cursor);
		Render2D.rect(cx - 0.75F, barY - 2, 1.5F, 20, Theme.accent());
		Render2D.triangle(cx - 3.5F, barY - 4, cx + 3.5F, barY - 4, cx, barY + 1, Theme.accent());
		Render2D.textScaled(ReplayController.timeTenths(cursor) + " / " + ReplayController.time(dur), barX, barY + 20, 0.72F, Theme.TEXT);
		if (inside(mx, my, barX, barY - 4, barW, 24) && !dragging) {
			String t = ReplayController.timeTenths(snap(mx));
			Render2D.textScaled(t, mx - Render2D.widthF(t) * 0.3F, barY - 11, 0.6F, Theme.TEXT_DIM);
		}

		// what happens on Apply
		int parts = splits.size() + 1;
		double after = dur - removed();
		String sum = (cuts.isEmpty() ? "" : cuts.size() + (cuts.size() == 1 ? " cut" : " cuts") + " (" + ReplayController.time(removed()) + " out)  -  ")
				+ parts + (parts == 1 ? " replay" : " replays") + " of " + ReplayController.time(after) + " in all";
		Render2D.textScaled(sum, px + pw - 14 - Render2D.widthF(sum) * 0.72F, barY + 20, 0.72F, Theme.TEXT_DIM);

		float by = py + 84, bw = (pw - 28 - 8) / 3;
		button("Insert split", px + 14, by, bw, 18, false, cutFrom < 0, mx, my, this::split);
		button(cutFrom < 0 ? "Insert cut" : "End cut", px + 18 + bw, by, bw, 18, cutFrom >= 0, true, mx, my, this::cut);
		button("Undo", px + 22 + bw * 2, by, bw, 18, false, !history.isEmpty() || cutFrom >= 0, mx, my, this::undo);
		String help = cutFrom >= 0 ? "Move the cursor to where the cut ends, then End cut." :
				"Click the timeline (it snaps to markers). Cuts keep the world right after them.";
		Render2D.textScaled(help, px + 14, by + 24, 0.65F, Theme.TEXT_DIM);
		if (error != null) Render2D.textScaled(error, px + 14, by + 36, 0.7F, 0xFFE5484D);
		float ay = py + ph - 26;
		button("Cancel", px + pw - 150, ay, 64, 18, false, true, mx, my, () -> mc.displayGuiScreen(list));
		button(applying ? "Saving..." : "Apply", px + pw - 80, ay, 66, 18, true, !applying && cutFrom < 0 && (!cuts.isEmpty() || !splits.isEmpty()), mx, my,
				() -> {
					error = null;
					applying = true;
				});
	}

	private float x(double ms) {
		return barX + (float) (barW * Math.max(0, Math.min(1, ms / dur)));
	}

	/** The time under the mouse, snapped to a marker within 4 px. */
	private double snap(int mx) {
		double t = Math.max(0, Math.min(1, (mx - barX) / barW)) * dur;
		for (Marker m : markers) if (Math.abs(x(m.ms) - mx) <= 4) return m.ms;
		return Math.round(t / 100.0) * 100.0;
	}

	private void split() {
		if (cursor <= 0 || cursor >= dur) {
			error = "Put the cursor inside the replay first";
			return;
		}
		for (double s : splits) if (Math.abs(s - cursor) < 1) return;
		Double s = cursor;
		splits.add(s);
		history.add(s);
		error = null;
	}

	private void cut() {
		if (cutFrom < 0) {
			cutFrom = cursor;
			return;
		}
		double a = Math.min(cutFrom, cursor), b = Math.max(cutFrom, cursor);
		cutFrom = -1;
		if (b - a < 100) {
			error = "That cut is too short";
			return;
		}
		for (double[] c : cuts) if (a < c[1] && b > c[0]) {
			error = "Cuts can't overlap";
			return;
		}
		double[] c = { a, b };
		cuts.add(c);
		history.add(c);
		error = null;
	}

	private void undo() {
		if (cutFrom >= 0) {
			cutFrom = -1;
			return;
		}
		if (history.isEmpty()) return;
		Object o = history.remove(history.size() - 1);
		if (o instanceof double[]) cuts.remove(o);
		else splits.remove(o);
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (button == 0 && inside(mx, my, barX - 3, barY - 4, barW + 6, 24)) {
			dragging = true;
			cursor = snap(mx);
			return;
		}
		super.mouseClicked(mx, my, button);
	}

	@Override
	protected void mouseReleased(int mx, int my, int state) {
		dragging = false;
		super.mouseReleased(mx, my, state);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE) mc.displayGuiScreen(list);
		else if (key == KeyboardConstants.KEY_LEFT) cursor = Math.max(0, cursor - 1000);
		else if (key == KeyboardConstants.KEY_RIGHT) cursor = Math.min(dur, cursor + 1000);
	}
}
