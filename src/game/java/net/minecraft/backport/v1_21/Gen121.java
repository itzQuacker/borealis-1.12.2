package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.21 trial chambers for 1.12 worlds (new chunks only): a buried tuff and copper complex
 * around y 20 in about half of all 224-block regions. A big hall with three trial
 * spawners, a breeze spawner on a raised centre, a vault and an ominous vault; four
 * corridors lead to side rooms, each with its own spawner, a chest and decorated pots.
 * Painted one chunk at a time from the world seed, like the ancient cities.
 */
public final class Gen121 {

	private Gen121() {
	}

	static final int CELL = 224, FLOOR = 20, HALL = 12, ROOM = 4, ARM = 26;

	static int floorDiv(int a, int b) {
		return a >= 0 ? a / b : -((-a + b - 1) / b);
	}

	static int rnd(long seed, int a, int b, int c, int n) {
		long h = seed ^ 0x6A09E667F3BCC909L;
		h = (h ^ a * 0xBF58476D1CE4E5B9L) * 0x94D049BB133111EBL;
		h = (h ^ b * 0xC2B2AE3D27D4EB4FL) * 0x165667B19E3779F9L;
		h = (h ^ c * 0x27D4EB2F165667C5L) * 0x9E3779B97F4A7C15L;
		return (int) (((h ^ (h >>> 31)) >>> 1) % n);
	}

	/** Centre of the trial chambers of region (cx, cz), or null. */
	public static int[] chambers(long seed, int cx, int cz) {
		if (rnd(seed, cx, 41, cz, 2) != 0) return null;
		return new int[] { cx * CELL + CELL / 2 - 30 + rnd(seed, cx, 43, cz, 61), FLOOR, cz * CELL + CELL / 2 - 30 + rnd(seed, cx, 47, cz, 61) };
	}

	static int[] at(World w, int x, int z) {
		return chambers(w.getSeed(), floorDiv(x, CELL), floorDiv(z, CELL));
	}

