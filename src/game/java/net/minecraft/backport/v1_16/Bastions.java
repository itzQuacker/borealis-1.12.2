package net.minecraft.backport.v1_16;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Bastion remnants for the 1.16 nether: a square blackstone keep on a foundation that reaches
 * down to the lava sea, two floors joined by a stair, piglins inside, and chests of gold,
 * obsidian, iron and string. A treasure pedestal of gold blocks with a chest on top stands in the
 * middle under an open atrium. One may stand in each 20 x 20 chunk region (not in basalt deltas).
 *
 * Built piece by piece as the chunks around it are decorated: each chunk sets only the blocks in
 * its own decoration square, so the keep comes out whole whatever order the chunks generate in.
 */
public final class Bastions {

	private Bastions() {
	}

	/** Region size in chunks. */
	static final int REGION = 20;
	/** Half the width of the walls, and of the whole site (a cleared yard all round). */
	static final int WALL = 11, SITE = 13;
	/** Wall height above the floor, and the upper floor's level. */
	static final int HEIGHT = 12, UPPER = 6;

	/** The bastion of a region: its middle at the ground floor, or null when the region has none. */
	public static BlockPos inRegion(long seed, int rx, int rz) {
		EaglercraftRandom r = new EaglercraftRandom(seed + rx * 341873128712L + rz * 132897987541L + 0x0BA57104L);
		int cx = rx * REGION + 2 + r.nextInt(REGION - 4), cz = rz * REGION + 2 + r.nextInt(REGION - 4);
		boolean there = r.nextInt(10) < 7;
		int floor = 36 + r.nextInt(10);
		if (!there) return null;
		int x = cx * 16 + 8, z = cz * 16 + 8;
		if (NetherPatches.zoneAt(seed, x, z) == NetherPatches.Zone.BASALT) return null;
		return new BlockPos(x, floor, z);
	}

	/** The nearest bastion's middle (nether coordinates) within maxDist blocks, or null. */
	public static BlockPos nearest(long seed, int x, int z, int maxDist) {
		int span = REGION * 16;
		int rx0 = floorDiv(x - maxDist, span), rx1 = floorDiv(x + maxDist, span);
		int rz0 = floorDiv(z - maxDist, span), rz1 = floorDiv(z + maxDist, span);
		BlockPos best = null;
		double bd = (double) maxDist * maxDist;
		for (int rx = rx0; rx <= rx1; rx++) {
			for (int rz = rz0; rz <= rz1; rz++) {
				BlockPos b = inRegion(seed, rx, rz);
				if (b == null) continue;
				double dx = b.getX() - x, dz = b.getZ() - z, d = dx * dx + dz * dz;
				if (d <= bd) {
					bd = d;
					best = b;
				}
			}
		}
		return best;
	}

	/** Chunk decoration: the part of any bastion that falls in this chunk's decoration square. */
	public static void decorate(World world, BlockPos corner) {
		if (Backport116.BLACKSTONE == null) return;
		int x0 = corner.getX() + 8, z0 = corner.getZ() + 8; // the square this chunk decorates
		int span = REGION * 16;
		int rx = floorDiv(x0 + 8, span), rz = floorDiv(z0 + 8, span);
		for (int ax = rx - 1; ax <= rx + 1; ax++) {
			for (int az = rz - 1; az <= rz + 1; az++) {
				BlockPos b = inRegion(world.getSeed(), ax, az);
				if (b == null) continue;
				if (b.getX() + SITE < x0 || b.getX() - SITE > x0 + 15 || b.getZ() + SITE < z0 || b.getZ() - SITE > z0 + 15) continue;
				build(world, b, x0, z0);
			}
		}
	}

