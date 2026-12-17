package borealis.client.speedrun;

import borealis.client.util.BlockUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;

/** Breaks one block at a time with the best tool, the way holding left click does. */
public final class Dig {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static boolean minedThisTick;
	private BlockPos breaking;
	private int ticks;
	/** The block last hit and when, so a stop and restart on the same block a tick later keeps its count. */
	private BlockPos lastPos;
	private int lastTick = -100;
	/**
	 * The singleplayer server times each break by its own ticks. When it runs behind (a slow
	 * computer: "sending move packets too frequently"), a break the client finishes on time is
	 * "too fast" for it: it puts the block back and the bot starts over, again and again (the
	 * block under its feet took 5 to 8 seconds). So after the server puts one back, hit only every
	 * slow-th tick, which is how far behind it is; back to full speed once it keeps up again.
	 */
	private int slow = 1, calls, lastPutBack = -10000;
	private BlockPos brokePos, waitFor;
	private int waitUntil;
	private int brokeTick = -100;
	/** Breaks the server undid, for the status line. */
	int putBacks;

	/** Minecraft.sendClickBlockToController: don't cancel the bot's mining this tick. */
	public static boolean active() {
		return minedThisTick;
	}

	static void newTick() {
		minedThisTick = false;
	}

	/** Call every tick while mining p. @return true once it's gone. */
	boolean mine(BlockPos p) {
		int now = mc.player.ticksExisted;
		if (gone(p)) {
			breaking = null;
			return true;
		}
		if (p.equals(brokePos) && now - brokeTick < 60) {
			// broken a moment ago and back: the server found it "too fast" by its clock. It sent the
			// block back and finishes the break itself once its ticks catch up; hitting it again now
			// would start that over. Wait for it a moment, and mine the next ones slower
			brokePos = null;
			putBacks++;
			if (now - lastPutBack < 600 && slow < 6) slow++; // a second one soon after: the server keeps falling behind
			lastPutBack = now;
			waitFor = p;
			waitUntil = now + 30;
			System.out.println("[Speedrun] the server put back " + mc.world.getBlockState(p).getBlock().getLocalizedName() + " at " + p.getX() + " " + p.getY() + " "
					+ p.getZ() + ": waiting for it" + (slow > 1 ? ", mining at 1/" + slow + " speed" : ""));
		}
		if (p.equals(waitFor) && now < waitUntil) {
			breaking = null;
			minedThisTick = true;
			ticks++;
			return false;
		}
		if (slow > 1 && now - lastPutBack > 600) { // half a minute without one: try faster again
			slow--;
			lastPutBack = now;
		}
		BlockUtil.equipBestTool(p);
		Nav.face(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
		EnumFacing face = BlockUtil.faceToward(p);
		if (!p.equals(breaking)) {
			stop();
			mc.playerController.clickBlock(p, face);
			breaking = p;
			// the same block again right after a stop: keep counting, so "too long on one block" still fires
			if (!p.equals(lastPos) || mc.player.ticksExisted - lastTick > 2) ticks = 0;
			else ticks++;
		} else {
			if (++calls % slow == 0) mc.playerController.onPlayerDamageBlock(p, face);
			ticks++;
		}
		lastPos = p;
		lastTick = mc.player.ticksExisted;
		mc.player.swingArm(EnumHand.MAIN_HAND);
		minedThisTick = true;
		boolean g = gone(p);
		if (g) { // broken here (the client's view): watch whether the server keeps it broken
			brokePos = p;
			brokeTick = now;
		}
		return g;
	}

	String debug() {
		return (putBacks > 0 ? " pb" + putBacks + "/" + slow : "") + (breaking == null ? "" : " dig " + mc.world.getBlockState(breaking).getBlock().getLocalizedName() + " " + breaking.getX() + "," + breaking.getY() + "," + breaking.getZ() + " t" + ticks);
	}

	/** The block being mined, or null. */
	BlockPos breaking() {
		return breaking;
	}

	/** Ticks spent on the current block. */
	int ticks() {
		return ticks;
	}

	static boolean gone(BlockPos p) {
		return mc.world.isAirBlock(p) || mc.world.getBlockState(p).getMaterial().isLiquid()
				|| (mc.world.getBlockState(p).getMaterial().isReplaceable() && !mc.world.getBlockState(p).getMaterial().blocksMovement());
	}

	void stop() {
		if (breaking != null) {
			mc.playerController.resetBlockRemoving();
			breaking = null;
		}
	}
}