	/** Inside (or right around) trial chambers: lava and water springs don't generate there. */
	public static boolean inside(World w, BlockPos p) {
		if (p.getY() > FLOOR + 14 || p.getY() < FLOOR - 4 || w.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return false;
		int[] c = at(w, p.getX(), p.getZ());
		return c != null && Math.abs(p.getX() - c[0]) <= ARM + ROOM + 3 && Math.abs(p.getZ() - c[2]) <= ARM + ROOM + 3;
	}

	public static void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		if (Backport121.TRIAL_SPAWNER == null || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return;
		if (world.getWorldType() == net.minecraft.world.WorldType.FLAT) return;
		BlockPos o = corner.add(8, 0, 8);
		int[] c = at(world, o.getX() + 8, o.getZ() + 8);
		if (c == null) return;
		int reach = ARM + ROOM + 2;
		if (o.getX() + 15 < c[0] - reach || o.getX() > c[0] + reach || o.getZ() + 15 < c[2] - reach || o.getZ() > c[2] + reach) return;
		long seed = world.getSeed();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int wx = o.getX() + x, wz = o.getZ() + z, dx = wx - c[0], dz = wz - c[2];
				for (int dy = -1; dy <= 10; dy++) {
					IBlockState s = block(seed, dx, dy, dz, wx, wz);
					if (s == KEEP) continue;
					BlockPos p = new BlockPos(wx, FLOOR + dy, wz);
					if (world.getBlockState(p).getBlock() == Blocks.BEDROCK) continue;
					world.setBlockState(p, s, 2);
					if (s.getBlock() == Backport121.TRIAL_SPAWNER) {
						TileEntity te = world.getTileEntity(p);
						if (te instanceof Blocks121.TrialSpawnerTE) ((Blocks121.TrialSpawnerTE) te).mob = mobFor(seed, dx, dz);
					} else if (s.getBlock() == Blocks.CHEST) fillChest(world, p, rand);
					else if (s.getBlock() == net.minecraft.backport.v1_20.Backport120.DECORATED_POT && rnd(seed, wx, 7, wz, 3) == 0) {
						TileEntity te = world.getTileEntity(p);
						if (te instanceof net.minecraft.backport.v1_20.Blocks120.PotTE)
							((net.minecraft.backport.v1_20.Blocks120.PotTE) te).stack = new ItemStack(rnd(seed, wx, 9, wz, 2) == 0 ? Items.EMERALD : Backport121.WIND_CHARGE, 1 + rnd(seed, wx, 11, wz, 3));
					}
				}
				// seal off cave water and lava around the walls
				for (int dy = -1; dy <= 11; dy++) {
					BlockPos p = new BlockPos(wx, FLOOR + dy, wz);
					if (world.getBlockState(p).getMaterial().isLiquid()) world.setBlockState(p, Block.getBlockFromName("tuff").getDefaultState(), 2);
				}
			}
		}
	}

	static final IBlockState KEEP = Blocks.BARRIER.getDefaultState();

	static IBlockState b(String name) {
		Block bl = Block.getBlockFromName(name);
		return bl != null ? bl.getDefaultState() : Blocks.STONE.getDefaultState();
	}

	/** Which mob a spawner at this spot makes. */
	static String mobFor(long seed, int dx, int dz) {
		if (dx == 0 && dz == 0) return "breeze";
		String[] hall = { "zombie", "skeleton", "spider", "husk", "stray", "slime" };
		String[] room = { "cave_spider", "bogged", "silverfish", "zombie", "skeleton", "breeze" };
		boolean inHall = Math.abs(dx) <= HALL && Math.abs(dz) <= HALL;
		String[] pool = inHall ? hall : room;
		return pool[rnd(seed, dx, 13, dz, pool.length)];
	}

	/** Room centres: the hall and four side rooms. */
	static boolean inRoom(int dx, int dz, int cx, int cz, int r) {
		return Math.abs(dx - cx) <= r && Math.abs(dz - cz) <= r;
	}

	static IBlockState block(long seed, int dx, int dy, int dz, int wx, int wz) {
		int adx = Math.abs(dx), adz = Math.abs(dz);
		boolean hall = adx <= HALL && adz <= HALL;
		int room = -1; // 0 east, 1 west, 2 south, 3 north
		int[][] rc = { { ARM, 0 }, { -ARM, 0 }, { 0, ARM }, { 0, -ARM } };
		for (int i = 0; i < 4; i++) if (inRoom(dx, dz, rc[i][0], rc[i][1], ROOM + 1)) room = i;
		boolean corridor = (adz <= 2 && adx > HALL && adx < ARM - ROOM) || (adx <= 2 && adz > HALL && adz < ARM - ROOM);
		boolean corridorWall = (adz == 3 && adx > HALL && adx < ARM - ROOM) || (adx == 3 && adz > HALL && adz < ARM - ROOM);
		if (!hall && room < 0 && !corridor && !corridorWall) {
			// a shell of tuff around everything so caves don't open straight into it
			boolean near = (adx <= HALL + 1 && adz <= HALL + 1) || (adz <= 4 && adx < ARM + ROOM + 2) || (adx <= 4 && adz < ARM + ROOM + 2);
			return near && (dy == -1 || dy == 10) ? b("tuff") : KEEP;
		}
		int h = hall ? 9 : room >= 0 ? 6 : 4;
		boolean edge = hall ? (adx == HALL || adz == HALL) : room >= 0 ? (Math.abs(dx - rc[room][0]) == ROOM + 1 || Math.abs(dz - rc[room][1]) == ROOM + 1) : corridorWall;
		// doorways between corridors and rooms / hall
		boolean doorway = adz <= 2 && adx == HALL || adx <= 2 && adz == HALL
				|| (room >= 0 && ((room < 2 && adz <= 2) || (room >= 2 && adx <= 2)) && edge && (room < 2 ? adx < ARM : adz < ARM));
		if (dy == -1) {
			if (edge && !doorway) return b("tuff_bricks");
			return ((adx + adz) % 6 == 0) ? b("waxed_oxidized_cut_copper") : b(corridor ? "tuff_bricks" : "polished_tuff");
		}
		if (dy > h) return dy == h + 1 ? b(edge ? "tuff_bricks" : "polished_tuff") : KEEP;
		if (edge && !(doorway && dy <= 3)) {
			if (dy == h) return b("polished_tuff");
			if (dy == 3 && (adx + adz) % 4 == 0) return b("waxed_oxidized_copper_grate");
			if (dy == 2 && (adx + adz) % 8 == 2) return b("waxed_copper_bulb").getBlock().getStateFromMeta(1); // lit
			return b(((adx * 7 + adz * 3 + dy) % 9 == 0) ? "chiseled_tuff_bricks" : "tuff_bricks");
		}
		if (dy == h) return b("polished_tuff");
		// contents
		if (hall) {
			if (adx <= 2 && adz <= 2 && dy == 0) return b("chiseled_tuff"); // raised centre
			if (dx == 0 && dz == 0 && dy == 1) return Backport121.TRIAL_SPAWNER.getDefaultState();
			if (dy == 0 && ((dx == -6 && dz == -6) || (dx == 6 && dz == -6) || (dx == -6 && dz == 6)))
				return Backport121.TRIAL_SPAWNER.getDefaultState();
			if (dy == 0 && dz == HALL - 2 && (dx == 4 || dx == 7))
				return (dx == 7 ? Backport121.OMINOUS_VAULT : Backport121.VAULT).getDefaultState().withProperty(Blocks121.Vault.FACING, EnumFacing.NORTH);
			if (dy == 0 && (adx == HALL - 1 && adz == HALL - 1)) return net.minecraft.backport.v1_20.Backport120.DECORATED_POT.getDefaultState();
			if ((adx == 8 && adz == 8) && dy < h) return b("chiseled_tuff"); // pillars
			return Blocks.AIR.getDefaultState();
		}
		if (room >= 0) {
			int rx = dx - rc[room][0], rz = dz - rc[room][1];
			if (rx == 0 && rz == 0 && dy == 0) return Backport121.TRIAL_SPAWNER.getDefaultState();
			if (dy == 0 && Math.abs(rx) == ROOM && Math.abs(rz) == ROOM) return rx > 0 && rz > 0 ? Blocks.CHEST.getDefaultState()
					: net.minecraft.backport.v1_20.Backport120.DECORATED_POT.getDefaultState();
			return Blocks.AIR.getDefaultState();
		}
		return Blocks.AIR.getDefaultState();
	}

	static void fillChest(World w, BlockPos p, EaglercraftRandom r) {
		TileEntity te = w.getTileEntity(p);
		if (!(te instanceof TileEntityChest)) return;
		TileEntityChest c = (TileEntityChest) te;
		Object[][] pool = { { Items.ARROW, 8 }, { Items.BREAD, 4 }, { Items.EMERALD, 3 }, { Items.IRON_INGOT, 3 }, { Backport121.WIND_CHARGE, 6 },
				{ Items.BAKED_POTATO, 4 }, { net.minecraft.backport.v1_15.Backport115.HONEY_BOTTLE, 2 }, { Items.GOLDEN_CARROT, 2 }, { Backport121.TRIAL_KEY, 1 } };
		int n = 3 + r.nextInt(4);
		for (int i = 0; i < n; i++) {
			Object[] e = pool[r.nextInt(pool.length)];
			if (!(e[0] instanceof net.minecraft.item.Item)) continue;
			c.setInventorySlotContents(r.nextInt(27), new ItemStack((net.minecraft.item.Item) e[0], 1 + r.nextInt((Integer) e[1])));
		}
	}
}
