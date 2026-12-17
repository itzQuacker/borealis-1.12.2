package borealis.client.module.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketEntity;
import net.minecraft.network.play.server.SPacketEntityTeleport;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Shows enemies a little in the past: their movement updates are held back
 * for a few hundred ms, so someone running away stays in reach a moment
 * longer. Each enemy has its own queue. By default only the enemy you're
 * fighting (hit recently or aimed at) is held, and only while it helps: they
 * are moving away, the copy you see is still in your reach, and the server
 * would still take the hit (6 blocks, 3 when their real spot is behind a
 * wall, the same check the server makes). Your ping is counted in: the hold
 * only lasts while the hit would still count by the time it reaches the server,
 * and in Auto the delay shrinks as your ping grows. Let-go is a quick glide
 * rather than a snap. A box shows where they really are, coloured by whether
 * a hit would count right now.
 */
public class Backtrack extends Module {

	public static Backtrack INSTANCE;

	private final Setting delayMode = addMode("Delay", "Auto", "Auto", "Fixed");
	private final Setting delay = addSlider("Delay ms", 200, 30, 600, true);
	private final Setting range = addSlider("Start within", 6, 3, 10, false);
	private final Setting who = addMode("Hold", "Who you fight", "Who you fight", "Everyone near");
	private final Setting hurtRelease = addCheck("Let go when you're hit", true);
	private final Setting smart = addCheck("Only when it helps", true);
	private final Setting maxReal = addSlider("Let go past (blocks)", 6, 3, 8, false);
	private final Setting playersOnly = addCheck("Players only", true);
	private final Setting show = addCheck("Show real position", true);
	private final Setting style = addMode("Box style", "Filled", "Filled", "Outline", "Ghost");
	private final Setting line = addCheck("Line to real position", true);

	private static final class Held {
		final Packet<INetHandlerPlayClient> packet;
		final long at;

		Held(Packet<INetHandlerPlayClient> packet, long at) {
			this.packet = packet;
			this.at = at;
		}
	}

	/** One enemy being held: its waiting packets and where the server says it is. */
	private static final class Track {
		final ArrayList<Held> queue = new ArrayList<Held>();
		long sx, sy, sz; // server position * 4096
		double rx, ry, rz; // drawn box position, eased towards the real one
		boolean drawn;
		long focus; // last time this was the enemy you're fighting
		double vx, vy, vz; // real speed in blocks per second, from the moves that arrive
		long movedAt;
		boolean catching; // being let go: the delay shrinks to nothing over CATCH_MS
		long catchAt;
		double pred = -1, limit = 6; // where the server will have them when a hit lands, and its limit

		double x() {
			return sx / 4096.0;
		}

		double y() {
			return sy / 4096.0;
		}

		double z() {
			return sz / 4096.0;
		}
	}

	private final HashMap<Integer, Track> tracks = new HashMap<Integer, Track>();
	private NetHandlerPlayClient handler;
	private boolean releasing;
	private long lastFrame;
	/** The enemy you hit last, and when. */
	private int fightId = -1;
	private long fightAt;
	private static final long FIGHT_MS = 3000, FOCUS_MS = 1500;
	private static final int MAX_QUEUE = 300;
	private static final double CATCH_MS = 120;
	/** Your ping, smoothed (0 in singleplayer). */
	private double ping;

	public Backtrack() {
		super("Backtrack", "Enemies stay where they were a moment longer, so you can still hit them", Category.COMBAT);
		INSTANCE = this;
	}

