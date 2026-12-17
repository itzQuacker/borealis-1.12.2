package borealis.client.speedrun;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.PriorityQueue;

import borealis.client.util.InvUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * Getting around for the speedrun bot: a route finder that, unlike the walking-only
 * PathFinder, may break blocks in the way, bridge gaps, pillar up and dig down, and the
 * code that follows that route with the real movement keys.
 *
 * Never plans through liquids, never breaks a block that has lava or water next to it,
 * and never stands next to lava. Far goals are reached in hops: when the search runs out
 * it walks to the explored spot nearest the goal and searches again from there.
 */
final class Nav {

	private static final Minecraft mc = Minecraft.getMinecraft();

	interface Goal {
		boolean reached(BlockPos feet);
	}

	static final int WALK = 0, UP = 1, DROP = 2, PILLAR = 3, DOWN = 4, BRIDGE = 5;

	static final class Step {
		final BlockPos from, to;
		final int type;

		Step(BlockPos from, BlockPos to, int type) {
			this.from = from;
			this.to = to;
			this.type = type;
		}
	}

	// ---- route state ----------------------------------------------------------------------

	private List<Step> path;
	private int idx;
	private Object pathKey;
	private int stuck, replans, failCool;
	private double bestDist;
	private boolean partial;
	/**
	 * Most a route may cost (0: no limit). Short trips (over to a dropped item) use it: a route
	 * that would cost more is no route, found out at once instead of after a wander.
	 */
	double maxCost;
	/** When go() last ran (player ticks), for the stall report. */
	int goAt;
	/** Where the current goal is (the hint given to go()), for the route line. */
	BlockPos goalHint;
	private final Bot bot;
	/** Spots we got stuck walking to (a block the server still has, an odd hitbox): avoided for a while. */
	private final Set<BlockPos> banned = new HashSet<BlockPos>();
	/** Blocks that wouldn't break however long they were mined (the server keeps them): routes go round. */
	private final Set<BlockPos> noBreak = new HashSet<BlockPos>();
	/** Moves the last search could make from where you stand (0: boxed in), for the status line. */
	private int startMoves = -1;
	private int bannedAge;

	Nav(Bot bot) {
		this.bot = bot;
	}

	void reset() {
		crawlAbort(null);
		path = null;
		pathKey = null;
		idx = 0;
		stuck = 0;
		replans = 0;
	}

	/** Why the last go() gave up, for the status line. */
	String problem = "";

	static final int RUNNING = 0, ARRIVED = 1, FAILED = 2;

	/**
	 * Call every tick. key identifies the goal (a new key plans a new route).
	 * @return RUNNING, ARRIVED or FAILED
	 */
	int go(Object key, Goal goal, BlockPos hint) {
		goAt = mc.player.ticksExisted;
		boolean nowCrawling = crawling();
		if (wasCrawling && !nowCrawling) System.out.println("[Speedrun] stood up after " + crawlBlocks + " blocks of crawling");
		if (!wasCrawling && nowCrawling) crawlBlocks = 0;
		wasCrawling = nowCrawling;
		if (nowCrawling && mc.player.hurtTime == 9) System.out.println("[Speedrun] crawl: hurt while crawling (hp " + (int) mc.player.getHealth() + ", air " + mc.player.getAir() + ", in water " + mc.player.isInWater() + ")");
		if (takeWaterBack()) return RUNNING;
		if (++bannedAge > 3000) {
			bannedAge = 0;
			banned.clear();
			noBreak.clear();
		}
		BlockPos feet = feet();
		goalHint = hint;
		if (goal.reached(feet) && mc.player.onGround) {
			bot.keys.release();
			reset();
			return ARRIVED;
		}
		if (!key.equals(pathKey) || path == null) {
			if (failCool > 0) {
				failCool--;
				return RUNNING;
			}
			pathKey = key;
			path = find(goal, hint, 5000);
			idx = 0;
			stuck = 0;
			bestDist = Double.MAX_VALUE;
			if (path != null) problem = "";
			if (path == null) {
				problem = "no way there from here";
				bot.keys.release();
				if (++replans > 6) {
					reset();
					return FAILED;
				}
				failCool = 10;
				return RUNNING;
			}
		}
		if (idx >= path.size()) { // end of a hop: plan the next one
			path = null;
			if (!partial) replans = 0;
			return RUNNING;
		}
		Step s = path.get(idx);
		// thrown off the route (fell, knocked back): plan again
		if (dist2(feet, s.to) > 9 && dist2(feet, s.from) > 9 && !(s.type == DROP && !mc.player.onGround && feet.getY() >= s.to.getY())) { // (not mid-fall)
			replan();
			return RUNNING;
		}
		int r = follow(s);
		if (r == 2) {
			stuck = 0;
			if (bot.dig.ticks() > 200) { // ten seconds on one block and it's still there (it takes under 2): go round it
				banned.add(new BlockPos(s.to));
				BlockPos b = bot.dig.breaking();
				if (b != null) noBreak.add(b); // and never plan through it again (a straight-down step ignored the ban)
				replan();
			}
		} else if (r == 1) {
			if (crawling()) crawlBlocks++;
			idx++;
			stuck = 0;
			bestDist = Double.MAX_VALUE;
		} else if (r == -1) {
			replan();
		} else if (r == 3) { // getting into the crawl: busy, not stuck
			stuck = 0;
		} else {
			double d = mc.player.getDistanceSq(s.to.getX() + 0.5, s.to.getY(), s.to.getZ() + 0.5);
			if (d < bestDist - 0.01) {
				bestDist = d;
				stuck = 0;
			} else if (++stuck > 80) {
				banned.add(new BlockPos(s.to));
				replan();
			}
		}
		return RUNNING;
	}

