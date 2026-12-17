package net.minecraft.backport.v1_16;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;

/**
 * 1.16 netherite upgrade, in the crafting grid: any diamond tool or armour piece
 * plus a netherite ingot gives the netherite version, keeping its enchantments,
 * name and wear.
 */
public class NetheriteUpgradeRecipe implements IRecipe {

	public static Item upgrade(Item diamond) {
		Item[] from = { Items.DIAMOND_SWORD, Items.DIAMOND_SHOVEL, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_HOE, Items.DIAMOND_HELMET,
				Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS };
		for (int i = 0; i < from.length; i++) if (from[i] == diamond) return Backport116.NETHERITE_GEAR[i];
		return null;
	}

	private ItemStack find(InventoryCrafting inv, boolean wantGear) {
		ItemStack gear = ItemStack.field_190927_a;
		int ingots = 0, others = 0, templates = 0;
		for (int i = 0; i < inv.getSizeInventory(); i++) {
			ItemStack s = inv.getStackInSlot(i);
			if (s.func_190926_b()) continue;
			if (s.getItem() == Backport116.NETHERITE_INGOT) ingots++;
			else if (s.getItem() == net.minecraft.backport.v1_20.Backport120.NETHERITE_UPGRADE) templates++; // 1.20: needs the template too
			else if (upgrade(s.getItem()) != null && gear.func_190926_b()) gear = s;
			else others++;
		}
		if (ingots != 1 || templates != 1 || others != 0 || gear.func_190926_b()) return null;
		return gear;
	}

	public boolean matches(InventoryCrafting inv, World worldIn) {
		return find(inv, true) != null;
	}

	public ItemStack getCraftingResult(InventoryCrafting inv) {
		ItemStack gear = find(inv, true);
		if (gear == null) return ItemStack.field_190927_a;
		ItemStack out = new ItemStack(upgrade(gear.getItem()));
		if (gear.hasTagCompound()) out.setTagCompound(gear.getTagCompound().copy());
		out.setItemDamage(gear.getItemDamage());
		return out;
	}

	public boolean func_194133_a(int width, int height) {
		return width * height >= 3;
	}

	public ItemStack getRecipeOutput() {
		return ItemStack.field_190927_a;
	}

	public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
		return NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(), ItemStack.field_190927_a);
	}

	public boolean func_192399_d() {
		return true; // not shown in the recipe book
	}
}