	/** NetHandlerPlayClient movement handlers. @return true if the packet was held back. */
	@SuppressWarnings("unchecked")
	public static boolean hold(Packet<?> packet, int entityId, NetHandlerPlayClient h) {
		Backtrack m = INSTANCE;
		if (m == null || m.releasing || !m.isToggled() || mc.world == null || mc.player == null) return false;
		Track t = m.tracks.get(entityId);
		if (t == null) { // only start holding for an enemy in range; once started, every packet queues so order is kept
			Entity e = mc.world.getEntityByID(entityId);
			if (e == null || !CombatUtil.validTarget(e, m.playersOnly.getValBoolean(), true)
					|| mc.player.getDistanceToEntity(e) > m.range.getValDouble() || !m.wanted(e)) return false;
			t = new Track();
			t.focus = System.currentTimeMillis();
			t.sx = e.serverPosX;
			t.sy = e.serverPosY;
			t.sz = e.serverPosZ;
			m.tracks.put(entityId, t);
		}
		long ox = t.sx, oy = t.sy, oz = t.sz;
		if (packet instanceof SPacketEntityTeleport) {
			SPacketEntityTeleport tp = (SPacketEntityTeleport) packet;
			t.sx = (long) (tp.getX() * 4096.0);
			t.sy = (long) (tp.getY() * 4096.0);
			t.sz = (long) (tp.getZ() * 4096.0);
		} else if (packet instanceof SPacketEntity) {
			SPacketEntity p = (SPacketEntity) packet;
			t.sx += p.getX();
			t.sy += p.getY();
			t.sz += p.getZ();
		}
		long now = System.currentTimeMillis();
		if (t.sx != ox || t.sy != oy || t.sz != oz) { // their real speed, smoothed over a few moves
			double dt = Math.max(0.03, Math.min(0.5, (now - t.movedAt) / 1000.0));
			double k = now - t.movedAt > 500 ? 1.0 : 0.5;
			t.vx += ((t.sx - ox) / 4096.0 / dt - t.vx) * k;
			t.vy += ((t.sy - oy) / 4096.0 / dt - t.vy) * k;
			t.vz += ((t.sz - oz) / 4096.0 / dt - t.vz) * k;
			t.movedAt = now;
		}
		m.handler = h;
		t.queue.add(new Held((Packet<INetHandlerPlayClient>) packet, System.currentTimeMillis()));
		return true;
	}

	/** Head turns of an enemy being held wait with the rest, so the head doesn't turn ahead of the body. */
	@SuppressWarnings("unchecked")
	public static boolean holdLook(Packet<?> packet, int entityId, NetHandlerPlayClient h) {
		Backtrack m = INSTANCE;
		if (m == null || m.releasing || !m.isToggled()) return false;
		Track t = m.tracks.get(entityId);
		if (t == null) return false; // never starts holding on its own
		m.handler = h;
		t.queue.add(new Held((Packet<INetHandlerPlayClient>) packet, System.currentTimeMillis()));
		return true;
	}

	private void updatePing() {
		ping = borealis.client.util.ServerHit.ping();
	}

	/** For Reach: where the server really has a held enemy and how fast they move (x, y, z, vx, vy, vz), or null. */
	public static double[] realPos(int entityId) {
		Backtrack m = INSTANCE;
		if (m == null || !m.isToggled()) return null;
		Track t = m.tracks.get(entityId);
		if (t == null) return null;
		boolean moving = System.currentTimeMillis() - t.movedAt < 300;
		return new double[] { t.x(), t.y(), t.z(), moving ? t.vx : 0, moving ? t.vy : 0, moving ? t.vz : 0 };
	}

	/** How long packets are held: the slider, or in Auto the slider minus the half of your ping you already see. */
	private double holdMs() {
		double d = delay.getValDouble();
		if (delayMode.getValString().equals("Auto")) d = Math.max(Math.min(40, d), d - ping / 2);
		return d;
	}

	/** Is this an enemy worth holding: anyone in "Everyone near", else the one you're fighting. */
	private boolean wanted(Entity e) {
		if (who.getValString().equals("Everyone near")) return true;
		if (e.getEntityId() == fightId && System.currentTimeMillis() - fightAt < FIGHT_MS) return true;
		RayTraceResult r = mc.objectMouseOver;
		return r != null && r.entityHit == e;
	}

