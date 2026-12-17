package borealis.client.speedrun;

import java.util.HashSet;
import java.util.Set;

import borealis.client.util.BlockUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/** Everything the speedrun bot's stages share: keys, digging, getting around, items. */
final class Bot {

	private static final Minecraft mc = Minecraft.getMinecraft();

	final Keys keys = new Keys();
	final Dig dig = new Dig();
	final Inv inv = new Inv();
	final Nav nav = new Nav(this);
	/** Jump while sprinting down long straight runs (the Sprint-jump setting). */
	boolean sprintJump = true;
	final Craft craft = new Craft(this);
	final Fight fight = new Fight(this);

	/** Use only blocks you could have seen (Knows the world off). */
	boolean seenOnly;
	String action = "";

	final Set<BlockPos> skip = new HashSet<BlockPos>();
	final Set<Integer> skipItems = new HashSet<Integer>();
	private BlockPos target, obstacle;
	private int targetTicks;
	/**
	 * The ore vein or tree being mined: its blocks already broken. The next block is one touching
	 * them (the rest of this tree, the rest of this vein) before any other, nearer or not.
	 */
	private final java.util.ArrayList<BlockPos> vein = new java.util.ArrayList<BlockPos>();
	private boolean targetVein, veinOnly;
	private Scan.Want veinWant;
	private int veinTicks;
	/** Blocks mined out of veins and trees (the status line). */
	int veinBlocks;
	private EntityItem itemTarget;
	/** When gold was last thrown to a piglin (player ticks): leave gold on the ground alone a while. */
	int goldThrownAt = -1000;
	private int itemTicks;

	void reset() {
		keys.releaseAll();
		dig.stop();
		nav.reset();
		craft.reset();
		fight.reset();
		target = null;
		itemTarget = null;
		vein.clear();
		veinWant = null;
	}

	/** Ore and logs come in veins and trees: those are mined out whole. */
	static boolean veinKind(net.minecraft.block.state.IBlockState s) {
		net.minecraft.block.Block b = s.getBlock();
		if (Inv.isLog(b) || b instanceof net.minecraft.block.BlockOre || b instanceof net.minecraft.block.BlockRedstoneOre) return true;
		net.minecraft.block.Block[] d = net.minecraft.backport.v1_17.Backport117.DEEPSLATE_ORES;
		if (d != null) for (net.minecraft.block.Block x : d) if (x != null && b == x) return true;
		return b == net.minecraft.init.Blocks.QUARTZ_ORE;
	}

	/** You have a tool that gets this block's drop (a stone pickaxe for iron...). */
	static boolean canHarvest(net.minecraft.block.state.IBlockState s) {
		if (s.getMaterial().isToolNotRequired()) return true;
		for (int i = 0; i < 36; i++) {
			net.minecraft.item.ItemStack st = mc.player.inventory.getStackInSlot(i);
			if (!borealis.client.util.InvUtil.isEmpty(st) && st.canHarvestBlock(s)) return true;
		}
		return false;
	}

	/** The nearest wanted block touching (sides, edges or corners) what's been mined of this vein, within 8. */
	private BlockPos veinNext(Scan.Want w) {
		BlockPos best = null;
		double bd = 8 * 8;
		BlockPos m = new BlockPos(0, 0, 0); // BlockPos is mutable here (setPos)
		for (int i = vein.size() - 1; i >= 0 && i >= vein.size() - 48; i--) {
			BlockPos v = vein.get(i);
			for (int dx = -1; dx <= 1; dx++)
				for (int dy = -1; dy <= 1; dy++)
					for (int dz = -1; dz <= 1; dz++) {
						m.setPos(v.getX() + dx, v.getY() + dy, v.getZ() + dz);
						if (skip.contains(m) || !w.is(mc.world.getBlockState(m), m)) continue;
						if (seenOnly && !Scan.exposed(m)) continue;
						double d = mc.player.getDistanceSq(m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5);
						if (d < bd) {
							bd = d;
							best = new BlockPos(m.getX(), m.getY(), m.getZ());
						}
					}
		}
		return best;
	}

