package net.minecraft.backport.v1_13;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.13 kelp stem: every kelp block except the top. Becomes a top again if the one above goes. */
public class BlockKelpPlant extends BlockWaterPlant {

	private static final AxisAlignedBB STEM = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);

	protected boolean canStayOn(World world, BlockPos below, IBlockState belowState) {
		return BlockKelp.isKelp(belowState.getBlock()) || super.canStayOn(world, below, belowState);
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
		super.neighborChanged(state, world, pos, blockIn, fromPos);
		if (world.getBlockState(pos).getBlock() == this && !BlockKelp.isKelp(world.getBlockState(pos.up()).getBlock())) {
			world.setBlockState(pos, Backport113.KELP.getDefaultState().withProperty(BlockKelp.AGE, Integer.valueOf(world.rand.nextInt(15))), 2);
		}
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return STEM;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(Backport113.KELP);
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(Backport113.KELP);
	}
}