	/** Could the server see them from you (where they really are)? Hits through walls only count within 3 blocks. */
	private static boolean seen(Track t, Entity e) {
		return borealis.client.util.ServerHit.seen(t.x(), t.y(), t.z(), e.getEyeHeight());
	}

	private static double distTo(double x, double y, double z) {
		double dx = mc.player.posX - x, dy = mc.player.posY - y, dz = mc.player.posZ - z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Lets this enemy's packets through: all of them, or only the ones that waited long enough. */
	private void release(Track t, boolean all) {
		release(t, all ? -1 : holdMs());
	}

	/** Lets through the packets that have waited at least this long (-1: all). */
	private void release(Track t, double waitMs) {
		if (t.queue.isEmpty() || handler == null) return;
		long now = System.currentTimeMillis();
		releasing = true;
		try {
			while (!t.queue.isEmpty() && (waitMs < 0 || now - t.queue.get(0).at >= waitMs)) {
				t.queue.remove(0).packet.processPacket(handler);
			}
		} catch (RuntimeException e) {
			System.err.println("[Borealis] Backtrack release failed: " + e);
			t.queue.clear();
		} finally {
			releasing = false;
		}
	}

	private void releaseAll() {
		for (Track t : tracks.values()) release(t, true);
		tracks.clear();
	}

	private void tick() {
		if (tracks.isEmpty()) return;
		if (mc.world == null || mc.player == null) {
			releaseAll();
			return;
		}
		updatePing();
		long now = System.currentTimeMillis();
		double hold = holdMs(), lead = ping / 1000.0;
		Iterator<Map.Entry<Integer, Track>> it = tracks.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Track> en = it.next();
			Track t = en.getValue();
			Entity e = mc.world.getEntityByID(en.getKey());
			if (e == null || !e.isEntityAlive() || t.queue.size() > MAX_QUEUE) { // gone: let go at once
				release(t, true);
				it.remove();
				continue;
			}
			// where the server will have them when a hit you send now gets there: what you know of the
			// server is half your ping old and the hit takes the other half, so lead by a whole ping
			boolean moving = now - t.movedAt < 300;
			double px = t.x() + (moving ? t.vx * lead : 0), py = t.y() + (moving ? t.vy * lead : 0), pz = t.z() + (moving ? t.vz * lead : 0);
			t.pred = distTo(px, py, pz);
			// the server takes hits within 6 blocks, or 3 when it can't see them (the same check it makes)
			t.limit = Math.min(maxReal.getValDouble(), seen(t, e) ? 6.0 : 3.0) - 0.1;
			if (!t.catching) {
				if (wanted(e)) t.focus = now;
				double real = distTo(t.x(), t.y(), t.z()), shown = mc.player.getDistanceToEntity(e);
				boolean letGo = false;
				// a hit would no longer count by the time it arrives, so holding only makes them look laggy
				if (t.pred > t.limit || shown > range.getValDouble() + 2) letGo = true;
				// you stopped fighting this one
				else if (now - t.focus > FOCUS_MS) letGo = true;
				else if (smart.getValBoolean()) {
					// they're coming towards you: the real spot is closer, so showing the old one only hurts
					if (real < shown - 0.05) letGo = true;
					// even the copy you see is out of your reach: holding can't land a hit
					else if (shown > Reach.entityReach() + 1.0) letGo = true;
				}
				if (letGo) {
					t.catching = true;
					t.catchAt = now;
				}
			}
			// letting go: the wait shrinks to nothing over CATCH_MS, so they glide back instead of jumping
			double wait = t.catching ? hold * Math.max(0, 1 - (now - t.catchAt) / CATCH_MS) : hold;
			release(t, t.catching && wait <= 0 ? -1 : wait);
			if (t.queue.isEmpty()) it.remove();
		}
	}

	@Override
	public void onUpdate() {
		tick();
	}

