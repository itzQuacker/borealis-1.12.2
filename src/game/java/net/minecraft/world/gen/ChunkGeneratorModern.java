package net.minecraft.world.gen;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.modern.ModernTerrain;

/**
 * Borealis: the "Modern" world type. Land, oceans, mountains, rivers and noise
 * caves come from {@link ModernTerrain} (the 1.18 to 1.21.11 generator, fitted
 * into 0 to 255); biomes from the modern multi-noise table. Surfaces, the old
 * carvers (which the modern game still has), structures and decoration are the
 * overworld's as before, without the surface water lakes 1.18 removed.
 */
public class ChunkGeneratorModern extends ChunkGeneratorOverworld {

	private final ModernTerrain terrain;
	private final World world;
	private final byte[] codes = new byte[65536];
	private static final IBlockState STONE = Blocks.STONE.getDefaultState(), WATER = Blocks.WATER.getDefaultState(),
			AIR = Blocks.AIR.getDefaultState(), LAVA = Blocks.LAVA.getDefaultState();

	public ChunkGeneratorModern(World world, long seed, boolean mapFeatures) {
		super(world, seed, mapFeatures, "{\"useWaterLakes\":false,\"useCaves\":false,\"useLavaLakes\":false,\"useRavines\":false,\"seaLevel\":" + ModernTerrain.SEA + "}");
		this.world = world;
		this.terrain = new ModernTerrain(seed);
	}

	public void setBlocksInChunk(int x, int z, ChunkPrimer primer) {
		terrain.fill(x, z, codes, null);
		for (int i = 0; i < 65536; i++) {
			byte b = codes[i];
			if (b == ModernTerrain.AIR) continue;
			primer.setBlockState(i >> 12, i & 255, (i >> 8) & 15, b == ModernTerrain.WATER ? WATER : b == ModernTerrain.DEEPSLATE ? deepslate() : STONE);
		}
	}

	private static IBlockState deepslate() {
		net.minecraft.block.Block d = net.minecraft.backport.v1_17.Backport117.DEEPSLATE;
		return d == null ? STONE : d.getDefaultState();
	}

	/** Ores at the modern game's heights (moved up by 64) on top of 1.12's. */
	public void populate(int x, int z) {
		super.populate(x, z);
		net.lax1dude.eaglercraft.EaglercraftRandom r = new net.lax1dude.eaglercraft.EaglercraftRandom(world.getSeed() ^ (x * 341873128712L + z * 132897987541L) ^ 0x6F7265L);
		net.minecraft.util.math.BlockPos o = new net.minecraft.util.math.BlockPos(x * 16, 0, z * 16); // the vein generator adds 8 itself
		ores(r, o, Blocks.IRON_ORE, 9, 10, 64, 136, true); // iron: around modern y 16
		ores(r, o, Blocks.IRON_ORE, 9, 6, 200, 255, false); // and high in the mountains
		ores(r, o, Blocks.COAL_ORE, 17, 12, 128, 255, false); // coal up into the mountains
		ores(r, o, Blocks.GOLD_ORE, 9, 3, 16, 96, true);
		ores(r, o, Blocks.REDSTONE_ORE, 8, 4, 0, 80, false);
		ores(r, o, Blocks.DIAMOND_ORE, 8, 3, 0, 80, true);
		ores(r, o, Blocks.LAPIS_ORE, 7, 2, 32, 128, true);
	}

	private void ores(net.lax1dude.eaglercraft.EaglercraftRandom r, net.minecraft.util.math.BlockPos o, net.minecraft.block.Block ore, int size, int count, int lo, int hi,
			boolean triangle) {
		net.minecraft.world.gen.feature.WorldGenMinable g = new net.minecraft.world.gen.feature.WorldGenMinable(ore.getDefaultState(), size);
		for (int i = 0; i < count; i++) {
			int y = triangle ? lo + (r.nextInt(hi - lo + 1) + r.nextInt(hi - lo + 1)) / 2 : lo + r.nextInt(hi - lo + 1);
			if (y > 255) y = 255;
			g.generate(world, r, o.add(r.nextInt(16), y, r.nextInt(16)));
		}
	}

