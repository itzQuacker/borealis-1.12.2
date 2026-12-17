package borealis.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Session numbers for the HUD: server TPS (from the time packets the server
 * sends every second), how long you've been on, and kills / deaths.
 */
public final class ServerStats {

	private ServerStats() {
	}

	// ---- TPS -------------------------------------------------------------------------------

	private static long lastPacketTime = -1, lastWorldTicks;
	private static final float[] samples = new float[6];
	private static int sampleCount, sampleAt;

	/** Called by NetHandlerPlayClient for every time update (about once a second). */
	public static void onTimeUpdate(long totalWorldTime) {
		long now = System.currentTimeMillis();
		if (lastPacketTime > 0) {
			float secs = (now - lastPacketTime) / 1000F;
			long ticks = totalWorldTime - lastWorldTicks;
			if (secs > 0.3F && ticks >= 0 && ticks < 400) {
				samples[sampleAt] = Math.min(20F, ticks / secs);
				sampleAt = (sampleAt + 1) % samples.length;
				if (sampleCount < samples.length) sampleCount++;
			}
		}
		lastPacketTime = now;
		lastWorldTicks = totalWorldTime;
	}

	/** Average TPS over the last few seconds, or -1 if unknown (singleplayer counts too). */
	public static float tps() {
		if (sampleCount == 0) return -1;
		if (System.currentTimeMillis() - lastPacketTime > 4000) return 0; // server stopped sending: lagging hard
		float sum = 0;
		for (int i = 0; i < sampleCount; i++) sum += samples[i];
		return sum / sampleCount;
	}

	// ---- session / kills / deaths ------------------------------------------------------------

	private static long sessionStart;
	public static int kills, mobKills, deaths, streak, bestStreak;
	private static Entity lastHit;
	private static long lastHitAt;
	private static boolean wasDead;
	private static Object world;

	/** Called when you hit something (before the hit). */
	public static void onAttack(Entity target) {
		lastHit = target;
		lastHitAt = System.currentTimeMillis();
	}

	/** Every tick. Returns true on the tick you die. */
	public static boolean tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world != world) {
			world = mc.world;
			lastPacketTime = -1;
			sampleCount = 0;
			if (mc.world != null && sessionStart == 0) sessionStart = System.currentTimeMillis();
			if (mc.world == null) sessionStart = 0;
			lastHit = null;
		}
		if (mc.player == null) return false;
		if (lastHit instanceof EntityLivingBase && System.currentTimeMillis() - lastHitAt < 3000) {
			EntityLivingBase t = (EntityLivingBase) lastHit;
			if (t.getHealth() <= 0 || t.isDead) {
				if (t instanceof EntityPlayer) {
					kills++;
					streak++;
					bestStreak = Math.max(bestStreak, streak);
				} else {
					mobKills++;
				}
				lastHit = null;
			}
		}
		boolean dead = mc.player.getHealth() <= 0 || mc.player.isDead;
		boolean died = dead && !wasDead;
		if (died) {
			deaths++;
			streak = 0;
		}
		wasDead = dead;
		return died;
	}

	public static void reset() {
		kills = mobKills = deaths = streak = bestStreak = 0;
		sessionStart = System.currentTimeMillis();
	}

	/** Time on this server/world, like 1h 05m or 12m 30s. */
	public static String session() {
		if (sessionStart == 0) return "0s";
		long s = (System.currentTimeMillis() - sessionStart) / 1000;
		if (s >= 3600) return (s / 3600) + "h " + pad(s / 60 % 60) + "m";
		return (s / 60) + "m " + pad(s % 60) + "s";
	}

	private static String pad(long v) {
		return v < 10 ? "0" + v : String.valueOf(v);
	}

	public static String kd() {
		float kd = deaths == 0 ? kills : kills / (float) deaths;
		return net.lax1dude.eaglercraft.HString.format("%.2f", kd);
	}
}
