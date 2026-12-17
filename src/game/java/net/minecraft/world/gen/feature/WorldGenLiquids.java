package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class WorldGenLiquids extends WorldGenerator {
	private final Block block;

	public WorldGenLiquids(Block blockIn) {
		this.block = blockIn;
	}

	public boolean generate(World worldIn, EaglercraftRandom rand, BlockPos position) {
		if (net.minecraft.backport.v1_19.Gen119.insideCity(worldIn, position) || net.minecraft.backport.v1_21.Gen121.inside(worldIn, position)) return false; // Backport: no lava falls into ancient cities
		if (worldIn.getBlockState(position.up()).getBlock() != Blocks.STONE) {
			return false;
		} else if (worldIn.getBlockState(position.down()).getBlock() != Blocks.STONE) {
			return false;
		} else {
			IBlockState iblockstate = worldIn.getBlockState(position);

			if (iblockstate.getMaterial() != Material.AIR && iblockstate.getBlock() != Blocks.STONE) {
				return false;
			} else {
				int i = 0;

				if (worldIn.getBlockState(position.west()).getBlock() == Blocks.STONE) {
					++i;
				}

				if (worldIn.getBlockState(position.east()).getBlock() == Blocks.STONE) {
					++i;
				}

				if (worldIn.getBlockState(position.north()).getBlock() == Blocks.STONE) {
					++i;
				}

				if (worldIn.getBlockState(position.south()).getBlock() == Blocks.STONE) {
					++i;
				}

				int j = 0;

				if (worldIn.isAirBlock(position.west())) {
					++j;
				}

				if (worldIn.isAirBlock(position.east())) {
					++j;
				}

				if (worldIn.isAirBlock(position.north())) {
					++j;
				}

				if (worldIn.isAirBlock(position.south())) {
					++j;
				}

				if (i == 3 && j == 1) {
					IBlockState iblockstate1 = this.block.getDefaultState();
					worldIn.setBlockState(position, iblockstate1, 2);
					if (net.minecraft.world.biome.BiomeModern.isModern(worldIn)) worldIn.scheduleUpdate(position, this.block, 1); // Borealis: big modern caves would make the instant flow recurse too deep
					else worldIn.immediateBlockTick(position, iblockstate1, rand);
				}

				return true;
			}
		}
	}
}
