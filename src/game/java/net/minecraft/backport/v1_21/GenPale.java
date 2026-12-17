package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenCanopyTree;

/**
 * 1.21.4 pale gardens for 1.12 worlds (new chunks only): round patches of roofed forest
 * turn into a pale garden - pale oak trees hung with pale moss (some with a creaking heart
 * in the trunk), pale moss on the ground and eyeblossoms.
 */
public final class GenPale {

	private GenPale() {
	}

	public static final int CELL = 192;

	public static boolean roofed(Biome b) {
		int id = Biome.getIdForBiome(b);
		return id == 29 || id == 157 || id == 54;
	}

	/** Middle and radius of the pale garden of a region, or null. */
	public static int[] garden(long seed, int cx, int cz) {
		if (Gen121.rnd(seed, cx, 31, cz, 2) != 0) return null;
		return new int[] { cx * CELL + 48 + Gen121.rnd(seed, cx, 33, cz, CELL - 96), cz * CELL + 48 + Gen121.rnd(seed, cx, 37, cz, CELL - 96), 56 + Gen121.rnd(seed, cx, 39, cz, 35) };
	}

	/** Above 0 inside a pale garden (1 in the middle). */
	public static double inside(World w, BlockPos p) {
		if (Backport121.PALE_OAK == null || w.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return 0;
		if (w.getBiome(p) == net.minecraft.world.biome.BiomeModern.PALE_GARDEN) return 1; // modern worlds: the real biome
		if (net.minecraft.world.biome.BiomeModern.isModern(w)) return 0;
		int cx = Gen121.floorDiv(p.getX(), CELL), cz = Gen121.floorDiv(p.getZ(), CELL);
		int[] g = garden(w.getSeed(), cx, cz);
		if (g == null || !centeredInForest(w, cx, cz, g) || !roofed(w.getBiome(p))) return 0;
		double dx = p.getX() - g[0], dz = p.getZ() - g[1];
		return 1.0D - Math.sqrt(dx * dx + dz * dz) / g[2];
	}

	static final java.util.Map<Long, Boolean> CENTERS = new java.util.HashMap<Long, Boolean>();

	/** A garden only grows where its middle is in a roofed forest (asks the biome generator, no chunk needed). */
	public static boolean centeredInForest(World w, int cx, int cz, int[] g) {
		long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL) ^ w.getSeed() * 31L;
		Boolean b = CENTERS.get(key);
		if (b == null) {
			if (CENTERS.size() > 4096) CENTERS.clear();
			b = Boolean.valueOf(roofed(w.getBiomeProvider().getBiome(new BlockPos(g[0], 64, g[1]), Biome.getBiome(1))));
			CENTERS.put(key, b);
		}
		return b.booleanValue();
	}

	public static boolean isPaleGarden(World w, BlockPos p) {
		return inside(w, p) > 0;
	}

