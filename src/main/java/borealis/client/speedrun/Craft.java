package borealis.client.speedrun;

import java.util.ArrayList;
import java.util.List;

import borealis.client.util.InvUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Crafting and smelting by clicking slots, like a player: 2x2 recipes in your inventory,
 * 3x3 ones at a crafting table it places (or finds) next to itself, smelting in a furnace.
 */
final class Craft {

	private static final Minecraft mc = Minecraft.getMinecraft();

	static final class Recipe {
		final String name;
		final boolean big;
		final int w;
		final Inv.Match[] grid; // row-major, w wide; null = empty

		Recipe(String name, boolean big, int w, Inv.Match... grid) {
			this.name = name;
			this.big = big;
			this.w = w;
			this.grid = grid;
		}
	}

	private static final Inv.Match P = Inv.PLANKS, S = Inv.item(Items.STICK), C = Inv.block(Blocks.COBBLESTONE),
			I = Inv.item(Items.IRON_INGOT), D = Inv.item(Items.DIAMOND);

	static final Recipe PLANKS = new Recipe("planks", false, 1, Inv.LOG);
	static final Recipe STICKS = new Recipe("sticks", false, 1, P, P);
	static final Recipe TABLE = new Recipe("crafting table", false, 2, P, P, P, P);
	static final Recipe WOOD_PICK = new Recipe("wooden pickaxe", true, 3, P, P, P, null, S, null, null, S, null);
	static final Recipe STONE_PICK = new Recipe("stone pickaxe", true, 3, C, C, C, null, S, null, null, S, null);
	static final Recipe IRON_PICK = new Recipe("iron pickaxe", true, 3, I, I, I, null, S, null, null, S, null);
	static final Recipe DIAMOND_PICK = new Recipe("diamond pickaxe", true, 3, D, D, D, null, S, null, null, S, null);
	static final Recipe STONE_SWORD = new Recipe("stone sword", true, 1, C, C, S);
	static final Recipe IRON_SWORD = new Recipe("iron sword", true, 1, I, I, S);
	static final Recipe TRAPDOOR = new Recipe("trapdoors", true, 3, P, P, P, P, P, P); // 2 of them: to crawl tunnels with
	static final Recipe STONE_AXE = new Recipe("stone axe", true, 2, C, C, C, S, null, S);
	static final Recipe FURNACE = new Recipe("furnace", true, 3, C, C, C, C, null, C, C, C, C);
	static final Recipe BUCKET = new Recipe("bucket", true, 3, I, null, I, null, I, null);
	static final Recipe FLINT_STEEL = new Recipe("flint and steel", false, 2, I, Inv.item(Items.FLINT));
	static final Recipe POWDER = new Recipe("blaze powder", false, 1, Inv.item(Items.BLAZE_ROD));
	static final Recipe EYE = new Recipe("eye of ender", false, 2, Inv.item(Items.ENDER_PEARL), Inv.item(Items.BLAZE_POWDER));

	static final Recipe BREAD = new Recipe("bread", true, 3, Inv.item(Items.WHEAT), Inv.item(Items.WHEAT), Inv.item(Items.WHEAT));
	static final Recipe GOLD_INGOTS = new Recipe("gold ingots", false, 1, Inv.block(Blocks.GOLD_BLOCK));
	static final Recipe SHEARS = new Recipe("shears", false, 2, null, I, I, null);
	static final Recipe GOLD_BOOTS;
	static final Recipe[] BEDS = new Recipe[16];
	static {
		Inv.Match g = Inv.item(Items.GOLD_INGOT);
		GOLD_BOOTS = new Recipe("golden boots", true, 3, g, null, g, g, null, g);
		for (int c = 0; c < 16; c++) {
			Inv.Match w = Inv.wool(c);
			BEDS[c] = new Recipe("bed", true, 3, w, w, w, P, P, P);
		}
	}

	/** A bed recipe you have the wool for (3 of one colour), or null. The planks are made after. */
	Recipe bed() {
		for (int c = 0; c < 16; c++) {
			int i = bot.inv.find(Inv.wool(c));
			if (i >= 0 && bot.inv.stack(i).func_190916_E() >= 3) return BEDS[c];
		}
		return null;
	}

	private final Bot bot;
	private int wait, opened, openWait;

	Craft(Bot bot) {
		this.bot = bot;
	}

	static final int RUNNING = 0, DONE = 1, FAILED = 2;