	/**
	 * The rest of the ore vein last mined, while any of it is left close by and the tool can
	 * break it (the stage only needed 3, the vein has 7: all 7). @return true while at it.
	 */
	boolean finishVein() {
		if (vein.isEmpty() || veinWant == null || Inv.isLog(mc.world.getBlockState(vein.get(vein.size() - 1)).getBlock())) return false;
		if (++veinTicks > 1200) { // a minute on the leftovers: enough
			vein.clear();
			return false;
		}
		veinOnly = true;
		int y = (int) mc.player.posY;
		int g = gather(veinWant, 12, y - 10, y + 10);
		veinOnly = false;
		if (g == NONE) {
			vein.clear();
			return false;
		}
		if (obstacle == null && (action == null || !action.startsWith("picking up"))) action = action + " (the rest of the vein)"; // not for a stone in the way
		return true;
	}

	/** The next block to mine: the rest of this tree or vein first, else the nearest. Null: none. */
	private BlockPos pick(Scan.Want fw, int radius, int minY, int maxY) {
		BlockPos t = vein.isEmpty() ? null : veinNext(fw);
		pickedFromVein = t != null;
		if (t != null) return t;
		if (veinOnly) return null;
		// nothing of the kind in range a moment ago: don't scan the whole area again every tick while exploring
		long key = ((long) radius << 24) ^ ((long) (minY + 1024) << 12) ^ (maxY + 1024);
		int now = mc.player.ticksExisted;
		Integer at = noneAt.get(key);
		if (at != null && now - at.intValue() >= 0 && now - at.intValue() < 10) return null;
		BlockPos r = Scan.nearest(fw, radius, minY, maxY, seenOnly, skip);
		if (noneAt.size() > 256) noneAt.clear(); // windows that follow your height make new keys
		if (r == null) noneAt.put(key, now);
		else noneAt.remove(key);
		return r;
	}

	private boolean pickedFromVein, targetFromVein;
	private final java.util.HashMap<Long, Integer> noneAt = new java.util.HashMap<Long, Integer>();

	private void setTarget(BlockPos t, Scan.Want want) {
		if (!pickedFromVein) { // not part of the vein or tree being mined: a new one starts
			vein.clear();
			veinTicks = 0;
		}
		if (!pickedFromVein) {
			BlockPos me = Nav.feet();
			System.out.println("[Speedrun] target " + mc.world.getBlockState(t).getBlock().getLocalizedName() + " at " + t.getX() + " " + t.getY() + " "
					+ t.getZ() + ", " + Math.round(Math.sqrt(Scan.dist(me, t))) + " blocks (bot at " + me.getX() + " " + me.getY() + " " + me.getZ() + ")");
		}
		target = t;
		targetFromVein = pickedFromVein;
		targetTicks = 0;
		targetVein = veinKind(mc.world.getBlockState(t));
		if (targetVein) veinWant = want;
	}