	private void replan() {
		crawlAbort(null);
		bot.keys.release();
		bot.dig.stop();
		path = null;
		if (++replans > 12) {
			problem = "kept getting stuck";
			pathKey = null;
		}
	}

	String debug() {
		if (path == null) return "no path r" + replans + " m" + startMoves;
		String[] names = { "walk", "up", "drop", "pillar", "down", "bridge" };
		Step st = idx < path.size() ? path.get(idx) : null;
		return (st == null ? "end" : names[st.type] + " to " + st.to.getX() + "," + st.to.getY() + "," + st.to.getZ()) + " " + idx + "/" + path.size()
				+ (partial ? " hop" : "") + " r" + replans + " s" + stuck + " sj" + sprintJumps + " dr" + drops;
	}

	/** The route being followed and how far along it is (the route line). */
	List<Step> route() {
		return path;
	}

	int routeIndex() {
		return idx;
	}

	/** Something has to be mined for this step (for the route line). */
	boolean digs(Step s) {
		for (BlockPos b : toClear(s)) if (!passable(b)) return true;
		return false;
	}

	/** Digging straight down right now (the block under you is being mined, or you're falling into its hole). */
	boolean digging() {
		return path != null && idx < path.size() && path.get(idx).type == DOWN;
	}

	/** The last search for this goal found no way to it at all. */
	boolean noWay(Object key) {
		return path == null && key.equals(pathKey) && "no way there from here".equals(problem);
	}

	boolean gaveUp() {
		return replans > 12;
	}

