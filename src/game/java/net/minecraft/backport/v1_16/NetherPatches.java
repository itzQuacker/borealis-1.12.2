package net.minecraft.backport.v1_16;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorSimplex;
import net.minecraft.world.gen.feature.WorldGenMinable;

/**
 * 1.16 nether for 1.12's single nether biome: a smooth noise splits the nether
 * into crimson forests, warped forests, soul sand valleys, basalt deltas and
 * plain wastes. Each zone re-dresses the exposed netherrack and adds its plants
 * (huge fungi, roots, sprouts) or basalt pillars. Everywhere: ancient debris and
 * blackstone blobs. New nether chunks only.
 */
public final class NetherPatches {

	enum Zone {
		WASTES, CRIMSON, WARPED, SOUL_VALLEY, BASALT
	}

	private static NoiseGeneratorSimplex noiseA, noiseB;
	private static long noiseSeed = Long.MIN_VALUE;

	private NetherPatches() {
	}

	private static NoiseGeneratorSimplex detail;

	/** Small-scale noise (-1..1) for patterns inside a zone. */
	static double detail(double x, double z) {
		return detail.getValue(x, z);
	}

	static Zone zoneAt(World world, int x, int z) {
		return zoneAt(world.getSeed(), x, z);
	}

	/** Which 1.16 nether zone a column is in, for a world seed ("WASTES", "CRIMSON", "WARPED", "SOUL_VALLEY" or "BASALT"). */
	public static String zoneName(long seed, int x, int z) {
		return zoneAt(seed, x, z).name();
	}

	static Zone zoneAt(long seed, int x, int z) {
		if (noiseA == null || noiseSeed != seed) {
			noiseSeed = seed;
			noiseA = new NoiseGeneratorSimplex(new EaglercraftRandom(noiseSeed ^ 0x5DEECE66DL));
			noiseB = new NoiseGeneratorSimplex(new EaglercraftRandom(noiseSeed ^ 0x2545F4914F6CDD1DL));
			detail = new NoiseGeneratorSimplex(new EaglercraftRandom(noiseSeed ^ 0x9E3779B97F4A7C15L));
		}
		double j = detail.getValue(x / 24.0D, z / 24.0D) * 0.06D; // ragged, natural-looking borders
		double a = noiseA.getValue(x / 320.0D, z / 320.0D) + j;
		double b = noiseB.getValue(x / 320.0D, z / 320.0D) - j;
		if (a > 0.32D) return Zone.CRIMSON;
		if (a < -0.32D) return Zone.WARPED;
		if (b > 0.38D) return Zone.SOUL_VALLEY;
		if (b < -0.42D) return Zone.BASALT;
		return Zone.WASTES;
	}