	/** Can this be made with what you carry now (ignoring the table)? */
	boolean canMake(Recipe r) {
		List<Inv.Match> kinds = new ArrayList<Inv.Match>();
		for (Inv.Match m : r.grid) if (m != null && !kinds.contains(m)) kinds.add(m);
		for (Inv.Match m : kinds) {
			int need = 0;
			for (Inv.Match x : r.grid) if (x == m) need++;
			if (bot.inv.count(m) < need) return false; // any mix of stacks (2 oak + 3 birch planks make a table)
		}
		return true;
	}

	/** Makes r, times times. Call every tick until it isn't RUNNING. */
	int make(Recipe r, int times) {
		if (!canMake(r)) {
			close();
			return FAILED;
		}
		Container open = mc.player.openContainer;
		boolean table = open instanceof ContainerWorkbench;
		if (table && openWait < 5) {
			// wait for the server's list of what's in the window: clicks sent before it arrives don't
			// match what the server has, it refuses them all and nothing gets made
			openWait++;
			return RUNNING;
		}
		if (!r.big) {
			// planks and sticks: in the table's grid when it's open (it holds 2x2 recipes too), so
			// making them on the way to a pickaxe doesn't close the table only to open it again
			if (!table && open != mc.player.inventoryContainer) close(); // a furnace: the inventory grid
			Container c = table ? open : mc.player.inventoryContainer;
			for (int t = 0; t < times && canMake(r); t++) {
				if (!fill(c, r, table ? 3 : 2)) return FAILED;
			}
			return DONE;
		}
		if (table) {
			int made = 0;
			for (int t = 0; t < times && canMake(r); t++) {
				if (!fill(open, r, 3)) break;
				made++;
			}
			// nothing went in (an ingredient it couldn't move): say so, so craft() counts a failure,
			// instead of "done" and opening the table again for the same thing straight away
			if (made == 0) {
				close();
				return FAILED;
			}
			// left open: the next thing to make (sword, bucket, the pickaxe after sticks) uses it,
			// and SpeedrunBot closes it the first tick nothing does
			return DONE;
		}
		int s = useStation(Blocks.CRAFTING_TABLE, TABLE);
		return s == FAILED ? FAILED : RUNNING;
	}

