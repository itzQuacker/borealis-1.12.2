package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.modern.Climate;

/**
 * Biomes of the modern overworld that 1.12 doesn't have: the 1.18 mountain
 * biomes (meadow, grove, snowy slopes, jagged, frozen and stony peaks), the 1.13
 * ocean temperatures, and real biomes for mangrove swamps, cherry groves, pale
 * gardens and bamboo jungles (which old worlds only get as patches).
 */
public final class BiomeModern {

	private BiomeModern() {
	}

	public static Biome MEADOW, GROVE, SNOWY_SLOPES, JAGGED_PEAKS, FROZEN_PEAKS, STONY_PEAKS;
	public static Biome WARM_OCEAN, LUKEWARM_OCEAN, COLD_OCEAN, DEEP_LUKEWARM_OCEAN, DEEP_COLD_OCEAN, DEEP_FROZEN_OCEAN;
	public static Biome MANGROVE_SWAMP, CHERRY_GROVE, PALE_GARDEN, BAMBOO_JUNGLE;

	/** Mountain biomes (goats live here). */
	public interface Mountain {
	}

	static Biome.BiomeProperties props(String name, float temp, float rain) {
		return new Biome.BiomeProperties(name).setTemperature(temp).setRainfall(rain);
	}

	static void register() {
		MEADOW = reg(Climate.MEADOW, "meadow", new Meadow(props("Meadow", 0.5F, 0.8F).setBaseHeight(0.5F).setHeightVariation(0.1F)));
		GROVE = reg(Climate.GROVE, "grove", new Grove(props("Grove", -0.2F, 0.8F).setSnowEnabled().setBaseHeight(1.0F).setHeightVariation(0.3F)));
		SNOWY_SLOPES = reg(Climate.SNOWY_SLOPES, "snowy_slopes",
				new Peak(props("Snowy Slopes", -0.3F, 0.9F).setSnowEnabled().setBaseHeight(1.2F).setHeightVariation(0.4F), Peak.SLOPES));
		JAGGED_PEAKS = reg(Climate.JAGGED_PEAKS, "jagged_peaks",
				new Peak(props("Jagged Peaks", -0.7F, 0.9F).setSnowEnabled().setBaseHeight(1.8F).setHeightVariation(0.6F), Peak.JAGGED));
		FROZEN_PEAKS = reg(Climate.FROZEN_PEAKS, "frozen_peaks",
				new Peak(props("Frozen Peaks", -0.7F, 0.9F).setSnowEnabled().setBaseHeight(1.8F).setHeightVariation(0.6F), Peak.FROZEN));
		STONY_PEAKS = reg(Climate.STONY_PEAKS, "stony_peaks", new Peak(props("Stony Peaks", 1.0F, 0.3F).setBaseHeight(1.8F).setHeightVariation(0.6F), Peak.STONY));
		WARM_OCEAN = reg(Climate.WARM_OCEAN, "warm_ocean", new Ocean(props("Warm Ocean", 0.5F, 0.5F).setBaseHeight(-1.0F).setHeightVariation(0.1F), true));
		LUKEWARM_OCEAN = reg(Climate.LUKEWARM_OCEAN, "lukewarm_ocean",
				new Ocean(props("Lukewarm Ocean", 0.5F, 0.5F).setBaseHeight(-1.0F).setHeightVariation(0.1F), false));
		COLD_OCEAN = reg(Climate.COLD_OCEAN, "cold_ocean",
				new Ocean(props("Cold Ocean", 0.5F, 0.5F).setBaseHeight(-1.0F).setHeightVariation(0.1F).setWaterColor(0xF7BCEF), false));
		DEEP_LUKEWARM_OCEAN = reg(Climate.DEEP_LUKEWARM_OCEAN, "deep_lukewarm_ocean",
				new Ocean(props("Deep Lukewarm Ocean", 0.5F, 0.5F).setBaseHeight(-1.8F).setHeightVariation(0.1F), false));
		DEEP_COLD_OCEAN = reg(Climate.DEEP_COLD_OCEAN, "deep_cold_ocean",
				new Ocean(props("Deep Cold Ocean", 0.5F, 0.5F).setBaseHeight(-1.8F).setHeightVariation(0.1F).setWaterColor(0xF7BCEF), false));
		DEEP_FROZEN_OCEAN = reg(Climate.DEEP_FROZEN_OCEAN, "deep_frozen_ocean",
				new Ocean(props("Deep Frozen Ocean", 0.0F, 0.5F).setSnowEnabled().setBaseHeight(-1.8F).setHeightVariation(0.1F).setWaterColor(0xE678E0), false));
		MANGROVE_SWAMP = reg(Climate.MANGROVE_SWAMP, "mangrove_swamp",
				new Mangrove(props("Mangrove Swamp", 0.8F, 0.9F).setBaseHeight(-0.2F).setHeightVariation(0.1F).setWaterColor(0xE0FFAE)));
		CHERRY_GROVE = reg(Climate.CHERRY_GROVE, "cherry_grove", new Cherry(props("Cherry Grove", 0.5F, 0.8F).setBaseHeight(0.5F).setHeightVariation(0.2F)));
		PALE_GARDEN = reg(Climate.PALE_GARDEN, "pale_garden", new Pale(props("Pale Garden", 0.7F, 0.8F)));
		BAMBOO_JUNGLE = reg(Climate.BAMBOO_JUNGLE, "bamboo_jungle", new BiomeJungle(false, props("Bamboo Jungle", 0.95F, 0.9F)));
	}

