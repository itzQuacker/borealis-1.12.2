package net.minecraft.backport.v1_13;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import javax.annotation.Nullable;
import net.minecraft.backport.core.BackportWater;
import net.minecraft.block.IGrowable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.13 seagrass: drops only with shears; bone meal grows it into tall seagrass. */
public class BlockSeagrass extends BlockWaterPlant implements IGrowable {

	public BlockSeagrass() {
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack stack) {
		if (!world.isRemote && stack.getItem() == Items.SHEARS) {
			player.addStat(StatList.getBlockStats(this));
			spawnAsEntity(world, pos, new ItemStack(Backport113.SEAGRASS));
		} else {
			super.harvestBlock(world, player, pos, state, te, stack);
		}
	}

	public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
		return BackportWater.isWaterSource(world, pos.up());
	}

	public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		Backport113.TALL_SEAGRASS.placeAt(world, pos, 2);
	}
}
