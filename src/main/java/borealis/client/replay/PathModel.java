package borealis.client.replay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A camera path, like the Java Replay Mod's: position keyframes (where the camera is and how
 * it looks, or "watch this entity" for spectator keyframes) and time keyframes (which moment
 * of the replay is showing), both placed on a timeline in real seconds. Undo / redo keep the
 * last 50 changes.
 */
public final class PathModel {

	/** A position keyframe (entity >= 0: a spectator keyframe watching that entity). */
	public static final class Pos {
		public double t, x, y, z, yaw, pitch, roll;
		public int entity = -1;
		/** -1: the path's interpolator; otherwise this segment's own (from this keyframe to the next). */
		public int interp = -1;

		Pos copy() {
			Pos p = new Pos();
			p.t = t;
			p.x = x;
			p.y = y;
			p.z = z;
			p.yaw = yaw;
			p.pitch = pitch;
			p.roll = roll;
			p.entity = entity;
			p.interp = interp;
			return p;
		}
	}

	/** A time keyframe: at timeline position t the replay shows moment ms. */
	public static final class Time {
		public double t, ms;
	}

	public final List<Pos> pos = new ArrayList<Pos>();
	public final List<Time> time = new ArrayList<Time>();
	/** The selected keyframe (a Pos or a Time), or null. */
	public Object selected;

	private final LinkedList<String> undo = new LinkedList<String>(), redo = new LinkedList<String>();

	/** Call before a change (so it can be undone). */
	public void snapshot() {
		undo.push(toJson().toString());
		while (undo.size() > 50) undo.removeLast();
		redo.clear();
	}

	public boolean undo() {
		if (undo.isEmpty()) return false;
		redo.push(toJson().toString());
		load(new JSONObject(undo.pop()));
		return true;
	}

	public boolean redo() {
		if (redo.isEmpty()) return false;
		undo.push(toJson().toString());
		load(new JSONObject(redo.pop()));
		return true;
	}

	public void clearHistory() {
		undo.clear();
		redo.clear();
	}

	public boolean isEmpty() {
		return pos.isEmpty() && time.isEmpty();
	}

	public void clear() {
		pos.clear();
		time.clear();
		selected = null;
	}

	public void sort() {
		Collections.sort(pos, (a, b) -> Double.compare(a.t, b.t));
		Collections.sort(time, (a, b) -> Double.compare(a.t, b.t));
	}

	/** Where the last keyframe is on the timeline. */
	public double length() {
		double l = 0;
		for (Pos p : pos) l = Math.max(l, p.t);
		for (Time t : time) l = Math.max(l, t.t);
		return l;
	}

	/** Adds (or replaces, at the same spot) a position keyframe. */
	public Pos putPos(double t, double x, double y, double z, double yaw, double pitch, double roll, int entity) {
		for (int i = pos.size() - 1; i >= 0; i--) if (Math.abs(pos.get(i).t - t) < 1) pos.remove(i);
		Pos p = new Pos();
		p.t = t;
		p.x = x;
		p.y = y;
		p.z = z;
		p.yaw = yaw;
		p.pitch = pitch;
		p.roll = roll;
		p.entity = entity;
		pos.add(p);
		sort();
		selected = p;
		return p;
	}

	public Time putTime(double t, double ms) {
		for (int i = time.size() - 1; i >= 0; i--) if (Math.abs(time.get(i).t - t) < 1) time.remove(i);
		Time k = new Time();
		k.t = t;
		k.ms = ms;
		time.add(k);
		sort();
		selected = k;
		return k;
	}

	public void remove(Object k) {
		pos.remove(k);
		time.remove(k);
		if (selected == k) selected = null;
	}

	/** A reason the path can't play, or null. */
	public String problem() {
		for (int i = 1; i < time.size(); i++) {
			if (time.get(i).ms < time.get(i - 1).ms - 0.5) return "Going backwards in time is not supported";
		}
		return null;
	}

	// ------------------------------------------------------------------ evaluation

