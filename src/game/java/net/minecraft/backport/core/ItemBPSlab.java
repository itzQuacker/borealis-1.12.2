package net.minecraft.backport.core;

import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Places a {@link BlockBPSlab}, or turns a single slab into a double one. */
public class ItemBPSlab extends ItemBlock {

	public ItemBPSlab(BlockBPSlab block) {
		super(block);
	}

	private boolean merge(World world, BlockPos pos, EntityPlayer player, ItemStack stack, EnumFacing face, boolean exact) {
		IBlockState s = world.getBlockState(pos);
		if (s.getBlock() != this.block) return false;
		BlockBPSlab.Type t = (BlockBPSlab.Type) s.getValue(BlockBPSlab.TYPE);
		if (t == BlockBPSlab.Type.DOUBLE) return false;
		if (exact && !((face == EnumFacing.UP && t == BlockBPSlab.Type.BOTTOM) || (face == EnumFacing.DOWN && t == BlockBPSlab.Type.TOP))) return false;
		IBlockState d = s.withProperty(BlockBPSlab.TYPE, BlockBPSlab.Type.DOUBLE);
		if (!world.checkNoEntityCollision(d.getCollisionBoundingBox(world, pos).offset(pos))) return false;
		if (!world.setBlockState(pos, d, 11)) return false;
		SoundType sound = this.block.getSoundType();
		world.playSound(player, pos, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
		stack.func_190918_g(1);
		return true;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack stack = player.getHeldItem(hand);
		if (!stack.func_190926_b() && player.canPlayerEdit(pos.offset(facing), facing, stack)) {
			if (this.merge(world, pos, player, stack, facing, true)) return EnumActionResult.SUCCESS;
			if (this.merge(world, pos.offset(facing), player, stack, facing, false)) return EnumActionResult.SUCCESS;
		}
		return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
	}

	public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side, EntityPlayer player, ItemStack stack) {
		IBlockState s = world.getBlockState(pos);
		if (s.getBlock() == this.block && !BlockBPSlab.isDouble(s)) return true;
		IBlockState o = world.getBlockState(pos.offset(side));
		if (o.getBlock() == this.block && !BlockBPSlab.isDouble(o)) return true;
		return super.canPlaceBlockOnSide(world, pos, side, player, stack);
	}
}
