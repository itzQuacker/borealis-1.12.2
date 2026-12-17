package net.minecraft.backport.v1_20;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.20 generation for 1.12 worlds (new chunks only):
 *  - cherry groves: a third of the patches of hills and forests get cherry trees with pink petals beneath;
 *  - archaeology: suspicious sand under desert wells and desert temples and on ocean floors, and trail ruins
 *    (buried terracotta and mud brick walls with suspicious gravel) in taiga, jungle and forest.
 */
public final class Gen120 {

	private Gen120() {
	}

	static int rnd(long seed, int a, int b, int c, int n) {
		long h = seed ^ 0x2545F4914F6CDD1DL;
		h = (h ^ a * 0xBF58476D1CE4E5B9L) * 0x94D049BB133111EBL;
		h = (h ^ b * 0xC2B2AE3D27D4EB4FL) * 0x165667B19E3779F9L;
		h = (h ^ c * 0x27D4EB2F165667C5L) * 0x9E3779B97F4A7C15L;
		return (int) (((h ^ (h >>> 31)) >>> 1) % n);
	}

	static final int GROVE_CELL = 160;

	/**
	 * Cherry groves: round patches (40-64 blocks across the middle) in plains and
	 * mountains, one in some 160-block regions. No other trees grow inside them.
	 */
	public static boolean isCherryGrove(World world, BlockPos p) {
		return grove(world, p) > 0.0D;
	}

	/** How far inside a grove this spot is: above 0 inside, 1 in the middle. */
	static double grove(World world, BlockPos p) {
		if (Backport120.CHERRY == null || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return 0.0D;
		long seed = world.getSeed();
		int cx = floorDiv(p.getX(), GROVE_CELL), cz = floorDiv(p.getZ(), GROVE_CELL);
		int[] m = groveCenter(seed, cx, cz);
		if (m == null) return 0.0D;
		Biome b = world.getBiome(p);
		if (b == net.minecraft.world.biome.BiomeModern.CHERRY_GROVE) return 0.6D; // modern worlds: the real biome
		if (net.minecraft.world.biome.BiomeModern.isModern(world)) return 0.0D;
		if (!(b instanceof net.minecraft.world.biome.BiomeHills || b instanceof net.minecraft.world.biome.BiomePlains) || b.isSnowyBiome()) return 0.0D;
		int mx = m[0], mz = m[1];
		double r = 40 + rnd(seed, cx, 19, cz, 25);
		double dx = p.getX() - mx, dz = p.getZ() - mz;
		return 1.0D - Math.sqrt(dx * dx + dz * dz) / r;
	}

	/** Middle of the cherry grove of a 160-block region (if the biome there allows one), or null. */
	public static int[] groveCenter(long seed, int cx, int cz) {
		if (rnd(seed, cx, 11, cz, 4) != 0) return null;
		return new int[] { cx * GROVE_CELL + 40 + rnd(seed, cx, 13, cz, GROVE_CELL - 80), cz * GROVE_CELL + 40 + rnd(seed, cx, 17, cz, GROVE_CELL - 80) };
	}

	static int floorDiv(int a, int b) {
		return a >= 0 ? a / b : -((-a + b - 1) / b);
	}

	public static void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		if (Backport120.CHERRY == null || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return;
		if (world.getWorldType() == net.minecraft.world.WorldType.FLAT) return;
		BlockPos o = corner.add(8, 0, 8);
		if (grove(world, o.add(8, 0, 8)) > -0.3D) cherryGrove(world, rand, o);
		if (biome instanceof net.minecraft.world.biome.BiomeDesert) desertTemple(world, rand, o);
		if (biome instanceof net.minecraft.world.biome.BiomeOcean && rand.nextInt(12) == 0) oceanSand(world, rand, o);
		if ((biome instanceof net.minecraft.world.biome.BiomeTaiga || biome instanceof net.minecraft.world.biome.BiomeJungle
				|| biome instanceof net.minecraft.world.biome.BiomeForest) && rand.nextInt(150) == 0)
			trailRuins(world, rand, o.add(4 + rand.nextInt(8), 0, 4 + rand.nextInt(8)));
	}

	// ------------------------------------------------------------------ cherry groves
	static void cherryGrove(World world, EaglercraftRandom rand, BlockPos o) {
		int trees = 3 + rand.nextInt(3);
		for (int i = 0; i < trees; i++) {
			BlockPos p = world.getHeight(o.add(2 + rand.nextInt(12), 0, 2 + rand.nextInt(12)));
			double g = grove(world, p);
			if (g <= 0.0D || rand.nextDouble() > 0.4D + g || p.getY() > 100 || world.getBiome(p).getFloatTemperature(p) < 0.25F) continue;
			Block below = world.getBlockState(p.down()).getBlock();
			if ((below == Blocks.GRASS || below == Blocks.DIRT) && world.isAirBlock(p) && room(world, p)) cherryTree(world, rand, p);
		}
		// pink petal carpets
		for (int i = 0; i < 28; i++) {
			BlockPos p = world.getHeight(o.add(rand.nextInt(16), 0, rand.nextInt(16)));
			if (grove(world, p) <= 0.0D || world.getBiome(p).getFloatTemperature(p) < 0.25F) continue;
			if (world.getBlockState(p.down()).getBlock() == Blocks.GRASS && world.isAirBlock(p))
				world.setBlockState(p, Backport120.PINK_PETALS.getDefaultState().withProperty(Blocks120.PinkPetals.FACING, EnumFacing.getHorizontal(rand.nextInt(4)))
						.withProperty(Blocks120.PinkPetals.AMOUNT, Integer.valueOf(1 + rand.nextInt(4))), 2);
		}
	}

	/** No tree trunk (other than leaves) close by, so canopies don't grow into each other. */
	static boolean room(World world, BlockPos p) {
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -4; dz <= 4; dz++)
				for (int dy = 1; dy <= 6; dy++)
					if (world.getBlockState(p.add(dx, dy, dz)).getMaterial() == Material.WOOD) return false;
		return true;
	}