	/** Puts one of each ingredient in the grid and takes the result. */
	private boolean fill(Container c, Recipe r, int gridW) {
		clearGrid(c, gridW * gridW);
		List<Inv.Match> kinds = new ArrayList<Inv.Match>();
		for (Inv.Match m : r.grid) if (m != null && !kinds.contains(m)) kinds.add(m);
		for (Inv.Match m : kinds) {
			int k = 0, stacks = 0;
			while (true) { // one stack at a time until every cell for m has one (a stack can run out part way)
				while (k < r.grid.length && r.grid[k] != m) k++;
				if (k >= r.grid.length) break;
				if (++stacks > 9) return false;
				int src = bot.inv.find(m);
				if (src < 0) return false;
				int slot = Inv.slotIn(c, src);
				if (slot < 0) return false;
				click(c, slot, 0, ClickType.PICKUP);
				for (; k < r.grid.length && !InvUtil.isEmpty(mc.player.inventory.getItemStack()); k++) {
					if (r.grid[k] == m) click(c, 1 + (k / r.w) * gridW + k % r.w, 1, ClickType.PICKUP);
				}
				if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) click(c, slot, 0, ClickType.PICKUP);
			}
		}
		click(c, 0, 0, ClickType.QUICK_MOVE);
		clearGrid(c, gridW * gridW);
		return true;
	}

	private void clearGrid(Container c, int cells) {
		for (int k = 1; k <= cells; k++) {
			if (c.getSlot(k).getHasStack()) click(c, k, 0, ClickType.QUICK_MOVE);
		}
	}

	static void click(Container c, int slot, int button, ClickType type) {
		mc.playerController.windowClick(c.windowId, slot, button, type, mc.player);
	}

	void close() {
		if (mc.player.openContainer != mc.player.inventoryContainer || mc.currentScreen != null) mc.player.closeScreen();
		opened = 0;
		openWait = 0;
	}

	/**
	 * Gets a crafting table or furnace open: uses one within reach, walks to one close by,
	 * or places one (making it first if needed). RUNNING while busy, FAILED if impossible.
	 */
	private int useStation(net.minecraft.block.Block station, Recipe makeIt) {
		if (wait > 0) {
			wait--;
			return RUNNING;
		}
		BlockPos at = Scan.nearest(station == Blocks.FURNACE ? Scan.blocks(Blocks.FURNACE, Blocks.LIT_FURNACE) : Scan.blocks(station), 6, (int) mc.player.posY - 3, (int) mc.player.posY + 3, false, null);
		lastStation = at;
		if (at != null && bot.eyeDist(at) > 4.2) {
			final BlockPos t = at;
			int g = bot.nav.go("station" + t, new Nav.Goal() {
				public boolean reached(BlockPos feet) {
					return Bot.eyeDist(feet, t) <= 4.0;
				}
			}, t);
			return g == Nav.FAILED ? FAILED : RUNNING;
		}
		bot.keys.release();
		if (at == null) {
			if (!bot.inv.has(net.minecraft.item.Item.getItemFromBlock(station))) {
				if (makeIt == TABLE) {
					if (make(TABLE, 1) == FAILED) return FAILED;
					wait = 2;
					return RUNNING;
				}
				// a furnace needs a table first
				int m = make(FURNACE, 1);
				return m == FAILED ? FAILED : RUNNING;
			}
			if (!bot.inv.hold(net.minecraft.item.Item.getItemFromBlock(station))) return FAILED;
			BlockPos spot = placeSpot();
			if (spot == null) { // boxed in (a shaft you dug): make room beside you
				BlockPos feet = Nav.feet();
				for (EnumFacing d : EnumFacing.HORIZONTALS) {
					BlockPos n = feet.offset(d);
					if (Nav.breakable(n) && Bot.safeToMine(n)) {
						bot.dig.mine(n);
						return RUNNING;
					}
				}
				return FAILED;
			}
			bot.dig.stop();
			if (spot.equals(lastSpot)) {
				if (++spotTries > 5) badSpots.add(spot);
			} else {
				lastSpot = spot;
				spotTries = 0;
			}
			if (!bot.place(spot)) badSpots.add(spot);
			wait = 3;
			return RUNNING;
		}
		// another window open (the table, when it's the furnace's turn): shut it first
		if (mc.player.openContainer != mc.player.inventoryContainer) {
			mc.player.closeScreen();
			return RUNNING;
		}
		if (++opened % 15 == 1) { // right-click it (again, if it didn't open)
			bot.keys.sneak(false);
			Vec3d hit = new Vec3d(at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
			Nav.face(hit.xCoord, hit.yCoord, hit.zCoord);
			mc.playerController.processRightClickBlock(mc.player, mc.world, at, EnumFacing.UP, hit, EnumHand.MAIN_HAND);
		}
		if (opened > 80) {
			opened = 0;
			return FAILED;
		}
		return RUNNING;
	}

	/** Somewhere next to you a block can go: on the ground beside you, or on top of a block beside you. */
	private BlockPos placeSpot() {
		if (badSpots.size() > 40) badSpots.clear();
		BlockPos feet = Nav.feet();
		for (EnumFacing d : EnumFacing.HORIZONTALS) {
			BlockPos p = feet.offset(d);
			if (canGo(p) && Nav.solid(p.down())) return p;
		}
		for (EnumFacing d : EnumFacing.HORIZONTALS) {
			BlockPos p = feet.offset(d).up();
			if (canGo(p) && Nav.solid(p.down())) return p;
		}
		// diagonally, when you stand on a block edge
		for (int dx = -1; dx <= 1; dx += 2) for (int dz = -1; dz <= 1; dz += 2) {
			BlockPos p = feet.add(dx, 0, dz);
			if (canGo(p) && Nav.solid(p.down())) return p;
		}
		// one down beside you, when you stand on a stump or a pillar
		for (EnumFacing d : EnumFacing.HORIZONTALS) {
			BlockPos p = feet.offset(d).down();
			if (canGo(p) && Nav.solid(p.down())) return p;
		}
		// over your head, against the shaft wall
		BlockPos up = feet.up(2);
		if (canGo(up)) {
			for (EnumFacing d : EnumFacing.HORIZONTALS) if (Nav.solid(up.offset(d))) return up;
		}
		return null;
	}

	private final java.util.Set<BlockPos> badSpots = new java.util.HashSet<BlockPos>();
	private BlockPos lastSpot;
	private int spotTries;

	/** Free, not liquid, not where you stand, and not a spot that already failed. */
	private boolean canGo(BlockPos p) {
		return mc.world.getBlockState(p).getMaterial().isReplaceable() && !Nav.liquid(p) && !badSpots.contains(p)
				&& !mc.player.getEntityBoundingBox().intersectsWith(new net.minecraft.util.math.AxisAlignedBB(p));
	}

	// ---- smelting ---------------------------------------------------------------------------

	private int smeltStart = -1;

	/**
	 * Smelts everything matching input you carry (up to max) into output. Waits at the furnace.
	 * DONE once the output count has gone up by what went in.
	 */
	int smelt(Inv.Match input, net.minecraft.item.Item output, int max) {
		Container open = mc.player.openContainer;
		if (!(open instanceof ContainerFurnace)) {
			if (smeltStart >= 0) return waitOutside();
			if (bot.inv.count(input) == 0) return FAILED;
			return useStation(Blocks.FURNACE, FURNACE);
		}
		if (openWait < 5) { // just opened: the server's list of its contents first (see make)
			openWait++;
			return RUNNING;
		}
		Container c = open;
		// take finished items
		if (c.getSlot(2).getHasStack()) click(c, 2, 0, ClickType.QUICK_MOVE);
		boolean inputEmpty = !c.getSlot(0).getHasStack();
		if (inputEmpty) {
			int src = bot.inv.find(input);
			if (src >= 0 && smeltStart < 0) {
				int slot = Inv.slotIn(c, src);
				int n = Math.min(max, bot.inv.stack(src).func_190916_E());
				click(c, slot, 0, ClickType.PICKUP);
				for (int k = 0; k < n; k++) click(c, 0, 1, ClickType.PICKUP);
				if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) click(c, slot, 0, ClickType.PICKUP);
				smeltStart = n;
				smeltAt = lastStation;
				addFuel(c, n);
				return RUNNING;
			}
			if (smeltStart >= 0 && !c.getSlot(2).getHasStack() && !cooking(c)) {
				smeltStart = -1;
				close();
				return DONE;
			}
		} else if (!c.getSlot(1).getHasStack() && !burning(c)) {
			addFuel(c, c.getSlot(0).getStack().func_190916_E());
		}
		return RUNNING;
	}

	/** Interrupted while the furnace still has your items: open it again (if it's still close). */
	private int waitOutside() {
		int y = (int) mc.player.posY;
		if (Scan.nearest(Scan.blocks(Blocks.FURNACE, Blocks.LIT_FURNACE), 6, y - 3, y + 3, false, null) == null) {
			// walked off (to eat, fight...): go back to the furnace that has your items
			final BlockPos f = smeltAt;
			if (f != null && f.distanceSq(Nav.feet()) < 80 * 80 && ++backTicks < 2400
					&& (mc.world.getBlockState(f).getBlock() == Blocks.FURNACE || mc.world.getBlockState(f).getBlock() == Blocks.LIT_FURNACE)) {
				int g = bot.nav.go("furnace" + f, new Nav.Goal() {
					public boolean reached(BlockPos feet) {
						return Bot.eyeDist(feet, f) <= 4.0;
					}
				}, f);
				if (g != Nav.FAILED) return RUNNING;
			}
			smeltStart = -1;
			smeltAt = null;
			backTicks = 0;
			return DONE;
		}
		backTicks = 0;
		return useStation(Blocks.FURNACE, FURNACE);
	}

	private BlockPos smeltAt;
	private int backTicks;

	private BlockPos lastStation;

	String debug() {
		return "st " + (lastStation == null ? "-" : lastStation.getX() + "," + lastStation.getY() + "," + lastStation.getZ()) + " o" + opened
				+ " sm" + smeltStart + " " + mc.player.openContainer.getClass().getSimpleName();
	}

	boolean smelting() {
		return smeltStart >= 0;
	}

	private static boolean burning(Container c) {
		return ((ContainerFurnace) c).bcBurnTime() > 0;
	}

	private static boolean cooking(Container c) {
		return ((ContainerFurnace) c).bcCookTime() > 0 || c.getSlot(0).getHasStack();
	}

	/** Enough fuel for n items: coal (8 each), then planks or logs (1.5 each). */
	private void addFuel(Container c, int n) {
		Inv.Match[] fuels = { Inv.item(Items.COAL), Inv.PLANKS, Inv.LOG, Inv.item(Items.STICK) };
		double[] per = { 8, 1.5, 1.5, 0.5 };
		for (int f = 0; f < fuels.length; f++) {
			int src = bot.inv.find(fuels[f]);
			if (src < 0) continue;
			int need = (int) Math.ceil(n / per[f]);
			int have = bot.inv.stack(src).func_190916_E();
			int put = Math.min(need, have);
			int slot = Inv.slotIn(c, src);
			click(c, slot, 0, ClickType.PICKUP);
			for (int k = 0; k < put; k++) click(c, 1, 1, ClickType.PICKUP);
			if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) click(c, slot, 0, ClickType.PICKUP);
			return;
		}
	}

	boolean busy() {
		return smeltStart >= 0 || mc.player.openContainer != mc.player.inventoryContainer;
	}

	void reset() {
		smeltStart = -1;
		smeltAt = null;
		wait = 0;
		opened = 0;
	}

	static boolean isEmptyStack(ItemStack s) {
		return InvUtil.isEmpty(s);
	}
}
