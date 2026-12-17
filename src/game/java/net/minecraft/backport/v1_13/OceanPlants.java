package net.minecraft.backport.v1_13;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BackportWater;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.13 ocean plants for 1.12 oceans, run from BiomeOcean.decorate: seagrass
 * meadows on the sea floor, kelp forests that reach up towards the surface
 * (not in frozen oceans), and the odd cluster of sea pickles. Only new chunks
 * get them; existing oceans stay as they were.
 */
public final class OceanPlants {

	private OceanPlants() {
	}

	public static void decorate(World world, EaglercraftRandom rand, BlockPos chunkCorner, Biome biome) {
		if (Backport113.KELP == null) return;
		boolean frozen = biome.getEnableSnow() || biome.getTemperature() < 0.15F;
		// seagrass: about 48 tries per chunk
		for (int i = 0; i < 48; i++) {
			BlockPos floor = seaFloor(world, chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
			if (floor == null) continue;
			BlockPos p = floor.up();
			if (!Backport113.SEAGRASS.canPlaceBlockAt(world, p)) continue;
			if (rand.nextInt(5) == 0 && BackportWater.isWaterSource(world, p.up())) {
				Backport113.TALL_SEAGRASS.placeAt(world, p, 2);
			} else {
				world.setBlockState(p, Backport113.SEAGRASS.getDefaultState(), 2);
			}
		}
		// kelp: a forest of 0-30 stalks, none in frozen oceans
		if (!frozen) {
			int stalks = rand.nextInt(3) == 0 ? 0 : 6 + rand.nextInt(24);
			for (int i = 0; i < stalks; i++) {
				BlockPos floor = seaFloor(world, chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
				if (floor == null) continue;
				growKelp(world, rand, floor.up());
			}
		}
		// sea pickles: rare, 1-4 together
		if (rand.nextInt(16) == 0) {
			BlockPos floor = seaFloor(world, chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
			if (floor != null && BackportWater.isWaterSource(world, floor.up())) {
				IBlockState pickle = Backport113.SEA_PICKLE.getDefaultState().withProperty(BlockSeaPickle.PICKLES, Integer.valueOf(1 + rand.nextInt(4)));
				world.setBlockState(floor.up(), pickle, 2);
			}
		}
	}

	/** 1.13 rivers: seagrass on the river bed (no kelp). */
	public static void decorateRiver(World world, EaglercraftRandom rand, BlockPos chunkCorner) {
		if (Backport113.SEAGRASS == null) return;
		for (int i = 0; i < 32; i++) {
			BlockPos floor = seaFloor(world, chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
			if (floor == null) continue;
			BlockPos p = floor.up();
			if (Backport113.SEAGRASS.canPlaceBlockAt(world, p)) world.setBlockState(p, Backport113.SEAGRASS.getDefaultState(), 2);
		}
	}

	/**
	 * Old chunks (saved before 1.13 plants existed): the same plants, placed only
	 * inside this chunk and only into water at sea level, so builds are never touched.
	 */
	public static void retrogen(World world, net.minecraft.world.chunk.Chunk chunk) {
		if (Backport113.KELP == null) return;
		BlockPos corner = new BlockPos(chunk.xPosition << 4, 0, chunk.zPosition << 4);
		Biome biome = world.getBiome(corner.add(8, 0, 8));
		boolean ocean = biome instanceof net.minecraft.world.biome.BiomeOcean;
		boolean river = biome instanceof net.minecraft.world.biome.BiomeRiver;
		if (!ocean && !river) return;
		EaglercraftRandom rand = new EaglercraftRandom(world.getSeed() ^ (chunk.xPosition * 341873128712L + chunk.zPosition * 132897987541L));
		boolean frozen = biome.getEnableSnow() || biome.getTemperature() < 0.15F;
		for (int i = 0; i < (ocean ? 48 : 32); i++) {
			BlockPos floor = seaFloor(world, corner.add(rand.nextInt(16), 0, rand.nextInt(16)));
			if (floor == null) continue;
			BlockPos p = floor.up();
			if (!Backport113.SEAGRASS.canPlaceBlockAt(world, p)) continue;
			if (ocean && rand.nextInt(5) == 0 && BackportWater.isWaterSource(world, p.up())) Backport113.TALL_SEAGRASS.placeAt(world, p, 2);
			else world.setBlockState(p, Backport113.SEAGRASS.getDefaultState(), 2);
		}
		if (ocean && !frozen && rand.nextInt(3) != 0) {
			int stalks = 6 + rand.nextInt(24);
			for (int i = 0; i < stalks; i++) {
				BlockPos floor = seaFloor(world, corner.add(rand.nextInt(16), 0, rand.nextInt(16)));
				if (floor != null) growKelp(world, rand, floor.up());
			}
		}
	}

	/** The top solid block under the water column at x/z, or null when there's no water there. */
	static BlockPos seaFloor(World world, BlockPos column) {
		int sea = world.getSeaLevel() - 1;
		BlockPos p = new BlockPos(column.getX(), sea, column.getZ());
		if (!BackportWater.isWaterSource(world, p)) return null;
		while (p.getY() > 1 && BackportWater.isWater(world.getBlockState(p))) p = p.down();
		return p;
	}

	/** Grows a stalk from base upwards, stopping a block or more below the surface. */
	static void growKelp(World world, EaglercraftRandom rand, BlockPos base) {
		if (!Backport113.KELP.canPlaceBlockAt(world, base)) return;
		int room = 0;
		while (BackportWater.isWaterSource(world, base.up(room + 1)) && room < 24) room++;
		if (room < 1) return;
		int height = 1 + rand.nextInt(Math.max(1, room));
		for (int i = 0; i < height - 1; i++) world.setBlockState(base.up(i), Backport113.KELP_PLANT.getDefaultState(), 2);
		world.setBlockState(base.up(height - 1), Backport113.KELP.getDefaultState().withProperty(BlockKelp.AGE, Integer.valueOf(rand.nextInt(15))), 2);
	}
}
