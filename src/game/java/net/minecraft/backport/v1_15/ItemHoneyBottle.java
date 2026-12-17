package net.minecraft.backport.v1_15;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** 1.15 honey bottle: drink for 6 hunger; cures poison; gives the bottle back. Stacks to 16. */
public class ItemHoneyBottle extends ItemFood {

	public ItemHoneyBottle() {
		super(6, 0.1F, false);
		this.setMaxStackSize(16);
		this.setAlwaysEdible();
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.DRINK;
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return 40;
	}

	public ItemStack onItemUseFinish(ItemStack stack, World world, EntityLivingBase entity) {
		ItemStack left = super.onItemUseFinish(stack, world, entity);
		if (!world.isRemote) entity.removePotionEffect(MobEffects.POISON);
		if (entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isCreativeMode) return left;
		if (left.func_190926_b()) return new ItemStack(Items.GLASS_BOTTLE);
		if (entity instanceof EntityPlayer && !((EntityPlayer) entity).inventory.addItemStackToInventory(new ItemStack(Items.GLASS_BOTTLE))) {
			((EntityPlayer) entity).dropItem(new ItemStack(Items.GLASS_BOTTLE), false);
		}
		return left;
	}
}