	/** BiomeForest (roofed forest): replaces the dark oaks and huge mushrooms where a pale garden is. Returns false to leave the chunk to vanilla. */
	public static boolean decorate(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome) {
		boolean any = false;
		for (int i = 0; i < 4 && !any; i++) any = isPaleGarden(world, chunk.add(8 + (i & 1) * 15, 0, 8 + (i >> 1) * 15)) || isPaleGarden(world, chunk.add(16, 0, 16));
		if (!any) return false;
		for (int i = 0; i < 4; ++i) {
			for (int j = 0; j < 4; ++j) {
				BlockPos p = world.getHeight(chunk.add(i * 4 + 9 + rand.nextInt(3), 0, j * 4 + 9 + rand.nextInt(3)));
				if (isPaleGarden(world, p)) {
					if (rand.nextInt(3) != 0) tree(world, rand, p, rand.nextInt(6) == 0);
				} else if (rand.nextInt(20) == 0) {
					new net.minecraft.world.gen.feature.WorldGenBigMushroom().generate(world, rand, p);
				} else {
					net.minecraft.world.gen.feature.WorldGenAbstractTree t = biome.genBigTreeChance(rand);
					t.setDecorationDefaults();
					if (t.generate(world, rand, p)) t.generateSaplings(world, rand, p);
				}
			}
		}
		// ground: pale moss patches, moss carpets and eyeblossoms
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				BlockPos top = world.getHeight(chunk.add(8 + x, 0, 8 + z));
				BlockPos ground = top.down();
				while (ground.getY() > 1 && (world.getBlockState(ground).getMaterial() == Material.LEAVES || world.getBlockState(ground).getMaterial() == Material.WOOD
						|| world.isAirBlock(ground) || world.getBlockState(ground).getMaterial() == Material.VINE))
					ground = ground.down();
				if (world.getBlockState(ground).getBlock() != Blocks.GRASS || !isPaleGarden(world, ground)) continue;
				double n = Math.sin((ground.getX()) * 0.23D) + Math.cos((ground.getZ()) * 0.19D) + Math.sin((ground.getX() + ground.getZ()) * 0.11D);
				BlockPos above = ground.up();
				if (n > 0.6D) {
					world.setBlockState(ground, Backport121.PALE_MOSS_BLOCK.getDefaultState(), 2);
					if (world.isAirBlock(above) && rand.nextInt(3) != 0) world.setBlockState(above, Backport121.PALE_MOSS_CARPET.getDefaultState(), 2);
				} else if (world.isAirBlock(above) || world.getBlockState(above).getBlock() == Blocks.TALLGRASS) {
					int r = rand.nextInt(40);
					if (r == 0) world.setBlockState(above, Backport121.CLOSED_EYEBLOSSOM.getDefaultState(), 2);
					else if (r < 6) world.setBlockState(above, Backport121.PALE_MOSS_CARPET.getDefaultState(), 2);
					else if (world.getBlockState(above).getBlock() == Blocks.TALLGRASS && rand.nextInt(3) == 0) world.setBlockToAir(above);
				}
			}
		}
		return true;
	}

	/** A pale oak (the dark oak shape) with pale moss hanging from its leaves; maybe a creaking heart in its trunk. */
	public static boolean tree(World world, EaglercraftRandom rand, BlockPos pos, boolean heart) {
		IBlockState log = Backport121.PALE_OAK.log.getDefaultState(), leaves = Backport121.PALE_OAK.leaves.getDefaultState();
		WorldGenCanopyTree t = new WorldGenCanopyTree(true, log, leaves);
		if (!t.generate(world, rand, pos)) return false;
		Block l = Backport121.PALE_OAK.leaves, lg = Backport121.PALE_OAK.log;
		// hanging moss under the canopy
		for (int dx = -6; dx <= 7; dx++) {
			for (int dz = -6; dz <= 7; dz++) {
				if (rand.nextInt(5) != 0) continue;
				for (int dy = 12; dy >= 3; dy--) {
					BlockPos p = pos.add(dx, dy, dz);
					if (world.getBlockState(p).getBlock() != l) continue;
					int len = 1 + rand.nextInt(3);
					for (int i = 1; i <= len && world.isAirBlock(p.down(i)); i++)
						world.setBlockState(p.down(i), Backport121.PALE_HANGING_MOSS.getDefaultState(), 2);
					break;
				}
			}
		}
		if (heart) {
			for (int dy = 2; dy < 6; dy++) {
				BlockPos p = pos.up(dy);
				if (world.getBlockState(p).getBlock() == lg && world.getBlockState(p.up()).getBlock() == lg && world.getBlockState(p.down()).getBlock() == lg) {
					world.setBlockState(p, Backport121.CREAKING_HEART.getDefaultState().withProperty(Pale.CreakingHeart.STATE, Pale.HeartState.DORMANT), 2);
					break;
				}
			}
		}
		return true;
	}
}