	static boolean free(World world, BlockPos p) {
		Material m = world.getBlockState(p).getMaterial();
		return m == Material.AIR || m == Material.LEAVES || m == Material.PLANTS || m == Material.VINE || world.getBlockState(p).getBlock() == Backport120.CHERRY.sapling;
	}

	/** A cherry tree: a short trunk splitting into two or three branches that bend outward, each with a round pink canopy. */
	public static void cherryTree(World world, EaglercraftRandom rand, BlockPos base) {
		Block log = Backport120.CHERRY.log, leaves = Backport120.CHERRY.leaves;
		int trunk = 2 + rand.nextInt(2);
		for (int y = 0; y < trunk; y++) if (free(world, base.up(y))) world.setBlockState(base.up(y), log.getDefaultState(), 2);
		int branches = 2 + rand.nextInt(2);
		EnumFacing first = EnumFacing.getHorizontal(rand.nextInt(4));
		for (int b = 0; b < branches; b++) {
			EnumFacing f = b == 0 ? first : b == 1 ? first.getOpposite() : first.rotateY();
			BlockPos p = base.up(trunk - 1);
			int len = 2 + rand.nextInt(2), up = 2 + rand.nextInt(2);
			for (int i = 0; i < len; i++) {
				p = p.offset(f);
				if (free(world, p)) world.setBlockState(p, log.getDefaultState().withProperty(net.minecraft.backport.v1_16.BlockPillar.AXIS, f.getAxis()), 2);
			}
			for (int i = 0; i < up; i++) {
				p = p.up();
				if (free(world, p)) world.setBlockState(p, log.getDefaultState(), 2);
			}
			canopy(world, rand, p, leaves);
		}
	}