	private static IBlockState bricks(EaglercraftRandom r) {
		int k = r.nextInt(100);
		if (k < 3) return Backport116.BLACKSTONE_BLOCKS[5].getDefaultState(); // gilded
		if (k < 18) return Backport116.BLACKSTONE_BLOCKS[4].getDefaultState(); // cracked
		if (k < 24) return Backport116.BLACKSTONE.getDefaultState();
		return Backport116.BLACKSTONE_BLOCKS[2].getDefaultState(); // polished bricks
	}

	private static void set(World world, BlockPos p, IBlockState s) {
		world.setBlockState(p, s, 2);
	}

	/** Sets the bastion's blocks with x in x0..x0+15 and z in z0..z0+15. */
	private static void build(World world, BlockPos mid, int x0, int z0) {
		int fy = mid.getY();
		IBlockState air = Blocks.AIR.getDefaultState();
		IBlockState polished = Backport116.BLACKSTONE_BLOCKS[1].getDefaultState();
		IBlockState chiseled = Backport116.BLACKSTONE_BLOCKS[3].getDefaultState();
		IBlockState gold = Blocks.GOLD_BLOCK.getDefaultState();
		IBlockState basalt = Backport116.BASALT.getDefaultState();
		for (int x = Math.max(x0, mid.getX() - SITE); x <= Math.min(x0 + 15, mid.getX() + SITE); x++) {
			for (int z = Math.max(z0, mid.getZ() - SITE); z <= Math.min(z0 + 15, mid.getZ() + SITE); z++) {
				int dx = x - mid.getX(), dz = z - mid.getZ();
				int ax = Math.abs(dx), az = Math.abs(dz);
				EaglercraftRandom r = new EaglercraftRandom(world.getSeed() ^ (x * 3129871L) ^ (z * 116129781L) ^ 0x5A5AL);
				// foundation: down to solid ground, or into the lava sea (at most 24 deep)
				for (int y = fy - 1; y >= Math.max(5, fy - 24); y--) {
					BlockPos p = new BlockPos(x, y, z);
					IBlockState s = world.getBlockState(p);
					boolean top = y == fy - 1;
					if (!top && s.getMaterial().isSolid() && !s.getMaterial().isLiquid()) break;
					if (top) set(world, p, ax <= WALL && az <= WALL ? polished : Backport116.BLACKSTONE.getDefaultState());
					else set(world, p, r.nextInt(6) == 0 ? basalt : Backport116.BLACKSTONE.getDefaultState());
				}
				boolean wall = ax == WALL && az <= WALL || az == WALL && ax <= WALL;
				boolean inside = ax < WALL && az < WALL;
				boolean door = wall && (ax <= 1 || az <= 1); // a 3 wide gate in the middle of each side
				for (int y = fy; y <= fy + HEIGHT + 1; y++) {
					BlockPos p = new BlockPos(x, y, z);
					int h = y - fy;
					IBlockState s = air;
					if (wall) {
						if (h < HEIGHT) s = door && h < 4 ? air : bricks(r);
						else if (h == HEIGHT) s = (dx + dz) % 2 == 0 ? polished : air; // battlements
						if (door && h == 4) s = chiseled;
					} else if (inside) {
						if (h == UPPER && !(ax <= 2 && az <= 2) && !(dz == -10 && dx >= -9 && dx <= -4)) s = polished; // upper floor round an open middle
						if (dz == -10 && dx >= -9 && dx <= -4 && h <= dx + 9) s = polished; // the stair up along the north wall
						if (h == 0 && ax <= 1 && az <= 1) s = (ax == az) ? gold : polished; // the treasure pedestal
						if (h == HEIGHT - 1 && (ax == WALL - 1 || az == WALL - 1)) s = r.nextInt(3) == 0 ? air : polished; // a broken roof edge
					} else if (h > 5) {
						continue; // the yard outside: clear only up to head height and a bit
					}
					set(world, p, s);
				}
			}
		}
		// chests and piglins: placed by the chunk that holds each spot
		chest(world, mid.add(0, 1, 0), x0, z0, true);
		chest(world, mid.add(-9, 0, 9), x0, z0, false);
		chest(world, mid.add(9, 0, -9), x0, z0, false);
		chest(world, mid.add(9, UPPER + 1, 9), x0, z0, false);
		chest(world, mid.add(-8, UPPER + 1, 8), x0, z0, false);
		if (mid.getX() >= x0 && mid.getX() <= x0 + 15 && mid.getZ() >= z0 && mid.getZ() <= z0 + 15) {
			EaglercraftRandom r = new EaglercraftRandom(world.getSeed() ^ mid.toLong());
			int n = 3 + r.nextInt(3);
			for (int i = 0; i < n; i++) {
				net.minecraft.backport.v1_16.mob.EntityPiglin pig = new net.minecraft.backport.v1_16.mob.EntityPiglin(world);
				double px = mid.getX() + 0.5 + (r.nextInt(15) - 7), pz = mid.getZ() + 0.5 + (r.nextInt(15) - 7);
				if (Math.abs(px - mid.getX()) < 2.5 && Math.abs(pz - mid.getZ()) < 2.5) px += 4; // not on the pedestal
				pig.setLocationAndAngles(px, mid.getY() + (i % 2 == 0 ? 0 : UPPER + 1), pz, r.nextFloat() * 360.0F, 0.0F);
				pig.enablePersistence();
				world.spawnEntityInWorld(pig);
			}
		}
	}