	static Biome reg(int id, String name, Biome b) {
		Biome.bpRegister(id, name, b);
		return b;
	}

	/** Grassy mountain meadows full of flowers, with a lone tree here and there. */
	static class Meadow extends BiomePlains {
		Meadow(Biome.BiomeProperties p) {
			super(false, p);
			this.theBiomeDecorator.treesPerChunk = 0;
			this.theBiomeDecorator.extraTreeChance = 0.02F;
			this.theBiomeDecorator.flowersPerChunk = 12;
			this.theBiomeDecorator.grassPerChunk = 14;
			this.spawnableCreatureList.clear();
			this.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityDonkey.class, 1, 1, 2));
			this.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityRabbit.class, 2, 2, 6));
			this.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntitySheep.class, 2, 2, 4));
		}

		public net.minecraft.world.gen.feature.WorldGenAbstractTree genBigTreeChance(EaglercraftRandom rand) {
			return rand.nextBoolean() ? new net.minecraft.world.gen.feature.WorldGenBirchTree(false, false) : TREE_FEATURE;
		}

		public void decorate(World w, EaglercraftRandom rand, BlockPos pos) {
			super.decorate(w, rand, pos);
			emeralds(w, rand, pos);
		}
	}

	/** Snowy spruce woods on mountain sides. */
	static class Grove extends BiomeTaiga implements Mountain {
		Grove(Biome.BiomeProperties p) {
			super(BiomeTaiga.Type.NORMAL, p);
			this.theBiomeDecorator.treesPerChunk = 5;
			this.theBiomeDecorator.grassPerChunk = 0;
			this.spawnableCreatureList.clear();
			this.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityWolf.class, 8, 4, 4));
			this.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityRabbit.class, 4, 2, 3));
		}

		public void decorate(World w, EaglercraftRandom rand, BlockPos pos) {
			super.decorate(w, rand, pos);
			emeralds(w, rand, pos);
		}
	}

	static void emeralds(World w, EaglercraftRandom rand, BlockPos pos) {
		int n = 3 + rand.nextInt(6);
		for (int i = 0; i < n; i++) {
			BlockPos p = pos.add(rand.nextInt(16) + 8, rand.nextInt(100) + 4, rand.nextInt(16) + 8);
			if (w.getBlockState(p).getBlock() == Blocks.STONE) w.setBlockState(p, Blocks.EMERALD_ORE.getDefaultState(), 2);
		}
	}

	/** Snowy slopes and the three kinds of peaks: bare rock, snow and ice, no trees. */
	static class Peak extends Biome implements Mountain {
		static final int SLOPES = 0, JAGGED = 1, FROZEN = 2, STONY = 3;
		final int kind;

		Peak(Biome.BiomeProperties p, int kind) {
			super(p);
			this.kind = kind;
			this.theBiomeDecorator.treesPerChunk = -999;
			this.theBiomeDecorator.grassPerChunk = 0;
			this.theBiomeDecorator.flowersPerChunk = 0;
			this.theBiomeDecorator.generateLakes = false;
			this.spawnableCreatureList.clear();
			if (kind == STONY) {
				this.topBlock = Blocks.STONE.getDefaultState();
				this.fillerBlock = Blocks.STONE.getDefaultState();
			} else {
				this.topBlock = Blocks.SNOW.getDefaultState();
				this.fillerBlock = kind == SLOPES ? Blocks.DIRT.getDefaultState() : Blocks.STONE.getDefaultState();
			}
		}

		public void genTerrainBlocks(World w, EaglercraftRandom rand, ChunkPrimer primer, int x, int z, double noise) {
			IBlockState top = this.topBlock, fill = this.fillerBlock;
			if (kind == STONY) {
				net.minecraft.block.Block calcite = net.minecraft.backport.v1_17.Backport117.CALCITE;
				if (calcite != null && Math.abs(noise) > 1.9D) top = fill = calcite.getDefaultState();
				else if (noise > 1.2D) top = fill = Blocks.GRAVEL.getDefaultState();
			} else if (kind == FROZEN && noise > 0.8D) {
				top = fill = Blocks.PACKED_ICE.getDefaultState();
			} else if (kind == FROZEN && noise < -1.6D) {
				top = Blocks.ICE.getDefaultState();
			} else if (kind != SLOPES && noise > 1.5D) {
				top = fill = Blocks.STONE.getDefaultState();
			} else if (kind == SLOPES && noise > 2.0D) {
				top = fill = Blocks.STONE.getDefaultState();
			}
			IBlockState t0 = this.topBlock, f0 = this.fillerBlock;
			this.topBlock = top;
			this.fillerBlock = fill;
			this.generateBiomeTerrain(w, rand, primer, x, z, noise);
			this.topBlock = t0;
			this.fillerBlock = f0;
		}

		public void decorate(World w, EaglercraftRandom rand, BlockPos pos) {
			super.decorate(w, rand, pos);
			emeralds(w, rand, pos);
		}
	}

	/** Oceans by temperature; warm ones have a sandy floor. */
	static class Ocean extends BiomeOcean {
		Ocean(Biome.BiomeProperties p, boolean sand) {
			super(p);
			if (sand) {
				this.topBlock = Blocks.SAND.getDefaultState();
				this.fillerBlock = Blocks.SAND.getDefaultState();
			}
		}
	}

	static class Mangrove extends BiomeSwamp {
		Mangrove(Biome.BiomeProperties p) {
			super(p);
			this.theBiomeDecorator.treesPerChunk = 0;
		}

		public int getGrassColorAtPos(BlockPos pos) {
			return 0x6A7039;
		}

		public int getFoliageColorAtPos(BlockPos pos) {
			return 0x8DB127;
		}
	}

	/** Cherry groves (the cherry trees and petals come from the 1.20 backport). */
	static class Cherry extends BiomePlains {
		Cherry(Biome.BiomeProperties p) {
			super(false, p);
			this.theBiomeDecorator.treesPerChunk = -999;
			this.theBiomeDecorator.flowersPerChunk = 2;
			this.theBiomeDecorator.grassPerChunk = 8;
		}

		public int getGrassColorAtPos(BlockPos pos) {
			return 0xB6DB61;
		}

		public int getFoliageColorAtPos(BlockPos pos) {
			return 0xB6DB61;
		}
	}

	/** Pale gardens (pale oaks, moss and creaking hearts come from the 1.21.4 backport). */
	static class Pale extends BiomeForest {
		Pale(Biome.BiomeProperties p) {
			super(BiomeForest.Type.ROOFED, p);
			this.spawnableCreatureList.clear();
		}

		public int getGrassColorAtPos(BlockPos pos) {
			return 0x778272;
		}

		public int getFoliageColorAtPos(BlockPos pos) {
			return 0x878D76;
		}

		public int getSkyColorByTemp(float t) {
			return 0xB9B9B9;
		}
	}

	public static boolean isModern(World w) {
		return w != null && w.getWorldInfo() != null && w.getWorldInfo().getTerrainType() == net.minecraft.world.WorldType.MODERN;
	}
}
