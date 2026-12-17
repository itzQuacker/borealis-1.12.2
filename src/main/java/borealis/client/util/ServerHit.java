package borealis.client.util;

import borealis.client.module.combat.Backtrack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * How the server judges a hit: it measures from your feet to theirs, takes it
 * within 6 blocks (3 when it can't see them) and judges where they are when your
 * hit arrives, which is a whole ping after what you know of them. Shared by Reach
 * and Backtrack so a swing only goes out when it would count.
 */
public final class ServerHit {

	private static double ping;
	private static long pingAt;

	private ServerHit() {
	}

	/** Your ping from the tab list, smoothed; 0 in singleplayer. */
	public static double ping() {
		Minecraft mc = Minecraft.getMinecraft();
		long now = System.currentTimeMillis();
		if (now - pingAt >= 50) {
			pingAt = now;
			int raw = 0;
			if (!mc.isSingleplayer() && mc.getConnection() != null && mc.player != null) {
				NetworkPlayerInfo pi = mc.getConnection().getPlayerInfo(mc.player.getUniqueID());
				if (pi != null) raw = Math.max(0, Math.min(1000, pi.getResponseTime()));
			}
			ping += (raw - ping) * 0.1;
		}
		return ping;
	}

	/** Can the server see a spot (feet at x, y, z with this eye height) from your eyes? */
	public static boolean seen(double x, double y, double z, double eyeHeight) {
		Minecraft mc = Minecraft.getMinecraft();
		Vec3d from = new Vec3d(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ);
		Vec3d to = new Vec3d(x, y + eyeHeight, z);
		return mc.world.rayTraceBlocks(from, to, false, true, false) == null;
	}

	/** Where the server really has them now and how fast they move (blocks per second): x, y, z, vx, vy, vz. */
	private static double[] real(Entity e) {
		double[] bt = Backtrack.realPos(e.getEntityId());
		if (bt != null) return bt;
		return new double[] { e.serverPosX / 4096.0, e.serverPosY / 4096.0, e.serverPosZ / 4096.0,
				(e.posX - e.prevPosX) * 20, (e.posY - e.prevPosY) * 20, (e.posZ - e.prevPosZ) * 20 };
	}

	/** Their spot when a hit you send now reaches the server. */
	public static double[] predicted(Entity e) {
		double[] r = real(e);
		double lead = ping() / 1000.0;
		return new double[] { r[0] + r[3] * lead, r[1] + r[4] * lead, r[2] + r[5] * lead };
	}

	/** The server's limit for this enemy: 6 blocks, or 3 when it can't see them. */
	public static double limit(Entity e) {
		double[] r = real(e);
		return seen(r[0], r[1], r[2], e.getEyeHeight()) ? 6.0 : 3.0;
	}

	/** Feet-to-feet distance the server will measure for a hit sent now. */
	public static double serverDist(Entity e) {
		Minecraft mc = Minecraft.getMinecraft();
		double[] p = predicted(e);
		double dx = mc.player.posX - p[0], dy = mc.player.posY - p[1], dz = mc.player.posZ - p[2];
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Would the server take a hit on this enemy sent right now? */
	public static boolean wouldCount(Entity e) {
		return serverDist(e) < limit(e) - 0.1;
	}
}