	private static void chest(World world, BlockPos p, int x0, int z0, boolean treasure) {
		if (p.getX() < x0 || p.getX() > x0 + 15 || p.getZ() < z0 || p.getZ() > z0 + 15) return;
		world.setBlockState(p, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.SOUTH), 2);
		TileEntity te = world.getTileEntity(p);
		if (!(te instanceof TileEntityChest)) return;
		TileEntityChest c = (TileEntityChest) te;
		EaglercraftRandom r = new EaglercraftRandom(world.getSeed() ^ p.toLong() ^ 0x7E57L);
		put(c, r, Items.GOLD_INGOT, treasure ? 8 : 3, treasure ? 16 : 9, 100);
		put(c, r, Items.GOLD_NUGGET, 4, 16, 50);
		put(c, r, Item.getItemFromBlock(Blocks.OBSIDIAN), treasure ? 4 : 1, treasure ? 8 : 5, treasure ? 100 : 50);
		put(c, r, Item.getItemFromBlock(Backport116.CRYING_OBSIDIAN), 1, 3, 30);
		put(c, r, Items.IRON_INGOT, 1, 4, 50);
		put(c, r, Items.STRING, 2, 6, 40);
		put(c, r, Items.ARROW, 4, 12, 40);
		put(c, r, Items.COOKED_PORKCHOP, 2, 5, 50);
		put(c, r, Items.GOLDEN_CARROT, 2, 6, 25);
		put(c, r, Items.FLINT_AND_STEEL, 1, 1, 15);
		if (treasure) {
			put(c, r, Items.DIAMOND, 1, 3, 40);
			put(c, r, Items.GOLDEN_APPLE, 1, 1, 30);
			put(c, r, Item.getItemFromBlock(Blocks.GOLD_BLOCK), 1, 2, 60);
		}
	}

	private static void put(TileEntityChest c, EaglercraftRandom r, Item item, int min, int max, int chance) {
		if (item == null || r.nextInt(100) >= chance) return;
		int n = min + (max > min ? r.nextInt(max - min + 1) : 0);
		int size = c.getSizeInventory();
		for (int tries = 0; tries < 12; tries++) {
			int slot = r.nextInt(size);
			if (!c.getStackInSlot(slot).func_190926_b()) continue;
			c.setInventorySlotContents(slot, new ItemStack(item, n));
			return;
		}
	}

	static int floorDiv(int a, int b) {
		int q = a / b;
		return (a % b != 0 && (a < 0) != (b < 0)) ? q - 1 : q;
	}
}
