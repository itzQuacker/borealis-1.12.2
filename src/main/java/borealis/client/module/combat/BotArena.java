package borealis.client.module.combat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Bot practice rounds (singleplayer): what the bot menu last started, the score, and the
 * next round. A bot counts as a win if it dies within 5 seconds of your last hit on it; you
 * dying is a loss. With "Next round by itself" on, a round ends when you die or no bot is
 * left standing near you, and 3 seconds later everyone is healed, re-kitted and back in place.
 */
public final class BotArena {

	public static int count = 1;
	public static String level = "normal";
	public static String kit = "pvp";
	public static boolean kitMe = true;
	/** A fight was started from the menu in this world. */
	public static boolean started;

	public static int wins, losses, streak, best;

	private static final Map<Integer, Long> lastHit = new HashMap<Integer, Long>();
	private static final Set<Integer> counted = new HashSet<Integer>();
	private static boolean meCounted;
	private static int nextIn = -1;
	private static boolean wonThisRound;
	private static Object lastWorld;
	private static boolean afterRespawn;

	private BotArena() {
	}

	static Minecraft mc() {
		return Minecraft.getMinecraft();
	}

	public static void hit(Entity t) {
		lastHit.put(Integer.valueOf(t.getEntityId()), Long.valueOf(System.currentTimeMillis()));
	}

	public static void command(String args) {
		Minecraft mc = mc();
		if (mc.player != null) mc.player.sendChatMessage("/botarena " + args);
	}

	public static void start() {
		command("start " + count + " " + level + " " + kit + (kitMe ? " kitme" : ""));
		started = true;
		nextIn = -1;
		wonThisRound = false;
	}

	public static void nextRound() {
		command("reset" + (kitMe ? " kitme" : ""));
		nextIn = -1;
		wonThisRound = false;
	}

	public static void resetScore() {
		wins = losses = streak = best = 0;
	}

	public static void worldChanged() {
		started = false;
		nextIn = -1;
		lastHit.clear();
		counted.clear();
		meCounted = false;
		afterRespawn = false;
	}

	/** Living bots near you. */
	public static int standing() {
		Minecraft mc = mc();
		int n = 0;
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p != mc.player && !p.isDead && p.getHealth() > 0 && p.getDistanceSqToEntity(mc.player) < 40 * 40) n++;
		}
		return n;
	}

	/** Every tick (whether AutoPlay is on or you're fighting yourself). */
	public static void tick() {
		Minecraft mc = mc();
		if (mc.world != lastWorld) {
			lastWorld = mc.world;
			worldChanged();
		}
		if (mc.player == null || mc.world == null || !mc.isSingleplayer()) return;
		long now = System.currentTimeMillis();
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player) continue;
			Integer id = Integer.valueOf(p.getEntityId());
			boolean dead = p.getHealth() <= 0 || p.deathTime > 0;
			if (!dead) {
				counted.remove(id);
				continue;
			}
			if (counted.add(id)) {
				Long h = lastHit.get(id);
				if (h != null && now - h.longValue() < 5000) {
					wins++;
					streak++;
					best = Math.max(best, streak);
					wonThisRound = true;
				}
			}
		}
		if (mc.player.getHealth() <= 0) {
			if (!meCounted) {
				meCounted = true;
				losses++;
				streak = 0;
				if (started && autoNext()) afterRespawn = true;
			}
			return;
		}
		meCounted = false;
		if (afterRespawn) { // back up: next round straight away, so you aren't fighting without your kit
			afterRespawn = false;
			nextIn = 10;
		}
		if (started && autoNext() && wonThisRound && nextIn < 0 && standing() == 0) nextIn = 60;
		if (nextIn > 0 && --nextIn == 0) {
			nextIn = -1;
			nextRound();
		}
	}

	private static boolean autoNext() {
		return AutoPlay.INSTANCE != null && AutoPlay.INSTANCE.nextRound.getValBoolean();
	}

	/** Ticks until the next round starts by itself, or -1. */
	public static int nextRoundIn() {
		return nextIn;
	}
}
