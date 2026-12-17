package net.minecraft.backport.v1_16;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.16 crimson / warped nylium: netherrack with a living top. Bone meal sprouts plants around it; it drops netherrack. */
public class BlockNylium extends Block implements IGrowable {

	final boolean warped;

	public BlockNylium(boolean warped) {
		super(Material.ROCK, warped ? MapColor.CYAN : MapColor.RED);
		this.warped = warped;
		this.setHardness(0.4F);
		this.setSoundType(SoundType.STONE);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		this.setTickRandomly(true);
	}

	/** Covered up: turns back into netherrack. */
	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (world.getBlockState(pos.up()).isOpaqueCube()) world.setBlockState(pos, Blocks.NETHERRACK.getDefaultState());
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(Blocks.NETHERRACK);
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
		return world.isAirBlock(pos.up());
	}

	public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		NetherPatches.sprout(world, rand, pos, warped, 3, 0.4F);
	}
}
