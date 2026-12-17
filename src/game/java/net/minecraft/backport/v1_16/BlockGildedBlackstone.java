package net.minecraft.backport.v1_16;

import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.16 gilded blackstone: 1 in 10 times it breaks into 2-5 gold nuggets instead of itself. */
public class BlockGildedBlackstone extends BlockSimple {

	public BlockGildedBlackstone() {
		super(Material.ROCK, MapColor.BLACK, 1.5F, 6.0F, SoundType.STONE, CreativeTabs.BUILDING_BLOCKS);
	}

	public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (world.isRemote) return;
		if (world.rand.nextInt(10) == 0) spawnAsEntity(world, pos, new ItemStack(Items.GOLD_NUGGET, 2 + world.rand.nextInt(4)));
		else spawnAsEntity(world, pos, new ItemStack(this));
	}
}
