package net.minecraft.backport.v1_14;

import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;

/** 1.14 smoker: cooks food only, in half the time. */
public class TileEntitySmoker extends TileEntityFurnace {

	public int getCookTime(ItemStack stack) {
		return 100;
	}

	protected boolean bpAccepts(ItemStack in, ItemStack out) {
		return out.getItem() instanceof ItemFood;
	}

	public String getName() {
		return this.hasCustomName() ? super.getName() : "container.smoker";
	}
}
