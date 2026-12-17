package net.minecraft.world.biome;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

public class BiomeColorHelper {
	private static final BiomeColorHelper.ColorResolver GRASS_COLOR = new BiomeColorHelper.ColorResolver() {
		public int getColorAtPos(Biome biome, BlockPos blockPosition) {
			return biome.getGrassColorAtPos(blockPosition);
		}
	};
	private static final BiomeColorHelper.ColorResolver FOLIAGE_COLOR = new BiomeColorHelper.ColorResolver() {
		public int getColorAtPos(Biome biome, BlockPos blockPosition) {
			return biome.getFoliageColorAtPos(blockPosition);
		}
	};
	private static final BiomeColorHelper.ColorResolver WATER_COLOR = new BiomeColorHelper.ColorResolver() {
		public int getColorAtPos(Biome biome, BlockPos blockPosition) {
			return biome.getWaterColor();
		}
	};

	private static int getColorAtPos(IBlockAccess blockAccess, BlockPos pos,
			BiomeColorHelper.ColorResolver colorResolver) {
		int i = 0;
		int j = 0;
		int k = 0;

		int r = bpBlend(); // Borealis: Biome Blend option
		if (r == 0) return colorResolver.getColorAtPos(blockAccess.getBiome(pos), pos);
		int n = (2 * r + 1) * (2 * r + 1);
		for (BlockPos blockpos$mutableblockpos : BlockPos.getAllInBoxMutable(pos.add(-r, 0, -r),
				pos.add(r, 0, r))) {
			int l = colorResolver.getColorAtPos(blockAccess.getBiome(blockpos$mutableblockpos),
					blockpos$mutableblockpos);
			i += (l & 16711680) >> 16;
			j += (l & 65280) >> 8;
			k += l & 255;
		}

		return (i / n & 255) << 16 | (j / n & 255) << 8 | k / n & 255;
	}

	private static int bpBlend() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		return mc == null || mc.gameSettings == null ? 1 : mc.gameSettings.bpBiomeBlend;
	}

	public static int getGrassColorAtPos(IBlockAccess blockAccess, BlockPos pos) {
		return getColorAtPos(blockAccess, pos, GRASS_COLOR);
	}

	public static int getFoliageColorAtPos(IBlockAccess blockAccess, BlockPos pos) {
		return getColorAtPos(blockAccess, pos, FOLIAGE_COLOR);
	}

	public static int getWaterColorAtPos(IBlockAccess blockAccess, BlockPos pos) {
		return getColorAtPos(blockAccess, pos, WATER_COLOR);
	}

	interface ColorResolver {
		int getColorAtPos(Biome biome, BlockPos blockPosition);
	}
}
