package net.minecraft.backport.v1_13;

import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;

/** 1.13 dried kelp: a quick snack (1 hunger), eaten in half the usual time. */
public class ItemDriedKelp extends ItemFood {

	public ItemDriedKelp() {
		super(1, 0.3F, false);
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return 16;
	}
}