	public static void decorate(World world, EaglercraftRandom rand, BlockPos corner) {
		if (Backport116.ANCIENT_DEBRIS == null) return;
		BlockPos origin = corner.add(8, 0, 8);
		Zone zone = zoneAt(world, origin.getX() + 8, origin.getZ() + 8);
		switch (zone) {
		case CRIMSON:
		case WARPED:
			boolean warped = zone == Zone.WARPED;
			for (int i = 0; i < 8; i++) {
				BlockPos top = surface(world, origin.add(rand.nextInt(16), 0, rand.nextInt(16)), rand);
				if (top != null && world.getBlockState(top).getBlock() instanceof BlockNylium && ((BlockNylium) world.getBlockState(top).getBlock()).warped == warped) hugeFungus(world, rand, top.up(), warped, true);
			}
			for (int i = 0; i < 6; i++) {
				BlockPos top = surface(world, origin.add(rand.nextInt(16), 0, rand.nextInt(16)), rand);
				if (top != null) sprout(world, rand, top, warped, 4, 0.6F);
			}
			break;
		case BASALT:
			// 1.16 basalt_columns: small clusters (reach 1, 1-4 tall) and big ones (reach 2-3, 5-10 tall)
			for (int i = 0; i < 4; i++) basaltColumns(world, rand, origin.add(rand.nextInt(16), 0, rand.nextInt(16)), 1, 1, 4, false);
			for (int i = 0; i < 2; i++) basaltColumns(world, rand, origin.add(rand.nextInt(16), 0, rand.nextInt(16)), 2 + rand.nextInt(2), 5, 10, false);
			for (int i = 0; i < 2; i++) basaltColumns(world, rand, origin.add(rand.nextInt(16), 0, rand.nextInt(16)), 1 + rand.nextInt(2), 2, 6, true);
			break;
		default:
			break;
		}
		// everywhere: blackstone blobs low down, ancient debris (rare, mostly at y 8-22)
		WorldGenMinable blackstone = new WorldGenMinable(Backport116.BLACKSTONE.getDefaultState(), 33, BlockMatcher.forBlock(Blocks.NETHERRACK));
		blackstone.generate(world, rand, corner.add(rand.nextInt(16), 5 + rand.nextInt(23), rand.nextInt(16)));
		new WorldGenMinable(Backport116.ANCIENT_DEBRIS.getDefaultState(), 3, BlockMatcher.forBlock(Blocks.NETHERRACK))
				.generate(world, rand, corner.add(rand.nextInt(16), 8 + rand.nextInt(15), rand.nextInt(16)));
		new WorldGenMinable(Backport116.ANCIENT_DEBRIS.getDefaultState(), 2, BlockMatcher.forBlock(Blocks.NETHERRACK))
				.generate(world, rand, corner.add(rand.nextInt(16), 8 + rand.nextInt(112), rand.nextInt(16)));
	}