	static double eyeDist(BlockPos feet, BlockPos b) {
		double dx = feet.getX() + 0.5 - (b.getX() + 0.5), dy = feet.getY() + 1.62 - (b.getY() + 0.5), dz = feet.getZ() + 0.5 - (b.getZ() + 0.5);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	double eyeDist(BlockPos b) {
		double dx = mc.player.posX - (b.getX() + 0.5), dy = mc.player.posY + mc.player.getEyeHeight() - (b.getY() + 0.5),
				dz = mc.player.posZ - (b.getZ() + 0.5);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Places the held block at p against any solid neighbour in reach. */
	boolean place(BlockPos p) {
		return BlockUtil.place(p, true);
	}

	/** Right-clicks a block's face with what you hold (flint and steel, eyes of ender...). */
	void useOn(BlockPos p, EnumFacing face) {
		Vec3d hit = new Vec3d(p.getX() + 0.5 + face.getFrontOffsetX() * 0.5, p.getY() + 0.5 + face.getFrontOffsetY() * 0.5,
				p.getZ() + 0.5 + face.getFrontOffsetZ() * 0.5);
		Nav.face(hit.xCoord, hit.yCoord, hit.zCoord);
		PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
		mc.playerController.processRightClickBlock(mc.player, mc.world, p, face, hit, EnumHand.MAIN_HAND);
		mc.player.swingArm(EnumHand.MAIN_HAND);
	}

	/** Uses the held item while looking at a point (buckets aim where you look). */
	void useLooking(double x, double y, double z) {
		Nav.face(x, y, z);
		PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
		mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
	}

	/** What a ray from your eyes to a point hits first (liquids count when withLiquids). */
	static RayTraceResult ray(Vec3d to, boolean withLiquids) {
		Vec3d eyes = new Vec3d(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ);
		return mc.world.rayTraceBlocks(eyes, to, withLiquids, !withLiquids, false);
	}

	static final int RUNNING = 0, DONE = 1, NONE = 2;

	/** A block worth mining: nothing it would let lava onto you, and its drop won't land in lava. */
	static boolean safeToMine(BlockPos p) {
		for (EnumFacing f : EnumFacing._VALUES) {
			if (f == EnumFacing.DOWN) continue;
			if (Nav.lava(p.offset(f))) return false;
		}
		return !Nav.lava(p.down()) && !(Nav.liquid(p.down()) && Nav.liquid(p.down(2)));
	}

	/**
	 * Mines the nearest wanted block and picks up what drops. RUNNING while busy,
	 * NONE when there's none to find nearby.
	 */
	int gather(Scan.Want want, int radius, int minY, int maxY) {
		gatherAt = mc.player.ticksExisted;
		if (target != null && targetTicks > 1200) { // a minute on one block: forget it
			skip.add(target);
			target = null;
		}
		if (pickUpDrops()) {
			if (target != null) targetTicks++;
			return RUNNING;
		}
		if (target != null && (Dig.gone(target) || skip.contains(target))) {
			if (targetVein && Dig.gone(target)) {
				vein.add(target);
				veinBlocks++;
				if (vein.size() > 96) vein.remove(0);
			}
			target = null;
		}
		final Scan.Want w = want;
		Scan.Want fw = new Scan.Want() {
			public boolean is(net.minecraft.block.state.IBlockState s, BlockPos p) {
				return w.is(s, p) && safeToMine(p) && (Nav.sculk.isEmpty() || !Nav.nearSculk(p, 10))
						&& (!veinKind(s) || canHarvest(s));
			}
		};
		// a block picked by another kind of gathering (the diamond being dug to, when this call looks
		// for gold on the way): leave it and its digging alone unless there's one of this kind to take
		// instead. Dropping it every time stopped the dig each tick (the gold check runs every tick),
		// so the block under the bot started over every tick and never broke: no digging down at all
		if (target != null && !want.is(mc.world.getBlockState(target), target)) {
			BlockPos mine = pick(fw, radius, minY, maxY);
			if (mine == null) return NONE;
			dig.stop();
			obstacle = null;
			setTarget(mine, want);
		}
		if (target == null) {
			BlockPos mine = pick(fw, radius, minY, maxY);
			if (mine == null) return NONE;
			setTarget(mine, want);
		}
		if (++targetTicks > 1200) { // a minute on one block: forget it
			skip.add(target);
			target = null;
			return RUNNING;
		}
		final BlockPos t = target;
		if (eyeDist(t) <= 4.3 && mc.player.onGround) {
			keys.release();
			if (dig.ticks() > 400) {
				skip.add(t);
				dig.stop();
				target = null;
				return RUNNING;
			}
			// something in the way (it would drop where you can't get it): dig through that first
			BlockPos hit = t;
			if (obstacle != null && !Dig.gone(obstacle) && eyeDist(obstacle) <= 4.5) {
				action = "mining " + mc.world.getBlockState(obstacle).getBlock().getLocalizedName();
				dig.mine(obstacle); // keep at it: switching blocks starts the break over
				return RUNNING;
			}
			obstacle = null;
			RayTraceResult r = ray(new Vec3d(t.getX() + 0.5, t.getY() + 0.5, t.getZ() + 0.5), false);
			if (r != null && r.typeOfHit == RayTraceResult.Type.BLOCK && r.getBlockPos() != null && !r.getBlockPos().equals(t)) {
				BlockPos o = r.getBlockPos();
				if (!Nav.breakable(o) || !safeToMine(o)) {
					skip.add(t);
					target = null;
					return RUNNING;
				}
				hit = o;
				obstacle = o;
			}
			action = "mining " + mc.world.getBlockState(hit).getBlock().getLocalizedName();
			dig.mine(hit);
			return RUNNING;
		}
		// on a long way to it: a much nearer one now (passed on the way, or the route came round
		// near another): go to that instead. Only a new find, not the rest of a vein
		if (targetTicks % 40 == 0 && !targetFromVein && eyeDist(t) > 8) {
			BlockPos alt = pick(fw, radius, minY, maxY);
			BlockPos me = Nav.feet();
			if (alt != null && !pickedFromVein && !alt.equals(t) && Scan.dist(me, alt) * 4 <= Scan.dist(me, t)) {
				dig.stop();
				obstacle = null;
				System.out.println("[Speedrun] a nearer one on the way");
				setTarget(alt, want);
				return RUNNING;
			}
		}
		action = "going to " + mc.world.getBlockState(t).getBlock().getLocalizedName();
		int g = nav.go("gather" + t, new Nav.Goal() {
			public boolean reached(BlockPos feet) {
				return eyeDist(feet, t) <= 4.0;
			}
		}, t);
		// "there" by the route's measure (from the middle of the block you stand on) but not in reach
		// from where you really are (up to half a block off): it would stand still for good. Give it up
		if (g == Nav.ARRIVED && !(eyeDist(t) <= 4.3 && mc.player.onGround)) {
			if (++arrivedFar > 40) {
				System.out.println("[Speedrun] at " + t.getX() + " " + t.getY() + " " + t.getZ() + " by the route but out of reach: leaving it");
				g = Nav.FAILED;
			}
		} else arrivedFar = 0;
		if (g == Nav.FAILED || nav.gaveUp()) {
			skip.add(t);
			target = null;
			nav.reset();
			arrivedFar = 0;
		}
		return RUNNING;
	}

	private int arrivedFar;
	/** When gather() and Nav.go() last ran (player ticks), for the stall report. */
	int gatherAt;

	/** What the gathering is up to, for the stall report. */
	String why() {
		int now = mc.player.ticksExisted;
		return "gather " + (now - gatherAt) + " ticks ago, route " + (now - nav.goAt) + " ticks ago, target "
				+ (target == null ? "none" : target.getX() + "," + target.getY() + "," + target.getZ() + " for " + targetTicks + " (eyes " + Math.round(eyeDist(target) * 10) / 10.0 + ")")
				+ ", item " + (itemTarget == null ? "none" : itemTarget.getEntityItem().getDisplayName() + " for " + itemTicks) + ", onGround " + mc.player.onGround
				+ ", arrivedFar " + arrivedFar;
	}

	/** How close the bot has got to the item it's after, and when it last got closer. */
	private double itemBest;
	private int itemBestAt;

	/** In pickup range of an item from where your feet are (your box grows a block sideways, half a block up and down). */
	private static boolean inReach(BlockPos feet, EntityItem it) {
		return Math.abs(feet.getX() + 0.5 - it.posX) <= 0.9 && Math.abs(feet.getZ() + 0.5 - it.posZ) <= 0.9 && it.posY >= feet.getY() - 0.35
				&& it.posY <= feet.getY() + 2.0;
	}

	/** Straight under you with only air between: you're dropping onto it anyway (digging down). */
	private static boolean fallingOnto(EntityItem it) {
		if (Math.abs(it.posX - mc.player.posX) > 0.7 || Math.abs(it.posZ - mc.player.posZ) > 0.7) return false;
		if (it.posY > mc.player.posY + 0.5 || it.posY < mc.player.posY - 4) return false;
		BlockPos feet = Nav.feet();
		for (int y = feet.getY() - 1; y > (int) Math.floor(it.posY); y--) {
			if (!Nav.passable(new BlockPos(feet.getX(), y, feet.getZ()))) return false;
		}
		return true;
	}

	/**
	 * Goes over to dropped items close by, digging through a block or two when that's the way
	 * (an item in a hole, under a ledge). Short trips only: an item more than a few steps of
	 * work away is left, at once. @return true while doing that.
	 */
	boolean pickUpDrops() {
		if (itemTarget != null && (itemTarget.isDead || ++itemTicks > 160)) {
			if (!itemTarget.isDead) skipItems.add(itemTarget.getEntityId());
			itemTarget = null;
		}
		if (itemTarget == null) {
			double bd = 7 * 7;
			boolean plenty = inv.blockCount() >= 64;
			for (Entity e : mc.world.loadedEntityList) {
				if (!(e instanceof EntityItem) || e.isDead || skipItems.contains(e.getEntityId())) continue;
				net.minecraft.item.ItemStack st = ((EntityItem) e).getEntityItem();
				if (Inv.isJunk(st)) continue;
				if (st.getItem() == net.minecraft.init.Items.GOLD_INGOT && mc.player.ticksExisted - goldThrownAt < 300) continue; // the piglins' gold
				if (plenty && Inv.BUILD.is(st)) continue; // cobblestone, dirt...: enough already, not worth a trip
				double d = mc.player.getDistanceSqToEntity(e);
				if (d < bd && Math.abs(e.posY - mc.player.posY) < 4) {
					bd = d;
					itemTarget = (EntityItem) e;
				}
			}
			itemTicks = 0;
			itemBest = Double.MAX_VALUE;
			itemBestAt = 0;
			if (itemTarget == null) return false;
		}
		final EntityItem it = itemTarget;
		// on its way to you already: in reach (it gets picked up once its pickup delay is over), or
		// right under you while you dig down onto it. Keep at the job instead of stopping for it
		if (inReach(Nav.feet(), it) || fallingOnto(it) || nav.digging()) return false;
		double d = mc.player.getDistanceSqToEntity(it);
		if (d < itemBest - 0.05) {
			itemBest = d;
			itemBestAt = itemTicks;
		} else if (itemTicks - itemBestAt > 40 && dig.ticks() == 0) { // two seconds without getting closer
			leaveItem(it);
			return false;
		}
		if (itemTicks == 0) dig.stop(); // only when switching to a new item: stopping every tick made a block nav was digging start over each tick
		final BlockPos at = new BlockPos(it.posX, it.posY + 0.3, it.posZ);
		action = "picking up items";
		String key = "item" + it.getEntityId() + at;
		int g;
		nav.maxCost = 16; // a short trip: a few steps, a block or two to dig through
		try {
			g = nav.go(key, new Nav.Goal() {
				public boolean reached(BlockPos feet) {
					return inReach(feet, it);
				}
			}, at);
		} finally {
			nav.maxCost = 0;
		}
		if (g == Nav.RUNNING && nav.noWay(key)) g = Nav.FAILED; // too much work to get to: leave it at once
		if (g == Nav.FAILED || nav.gaveUp()) {
			leaveItem(it);
			return false;
		}
		return g == Nav.RUNNING;
	}

	private void leaveItem(EntityItem it) {
		skipItems.add(it.getEntityId());
		itemTarget = null;
		nav.reset();
	}

	private int exploreDir;
	private BlockPos exploreTo;

	/** explore() height for things that live on top (animals, trees, sheep, endermen): never through the ground. */
	static final int SURFACE = -2;
	private String exploreWhat = "";
	private boolean exploreUp;

	/**
	 * Nothing useful in sight: head off somewhere new. y = the height to stay near, -1 for any, or
	 * SURFACE to stay on top of the ground (out of a cave or mine first). what = what it's looking for.
	 */
	void explore(int y, String what) {
		BlockPos feet = Nav.feet();
		if (y == SURFACE && mc.player.dimension != 0) y = -1; // the nether and the end have no sky to head for
		final boolean surface = y == SURFACE;
		if (!what.equals(exploreWhat)) {
			exploreWhat = what;
			exploreTo = null;
			System.out.println("[Speedrun] exploring for " + what);
		}
		// under the ground and after something that lives on top: up to the surface first, straight above
		boolean buried = surface && Scan.buried(feet);
		if (buried != exploreUp) {
			exploreUp = buried;
			exploreTo = null;
		}
		// far above the height wanted (diamonds, cave lava down at y 11): a short way out and down, so
		// the route is a steady way down instead of a walk over the top
		boolean descend = y >= 0 && feet.getY() - y > 6;
		final int fy = y;
		if (exploreTo == null || Math.abs(exploreTo.getX() - feet.getX()) + Math.abs(exploreTo.getZ() - feet.getZ()) < 6
				&& (y < 0 || Math.abs(feet.getY() - y) <= 3) && !buried) {
			if (buried) {
				int sy = Math.max(Scan.surfaceY(feet.getX(), feet.getZ()), Scan.groundAround(feet));
				exploreTo = new BlockPos(feet.getX(), sy > feet.getY() ? sy : feet.getY() + 8, feet.getZ());
			} else {
				// keep going the same way (new ground every hop); turn only when that way failed
				if (exploreFailed) exploreDir = (exploreDir + 3) % 8;
				exploreFailed = false;
				double a = exploreDir * Math.PI / 4, r = descend ? 12 : 48;
				int tx = (int) Math.floor(feet.getX() + Math.cos(a) * r), tz = (int) Math.floor(feet.getZ() + Math.sin(a) * r);
				int ty = y >= 0 ? y : feet.getY();
				if (surface) { // on the ground over there, not into the side of a hill at the height you're at now
					int sy = Scan.surfaceY(tx, tz);
					if (sy > 0) ty = sy;
				}
				exploreTo = new BlockPos(tx, ty, tz);
			}
		}
		final BlockPos t = exploreTo;
		action = (buried ? "heading up to the surface, looking for " : descend ? "digging down to y " + y + ", looking for " : "exploring, looking for ") + what;
		final boolean up = buried;
		// (the route search asks this of every spot it tries: the costly look-up only near the top)
		final int topY = up ? Math.max(t.getY() - 3, feet.getY() + 1) : 0;
		int g = nav.go("explore" + t, new Nav.Goal() {
			public boolean reached(BlockPos feet) {
				if (up) return feet.getY() >= topY && !Scan.buried(feet); // out on top: look around from there
				// at that height too, when one was asked for (it used to count as there on the surface above it)
				return Math.abs(feet.getX() - t.getX()) + Math.abs(feet.getZ() - t.getZ()) < 6
						&& (fy < 0 || Math.abs(feet.getY() - fy) <= 3) && !(surface && Scan.buried(feet));
			}
		}, t);
		if (g == Nav.FAILED || nav.gaveUp()) {
			exploreTo = null;
			exploreFailed = true;
			nav.reset();
		}
	}

	private boolean exploreFailed;

	/** Walks until within dist of p (eyes to block centre). */
	int goNear(final BlockPos p, final double dist, String why) {
		action = why;
		return nav.go("near" + p + dist, new Nav.Goal() {
			public boolean reached(BlockPos feet) {
				return eyeDist(feet, p) <= dist;
			}
		}, p);
	}
}