	@Override
	public void onRender3D(float pt) {
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1F, (now - lastFrame) / 1000.0F);
		lastFrame = now;
		tick(); // every frame too, so the delay stays smooth at high fps
		if (!show.getValBoolean() || tracks.isEmpty()) return;
		String st = style.getValString();
		RenderUtil.begin3D(2.5F, pt);
		for (Map.Entry<Integer, Track> en : tracks.entrySet()) {
			Entity e = mc.world.getEntityByID(en.getKey());
			Track t = en.getValue();
			if (e == null) continue;
			// ease the box towards the real spot so it glides instead of jumping 20 times a second
			if (!t.drawn) {
				t.rx = t.x();
				t.ry = t.y();
				t.rz = t.z();
				t.drawn = true;
			} else {
				double k = 1 - Math.pow(0.0005, dt);
				t.rx += (t.x() - t.rx) * k;
				t.ry += (t.y() - t.ry) * k;
				t.rz += (t.z() - t.rz) * k;
			}
			// would a hit count right now? green: even without Backtrack, yellow: thanks to it, red: no
			double pred = t.pred < 0 ? distTo(t.rx, t.ry, t.rz) : t.pred;
			int rgb = pred <= 3.0 ? 0x4CFF7A : pred <= t.limit ? 0xFFD54C : 0xFF5050;
			double w = e.width / 2 + 0.05, h = e.height + 0.1;
			AxisAlignedBB box = new AxisAlignedBB(t.rx - w, t.ry, t.rz - w, t.rx + w, t.ry + h, t.rz + w);
			if (st.equals("Filled")) {
				RenderUtil.box(box, 0xFF000000 | rgb, true, false); // the fill comes out at 20%
				RenderUtil.box(box, 0xFF000000 | rgb, false, true);
			} else if (st.equals("Outline")) {
				RenderUtil.box(box, 0xFF000000 | rgb, false, true);
			} else { // Ghost: a soft fill that fades out towards the feet, no hard edges
				RenderUtil.box(box, 0xB0000000 | rgb, true, false);
				RenderUtil.box(new AxisAlignedBB(box.minX, box.minY + h * 0.35, box.minZ, box.maxX, box.maxY, box.maxZ), 0xA0000000 | rgb, true, false);
				RenderUtil.box(box.expand(0.002, 0, 0.002), 0x80000000 | rgb, false, true);
			}
			// a mark at eye height, where hits register best
			double eye = t.ry + e.getEyeHeight();
			RenderUtil.line(t.rx - w, eye, t.rz - w, t.rx + w, eye, t.rz + w, 0xFF000000 | rgb);
			RenderUtil.line(t.rx - w, eye, t.rz + w, t.rx + w, eye, t.rz - w, 0xFF000000 | rgb);
			if (line.getValBoolean()) {
				double[] p = RenderUtil.interp(e, pt);
				RenderUtil.line(p[0], p[1] + e.height / 2, p[2], t.rx, t.ry + e.height / 2, t.rz, 0x90FFFFFF);
			}
		}
		RenderUtil.end3D();
	}

	@Override
	public void onAttack(Entity target) {
		fightId = target.getEntityId();
		fightAt = System.currentTimeMillis();
	}

	@Override
	public void onKnockback(double mx, double my, double mz, boolean explosion) {
		// someone hit you: show everyone where they really are, so you can see who and react
		if (!explosion && hurtRelease.getValBoolean() && !releasing) releaseAll();
	}

	@Override
	public void onDisable() {
		releaseAll();
		fightId = -1;
	}

	@Override
	public void onWorldChange() {
		tracks.clear(); // the old world's packets mean nothing now
		handler = null;
		fightId = -1;
	}

	@Override
	public String getInfo() {
		boolean auto = delayMode.getValString().equals("Auto");
		return (auto ? "Auto " : "") + (int) holdMs() + "ms" + (tracks.isEmpty() ? "" : " | " + tracks.size());
	}
}
