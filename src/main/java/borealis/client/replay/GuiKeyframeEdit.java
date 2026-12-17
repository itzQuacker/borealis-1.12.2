package borealis.client.replay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import borealis.client.ui.Render2D;
import borealis.client.ui.TextField;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.HString;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.minecraft.client.gui.GuiScreen;

/**
 * Edits one keyframe (double click it on the keyframe timeline): where it is on the timeline,
 * and the camera's position, look and roll and the way to the next keyframe (position
 * keyframes) or the moment of the replay (time keyframes).
 */
public class GuiKeyframeEdit extends ReplayScreen {

	private final GuiScreen parent;
	private final Object key;
	private final List<TextField> fields = new ArrayList<TextField>();
	private TextField at, x, y, z, yaw, pitch, roll, ms;
	private int interp;
	private String error;

	public GuiKeyframeEdit(GuiScreen parent, Object key) {
		this.parent = parent;
		this.key = key;
		if (key instanceof PathModel.Pos) {
			PathModel.Pos p = (PathModel.Pos) key;
			at = field("Timeline position", ReplayController.timeTenths(p.t));
			if (p.entity < 0) {
				x = field("X", num(p.x));
				y = field("Y", num(p.y));
				z = field("Z", num(p.z));
				yaw = field("Yaw", num(p.yaw));
				pitch = field("Pitch", num(p.pitch));
				roll = field("Roll", num(p.roll));
			}
			interp = p.interp;
		} else {
			PathModel.Time t = (PathModel.Time) key;
			at = field("Timeline position", ReplayController.timeTenths(t.t));
			ms = field("Replay time", ReplayController.timeTenths(t.ms));
		}
		fields.get(0).focused = true;
	}

	private TextField field(String label, String text) {
		TextField f = new TextField(label, text, false);
		f.maxLength = 16;
		fields.add(f);
		return f;
	}

	private static String num(double v) {
		return HString.format("%.2f", v);
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		Render2D.rect(0, 0, width, height, 0x88000000);
		boolean pos = key instanceof PathModel.Pos;
		boolean full = x != null;
		float pw = Math.min(300, width - 20), ph = full ? 186 : pos ? 120 : 110, px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		String title = !pos ? "Time keyframe" : full ? "Position keyframe" : "Spectator keyframe";
		Render2D.text(title, px + 12, py + 10, Theme.TEXT);
		float fy = py + 34, cw = (pw - 36) / 3;
		if (full) {
			at.setBounds(px + 12, fy, cw);
			fy += 28;
			x.setBounds(px + 12, fy, cw);
			y.setBounds(px + 18 + cw, fy, cw);
			z.setBounds(px + 24 + cw * 2, fy, cw);
			fy += 28;
			yaw.setBounds(px + 12, fy, cw);
			pitch.setBounds(px + 18 + cw, fy, cw);
			roll.setBounds(px + 24 + cw * 2, fy, cw);
			fy += 26;
		} else if (pos) {
			at.setBounds(px + 12, fy, pw - 24);
			fy += 26;
		} else {
			at.setBounds(px + 12, fy, (pw - 30) / 2);
			ms.setBounds(px + 18 + (pw - 30) / 2, fy, (pw - 30) / 2);
			fy += 26;
		}
		for (TextField f : fields) f.draw(mx, my);
		if (pos) {
			Render2D.textScaled("To the next keyframe", px + 12, fy + 4, 0.75F, Theme.TEXT_DIM);
			String[] names = { "Default", Interpolators.NAMES[0], Interpolators.NAMES[1], Interpolators.NAMES[2] };
			float bx = px + pw - 12 - 4 * 52 + 4;
			for (int i = 0; i < 4; i++) {
				final int v = i - 1;
				pill(names[i], interp == v, bx + i * 52, fy, 48, mx, my, () -> interp = v);
			}
		}
		if (error != null) Render2D.textScaled(error, px + 12, py + ph - 38, 0.7F, 0xFFE5484D);
		float by = py + ph - 26;
		button("Remove", px + 12, by, 60, 18, false, true, mx, my, () -> {
			ReplayController.path.snapshot();
			ReplayController.path.remove(key);
			ReplayController.markDirty();
			mc.displayGuiScreen(parent);
		});
		button("Cancel", px + pw - 136, by, 60, 18, false, true, mx, my, () -> mc.displayGuiScreen(parent));
		button("Save", px + pw - 72, by, 60, 18, true, true, mx, my, this::save);
	}

	/** "m:ss.t", "ss.t" or plain seconds to ms; NaN if it can't be read. */
	static double parseTime(String s) {
		s = s.trim();
		try {
			int c = s.lastIndexOf(':');
			if (c < 0) return Double.parseDouble(s) * 1000.0;
			double sec = Double.parseDouble(s.substring(c + 1));
			double min = Double.parseDouble(s.substring(0, c));
			return (min * 60 + sec) * 1000.0;
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	private static double parse(TextField f) {
		try {
			return Double.parseDouble(f.text.trim());
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	private void save() {
		double t = parseTime(at.text);
		if (Double.isNaN(t) || t < 0) {
			error = "Timeline position: use m:ss.t (like 0:12.5)";
			return;
		}
		if (key instanceof PathModel.Pos) {
			PathModel.Pos p = (PathModel.Pos) key;
			double[] v = new double[6];
			if (x != null) {
				TextField[] fs = { x, y, z, yaw, pitch, roll };
				for (int i = 0; i < 6; i++) {
					v[i] = parse(fs[i]);
					if (Double.isNaN(v[i])) {
						error = fs[i].label + " isn't a number";
						return;
					}
				}
			}
			ReplayController.path.snapshot();
			p.t = Math.round(t);
			if (x != null) {
				p.x = v[0];
				p.y = v[1];
				p.z = v[2];
				p.yaw = v[3];
				p.pitch = Math.max(-90, Math.min(90, v[4]));
				p.roll = v[5];
			}
			p.interp = interp;
		} else {
			double m = parseTime(ms.text);
			if (Double.isNaN(m) || m < 0) {
				error = "Replay time: use m:ss.t (like 1:05.0)";
				return;
			}
			ReplayController.path.snapshot();
			PathModel.Time k = (PathModel.Time) key;
			k.t = Math.round(t);
			k.ms = Math.min(ReplayController.durationMs(), Math.round(m));
		}
		ReplayController.path.sort();
		ReplayController.markDirty();
		String p = ReplayController.path.problem();
		if (p != null) ReplayController.toast(p);
		mc.displayGuiScreen(parent);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE) {
			mc.displayGuiScreen(parent);
			return;
		}
		if (key == KeyboardConstants.KEY_RETURN || key == KeyboardConstants.KEY_NUMPADENTER) {
			save();
			return;
		}
		if (key == KeyboardConstants.KEY_TAB) {
			int i = 0;
			for (int j = 0; j < fields.size(); j++) if (fields.get(j).focused) i = j;
			for (TextField f : fields) f.focused = false;
			fields.get((i + 1) % fields.size()).focused = true;
			return;
		}
		for (TextField f : fields) if (f.keyTyped(c, key)) {
			error = null;
			return;
		}
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		for (TextField f : fields) {
			if (f.inside(mx, my)) {
				for (TextField g : fields) g.focused = false;
				f.focused = true;
				return;
			}
		}
		super.mouseClicked(mx, my, button);
	}
}