	/**
	 * The camera {x, y, z, yaw, pitch, roll} at timeline position {@code t}, or null without
	 * position keyframes. Yaw turns the short way round.
	 */
	public double[] camAt(double t, int defInterp) {
		int n = pos.size();
		if (n == 0) return null;
		if (n == 1 || t <= pos.get(0).t) return vec(pos.get(0), pos.get(0).yaw);
		double[] ts = new double[n];
		double[][] ch = new double[6][n];
		double yaw = pos.get(0).yaw;
		for (int i = 0; i < n; i++) {
			Pos p = pos.get(i);
			ts[i] = p.t;
			if (i > 0) {
				double d = p.yaw - pos.get(i - 1).yaw;
				d = ((d % 360) + 540) % 360 - 180;
				yaw += d;
			}
			ch[0][i] = p.x;
			ch[1][i] = p.y;
			ch[2][i] = p.z;
			ch[3][i] = yaw;
			ch[4][i] = p.pitch;
			ch[5][i] = p.roll;
		}
		if (t >= ts[n - 1]) return new double[] { ch[0][n - 1], ch[1][n - 1], ch[2][n - 1], ch[3][n - 1], ch[4][n - 1], ch[5][n - 1] };
		int seg = Interpolators.segment(ts, t);
		int kind = pos.get(seg).interp >= 0 ? pos.get(seg).interp : defInterp;
		double[] out = new double[6];
		for (int c = 0; c < 6; c++) {
			double[] sp = kind == Interpolators.CUBIC ? Interpolators.spline(ts, ch[c]) : null;
			out[c] = Interpolators.eval(kind, ts, ch[c], sp, seg, t);
		}
		out[4] = Math.max(-90, Math.min(90, out[4]));
		return out;
	}

	private static double[] vec(Pos p, double yaw) {
		return new double[] { p.x, p.y, p.z, yaw, p.pitch, p.roll };
	}

	/** The entity watched at {@code t} (between two spectator keyframes of the same entity), or -1. */
	public int spectatorAt(double t) {
		for (int i = 0; i + 1 < pos.size(); i++) {
			Pos a = pos.get(i), b = pos.get(i + 1);
			if (t >= a.t && t <= b.t && a.entity >= 0 && a.entity == b.entity) return a.entity;
		}
		return -1;
	}

	/** Has enough time keyframes to drive the replay's clock. */
	public boolean drivesTime() {
		return time.size() >= 2;
	}

	/** The replay moment at timeline position {@code t} (straight between time keyframes, so it never goes back). */
	public double timeAt(double t) {
		int n = time.size();
		if (n == 0) return 0;
		if (t <= time.get(0).t) return time.get(0).ms;
		if (t >= time.get(n - 1).t) return time.get(n - 1).ms;
		int i = 0;
		while (i < n - 2 && t >= time.get(i + 1).t) i++;
		Time a = time.get(i), b = time.get(i + 1);
		double h = b.t - a.t;
		return h <= 0 ? b.ms : a.ms + (b.ms - a.ms) * (t - a.t) / h;
	}

	// ------------------------------------------------------------------ saving

	public JSONObject toJson() {
		JSONObject o = new JSONObject();
		JSONArray p = new JSONArray(), tm = new JSONArray();
		for (Pos k : pos) {
			JSONArray a = new JSONArray();
			a.put(k.t).put(k.x).put(k.y).put(k.z).put(k.yaw).put(k.pitch).put(k.roll).put(k.entity).put(k.interp);
			p.put(a);
		}
		for (Time k : time) tm.put(new JSONArray().put(k.t).put(k.ms));
		o.put("p", p);
		o.put("t", tm);
		return o;
	}

	public void load(JSONObject o) {
		clear();
		if (o == null) return;
		JSONArray p = o.optJSONArray("p"), tm = o.optJSONArray("t");
		if (p != null) for (int i = 0; i < p.length(); i++) {
			JSONArray a = p.optJSONArray(i);
			if (a == null || a.length() < 6) continue;
			Pos k = new Pos();
			k.t = a.optDouble(0);
			k.x = a.optDouble(1);
			k.y = a.optDouble(2);
			k.z = a.optDouble(3);
			k.yaw = a.optDouble(4);
			k.pitch = a.optDouble(5);
			k.roll = a.optDouble(6, 0);
			k.entity = a.optInt(7, -1);
			k.interp = a.optInt(8, -1);
			pos.add(k);
		}
		if (tm != null) for (int i = 0; i < tm.length(); i++) {
			JSONArray a = tm.optJSONArray(i);
			if (a == null || a.length() < 2) continue;
			Time k = new Time();
			k.t = a.optDouble(0);
			k.ms = a.optDouble(1);
			time.add(k);
		}
		sort();
	}
}