	/**
	 * While the chunk is generated (before lighting, so it's cheap): each column takes
	 * its own zone, so borders follow the noise instead of chunk edges.
	 *  - forests: the netherrack floor (air above) becomes nylium;
	 *  - soul sand valleys: the floor and up to 3 blocks under it become soul sand / soul soil;
	 *  - basalt deltas: all netherrack becomes basalt with blackstone veins, and the floor is pitted
 *    with shallow lava pools rimmed with magma (1.16's "delta" feature).
	 */
	public static void dressPrimer(World world, int chunkX, int chunkZ, net.minecraft.world.chunk.ChunkPrimer primer) {
		if (Backport116.BASALT == null) return;
		IBlockState netherrack = Blocks.NETHERRACK.getDefaultState(), air = Blocks.AIR.getDefaultState();
		IBlockState basalt = Backport116.BASALT.getDefaultState(), blackstone = Backport116.BLACKSTONE.getDefaultState();
		IBlockState soulSand = Blocks.SOUL_SAND.getDefaultState(), soulSoil = Backport116.SOUL_SOIL.getDefaultState();
		IBlockState crimson = Backport116.CRIMSON_NYLIUM.getDefaultState(), warped = Backport116.WARPED_NYLIUM.getDefaultState();
		IBlockState gravel = Blocks.GRAVEL.getDefaultState();
		IBlockState magma = Blocks.MAGMA.getDefaultState(), lava = Blocks.LAVA.getDefaultState();
		java.util.List<int[]> pools = new java.util.ArrayList<int[]>();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int bx = (chunkX << 4) + x, bz = (chunkZ << 4) + z;
				Zone zone = zoneAt(world, bx, bz);
				if (zone == Zone.WASTES) continue;
				double d = detail(bx / 9.0D, bz / 9.0D);
				for (int y = 126; y > 0; y--) {
					IBlockState s = primer.getBlockState(x, y, z);
					// deltas have no soul sand or gravel beaches
					if (s != netherrack && !(zone == Zone.BASALT && (s == soulSand || s == gravel))) continue;
					boolean top = primer.getBlockState(x, y + 1, z) == air;
					switch (zone) {
					case CRIMSON:
					case WARPED:
						if (top) primer.setBlockState(x, y, z, zone == Zone.CRIMSON ? crimson : warped);
						break;
					case SOUL_VALLEY:
						if (top) {
							IBlockState soul = d > 0.0D ? soulSoil : soulSand;
							for (int k = 0; k < 3 && y - k > 0 && primer.getBlockState(x, y - k, z) == netherrack; k++) primer.setBlockState(x, y - k, z, soul);
						}
						break;
					case BASALT:
						double v = detail(bx / 7.0D + y * 0.31D, bz / 7.0D - y * 0.17D);
						primer.setBlockState(x, y, z, v > 0.35D ? blackstone : basalt);
						if (top && x > 0 && x < 15 && z > 0 && z < 15 && isDelta(bx, bz)) pools.add(new int[] { x, y, z });
						break;
					default:
						break;
					}
				}
			}
		}
		// deltas: shallow lava pools sunk into the floor, only where all four sides and the bottom hold the lava
		java.util.List<int[]> placed = new java.util.ArrayList<int[]>();
		for (int[] p : pools) {
			int x = p[0], y = p[1], z = p[2];
			if (!solid(primer.getBlockState(x, y - 1, z)) || !solid(primer.getBlockState(x + 1, y, z)) || !solid(primer.getBlockState(x - 1, y, z))
					|| !solid(primer.getBlockState(x, y, z + 1)) || !solid(primer.getBlockState(x, y, z - 1))) continue;
			placed.add(p);
		}
		for (int[] p : placed) primer.setBlockState(p[0], p[1], p[2], lava);
		// ...rimmed with magma blocks
		for (int[] p : placed) {
			for (int[] o : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { -1, -1 }, { 1, -1 }, { -1, 1 } }) {
				int x = p[0] + o[0], z = p[2] + o[1];
				if (x < 0 || x > 15 || z < 0 || z > 15) continue;
				IBlockState rim = primer.getBlockState(x, p[1], z);
				if ((rim == basalt || rim == blackstone) && primer.getBlockState(x, p[1] + 1, z) == air) primer.setBlockState(x, p[1], z, magma);
			}
		}
	}

	/** Where the basalt-delta floor has lava pools (blobs a few blocks across, like 1.16's delta feature). */
	static boolean isDelta(int bx, int bz) {
		return detail(bx / 5.5D + 311.0D, bz / 5.5D - 173.0D) > 0.42D;
	}

	private static boolean solid(IBlockState s) {
		return s.getMaterial().isSolid();
	}

	/**
	 * 1.16 basalt columns: a cluster of basalt pillars around a point, each column
	 * a little shorter towards the edge. Hanging ones grow down from the ceiling.
	 */
	static void basaltColumns(World world, EaglercraftRandom rand, BlockPos column, int reach, int minH, int maxH, boolean ceiling) {
		BlockPos centre = ceiling ? ceiling(world, column, rand) : surface(world, column, rand);
		if (centre == null) return;
		Block base = world.getBlockState(centre).getBlock();
		if (base != Backport116.BASALT && base != Backport116.BLACKSTONE && base != Blocks.MAGMA && base != Blocks.NETHERRACK) return;
		IBlockState basalt = Backport116.BASALT.getDefaultState();
		int height = minH + rand.nextInt(maxH - minH + 1);
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				int dist = Math.abs(dx) + Math.abs(dz);
				if (dist > reach + 1 || (dist > 0 && rand.nextInt(reach + 2) < dist)) continue;
				BlockPos start = findFloor(world, centre.add(dx, 0, dz), ceiling);
				if (start == null) continue;
				int h = Math.max(1, height - rand.nextInt(dist + 1) * 2 - rand.nextInt(2));
				for (int k = 1; k <= h; k++) {
					BlockPos p = ceiling ? start.down(k) : start.up(k);
					if (!world.isAirBlock(p)) break;
					world.setBlockState(p, basalt, 2);
				}
			}
		}
	}

	/** The floor (or ceiling) block within a few blocks of the given height in this column, or null. */
	private static BlockPos findFloor(World world, BlockPos near, boolean ceiling) {
		for (int k = 0; k <= 8; k++) {
			BlockPos p = near.up(ceiling ? -4 + k : 4 - k);
			IBlockState s = world.getBlockState(p);
			if (!s.getMaterial().isSolid()) continue;
			if (world.isAirBlock(ceiling ? p.down() : p.up())) return p;
		}
		return null;
	}

	/** A random ceiling block (with air under it) in the column, or null. */
	private static BlockPos ceiling(World world, BlockPos column, EaglercraftRandom rand) {
		int start = 34 + rand.nextInt(80);
		for (int y = start; y < 125; y++) {
			BlockPos p = new BlockPos(column.getX(), y, column.getZ());
			if (world.getBlockState(p).getMaterial().isSolid() && world.isAirBlock(p.down())) return p;
		}
		return null;
	}

	/** A random ground block (with air above) in the column, or null. */
	private static BlockPos surface(World world, BlockPos column, EaglercraftRandom rand) {
		int start = 30 + rand.nextInt(90);
		for (int y = start; y > 6; y--) {
			BlockPos p = new BlockPos(column.getX(), y, column.getZ());
			IBlockState s = world.getBlockState(p);
			if (s.getMaterial().isSolid() && world.isAirBlock(p.up())) return p;
		}
		return null;
	}

	/** Roots, fungi and (warped) sprouts on nylium around a block (nylium bone meal and forest floors). */
	public static void sprout(World world, EaglercraftRandom rand, BlockPos centre, boolean warped, int radius, float chance) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dy = -2; dy <= 2; dy++) {
					BlockPos ground = centre.add(dx, dy, dz);
					Block g = world.getBlockState(ground).getBlock();
					if (!(g instanceof BlockNylium) || ((BlockNylium) g).warped != warped || !world.isAirBlock(ground.up()) || rand.nextFloat() > chance) continue;
					int r = rand.nextInt(10);
					Block plant = r < 6 ? (warped ? Backport116.WARPED_ROOTS : Backport116.CRIMSON_ROOTS)
							: r < 8 && warped ? Backport116.NETHER_SPROUTS : (warped ? Backport116.WARPED_FUNGUS : Backport116.CRIMSON_FUNGUS);
					world.setBlockState(ground.up(), plant.getDefaultState(), 2);
				}
			}
		}
	}

	/** A huge crimson or warped fungus: a stem 4-13 tall under a cap of wart blocks dotted with shroomlights. */
	public static void hugeFungus(World world, EaglercraftRandom rand, BlockPos base, boolean warped, boolean worldgen) {
		int height = 4 + rand.nextInt(10);
		for (int y = 1; y <= height + 1; y++) {
			if (!world.isAirBlock(base.up(y)) && !(world.getBlockState(base.up(y)).getBlock() instanceof BlockNetherPlant)) return; // no room
		}
		IBlockState stem = (warped ? Backport116.WARPED_STEM : Backport116.CRIMSON_STEM).getDefaultState().withProperty(BlockRotatedPillar.AXIS,
				EnumFacing.Axis.Y);
		IBlockState wart = warped ? Backport116.WARPED_WART_BLOCK.getDefaultState() : Blocks.NETHER_WART_BLOCK.getDefaultState();
		int flags = worldgen ? 2 : 3;
		for (int y = 0; y < height; y++) world.setBlockState(base.up(y), stem, flags);
		BlockPos top = base.up(height);
		for (int layer = 0; layer < 4; layer++) {
			int r = layer == 0 ? 1 : 2;
			BlockPos c = top.down(layer);
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) == r && Math.abs(dz) == r) continue; // round corners
					BlockPos p = c.add(dx, 0, dz);
					boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
					if (layer > 0 && !edge) continue; // the cap is hollow underneath
					if (!world.isAirBlock(p) || (layer == 3 && rand.nextInt(3) == 0)) continue;
					world.setBlockState(p, rand.nextInt(14) == 0 ? Backport116.SHROOMLIGHT.getDefaultState() : wart, flags);
				}
			}
		}
		world.setBlockState(top, wart, flags);
	}
}
