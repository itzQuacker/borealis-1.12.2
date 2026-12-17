package net.minecraft.backport.v1_14;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.14 sweet berries: food (2), and right-click the top of grass or dirt to plant a bush. */
public class ItemSweetBerries extends ItemFood {

	public ItemSweetBerries() {
		super(2, 0.1F, false);
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack stack = player.getHeldItem(hand);
		BlockPos up = pos.up();
		if (facing != EnumFacing.UP || !player.canPlayerEdit(up, facing, stack) || !world.isAirBlock(up)
				|| !Backport114.SWEET_BERRY_BUSH.canPlaceBlockAt(world, up)) {
			return EnumActionResult.PASS;
		}
		world.setBlockState(up, Backport114.SWEET_BERRY_BUSH.getDefaultState(), 11);
		world.playSound(player, up, net.minecraft.init.SoundEvents.BLOCK_GRASS_PLACE, net.minecraft.util.SoundCategory.BLOCKS, 1.0F, 0.8F);
		if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
		return EnumActionResult.SUCCESS;
	}
}