	private static double dist2(BlockPos a, BlockPos b) {
		double dx = a.getX() - b.getX(), dy = a.getY() - b.getY(), dz = a.getZ() - b.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	// ---- following a step -----------------------------------------------------------------

	private int placedTick = -100;
	/** Counts for the status line: sprint-jumps made, and drops of 2 or 3 blocks taken. */
	private int sprintJumps, drops;

	/** @return 1 done, 0 working, 2 mining, -1 can't (plan again) */
	private int follow(Step s) {
		// 0. a long tunnel through slow rock: get down and crawl it (one block a step instead of two)
		if (crawlPhase != 0) return crawlSetup(s);
		if (wantCrawl(s)) {
			crawlPhase = bot.inv.has(trapdoor()) ? T_DIG : W_DIG;
			crawlCell = s.to;
			crawlFrom = s.from;
			crawlPhaseAt = mc.player.ticksExisted;
			crawlStartAt = crawlPhaseAt;
			return crawlSetup(s);
		}
		// 1. clear what's in the way
		for (BlockPos b : toClear(s)) {
			if (passable(b) || (Dig.gone(b) && !liquid(b))) continue; // nothing to mine there
			if (!breakable(b)) return -1;
			bot.keys.release();
			bot.dig.mine(b);
			return 2; // busy mining: not stuck
		}
		bot.dig.stop();
		if (s.type != BRIDGE) bot.keys.sneak(false);
		double cx = s.to.getX() + 0.5, cz = s.to.getZ() + 0.5;
		double dx = cx - mc.player.posX, dz = cz - mc.player.posZ, flat = Math.sqrt(dx * dx + dz * dz);
		switch (s.type) {
		case BRIDGE: {
			BlockPos under = s.to.down();
			if (!solid(under)) {
				if (!under.equals(s.to.down()) || !mc.world.getBlockState(under).getMaterial().isReplaceable()) return -1;
				if (!bot.inv.holdBlocks()) return -1;
				bot.keys.release();
				bot.keys.sneak(true);
				face(under.getX() + 0.5, under.getY() + 0.5, under.getZ() + 0.5);
				bot.place(under);
				placedTick = mc.player.ticksExisted;
				return 0;
			}
			// give the server a moment to keep (or undo) the block, and stay sneaking over the gap
			// so a block it undid leaves you on the edge instead of falling
			if (mc.player.ticksExisted - placedTick < 6) {
				bot.keys.release();
				bot.keys.sneak(true);
				return 0;
			}
			bot.keys.sneak(true);
			int r = walkTo(s, cx, cz, flat);
			if (r != 0) bot.keys.sneak(false);
			return r;
		}
		case PILLAR: {
			if (feet().getY() > s.from.getY() && mc.player.onGround) {
				bot.keys.release();
				return 1;
			}
			// center over the block, jump, place under you at the top of the jump (0.3: a mob pushing
			// you about kept it from ever getting within 0.2)
			if (flat > 0.3 && mc.player.onGround) {
				moveToward(cx, cz, false);
				return 0;
			}
			bot.keys.release();
			mc.player.rotationPitch = 90;
			if (mc.player.onGround) mc.player.jump();
			if (mc.player.posY >= s.from.getY() + 1.0 && mc.world.getBlockState(s.from).getMaterial().isReplaceable()) {
				if (!bot.inv.holdBlocks()) return -1;
				bot.place(s.from);
			}
			return 0;
		}
		case DOWN: {
			if (mc.player.onGround && Math.abs(mc.player.posY - s.to.getY()) < 0.3) {
				bot.keys.release();
				return 1;
			}
			if (flat > 0.25) moveToward(cx, cz, false);
			else bot.keys.release();
			return 0;
		}
		case DROP:
			if (mc.player.onGround && Math.abs(mc.player.posY - s.to.getY()) < 0.6 && flat < 0.45) {
				if (s.from.getY() - s.to.getY() >= 2) drops++;
				return 1;
			}
			moveToward(cx, cz, false);
			return 0;
		case UP:
			if (mc.player.onGround && Math.abs(mc.player.posY - s.to.getY()) < 0.3 && flat < 0.45) return 1;
			moveToward(cx, cz, false);
			if (mc.player.onGround && flat < 1.4) mc.player.jump();
			return 0;
		default:
			return walkTo(s, cx, cz, flat);
		}
	}

	private int walkTo(Step s, double cx, double cz, double flat) {
		boolean straightOn = idx + 1 < path.size() && path.get(idx + 1).type == WALK
				&& path.get(idx + 1).to.subtract(s.to).equals(s.to.subtract(s.from));
		double dy = mc.player.posY - s.to.getY();
		if (Math.abs(dy) < 0.6 && flat < (straightOn ? 0.6 : 0.3)) return 1;
		// mid-air in a sprint-jump down a straight run: once past this block's middle it's done,
		// rather than turning back toward a spot already flown over
		if (!mc.player.onGround && straightOn && s.type == WALK && dy > -0.6 && dy < 1.3) {
			int ux = s.to.getX() - s.from.getX(), uz = s.to.getZ() - s.from.getZ();
			double ox = mc.player.posX - cx, oz = mc.player.posZ - cz;
			if (ox * ux + oz * uz >= -0.2 && Math.abs(ox * uz - oz * ux) < 0.6) return 1;
		}
		moveToward(cx, cz, straightOn);
		if (mc.player.onGround && mc.player.isCollidedHorizontally && flat < 1.2) mc.player.jump();
		else if (s.type == WALK && bot.sprintJump && mc.player.onGround && mc.player.isSprinting() && !mc.player.isSneaking() && longStraight()) {
			mc.player.jump(); // sprint-jumping is faster
			sprintJumps++;
		}
		return 0;
	}

	/**
	 * This step and the three after it are flat walking in one line with room overhead and ground
	 * under every one (no turn, drop, step up or end of the route inside a jump): safe to sprint-jump.
	 */
	private boolean longStraight() {
		if (idx + 3 >= path.size()) return false;
		Step a = path.get(idx);
		BlockPos d = a.to.subtract(a.from);
		if (!passable(a.from.up(2))) return false;
		for (int k = 0; k <= 3; k++) {
			Step s = path.get(idx + k);
			if (s.type != WALK || !s.to.subtract(s.from).equals(d) || s.to.getY() != a.to.getY()) return false;
			if (!passable(s.to.up(2)) || !solid(s.to.down()) || liquid(s.to) || nearLava(s.to)) return false;
		}
		return true;
	}

	private void moveToward(double x, double z, boolean sprint) {
		double dx = x - mc.player.posX, dz = z - mc.player.posZ;
		float want = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		mc.player.rotationYaw = mc.player.rotationYaw + MathHelper.wrapDegrees(want - mc.player.rotationYaw);
		mc.player.rotationPitch = 20;
		bot.keys.forward(true);
		bot.keys.sprint(sprint && mc.player.getFoodStats().getFoodLevel() > 6);
		if (mc.player.isInWater() || mc.player.isInLava()) bot.keys.jump(true);
		else bot.keys.jump(false);
	}

	static void face(double x, double y, double z) {
		double dx = x - mc.player.posX, dy = y - (mc.player.posY + mc.player.getEyeHeight()), dz = z - mc.player.posZ;
		mc.player.rotationYaw = mc.player.rotationYaw
				+ MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F - mc.player.rotationYaw);
		mc.player.rotationPitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -90, 90);
	}

	/** Blocks that have to be gone before this step, in the order to break them. */
	private List<BlockPos> toClear(Step s) {
		List<BlockPos> l = new ArrayList<BlockPos>(4);
		boolean low = crawling() || (crawlPhase >= W_DIG && s.to.equals(crawlCell));
		if (low && (s.type == UP || s.type == PILLAR || s.type == BRIDGE)) l.add(s.from.up()); // stand up for these first
		if (low && s.type == WALK) { // crawling: a 1-tall tunnel, only the block at your feet
			l.add(s.to);
			return l;
		}
		switch (s.type) {
		case UP:
			l.add(s.from.up(2));
			l.add(s.to.up());
			l.add(s.to);
			break;
		case PILLAR:
			l.add(s.from.up(2));
			break;
		case DOWN:
			l.add(s.to);
			break;
		case DROP:
			break;
		default:
			l.add(s.to.up());
			l.add(s.to);
		}
		return l;
	}

	// ---- crawling a tunnel ------------------------------------------------------------------
	//
	// A crawler (0.6 tall, from 1.14) mines one block a step instead of two, but moves at 0.3 of
	// walking speed. So only where a block takes over 10 ticks to break (stone with a wooden pick,
	// deepslate with a stone or iron one) and the tunnel is 6+ blocks: then it's faster. In with a
	// trapdoor (put down in the head space of the next spot, opened, stepped under, shut on you) or,
	// with none, a water bucket (water at head height, swim into the 1-tall gap, pick it back up).

	private static final int T_DIG = 1, T_PLACE = 2, T_OPEN = 3, T_STEP = 4, T_CLOSE = 5, W_DIG = 10, W_POUR = 11, W_SWIM = 12, W_TAKE = 13;
	private int crawlPhase, crawlPhaseAt, crawlStartAt, crawlCool, crawlBlocks;
	private BlockPos crawlCell, crawlFrom;
	private boolean wasCrawling;

	static net.minecraft.item.Item trapdoor() {
		return net.minecraft.item.Item.getItemFromBlock(Blocks.TRAPDOOR);
	}

	/** Lying flat for lack of room (not swimming): only 1 block of headroom needed. */
	static boolean crawling() {
		return net.minecraft.backport.core.SwimPose.isCrawling(mc.player) && net.minecraft.backport.core.SwimPose.physicsAllowed(mc.player);
	}

	/** About how many ticks p takes to break with the best tool you carry. */
	static double digTicks(BlockPos p) {
		IBlockState st = mc.world.getBlockState(p);
		float hard = st.getBlockHardness(mc.world, p);
		if (hard < 0) return 1e9;
		if (hard == 0) return 1;
		float best = 1;
		boolean harvest = st.getMaterial().isToolNotRequired();
		for (int i = 0; i < 36; i++) {
			ItemStack it = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(it)) continue;
			best = Math.max(best, it.getStrVsBlock(st));
			if (it.canHarvestBlock(st)) harvest = true;
		}
		return Math.ceil(hard * (harvest ? 30 : 100) / best);
	}

	private boolean wantCrawl(Step s) {
		if (crawling() || mc.player.ticksExisted < crawlCool || mc.player.dimension != 0) return false;
		if (s.type != WALK || s.to.getY() != s.from.getY() || !feet().equals(s.from) || !mc.player.onGround) return false;
		if (mc.player.isInWater() || mc.player.isInLava() || !net.minecraft.backport.core.SwimPose.physicsAllowed(mc.player)) return false;
		boolean door = bot.inv.has(trapdoor());
		boolean water = bot.inv.has(net.minecraft.init.Items.WATER_BUCKET) && mc.player.getFoodStats().getFoodLevel() > 6 // swimming needs a sprint
				&& mc.player.getHealth() >= 10 && mc.player.getAir() >= 300; // and never short of health or breath
		if (!door && !water) return false;
		int n = 0;
		double ticks = 0;
		for (int i = idx; i < path.size() && n < 12; i++) {
			Step t = path.get(i);
			if (t.type != WALK || t.to.getY() != s.from.getY()) break;
			BlockPos h = t.to.up();
			if (passable(h) || !breakable(h) || liquid(h) || liquid(t.to) || nearLava(t.to)) break;
			ticks += digTicks(h);
			n++;
		}
		return n >= 6 && ticks / n > 10;
	}

	/** In the water it poured to swim into a crawl, and still at it: not water to escape from. */
	boolean crawlWater() {
		return crawlPhase >= W_POUR && mc.player.ticksExisted - goAt < 5;
	}

	private void crawlAbort(String why) {
		if (crawlPhase == 0) return;
		if (why != null) {
			System.out.println("[Speedrun] crawl: " + why + ", walking it instead");
			crawlCool = mc.player.ticksExisted + 1200;
		}
		if (crawlPhase >= W_POUR && crawlFrom != null) { // water poured: take it back before anything else (it fills a tunnel)
			waterLeft = crawlFrom.up();
			waterLeftAt = mc.player.ticksExisted;
		}
		crawlPhase = 0;
		bot.keys.sneak(false);
		bot.keys.sprint(false);
	}

	private BlockPos waterLeft;
	private int waterLeftAt;

	/** A still water block within 2 of c and in reach, nearest you first, or null. */
	private BlockPos waterSourceNear(BlockPos c) {
		BlockPos best = null;
		double bd = 4.5 * 4.5;
		for (int dx = -2; dx <= 2; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -2; dz <= 2; dz++) {
			BlockPos p = c.add(dx, dy, dz);
			IBlockState st = mc.world.getBlockState(p);
			if (st.getMaterial() != Material.WATER || st.getValue(net.minecraft.block.BlockLiquid.LEVEL).intValue() != 0) continue;
			double d = mc.player.getDistanceSqToCenter(p);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	/** Water left behind by a crawl that didn't work out: pick it back up. @return true while at it */
	private boolean takeWaterBack() {
		if (waterLeft == null) return false;
		BlockPos src = waterSourceNear(waterLeft);
		if (src == null || mc.player.ticksExisted - waterLeftAt > 200 || !bot.inv.has(net.minecraft.init.Items.BUCKET)) {
			waterLeft = null;
			return false;
		}
		bot.keys.release();
		bot.action = "taking my water back";
		if ((mc.player.ticksExisted - waterLeftAt) % 5 == 0 && bot.inv.hold(net.minecraft.init.Items.BUCKET))
			bot.useLooking(src.getX() + 0.5, src.getY() + 0.5, src.getZ() + 0.5);
		return true;
	}

	private void crawlPhase(int p) {
		crawlPhase = p;
		crawlPhaseAt = mc.player.ticksExisted;
	}

	/** One tick of getting down into the crawl at the start of the tunnel. @return like follow(), or 3: busy at it */
	private int crawlSetup(Step s) {
		int now = mc.player.ticksExisted, t = now - crawlPhaseAt;
		if (!s.to.equals(crawlCell)) {
			crawlAbort(null);
			return 0;
		}
		if (now - crawlStartAt > 240) {
			crawlAbort("took too long getting down");
			return 0;
		}
		BlockPos door = crawlCell.up(), head = crawlFrom.up();
		if (mc.player.hurtTime == 9) System.out.println("[Speedrun] crawl: hurt getting down (phase " + crawlPhase + ", hp " + (int) mc.player.getHealth() + ", air " + mc.player.getAir() + ")");
		EnumFacing ahead = EnumFacing.getFacingFromVector(crawlCell.getX() - crawlFrom.getX(), 0, crawlCell.getZ() - crawlFrom.getZ());
		double cx = crawlCell.getX() + 0.5, cz = crawlCell.getZ() + 0.5;
		switch (crawlPhase) {
		case T_DIG:
		case W_DIG:
			for (BlockPos b : toClear(s)) {
				if (passable(b) || (Dig.gone(b) && !liquid(b))) continue;
				if (!breakable(b)) {
					crawlAbort("can't mine the way in");
					return -1;
				}
				bot.keys.release();
				bot.dig.mine(b);
				return 2;
			}
			bot.dig.stop();
			crawlPhase(crawlPhase == T_DIG ? T_PLACE : W_POUR);
			return 3;
		case T_PLACE: {
			if (mc.world.getBlockState(door).getBlock() == Blocks.TRAPDOOR) {
				crawlPhase(T_OPEN);
				return 3;
			}
			if (t > 40) {
				crawlAbort("couldn't put the trapdoor down");
				return 0;
			}
			if (t % 5 != 0) return 3;
			if (!bot.inv.hold(trapdoor())) {
				crawlAbort("no trapdoor");
				return 0;
			}
			bot.keys.release();
			// hung on a wall beside the head space, on its lower half: it goes in shut, in the bottom of the block
			EnumFacing[] walls = { ahead, ahead.rotateY(), ahead.rotateYCCW() };
			for (EnumFacing f : walls) {
				BlockPos w = door.offset(f);
				if (!mc.world.getBlockState(w).isNormalCube()) continue;
				EnumFacing side = f.getOpposite();
				net.minecraft.util.math.Vec3d hit = new net.minecraft.util.math.Vec3d(w.getX() + 0.5 + side.getFrontOffsetX() * 0.5, door.getY() + 0.25,
						w.getZ() + 0.5 + side.getFrontOffsetZ() * 0.5);
				face(hit.xCoord, hit.yCoord, hit.zCoord);
				borealis.client.util.PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
				mc.playerController.processRightClickBlock(mc.player, mc.world, w, side, hit, net.minecraft.util.EnumHand.MAIN_HAND);
				mc.player.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
				return 3;
			}
			crawlAbort("no wall to hang a trapdoor on");
			return 0;
		}
		case T_OPEN: {
			IBlockState ds = mc.world.getBlockState(door);
			if (ds.getBlock() != Blocks.TRAPDOOR) {
				crawlAbort("the trapdoor went");
				return 0;
			}
			if (ds.getValue(net.minecraft.block.BlockTrapDoor.OPEN).booleanValue()) {
				crawlPhase(T_STEP);
				return 3;
			}
			if (t > 40) {
				crawlAbort("couldn't open the trapdoor");
				return 0;
			}
			if (t % 5 == 0) bot.useOn(door, ahead.getOpposite());
			return 3;
		}
		case T_STEP: {
			double dx = cx - mc.player.posX, dz = cz - mc.player.posZ;
			if (Math.sqrt(dx * dx + dz * dz) < 0.15 && mc.player.onGround && feet().equals(crawlCell)) {
				bot.keys.release();
				crawlPhase(T_CLOSE);
				return 3;
			}
			if (t > 80) {
				crawlAbort("couldn't step under the trapdoor");
				return 0;
			}
			bot.keys.sneak(true); // slow, to stop in the middle
			moveToward(cx, cz, false);
			return 3;
		}
		case T_CLOSE: {
			if (crawling()) {
				bot.keys.release();
				bot.keys.sneak(false);
				crawlPhase = 0;
				System.out.println("[Speedrun] crawling: " + tunnelLength() + "-block tunnel (trapdoor)");
				return 1;
			}
			IBlockState ds = mc.world.getBlockState(door);
			if (ds.getBlock() != Blocks.TRAPDOOR || t > 40) {
				crawlAbort("the trapdoor didn't put me down");
				return 0;
			}
			bot.keys.release();
			bot.keys.sneak(false);
			if (ds.getValue(net.minecraft.block.BlockTrapDoor.OPEN).booleanValue() && t % 5 == 0) bot.useOn(door, EnumFacing.DOWN);
			return 3;
		}
		case W_POUR: {
			if (liquid(head)) {
				crawlPhase(W_SWIM);
				return 3;
			}
			if (t > 40) {
				crawlAbort("couldn't pour the water");
				return 0;
			}
			if (t % 5 != 0) return 3;
			if (!bot.inv.hold(net.minecraft.init.Items.WATER_BUCKET)) {
				crawlAbort("no water bucket");
				return 0;
			}
			bot.keys.release();
			EnumFacing[] walls = { ahead.rotateY(), ahead.rotateYCCW(), ahead.getOpposite() };
			for (EnumFacing f : walls) {
				BlockPos w = head.offset(f);
				if (!mc.world.getBlockState(w).isNormalCube()) continue;
				bot.useLooking(w.getX() + 0.5 - f.getFrontOffsetX() * 0.5, head.getY() + 0.5, w.getZ() + 0.5 - f.getFrontOffsetZ() * 0.5);
				return 3;
			}
			crawlAbort("no wall to pour water against");
			return 0;
		}
		case W_SWIM: {
			if (feet().equals(crawlCell) && mc.player.height < 1.0F) {
				bot.keys.release();
				crawlPhase(W_TAKE);
				return 3;
			}
			if (t > 80) {
				crawlAbort("couldn't swim into the gap");
				return 0;
			}
			// sprint in the water to swim flat, looking a little down so the swim heads into the gap
			face(cx, crawlCell.getY() + 0.3, cz);
			bot.keys.forward(true);
			bot.keys.sprint(true);
			bot.keys.jump(false);
			return 3;
		}
		case W_TAKE: {
			// the source it poured, wherever it ended up (not only the head space it aimed at)
			BlockPos src = waterSourceNear(head);
			if (src == null && crawling() && !mc.player.isInWater()) {
				bot.keys.release();
				crawlPhase = 0;
				System.out.println("[Speedrun] crawling: " + tunnelLength() + "-block tunnel (water)");
				return 1;
			}
			if (t > 80) {
				crawlAbort("the water didn't put me down");
				return 0;
			}
			bot.keys.release();
			if (src != null && t % 5 == 0 && bot.inv.hold(net.minecraft.init.Items.BUCKET)) bot.useLooking(src.getX() + 0.5, src.getY() + 0.5, src.getZ() + 0.5);
			return 3;
		}
		default:
			crawlPhase = 0;
			return 0;
		}
	}

	private int tunnelLength() {
		int n = 0;
		for (int i = idx; i < path.size(); i++) {
			Step t = path.get(i);
			if (t.type != WALK || t.to.getY() != crawlCell.getY()) break;
			n++;
		}
		return n;
	}

	// ---- world checks -----------------------------------------------------------------------

	static BlockPos feet() {
		return new BlockPos(mc.player.posX, mc.player.posY + 0.2, mc.player.posZ);
	}

	static boolean passable(BlockPos p) {
		IBlockState s = mc.world.getBlockState(p);
		Material m = s.getMaterial();
		return !m.blocksMovement() && !m.isLiquid() && m != Material.FIRE && m != Material.CACTUS && m != Material.WEB
				&& s.getBlock() != Blocks.END_PORTAL && s.getBlock() != Blocks.PORTAL
				&& thin(s.getCollisionBoundingBox(mc.world, p));
	}

	/** No hitbox, or one you walk over without noticing (a snow layer, a carpet). */
	private static boolean thin(net.minecraft.util.math.AxisAlignedBB bb) {
		return bb == Block.NULL_AABB || bb.maxY - bb.minY <= 0.13;
	}

	static boolean solid(BlockPos p) {
		IBlockState s = mc.world.getBlockState(p);
		Material m = s.getMaterial();
		return m.blocksMovement() && m != Material.LAVA && m != Material.CACTUS && s.getBlock() != Blocks.MAGMA;
	}

	static boolean liquid(BlockPos p) {
		return mc.world.getBlockState(p).getMaterial().isLiquid();
	}

	static boolean lava(BlockPos p) {
		return mc.world.getBlockState(p).getMaterial() == Material.LAVA;
	}

	/** Breaking it is fine: not bedrock or obsidian, nothing liquid would flow in. */
	static boolean breakable(BlockPos p) {
		if (!mc.world.isBlockLoaded(p, false)) return false;
		IBlockState s = mc.world.getBlockState(p);
		float h = s.getBlockHardness(mc.world, p);
		if (h < 0 || h > 20 || s.getMaterial().isLiquid()) return false;
		Block b = s.getBlock();
		if (b == Blocks.END_PORTAL_FRAME || b == Blocks.MOB_SPAWNER || b == Blocks.PORTAL || isSculk(b)) return false;
		for (EnumFacing f : EnumFacing._VALUES) {
			if (f == EnumFacing.DOWN) {
				if (lava(p.down())) return false;
				continue;
			}
			if (liquid(p.offset(f))) return false;
		}
		return true;
	}

	/** Sculk sensors and shriekers near the bot (refreshed by the bot): wake them and a warden comes. */
	static final List<BlockPos> sculk = new ArrayList<BlockPos>();

	private static final Map<Block, Boolean> SCULK = new HashMap<Block, Boolean>();

	static boolean isSculk(Block b) {
		Boolean v = SCULK.get(b);
		if (v == null) {
			ResourceLocation r = Block.REGISTRY.getNameForObject(b);
			String n = r == null ? "" : r.getResourcePath();
			v = Boolean.valueOf(n.equals("sculk_sensor") || n.equals("sculk_shrieker") || n.equals("calibrated_sculk_sensor"));
			SCULK.put(b, v);
		}
		return v.booleanValue();
	}

	/** Within d blocks of a sculk sensor or shrieker. */
	static boolean nearSculk(BlockPos p, double d) {
		for (int i = 0; i < sculk.size(); i++) {
			if (sculk.get(i).distanceSq(p) < d * d) return true;
		}
		return false;
	}

	/** Lava level with your legs or head, or right above (lava under you is a lava bridge). */
	private static boolean lavaBeside(BlockPos feet) {
		for (EnumFacing f : EnumFacing.HORIZONTALS) {
			if (lava(feet.offset(f)) || lava(feet.up().offset(f))) return true;
		}
		return lava(feet.up(2));
	}

	/** Lava 2 to 4 blocks under a spot: bridging over that air is one slip from death (bridge at lava level instead). */
	private static boolean lavaUnder(BlockPos t) {
		for (int k = 2; k <= 4; k++) {
			BlockPos b = t.down(k);
			if (lava(b)) return true;
			if (solid(b)) return false;
		}
		return false;
	}

	/** Walking a bridge out over lava now (time for fire resistance, if you have it). */
	boolean onLavaBridge() {
		if (path == null || idx >= path.size()) return false;
		Step s = path.get(idx);
		return s.type == BRIDGE && lava(s.to.down());
	}

	/** Lava right next to where you'd stand. */
	private static boolean nearLava(BlockPos feet) {
		if (lava(feet.down())) return true;
		for (EnumFacing f : EnumFacing.HORIZONTALS) {
			if (lava(feet.offset(f)) || lava(feet.up().offset(f))) return true;
		}
		return lava(feet.up(2));
	}

	// ---- search -----------------------------------------------------------------------------

	private Map<Block, Double> digCache;

	/** Rough cost (in steps) of breaking a block with your best tool, 0 if it's already clear. */
	private double clearCost(BlockPos p) {
		if (passable(p)) return 0;
		if (!breakable(p) || !noBreak.isEmpty() && noBreak.contains(p)) return -1;
		return stateCost(mc.world.getBlockState(p), p);
	}

	private double stateCost(IBlockState s, BlockPos p) {
		Double c = digCache.get(s.getBlock());
		if (c == null) {
			float h = s.getBlockHardness(mc.world, p);
			float best = 1;
			boolean harvest = s.getMaterial().isToolNotRequired();
			for (int i = 0; i < 36; i++) {
				ItemStack st = mc.player.inventory.getStackInSlot(i);
				if (InvUtil.isEmpty(st)) continue;
				best = Math.max(best, st.getStrVsBlock(s));
				if (st.canHarvestBlock(s)) harvest = true;
			}
			double ticks = h * (harvest ? 30 : 100) / best;
			c = Double.valueOf(1.0 + ticks / 6.0 + (s.getBlock() instanceof BlockFalling ? 4 : 0));
			digCache.put(s.getBlock(), c);
		}
		return c.doubleValue();
	}

	private static final class Node implements Comparable<Node> {
		final BlockPos pos;
		final double cost, est;

		Node(BlockPos pos, double cost, double est) {
			this.pos = pos;
			this.cost = cost;
			this.est = est;
		}

		public int compareTo(Node o) {
			return Double.compare(cost + est, o.cost + o.est);
		}
	}

	private static final EnumFacing[] DIRS = EnumFacing.HORIZONTALS;

	List<Step> find(Goal goal, BlockPos hint, int maxNodes) {
		digCache = new HashMap<Block, Double>();
		BlockPos start = feet();
		// in the air above the ground (mid-jump, mid-drop): plan from where you'll land, up to 3 below
		for (int k = 1; k <= 3 && !solid(start.down()) && passable(start.down()); k++) {
			if (solid(start.down(2))) {
				start = start.down();
				break;
			}
			if (!passable(start.down(2))) break;
			start = start.down();
		}
		if (!solid(start.down())) start = feet();
		partial = false;
		// longer drops when healthy: a fall of n blocks costs n - 3 health; keep 12 after it
		float hp = mc.player.getHealth();
		maxDrop = maxCost > 0 ? 4 : hp >= 16 ? 8 : hp >= 14 ? 6 : 4;
		// a block of height costs what digging down through stone (netherrack) costs, not a step's worth:
		// priced like a step, a deep goal had the search spend itself on the ground all around first
		downCost = 0.75 * (1.5 + stateCost((mc.player.dimension == -1 ? Blocks.NETHERRACK : Blocks.STONE).getDefaultState(), start));
		if (goal.reached(start)) return new ArrayList<Step>();
		boolean blocks = bot.inv.blockCount() > 0;
		PriorityQueue<Node> open = new PriorityQueue<Node>();
		Map<BlockPos, Step> came = new HashMap<BlockPos, Step>();
		Map<BlockPos, Double> best = new HashMap<BlockPos, Double>();
		open.add(new Node(start, 0, est(start, hint)));
		best.put(start, 0.0);
		BlockPos closest = start;
		double closestEst = est(start, hint);
		int expanded = 0;
		List<Step> moves = new ArrayList<Step>(12);
		double[] costs = new double[12];
		while (!open.isEmpty() && expanded++ < maxNodes) {
			Node n = open.poll();
			if (n.cost > best.get(n.pos)) continue;
			if (goal.reached(n.pos)) return rebuild(came, n.pos);
			if (maxCost > 0 && n.cost > maxCost) continue; // too far for a short trip
			if (n.est < closestEst) {
				closestEst = n.est;
				closest = n.pos;
			}
			moves.clear();
			int k = expand(n.pos, blocks, moves, costs);
			if (expanded == 1) startMoves = k;
			for (int i = 0; i < k; i++) {
				Step st = moves.get(i);
				double c = n.cost + costs[i];
				Double old = best.get(st.to);
				if (old != null && old <= c) continue;
				best.put(st.to, c);
				came.put(st.to, st);
				open.add(new Node(st.to, c, est(st.to, hint)));
			}
		}
		// ran out: go as far toward the goal as we got, then look again from there
		if (maxCost <= 0 && hint != null && !closest.equals(start) && est(start, hint) - closestEst > 2) {
			partial = true;
			return rebuild(came, closest);
		}
		return null;
	}

	/** Deepest drop the search may plan this time (4 = falls of up to 3 blocks, no damage). */
	private int maxDrop = 4;

	private int expand(BlockPos n, boolean blocks, List<Step> out, double[] costs) {
		int k = 0;
		for (EnumFacing d : DIRS) {
			BlockPos t = n.offset(d);
			if (!mc.world.isBlockLoaded(t, false)) continue;
			if (!banned.isEmpty() && (banned.contains(t) || banned.contains(t.down()) || banned.contains(t.up()))) continue;
			if (!sculk.isEmpty() && nearSculk(t, 8)) continue;
			// same level
			double c1 = clearCost(t), c2 = clearCost(t.up());
			if (c1 >= 0 && c2 >= 0 && !nearLava(t)) {
				if (solid(t.down())) {
					out.add(new Step(n, t, WALK));
					costs[k++] = 1 + c1 + c2;
				} else if (c1 == 0 && c2 == 0) {
					// step off and land 1 to 3 blocks lower (a 3 block fall does no damage)
					boolean dropped = false;
					for (int dy = 1; dy <= maxDrop; dy++) {
						BlockPos below = t.down(dy);
						if (!passable(below)) {
							if (liquid(below)) break;
							if (solid(below) && dy > 1 && !nearLava(t.down(dy - 1)) && !banned.contains(t.down(dy - 1))) {
								out.add(new Step(n, t.down(dy - 1), DROP));
								costs[k++] = 1 + dy * 0.4 + (dy > 4 ? (dy - 4) * 6 : 0); // a fall that hurts: only when there's no better way
								dropped = true;
							}
							break;
						}
					}
					if (!dropped && blocks && mc.world.getBlockState(t.down()).getMaterial().isReplaceable() && !liquid(t.down()) && !lavaUnder(t)) {
						out.add(new Step(n, t, BRIDGE));
						costs[k++] = 4;
					}
				}
			} else if (blocks && c1 == 0 && c2 == 0 && lava(t.down()) && !lavaBeside(t) && !liquid(t) && !liquid(t.up())) {
				// lava bridge: a block put into the lava under the next spot, walked on sneaking. Lava only
				// under you, none level with your legs or head; costs more than going round on land
				out.add(new Step(n, t, BRIDGE));
				costs[k++] = 7;
			}
			// one up
			BlockPos u = t.up();
			if (solid(t) || clearCost(t) > 0) {
				double h = clearCost(n.up(2)), a = clearCost(u), b = clearCost(u.up());
				if (h >= 0 && a >= 0 && b >= 0 && !nearLava(u) && (solid(t) || blocks)) {
					if (solid(t)) {
						out.add(new Step(n, u, UP));
						costs[k++] = 2 + h + a + b;
					}
				}
			}
		}
		// straight up and straight down
		double head = clearCost(n.up(2));
		// (not a pillar it got stuck on before, and not from in water: you can't jump a whole block out of it)
		if (blocks && head >= 0 && !nearLava(n.up()) && !banned.contains(n.up())
				&& !mc.world.getBlockState(n).getMaterial().isLiquid()) {
			out.add(new Step(n, n.up(), PILLAR));
			costs[k++] = 5 + head;
		}
		BlockPos dn = n.down();
		if (dn.getY() > 4 && solid(dn) && breakable(dn) && solid(dn.down()) && !nearLava(dn) && !noBreak.contains(dn) && !banned.contains(dn)) {
			out.add(new Step(n, dn, DOWN));
			costs[k++] = 1.5 + clearCost(dn);
		}
		return k;
	}

	/** Cost of a block of height to go down (set per search from your pickaxe; see find). */
	private double downCost = 3;

	private double est(BlockPos p, BlockPos hint) {
		if (hint == null) return 0;
		double dx = p.getX() - hint.getX(), dy = p.getY() - hint.getY(), dz = p.getZ() - hint.getZ();
		return Math.sqrt(dx * dx + dz * dz) * 1.1 + (dy > 0 ? dy * downCost : -dy * 2.0);
	}

	private static List<Step> rebuild(Map<BlockPos, Step> came, BlockPos end) {
		List<Step> l = new ArrayList<Step>();
		for (Step s = came.get(end); s != null; s = came.get(s.from)) l.add(s);
		Collections.reverse(l);
		return l;
	}
}
