package borealis.client.replay;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.SPacketAnimation;
import net.minecraft.network.play.server.SPacketBlockBreakAnim;
import net.minecraft.network.play.server.SPacketChat;
import net.minecraft.network.play.server.SPacketCollectItem;
import net.minecraft.network.play.server.SPacketCustomSound;
import net.minecraft.network.play.server.SPacketEffect;
import net.minecraft.network.play.server.SPacketEntityStatus;
import net.minecraft.network.play.server.SPacketParticles;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.network.play.server.SPacketTitle;

/**
 * Cuts and splits a recorded replay, like the Java Replay Mod's editor. Everything that
 * changes the world (chunks, blocks, entities, their moves) is kept even inside a cut part,
 * squeezed to the moment the cut starts, so the world after it is right; passing effects
 * (sounds, particles, chat, swings, titles) inside it are dropped. Skins are always kept.
 */
public final class ReplayEdit {

	/** One record of the stream: type, time, and where its bytes are. */
	static final class Rec {
		int type, time, off, len;
	}

	private ReplayEdit() {
	}

	static List<Rec> parse(byte[] d) {
		List<Rec> out = new ArrayList<Rec>();
		int p = 0;
		while (p + 6 <= d.length) {
			Rec r = new Rec();
			r.type = d[p];
			r.time = ((d[p + 1] & 0xFF) << 24) | ((d[p + 2] & 0xFF) << 16) | ((d[p + 3] & 0xFF) << 8) | (d[p + 4] & 0xFF);
			p += 5;
			int l = 0, shift = 0;
			while (p < d.length) {
				int b = d[p++] & 0xFF;
				l |= (b & 0x7F) << shift;
				shift += 7;
				if ((b & 0x80) == 0) break;
			}
			if (l < 0 || p + l > d.length) break;
			r.off = p;
			r.len = l;
			out.add(r);
			p += l;
		}
		return out;
	}

	private static boolean[] effectIds;

	/** Packet ids of passing effects (worked out once from the protocol). */
	private static boolean[] effects() {
		if (effectIds != null) return effectIds;
		boolean[] e = new boolean[256];
		for (int id = 0; id < 256; id++) {
			Packet p;
			try {
				p = EnumConnectionState.PLAY.getPacket(EnumPacketDirection.CLIENTBOUND, id);
			} catch (Throwable t) {
				p = null;
			}
			e[id] = p instanceof SPacketSoundEffect || p instanceof SPacketCustomSound || p instanceof SPacketParticles
					|| p instanceof SPacketEffect || p instanceof SPacketChat || p instanceof SPacketAnimation || p instanceof SPacketTitle
					|| p instanceof SPacketBlockBreakAnim || p instanceof SPacketCollectItem || p instanceof SPacketEntityStatus;
		}
		return effectIds = e;
	}

	private static boolean isEffect(byte[] d, Rec r) {
		if (r.type != ReplayRecorder.T_PACKET || r.len == 0) return false;
		int id = 0, shift = 0, p = r.off;
		while (p < r.off + r.len) {
			int b = d[p++] & 0xFF;
			id |= (b & 0x7F) << shift;
			shift += 7;
			if ((b & 0x80) == 0) break;
		}
		return id >= 0 && id < 256 && effects()[id];
	}

	private static void write(ByteArrayOutputStream o, byte[] d, Rec r, int time) {
		o.write(r.type);
		o.write(time >>> 24);
		o.write(time >>> 16);
		o.write(time >>> 8);
		o.write(time);
		int l = r.len;
		while ((l & ~0x7F) != 0) {
			o.write((l & 0x7F) | 0x80);
			l >>>= 7;
		}
		o.write(l);
		o.write(d, r.off, r.len);
	}

	/**
	 * Applies the cuts (sorted [from, to) pairs in ms) and splits at the given moments (on the
	 * original replay's time). Returns one stream per part.
	 */
	public static List<byte[]> apply(byte[] d, List<double[]> cuts, List<Double> splits) {
		List<Rec> recs = parse(d);
		List<byte[]> parts = new ArrayList<byte[]>();
		List<Double> ss = new ArrayList<Double>(splits);
		java.util.Collections.sort(ss);
		int part = 0;
		ByteArrayOutputStream o = new ByteArrayOutputStream(d.length / Math.max(1, ss.size() + 1) + 1024);
		double partStart = 0; // original time the current part starts at
		List<Rec> before = new ArrayList<Rec>(); // state so far (for the next part's start)
		for (Rec r : recs) {
			while (part < ss.size() && r.time >= ss.get(part)) {
				parts.add(o.toByteArray());
				o = new ByteArrayOutputStream(d.length / Math.max(1, ss.size() + 1) + 1024);
				partStart = ss.get(part);
				part++;
				// the new part starts with the world as it was (state only, at 0:00)
				for (Rec b : before) write(o, d, b, 0);
			}
			boolean effect = isEffect(d, r);
			double t = r.time;
			double inCut = -1;
			for (double[] c : cuts) if (t >= c[0] && t < c[1]) inCut = c[0];
			if (inCut >= 0) {
				if (!effect) {
					double nt = Math.max(partStart, inCut);
					write(o, d, r, (int) Math.round(newTime(nt, partStart, cuts)));
					before.add(r);
				}
				continue;
			}
			write(o, d, r, (int) Math.round(newTime(t, partStart, cuts)));
			if (!effect || r.type != ReplayRecorder.T_PACKET) before.add(r);
		}
		parts.add(o.toByteArray());
		return parts;
	}

	/** Where original time {@code t} ends up in a part that starts at {@code start}, with the cuts taken out. */
	static double newTime(double t, double start, List<double[]> cuts) {
		double removed = 0;
		for (double[] c : cuts) {
			double a = Math.max(c[0], start), b = Math.min(c[1], t);
			if (b > a) removed += b - a;
		}
		return Math.max(0, t - start - removed);
	}

	/** The markers of a part, moved like the stream. */
	public static JSONArray markers(List<Marker> all, double start, double end, List<double[]> cuts) {
		List<Marker> out = new ArrayList<Marker>();
		for (Marker m : all) {
			if (m.ms < start || m.ms >= end) continue;
			boolean cut = false;
			for (double[] c : cuts) if (m.ms >= c[0] && m.ms < c[1]) cut = true;
			if (!cut) out.add(new Marker(newTime(m.ms, start, cuts), m.name));
		}
		return Marker.write(out);
	}

	/** Length in ms of a stream (time of its last record). */
	public static int duration(byte[] d) {
		List<Rec> r = parse(d);
		return r.isEmpty() ? 0 : r.get(r.size() - 1).time;
	}

	/** New info for an edited part. */
	public static JSONObject meta(JSONObject old, long id, String name, byte[] data, JSONArray markers) {
		JSONObject m = new JSONObject();
		m.put("id", id);
		m.put("name", name);
		m.put("where", old.optString("where", ""));
		m.put("sp", old.optBoolean("sp"));
		m.put("player", old.optString("player", ""));
		m.put("dur", duration(data));
		m.put("size", data.length);
		m.put("v", 1);
		m.put("markers", markers);
		return m;
	}
}
