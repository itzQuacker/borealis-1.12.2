package borealis.client.module.world;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.BlockUtil;
import borealis.client.util.CommandModule;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import borealis.client.util.WalkUtil;
import borealis.client.util.CombatUtil;
import borealis.client.util.PathFinder;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * Clears every block inside a box. Turn it on, hold a stick and click one
 * corner block, then the opposite corner: it mines everything in between
 * (a flat square/rectangle or a full box). Clicking with the stick never
 * breaks the block. ".miner pos1 / pos2" still work too.
 * Mines from the top layer down so nothing falls on you.
 */
public class AreaMiner extends Module implements CommandModule {

	public static AreaMiner INSTANCE;

	private final Setting stickSelect = addCheck("Select with stick", true);
	private final Setting newArea = addCheck("New area each time", true);
	private final Setting walk = addCheck("Walk to blocks", true);
	private final Setting fast = addCheck("No break delay", true);
	private final Setting collect = addCheck("Pick up drops", true);
	private final Setting avoidLava = addCheck("Avoid lava", true);
	private final Setting stopFull = addCheck("Stop when inventory full", true);
	private final Setting saveTool = addCheck("Don't break tools", true);
	private final Setting skipLiquids = addCheck("Skip liquids", true);
	private final Setting showBox = addCheck("Show box", true);

	private BlockPos pos1, pos2;
	private BlockPos current;
	private int layer = Integer.MIN_VALUE;
	private int scanTimer;
	private BlockPos walkTarget;
	private int left;
	private boolean selecting; // waiting for the two stick clicks
	/** Blocks we gave up on (protected, out of reach...) for this run. */
	private final java.util.Set<BlockPos> skipped = new java.util.HashSet<BlockPos>();
	private int miningTicks, total, mined, walkStuckTicks;
	private double lastWalkDist;
	private BlockPos walkingTo;
	private BlockPos breaking; // block we're currently hitting
	private int blockedTicks;  // crosshair stuck on something outside the area
	private static final double MINE_REACH = 4.3, COMFORT = 3.2;
	private int lostTicks;
	/** Both corners were just set with .miner pos1 / pos2. */
	private boolean typedArea;
	/** Blocks closer than this (in blocks) to the best one count as a tie: one is picked at random. */
	private static final double TIE = 0.75;
	private final java.util.List<BlockPos> ties = new java.util.ArrayList<BlockPos>();
	private final java.util.Random rng = new java.util.Random();
	// walking along a found path
	private java.util.List<BlockPos> path;
	private int pathIdx, pathTicks, pathFails;
	private BlockPos pathFor;
	private boolean keysHeld;
	private final java.util.Set<Integer> skippedItems = new java.util.HashSet<Integer>();
	private int collectTicks;
	private boolean finishing; // area is mined, just collecting what's left

	public AreaMiner() {
		super("AreaMiner", "Click two corners with a stick and it mines everything between", Category.BAGEL);
		INSTANCE = this;
	}

	private static boolean holdingStick() {
		return mc.player != null && mc.player.getHeldItemMainhand().getItem() == Items.STICK;
	}

	/** True while a stick click should pick a corner instead of hitting the block. */
	public static boolean selectingWithStick() {
		return INSTANCE != null && INSTANCE.isToggled() && INSTANCE.selecting && holdingStick();
	}

	/** Called by the game when you left-click a block; returns true if it was used as a corner. */
	public static boolean onStickClick(BlockPos p) {
		if (!selectingWithStick()) return false;
		INSTANCE.corner(p);
		return true;
	}

	private void corner(BlockPos p) {
		if (pos1 == null) {
			pos1 = p;
			PlayerUtil.chat("§aCorner 1§7 set at §f" + p.getX() + " " + p.getY() + " " + p.getZ() + "§7. Now click the opposite corner.");
		} else {
			pos2 = p;
			save();
			selecting = false;
			layer = Integer.MIN_VALUE;
			PlayerUtil.chat("§aCorner 2§7 set. Mining §f" + sizeText() + "§7 (" + volume() + " blocks)...");
		}
	}

