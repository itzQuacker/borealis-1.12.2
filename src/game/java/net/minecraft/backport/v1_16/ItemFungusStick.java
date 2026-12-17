package net.minecraft.backport.v1_16;

import net.minecraft.backport.v1_16.mob.EntityStrider;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/** 1.16 warped fungus on a stick: steers a saddled strider; right-click for a speed boost. */
public class ItemFungusStick extends Item {

	public ItemFungusStick() {
		this.setCreativeTab(CreativeTabs.TRANSPORTATION);
		this.setMaxStackSize(1);
		this.setMaxDamage(100);
	}

	public boolean isFull3D() {
		return true;
	}

	public boolean shouldRotateAroundWhenRendering() {
		return true;
	}

	public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		if (!world.isRemote && player.getRidingEntity() instanceof EntityStrider) {
			EntityStrider s = (EntityStrider) player.getRidingEntity();
			if (stack.getMaxDamage() - stack.getMetadata() >= 1 && s.boost()) {
				stack.damageItem(1, player);
				if (stack.func_190926_b()) {
					ItemStack rod = new ItemStack(Items.FISHING_ROD);
					rod.setTagCompound(stack.getTagCompound());
					return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, rod);
				}
				return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
			}
		}
		return new ActionResult<ItemStack>(EnumActionResult.PASS, stack);
	}
}
