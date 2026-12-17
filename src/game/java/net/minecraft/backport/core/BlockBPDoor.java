package net.minecraft.backport.core;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A door for any new wood (or metal) that drops its own door item. */
public class BlockBPDoor extends BlockDoor {

	public Item item;

	public BlockBPDoor(Material material, float hardness, SoundType sound) {
		super(material);
		this.setHardness(hardness);
		this.setSoundType(sound);
		this.disableStats();
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return state.getValue(HALF) == BlockDoor.EnumDoorHalf.UPPER ? net.minecraft.init.Items.AIR : this.item;
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(this.item);
	}
}