	private int volume() {
		return (maxX() - minX() + 1) * (maxY() - minY() + 1) * (maxZ() - minZ() + 1);
	}

	public String command() {
		return "miner";
	}

	public String usage() {
		return ".miner pos1 | pos2 [x y z, ~ = relative] | clear | info";
	}

	public void onCommand(String[] a) {
		String sub = a.length > 0 ? a[0].toLowerCase() : "info";
		if (sub.equals("pos1") || sub.equals("pos2")) {
			BlockPos p = a.length >= 4 ? typed(a[1], a[2], a[3]) : lookedAtOrFeet();
			if (sub.equals("pos1")) pos1 = p;
			else pos2 = p;
			save();
			PlayerUtil.chat("Miner " + sub + " set to §f" + p.getX() + " " + p.getY() + " " + p.getZ());
			layer = Integer.MIN_VALUE;
			if (pos1 != null && pos2 != null) {
				selecting = false;
				typedArea = true; // use these corners next time instead of asking for stick clicks
			}
		} else if (sub.equals("clear")) {
			pos1 = pos2 = null;
			save();
			PlayerUtil.chat("Miner area cleared");
		} else if (pos1 == null || pos2 == null) {
			PlayerUtil.chat("Set both corners: §f.miner pos1§7 and §f.miner pos2");
		} else {
			PlayerUtil.chat("Area " + sizeText() + ", about §f" + left + "§7 blocks left");
		}
	}

	/** ".miner pos1 10 64 -20" or relative to you: ".miner pos1 ~-3 ~-1 ~2". */
	private BlockPos typed(String x, String y, String z) {
		return new BlockPos(coord(x, mc.player.posX), coord(y, mc.player.posY), coord(z, mc.player.posZ));
	}

	private static int coord(String v, double here) {
		if (v.startsWith("~")) return (int) Math.floor(here) + (v.length() > 1 ? Integer.parseInt(v.substring(1)) : 0);
		return Integer.parseInt(v);
	}