	/** A wide pink dome around the end of a branch, with petals hanging off its underside. */
	static void canopy(World world, EaglercraftRandom rand, BlockPos c, Block leaves) {
		double[] radius = { 3.2D, 4.6D, 4.9D, 4.1D, 2.6D }; // layers from 1 below the branch end to 3 above
		for (int layer = 0; layer < radius.length; layer++) {
			int dy = layer - 1;
			double r = radius[layer];
			int ri = (int) Math.ceil(r);
			for (int dx = -ri; dx <= ri; dx++) {
				for (int dz = -ri; dz <= ri; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > r) continue;
					// only the rim of the lowest layer is ragged; the top stays closed
					if (layer == 0 && d > r - 1.0D && rand.nextInt(3) == 0) continue;
					BlockPos p = c.add(dx, dy, dz);
					if (world.isAirBlock(p) || world.getBlockState(p).getMaterial() == Material.PLANTS) world.setBlockState(p, leaves.getDefaultState(), 2);
				}
			}
		}
		// hanging leaves under the rim of the canopy
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < 2.5D || d > 4.6D || rand.nextInt(3) != 0) continue;
				BlockPos top = c.add(dx, d <= 3.2D ? -1 : 0, dz);
				if (world.getBlockState(top).getBlock() != leaves) continue;
				int len = 1 + rand.nextInt(2);
				for (int i = 1; i <= len; i++) {
					BlockPos p = top.down(i);
					if (!world.isAirBlock(p)) break;
					world.setBlockState(p, leaves.getDefaultState(), 2);
				}
			}
		}
	}

	// ------------------------------------------------------------------ archaeology
	static void suspicious(World world, BlockPos p, Block block, String table) {
		world.setBlockState(p, block.getDefaultState(), 2);
		TileEntity te = world.getTileEntity(p);
		if (te instanceof Blocks120.ArchaeologyTE) ((Blocks120.ArchaeologyTE) te).lootTable = "minecraft:archaeology/" + table;
	}

	/** Called by WorldGenDesertWells: one or two suspicious sand blocks around the bottom of the well. */
	public static void desertWell(World world, EaglercraftRandom rand, BlockPos well) {
		if (Backport120.SUSPICIOUS_SAND == null) return;
		int n = 1 + rand.nextInt(2);
		for (int i = 0; i < n; i++) {
			BlockPos p = well.add(rand.nextInt(5) - 2, -1 - rand.nextInt(2), rand.nextInt(5) - 2);
			if (world.getBlockState(p).getBlock() == Blocks.SAND || world.getBlockState(p).getBlock() == Blocks.SANDSTONE)
				suspicious(world, p, Backport120.SUSPICIOUS_SAND, "desert_well");
		}
	}

	/** Desert temples: their middle floor is orange terracotta around a blue one; bury suspicious sand around their base. */
	static void desertTemple(World world, EaglercraftRandom rand, BlockPos o) {
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 50; y < 80; y++) {
					BlockPos p = o.add(x, y, z);
					IBlockState s = world.getBlockState(p);
					if (s.getBlock() == Blocks.STAINED_HARDENED_CLAY && s.getBlock().getMetaFromState(s) == 11) {
						// the blue centre of the temple floor; the treasure room is 12 below
						for (int i = 0; i < 8; i++) {
							BlockPos q = p.add(rand.nextInt(17) - 8, -2 - rand.nextInt(4), rand.nextInt(17) - 8);
							if (world.getBlockState(q).getBlock() == Blocks.SAND && world.isAirBlock(q.up()) == false)
								suspicious(world, q, Backport120.SUSPICIOUS_SAND, "desert_pyramid");
						}
						return;
					}
				}
			}
		}
	}

	/** A few suspicious sand blocks on the sea floor (warm ruins give sniffer eggs). */
	static void oceanSand(World world, EaglercraftRandom rand, BlockPos o) {
		BlockPos top = world.getTopSolidOrLiquidBlock(o.add(rand.nextInt(16), 0, rand.nextInt(16)));
		BlockPos p = top;
		while (p.getY() > 20 && world.getBlockState(p).getMaterial() == Material.WATER) p = p.down();
		Block b = world.getBlockState(p).getBlock();
		boolean warm = world.getBiome(p).getFloatTemperature(p) >= 0.5F;
		if (b == Blocks.SAND) suspicious(world, p, Backport120.SUSPICIOUS_SAND, warm ? "ocean_ruin_warm" : "ocean_ruin_cold");
		else if (b == Blocks.GRAVEL) suspicious(world, p, Backport120.SUSPICIOUS_GRAVEL, warm ? "ocean_ruin_warm" : "ocean_ruin_cold");
	}

	/** The top solid ground block of a column (under trees, plants and snow), or -1 over water. */
	static int groundY(World world, int x, int z) {
		BlockPos p = world.getHeight(new BlockPos(x, 0, z));
		while (p.getY() > 1) {
			net.minecraft.block.material.Material m = world.getBlockState(p).getMaterial();
			if (m == net.minecraft.block.material.Material.AIR || m == net.minecraft.block.material.Material.LEAVES || m == net.minecraft.block.material.Material.WOOD
					|| m == net.minecraft.block.material.Material.PLANTS || m == net.minecraft.block.material.Material.VINE || m == net.minecraft.block.material.Material.SNOW
					|| m == net.minecraft.block.material.Material.GOURD || m == net.minecraft.block.material.Material.CACTUS) {
				p = p.down();
				continue;
			}
			return m.isLiquid() ? -1 : p.getY();
		}
		return -1;
	}

	/**
	 * Trail ruins: old terracotta and mud brick walls buried under the ground, the
	 * room between them filled with gravel and dirt. Each column follows the real
	 * ground (not the tree tops), only a few wall tops show at the surface, and
	 * steep or watery spots are skipped.
	 */
	static void trailRuins(World world, EaglercraftRandom rand, BlockPos c) {
		int[][] g = new int[11][11];
		int lo = 999, hi = -1;
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				int y = groundY(world, c.getX() + dx, c.getZ() + dz);
				if (y < 0) return;
				g[dx + 5][dz + 5] = y;
				lo = Math.min(lo, y);
				hi = Math.max(hi, y);
			}
		}
		if (hi - lo > 4) return; // too steep: it would show on the downhill side
		int depth = 6;
		Block mudBricks = net.minecraft.backport.v1_19.Backport119.MUD_BRICKS;
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 5 || (dx == 0 && Math.abs(dz) < 4);
				int top = g[dx + 5][dz + 5] - 1; // keep the grass (or sand) on top
				for (int dy = 0; dy < depth; dy++) {
					BlockPos p = new BlockPos(c.getX() + dx, top - dy, c.getZ() + dz);
					if (p.getY() < 2) break;
					if (wall && rand.nextInt(6) != 0) {
						int r = rand.nextInt(4);
						world.setBlockState(p, r == 0 && mudBricks != null ? mudBricks.getDefaultState()
								: Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(new int[] { 1, 4, 14, 12, 0 }[rand.nextInt(5)]), 2);
					} else if (rand.nextInt(14) == 0) {
						suspicious(world, p, Backport120.SUSPICIOUS_GRAVEL, rand.nextInt(8) == 0 ? "trail_ruins_rare" : "trail_ruins_common");
					} else {
						world.setBlockState(p, (dy < 2 ? Blocks.DIRT : Blocks.GRAVEL).getDefaultState(), 2);
					}
				}
			}
		}
		// a couple of wall tops show through the grass, level with it
		for (int i = 0; i < 3; i++) {
			int dx = rand.nextBoolean() ? 5 : -5, dz = rand.nextInt(11) - 5;
			int y = g[dx + 5][dz + 5];
			BlockPos p = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
			Block b = world.getBlockState(p).getBlock();
			if ((b == Blocks.GRASS || b == Blocks.DIRT) && world.isAirBlock(p.up())) world.setBlockState(p, Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(1), 2);
		}
	}
}