	public void replaceBiomeBlocks(int x, int z, ChunkPrimer primer, Biome[] biomes) {
		super.replaceBiomeBlocks(x, z, primer, biomes);
		this.oceanFloors(x, z, primer, biomes);
		// now open the caves (after the surface so cave floors don't get grass)
		for (int bx = 0; bx < 16; bx++) {
			for (int bz = 0; bz < 16; bz++) {
				int col = bx << 12 | bz << 8;
				for (int y = 255; y > 0; y--) {
					byte b = codes[col | y];
					if (b != ModernTerrain.CAVE_AIR && b != ModernTerrain.CAVE_WATER && b != ModernTerrain.CAVE_LAVA) continue; // (deepslate is code 6: not a cave)
					IBlockState was = primer.getBlockState(bx, y, bz);
					if (was.getBlock() == Blocks.BEDROCK) continue;
					primer.setBlockState(bx, y, bz, b == ModernTerrain.CAVE_AIR ? AIR : b == ModernTerrain.CAVE_WATER ? WATER : LAVA);
					// a cave opening at the surface: keep the grass on the dirt below
					if (b == ModernTerrain.CAVE_AIR && was.getBlock() == Blocks.GRASS && (codes[col | (y - 1)] < ModernTerrain.CAVE_AIR || codes[col | (y - 1)] == ModernTerrain.DEEPSLATE)
							&& primer.getBlockState(bx, y - 1, bz).getBlock() == Blocks.DIRT)
						primer.setBlockState(bx, y - 1, bz, was);
					// sand and gravel over a cave would fall: turn them to stone like the modern game's surface rules do
					IBlockState above = primer.getBlockState(bx, y + 1 > 255 ? 255 : y + 1, bz);
					if (b == ModernTerrain.CAVE_AIR && y < 255 && above.getBlock() == Blocks.SAND)
						primer.setBlockState(bx, y + 1, bz, Blocks.SANDSTONE.getDefaultState());
					else if (b == ModernTerrain.CAVE_AIR && y < 255 && above.getBlock() == Blocks.GRAVEL)
						primer.setBlockState(bx, y + 1, bz, STONE);
				}
			}
		}
	}

	/** Modern ocean floors: sand in warm seas, sand and gravel elsewhere, clay patches (1.12 makes every deep floor gravel). */
	private void oceanFloors(int cx, int cz, ChunkPrimer primer, Biome[] biomes) {
		for (int bx = 0; bx < 16; bx++) {
			for (int bz = 0; bz < 16; bz++) {
				Biome b = biomes[bz + bx * 16];
				if (!(b instanceof net.minecraft.world.biome.BiomeOcean)) continue;
				int y = ModernTerrain.SEA - 1;
				while (y > 2 && primer.getBlockState(bx, y, bz).getMaterial() == net.minecraft.block.material.Material.WATER) y--;
				if (y >= ModernTerrain.SEA - 1) continue;
				int wx = cx * 16 + bx, wz = cz * 16 + bz;
				double n = Math.sin(wx * 0.071D) + Math.cos(wz * 0.063D) + Math.sin((wx + wz) * 0.047D) + Math.cos((wx - wz) * 0.029D) * 0.8D;
				boolean warm = b == net.minecraft.world.biome.BiomeModern.WARM_OCEAN || b == net.minecraft.world.biome.BiomeModern.LUKEWARM_OCEAN
						|| b == net.minecraft.world.biome.BiomeModern.DEEP_LUKEWARM_OCEAN;
				boolean cold = b.getTemperature() < 0.2F || b == net.minecraft.world.biome.BiomeModern.COLD_OCEAN || b == net.minecraft.world.biome.BiomeModern.DEEP_COLD_OCEAN;
				IBlockState top;
				if (n > 2.3D) top = Blocks.CLAY.getDefaultState();
				else if (warm) top = Blocks.SAND.getDefaultState();
				else if (cold) top = n > 0.9D ? Blocks.SAND.getDefaultState() : Blocks.GRAVEL.getDefaultState();
				else top = n > -0.2D ? Blocks.SAND.getDefaultState() : Blocks.GRAVEL.getDefaultState();
				for (int d = 0; d < 3 && y - d > 4; d++) {
					net.minecraft.block.Block was = primer.getBlockState(bx, y - d, bz).getBlock();
					if (was != Blocks.GRAVEL && was != Blocks.DIRT && was != Blocks.STONE && was != Blocks.SAND && was != Blocks.CLAY) break;
					primer.setBlockState(bx, y - d, bz, d == 2 && top.getBlock() == Blocks.SAND ? Blocks.SANDSTONE.getDefaultState() : top);
				}
			}
		}
	}
}