		private BlockPos lookedAtOrFeet() {
		RayTraceResult hit = mc.objectMouseOver;
		if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) return hit.getBlockPos();
		return new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
	}

	private void save() {
		put("miner.pos1", pos1);
		put("miner.pos2", pos2);
	}

	private static void put(String key, BlockPos p) {
		if (p == null) Borealis.instance.extra.remove(key);
		else Borealis.instance.extra.put(key, p.getX() + "," + p.getY() + "," + p.getZ());
	}

	private static BlockPos get(String key) {
		String v = Borealis.instance.extra.get(key);
		if (v == null) return null;
		try {
			String[] p = v.split(",");
			return new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
		} catch (RuntimeException e) {
			return null;
		}
	}

	@Override
	public void onConfigLoaded() {
		pos1 = get("miner.pos1");
		pos2 = get("miner.pos2");
	}

	private int minX() { return Math.min(pos1.getX(), pos2.getX()); }
	private int maxX() { return Math.max(pos1.getX(), pos2.getX()); }
	private int minY() { return Math.max(0, Math.min(pos1.getY(), pos2.getY())); }
	private int maxY() { return Math.min(255, Math.max(pos1.getY(), pos2.getY())); }
	private int minZ() { return Math.min(pos1.getZ(), pos2.getZ()); }
	private int maxZ() { return Math.max(pos1.getZ(), pos2.getZ()); }

	private String sizeText() {
		return (maxX() - minX() + 1) + "x" + (maxY() - minY() + 1) + "x" + (maxZ() - minZ() + 1);
	}

	private boolean mineable(BlockPos p) {
		if (BlockUtil.isAir(p) || BlockUtil.isUnbreakable(p) || skipped.contains(p)) return false;
		if (mc.world.getBlockState(p).getMaterial().isLiquid()) return !skipLiquids.getValBoolean();
		return !(avoidLava.getValBoolean() && touchesLava(p));
	}

	private boolean touchesLava(BlockPos p) {
		for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.values()) {
			if (mc.world.getBlockState(p.offset(f)).getMaterial() == net.minecraft.block.material.Material.LAVA) return true;
		}
		return false;
	}

	/** Counts what's left to mine (used for the progress shown in the module list). */
	private int countRemaining() {
		int n = 0;
		for (int y = minY(); y <= maxY(); y++)
			for (int x = minX(); x <= maxX(); x++)
				for (int z = minZ(); z <= maxZ(); z++) {
					BlockPos p = new BlockPos(x, y, z);
					if (mc.world.isBlockLoaded(p) && mineable(p)) n++;
				}
		return n;
	}

	private boolean toolAboutToBreak() {
		net.minecraft.item.ItemStack held = mc.player.getHeldItemMainhand();
		return !borealis.client.util.InvUtil.isEmpty(held) && held.isItemStackDamageable() && held.getMaxDamage() - held.getItemDamage() <= 5;
	}

	@Override
	public void onEnable() {
		layer = Integer.MIN_VALUE;
		current = null;
		selecting = false;
		boolean typed = typedArea;
		typedArea = false;
		if (!typed && stickSelect.getValBoolean() && (newArea.getValBoolean() || pos1 == null || pos2 == null)) {
			pos1 = pos2 = null;
			selecting = true;
			PlayerUtil.chat("Hold a §fstick§7 and click the §afirst corner§7 block, then the opposite corner.");
		} else if (pos1 == null || pos2 == null) {
			PlayerUtil.chat("§cSet the area first: §f.miner pos1§c and §f.miner pos2");
		}
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || selecting || pos1 == null || pos2 == null || mc.currentScreen != null) {
			releaseKeys();
			return;
		}
		if (layer == Integer.MIN_VALUE) {
			layer = maxY();
			skipped.clear();
			skippedItems.clear();
			finishing = false;
			mined = 0;
			total = volume() <= 300000 ? countRemaining() : volume(); // counting huge areas would stall the game
		}
		if (stopFull.getValBoolean() && mc.player.inventory.getFirstEmptyStack() < 0) {
			PlayerUtil.chat("§eInventory full: AreaMiner stopped. Empty it and turn it back on.");
			setToggled(false);
			return;
		}

		// keep mining the current block while it is valid
		if (current != null && mineable(current) && current.getY() >= layer) {
			double d2 = BlockUtil.distSqToCenter(current);
			if (d2 <= MINE_REACH * MINE_REACH) {
				lostTicks = 0;
				// a bit far: walk up to it while mining, like a player would (stops the back-and-forth)
				if (walk.getValBoolean() && d2 > COMFORT * COMFORT && canStepToward(current)) stepToward(current);
				else releaseKeys();
				mineCurrent();
				return;
			}
			if (walk.getValBoolean() && ++lostTicks < 60 && canStepToward(current)) { // just out of reach: go closer, don't switch
				stopHitting();
				faceBlock(current);
				stepToward(current);
				return;
			}
		}
		lostTicks = 0;
		if (current != null && BlockUtil.isAir(current)) mined++;
		current = null;
		miningTicks = 0;

		if (++scanTimer >= 10) {
			scanTimer = 0;
			scanLayer();
			if (!isToggled()) return;
		}

		// like a player: highest reachable block first (so nothing falls on you), then the
		// closest; the block you're standing on is dug last
		int px = (int) Math.floor(mc.player.posX), pz = (int) Math.floor(mc.player.posZ);
		BlockPos underFeet = PathFinder.feet().down();
		int bestY = Integer.MIN_VALUE;
		double best = Double.MAX_VALUE;
		ties.clear();
		for (int y = Math.min(maxY(), layer + 4); y >= layer; y--) {
			for (int x = Math.max(minX(), px - 5); x <= Math.min(maxX(), px + 5); x++) {
				for (int z = Math.max(minZ(), pz - 5); z <= Math.min(maxZ(), pz + 5); z++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!reachable(p) || !mineable(p)) continue;
					double d = BlockUtil.distSqToCenter(p);
					if (p.equals(underFeet)) {
						if (current == null) {
							current = p; // only if nothing else is in reach
							bestY = Integer.MIN_VALUE + 1;
						}
						continue;
					}
					if (y > bestY || y == bestY && d < best) {
						bestY = y;
						best = d;
						current = p;
					}
				}
			}
		}
		// two (or more) blocks just as good: flip a coin instead of dithering between them;
		// once picked, it's kept until it's mined (see "keep mining the current block")
		if (bestY > Integer.MIN_VALUE + 1) {
			double lim = Math.sqrt(best) + TIE;
			for (int x = Math.max(minX(), px - 5); x <= Math.min(maxX(), px + 5); x++) {
				for (int z = Math.max(minZ(), pz - 5); z <= Math.min(maxZ(), pz + 5); z++) {
					BlockPos p = new BlockPos(x, bestY, z);
					if (p.equals(underFeet) || !reachable(p) || !mineable(p)) continue;
					if (Math.sqrt(BlockUtil.distSqToCenter(p)) <= lim) ties.add(p);
				}
			}
			if (ties.size() > 1) current = ties.get(rng.nextInt(ties.size()));
		}
		if (current != null) {
			releaseKeys();
			path = null;
			mineCurrent();
		} else if (walk.getValBoolean() && collectDrops()) {
			// picking up what we mined before moving on, like a player would
		} else if (walk.getValBoolean() && walkTarget != null) {
			stopHitting();
			walkTo(walkTarget);
		} else {
			releaseKeys();
		}
	}

	private static boolean reachable(BlockPos p) {
		return BlockUtil.distSqToCenter(p) <= MINE_REACH * MINE_REACH;
	}

	private boolean inArea(BlockPos p) {
		return p.getX() >= minX() && p.getX() <= maxX() && p.getY() >= minY() && p.getY() <= maxY()
				&& p.getZ() >= minZ() && p.getZ() <= maxZ();
	}

	/**
	 * Turns your real camera onto the block (smoothly, like moving the mouse)
	 * and mines whatever your crosshair is on, exactly as if you held left click.
	 * Nothing is sent with a different rotation than the one you see.
	 */
	private void mineLikeAPlayer() {
		float[] rot = PlayerUtil.rotationsTo(new Vec3d(current.getX() + 0.5, current.getY() + 0.5, current.getZ() + 0.5));
		float step = 18 + (float) Math.random() * 10;
		mc.player.rotationYaw = CombatUtil.approach(mc.player.rotationYaw, rot[0], step);
		mc.player.rotationPitch = MathHelper.clamp(CombatUtil.approach(mc.player.rotationPitch, rot[1], step), -90, 90);

		// how far the camera still is from the target: while turning, ignore whatever the
		// crosshair sweeps over (that's what made it flick between two blocks)
		boolean aimed = Math.abs(MathHelper.wrapDegrees(rot[0] - mc.player.rotationYaw)) < 3.0F
				&& Math.abs(rot[1] - mc.player.rotationPitch) < 3.0F;
		RayTraceResult hit = mc.objectMouseOver;
		if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
			if (aimed) stopHitting();
			return; // still turning
		}
		BlockPos hp = hit.getBlockPos();
		if (!hp.equals(current) && !aimed) return; // keep turning toward the block we picked
		if (!hp.equals(current)) {
			// aimed right at it and something else is still in front: that block really is in the way
			if (inArea(hp) && mineable(hp)) {
				current = hp; // something in the way that we have to mine anyway
			} else if (inTheWay(hp)) {
				// tall grass / flowers / vines in front: knock them out of the way like a player would
			} else {
				stopHitting();
				if (Math.abs(MathHelper.wrapDegrees(rot[0] - mc.player.rotationYaw)) < 3 && ++blockedTicks > 40) {
					skipped.add(current); // blocked by something outside the area
					current = null;
					blockedTicks = 0;
				}
				return;
			}
		}
		blockedTicks = 0;
		if (!hp.equals(breaking)) {
			stopHitting();
			mc.playerController.clickBlock(hp, hit.sideHit);
			breaking = hp;
		} else if (mc.playerController.onPlayerDamageBlock(hp, hit.sideHit)) {
			mc.effectRenderer.addBlockHitEffects(hp, hit.sideHit);
		}
		mc.player.swingArm(EnumHand.MAIN_HAND);
	}

	/** Plants and snow layers that a player would just break to get past. */
	private boolean inTheWay(BlockPos p) {
		net.minecraft.block.material.Material m = mc.world.getBlockState(p).getMaterial();
		return m.isReplaceable() || m == net.minecraft.block.material.Material.PLANTS
				|| m == net.minecraft.block.material.Material.VINE || m == net.minecraft.block.material.Material.SNOW;
	}

		private void stopHitting() {
		if (breaking != null) {
			mc.playerController.resetBlockRemoving();
			breaking = null;
		}
	}

	/** Turns the camera toward a block (smoothly). */
	private void faceBlock(BlockPos p) {
		float[] rot = PlayerUtil.rotationsTo(new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
		float step = 18 + (float) Math.random() * 10;
		mc.player.rotationYaw = CombatUtil.approach(mc.player.rotationYaw, rot[0], step);
		mc.player.rotationPitch = MathHelper.clamp(CombatUtil.approach(mc.player.rotationPitch, rot[1], step), -90, 90);
	}

	/** Safe to walk forward toward this block? Not for blocks below you, and never off a big drop. */
	private boolean canStepToward(BlockPos p) {
		BlockPos feet = PathFinder.feet();
		if (p.getY() < feet.getY() - 1) return false; // mine those from where you stand
		double dx = p.getX() + 0.5 - mc.player.posX, dz = p.getZ() + 0.5 - mc.player.posZ;
		double len = Math.sqrt(dx * dx + dz * dz);
		if (len < 0.5) return false;
		BlockPos ahead = new BlockPos(mc.player.posX + dx / len * 0.9, feet.getY(), mc.player.posZ + dz / len * 0.9);
		return PathFinder.standable(ahead) || PathFinder.standable(ahead.up()) || PathFinder.standable(ahead.down());
	}

	/** Walks forward (toward where you're looking at the block), jumping up single blocks. */
	private void stepToward(BlockPos p) {
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), mc.player.onGround && mc.player.isCollidedHorizontally);
		keysHeld = true;
	}

	private void mineCurrent() {
		if (saveTool.getValBoolean() && toolAboutToBreak()) {
			PlayerUtil.chat("§eYour tool is about to break: AreaMiner stopped.");
			setToggled(false);
			return;
		}
		if (fast.getValBoolean()) mc.playerController.bcClearBlockHitDelay();
		BlockUtil.equipBestTool(current); // best tool anywhere in your inventory
		mineLikeAPlayer();
		if (current != null && ++miningTicks > 240) { // ~12s on one block: protected or impossible, move on
			skipped.add(current);
			stopHitting();
			current = null;
			miningTicks = 0;
		}
	}

	/**
	 * Walks (with a real path) to a spot where the block is in reach, like a
	 * player would: around walls, jumping up single blocks, never dropping more
	 * than 3, always facing the way it walks.
	 */
	private void walkTo(final BlockPos target) {
		walkPath(target, new PathFinder.Goal() {
			public boolean reached(BlockPos feet) {
				double dx = feet.getX() + 0.5 - (target.getX() + 0.5), dy = feet.getY() + 1.62 - (target.getY() + 0.5),
						dz = feet.getZ() + 0.5 - (target.getZ() + 0.5);
				return dx * dx + dy * dy + dz * dz <= (MINE_REACH - 0.4) * (MINE_REACH - 0.4);
			}
		}, false);
	}

	/** Walks onto a dropped item so it gets picked up. */
	private void walkToItem(final net.minecraft.entity.item.EntityItem item) {
		final BlockPos at = new BlockPos(item.posX, item.posY + 0.2, item.posZ);
		walkPath(at, new PathFinder.Goal() {
			public boolean reached(BlockPos feet) {
				return Math.abs(feet.getX() - at.getX()) <= 0 && Math.abs(feet.getZ() - at.getZ()) <= 0 && Math.abs(feet.getY() - at.getY()) <= 1;
			}
		}, true);
		if (++collectTicks > 200) { // 10s and still not picked up: leave it
			skippedItems.add(item.getEntityId());
			collectTicks = 0;
			giveUpWalk();
		}
	}

	private void walkPath(BlockPos target, PathFinder.Goal goal, boolean forItem) {
		if (path == null || !target.equals(pathFor)) {
			pathFor = target;
			pathIdx = 0;
			pathTicks = 0;
			path = PathFinder.find(goal, target, 3000);
			if (path == null) { // no way to walk there (yet): try something else
				if (!forItem) skipped.add(target);
				else if (itemTarget != null) skippedItems.add(itemTarget.getEntityId());
				giveUpWalk();
				return;
			}
		}
		if (pathIdx >= path.size()) { // arrived
			if (!forItem && mc.player.onGround && !reachable(target)) skipped.add(target);
			giveUpWalk();
			return;
		}
		BlockPos node = path.get(pathIdx);
		double dx = node.getX() + 0.5 - mc.player.posX, dz = node.getZ() + 0.5 - mc.player.posZ;
		if (dx * dx + dz * dz < 0.35 * 0.35 && Math.abs(mc.player.posY - node.getY()) < 1.1) {
			pathIdx++;
			pathTicks = 0;
			return;
		}
		// face the next step smoothly and walk into it
		float want = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		float diff = MathHelper.wrapDegrees(want - mc.player.rotationYaw);
		mc.player.rotationYaw += Math.signum(diff) * Math.min(Math.abs(diff), 16 + (float) Math.random() * 6);
		mc.player.rotationPitch += (14.0F - mc.player.rotationPitch) * 0.12F;
		boolean up = node.getY() > Math.floor(mc.player.posY + 0.01);
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), Math.abs(diff) < 45);
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(),
				mc.player.onGround && (up || mc.player.isCollidedHorizontally));
		keysHeld = true;
		if (++pathTicks > 60) { // stuck on this step for 3s: find a new path
			path = null;
			pathFor = null;
			if (++pathFails > 3) {
				if (!forItem) skipped.add(target);
				else if (itemTarget != null) skippedItems.add(itemTarget.getEntityId());
				giveUpWalk();
			}
		}
	}

	private net.minecraft.entity.item.EntityItem itemTarget;

	/** Nearest dropped item in (or next to) the area that we haven't given up on. */
	private net.minecraft.entity.item.EntityItem nearestDrop() {
		net.minecraft.entity.item.EntityItem best = null;
		double bd = 24 * 24;
		for (net.minecraft.entity.Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof net.minecraft.entity.item.EntityItem) || !e.isEntityAlive() || skippedItems.contains(e.getEntityId())) continue;
			if (e.posX < minX() - 1 || e.posX > maxX() + 2 || e.posZ < minZ() - 1 || e.posZ > maxZ() + 2
					|| e.posY < minY() - 1 || e.posY > maxY() + 2) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			if (d < bd) {
				bd = d;
				best = (net.minecraft.entity.item.EntityItem) e;
			}
		}
		return best;
	}

	/** Goes to pick up drops; returns true while it's busy doing that. */
	private boolean collectDrops() {
		if (!collect.getValBoolean() || mc.player.inventory.getFirstEmptyStack() < 0) return false;
		net.minecraft.entity.item.EntityItem item = nearestDrop();
		if (item == null) {
			itemTarget = null;
			return false;
		}
		if (item != itemTarget) collectTicks = 0;
		itemTarget = item;
		stopHitting();
		walkToItem(item);
		return true;
	}

	private void giveUpWalk() {
		path = null;
		pathFor = null;
		pathFails = 0;
		walkTarget = null;
		releaseKeys();
	}

	private void releaseKeys() {
		WalkUtil.stop();
		if (!keysHeld) return;
		keysHeld = false;
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), false);
	}

	/** Moves down a layer once the current one is empty, and picks a walk target. */
	private void scanLayer() {
		// keep walking to the block we already chose: re-picking "the closest" every scan
		// made it turn back and forth between two blocks that were about as far away
		BlockPos keep = walkTarget != null && walkTarget.getY() == layer && !skipped.contains(walkTarget)
				&& mc.world.isBlockLoaded(walkTarget) && mineable(walkTarget) ? walkTarget : null;
		walkTarget = null;
		while (layer >= minY()) {
			double best = Double.MAX_VALUE;
			int count = 0;
			ties.clear();
			for (int x = minX(); x <= maxX(); x++) {
				for (int z = minZ(); z <= maxZ(); z++) {
					BlockPos p = new BlockPos(x, layer, z);
					if (!mc.world.isBlockLoaded(p) || !mineable(p)) continue;
					count++;
					double d = mc.player.getDistanceSq(p);
					if (d < best) best = d;
				}
			}
			if (count > 0) {
				left = Math.max(count, total - mined);
				if (keep != null) {
					walkTarget = keep;
					return;
				}
				// every block about as close as the closest one: pick one of them at random
				double lim = Math.sqrt(best) + TIE;
				for (int x = minX(); x <= maxX(); x++) {
					for (int z = minZ(); z <= maxZ(); z++) {
						BlockPos p = new BlockPos(x, layer, z);
						if (!mc.world.isBlockLoaded(p) || !mineable(p)) continue;
						if (Math.sqrt(mc.player.getDistanceSq(p)) <= lim) ties.add(p);
					}
				}
				walkTarget = ties.isEmpty() ? null : ties.get(rng.nextInt(ties.size()));
				return;
			}
			layer--;
		}
		if (walk.getValBoolean() && collect.getValBoolean() && nearestDrop() != null && mc.player.inventory.getFirstEmptyStack() >= 0) {
			finishing = true; // pick up the last drops first
			layer = minY();
			return;
		}
		PlayerUtil.chat("§aArea cleared!" + (skipped.isEmpty() ? "" : " §7(" + skipped.size() + " blocks skipped)"));
		setToggled(false);
	}

	@Override
	public void onRender3D(float pt) {
		if (selecting) { // preview the box from corner 1 to the block you're looking at
			RayTraceResult hit = mc.objectMouseOver;
			BlockPos look = hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK && holdingStick() ? hit.getBlockPos() : null;
			RenderUtil.begin3D(2.0F, pt);
			if (look != null) RenderUtil.box(new AxisAlignedBB(look), 0xFF55FF55, true);
			if (pos1 != null) {
				RenderUtil.box(new AxisAlignedBB(pos1), 0xFF22C55E, true);
				if (look != null) {
					RenderUtil.box(new AxisAlignedBB(Math.min(pos1.getX(), look.getX()), Math.min(pos1.getY(), look.getY()),
							Math.min(pos1.getZ(), look.getZ()), Math.max(pos1.getX(), look.getX()) + 1,
							Math.max(pos1.getY(), look.getY()) + 1, Math.max(pos1.getZ(), look.getZ()) + 1), 0xFFFFAA00, false);
				}
			}
			RenderUtil.end3D();
			return;
		}
		if (!showBox.getValBoolean() || pos1 == null || pos2 == null) return;
		RenderUtil.begin3D(2.0F, pt);
		RenderUtil.box(new AxisAlignedBB(minX(), minY(), minZ(), maxX() + 1, maxY() + 1, maxZ() + 1), 0xFFFFAA00, false);
		if (current != null) RenderUtil.box(new AxisAlignedBB(current), 0xFFFF5555, true);
		RenderUtil.end3D();
	}

	@Override
	public void onDisable() {
		releaseKeys();
		path = null;
		stopHitting();
	}

	@Override
	public String getInfo() {
		if (selecting) return pos1 == null ? "click corner 1" : "click corner 2";
		if (pos1 == null || pos2 == null) return "no area";
		if (isToggled() && total > 0) return Math.min(100, mined * 100 / Math.max(1, total)) + "%";
		return sizeText();
	}
}
