package net.minecraft.backport.v1_14;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;

/** 1.14 blast furnace: smelts ores and metal (tools and armour into nuggets) only, in half the time. */
public class TileEntityBlastFurnace extends TileEntityFurnace {

	public int getCookTime(ItemStack stack) {
		return 100;
	}

	protected boolean bpAccepts(ItemStack in, ItemStack out) {
		Item o = out.getItem();
		if (o == Items.IRON_INGOT || o == Items.GOLD_INGOT || o == Items.IRON_NUGGET || o == Items.GOLD_NUGGET || o == Items.DIAMOND
				|| o == Items.EMERALD || o == Items.REDSTONE || o == Items.QUARTZ || o == Items.COAL) return true;
		if (o == Items.DYE && out.getMetadata() == 4) return true; // lapis
		if (net.minecraft.backport.v1_16.Backport116.NETHERITE_SCRAP != null && o == net.minecraft.backport.v1_16.Backport116.NETHERITE_SCRAP) return true;
		return in.getItem() instanceof ItemBlock && net.minecraft.block.Block.REGISTRY.getNameForObject(((ItemBlock) in.getItem()).getBlock()).getResourcePath().endsWith("_ore");
	}

	public String getName() {
		return this.hasCustomName() ? super.getName() : "container.blast_furnace";
	}
}
