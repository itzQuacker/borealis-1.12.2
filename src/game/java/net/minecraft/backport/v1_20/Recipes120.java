package net.minecraft.backport.v1_20;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;

/** 1.20 recipes the JSON recipe format of 1.12 can't express. */
public final class Recipes120 {

	private Recipes120() {
	}

	static boolean isSherdOrBrick(ItemStack s) {
		if (s.getItem() == Items.BRICK) return true;
		for (Item i : Archaeology.SHERD_ITEMS) if (s.getItem() == i) return true;
		return false;
	}

	/** Decorated pot: bricks or sherds in a diamond (top = back, left, right, bottom = front). */
	public static class Pot implements IRecipe {
		static final int[] SLOTS = { 1, 3, 5, 7 };

		ItemStack[] parts(InventoryCrafting inv) {
			if (inv.getWidth() < 3 || inv.getHeight() < 3) return null;
			ItemStack[] p = new ItemStack[4];
			for (int i = 0; i < 9; i++) {
				ItemStack s = inv.getStackInRowAndColumn(i % 3, i / 3);
				int k = -1;
				for (int j = 0; j < 4; j++) if (SLOTS[j] == i) k = j;
				if (k < 0) {
					if (!s.func_190926_b()) return null;
				} else {
					if (s.func_190926_b() || !isSherdOrBrick(s)) return null;
					p[k] = s;
				}
			}
			for (int x = 3; x < inv.getWidth(); x++) for (int y = 0; y < inv.getHeight(); y++) if (!inv.getStackInRowAndColumn(x, y).func_190926_b()) return null;
			return p;
		}

		public boolean matches(InventoryCrafting inv, World world) {
			return parts(inv) != null;
		}

		public ItemStack getCraftingResult(InventoryCrafting inv) {
			ItemStack[] p = parts(inv);
			if (p == null) return ItemStack.field_190927_a;
			ItemStack out = new ItemStack(Backport120.DECORATED_POT);
			boolean any = false;
			NBTTagList l = new NBTTagList();
			for (ItemStack s : p) {
				any |= s.getItem() != Items.BRICK;
				l.appendTag(new NBTTagString(String.valueOf(Item.REGISTRY.getNameForObject(s.getItem()))));
			}
			if (any) out.func_190925_c("BlockEntityTag").setTag("sherds", l);
			return out;
		}

		public boolean func_194133_a(int w, int h) {
			return w >= 3 && h >= 3;
		}

		public ItemStack getRecipeOutput() {
			return new ItemStack(Backport120.DECORATED_POT);
		}

		public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
			return NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(), ItemStack.field_190927_a);
		}

		public boolean func_192399_d() {
			return true;
		}
	}

	/** The block each smithing template is copied with (7 diamonds + the template + this = 2 templates). */
	static Block copyMaterial(Item template) {
		if (template == Backport120.NETHERITE_UPGRADE) return Blocks.NETHERRACK;
		String[] t = Backport120.TRIMS;
		for (int i = 0; i < t.length; i++) {
			if (Backport120.TRIM_TEMPLATES[i] != template) continue;
			String n = t[i];
			if (n.equals("wild")) return Blocks.MOSSY_COBBLESTONE;
			if (n.equals("dune")) return Blocks.SANDSTONE;
			if (n.equals("wayfinder") || n.equals("raiser") || n.equals("shaper") || n.equals("host")) return Blocks.HARDENED_CLAY;
			if (n.equals("ward") || n.equals("silence")) return net.minecraft.backport.v1_17.Backport117.COBBLED_DEEPSLATE;
			if (n.equals("tide")) return Blocks.PRISMARINE;
			if (n.equals("snout")) return net.minecraft.backport.v1_16.Backport116.BLACKSTONE;
			if (n.equals("rib")) return Blocks.NETHERRACK;
			if (n.equals("eye")) return Blocks.END_STONE;
			if (n.equals("spire")) return Blocks.PURPUR_BLOCK;
			if (n.equals("bolt")) return net.minecraft.backport.v1_17.Backport117.COPPER[0][0];
			if (n.equals("flow")) return null; // made with a breeze rod (1.21)
			return Blocks.COBBLESTONE;
		}
		return null;
	}

	public static class TemplateCopy implements IRecipe {
		Item template(InventoryCrafting inv) {
			Item tpl = null;
			int diamonds = 0, other = 0;
			ItemStack material = ItemStack.field_190927_a;
			for (int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack s = inv.getStackInSlot(i);
				if (s.func_190926_b()) continue;
				if (s.getItem() == Items.DIAMOND) diamonds++;
				else if (tpl == null && (s.getItem() == Backport120.NETHERITE_UPGRADE || isTrim(s.getItem()))) tpl = s.getItem();
				else if (material.func_190926_b()) material = s;
				else other++;
			}
			if (tpl == null || diamonds != 7 || other != 0 || material.func_190926_b()) return null;
			Block need = copyMaterial(tpl);
			Item needItem = need != null ? Item.getItemFromBlock(need) : Item.getByNameOrId("breeze_rod");
			return material.getItem() == needItem ? tpl : null;
		}

		static boolean isTrim(Item i) {
			for (Item t : Backport120.TRIM_TEMPLATES) if (t == i) return true;
			return false;
		}

		public boolean matches(InventoryCrafting inv, World world) {
			return template(inv) != null;
		}

		public ItemStack getCraftingResult(InventoryCrafting inv) {
			Item t = template(inv);
			return t == null ? ItemStack.field_190927_a : new ItemStack(t, 2);
		}

		public boolean func_194133_a(int w, int h) {
			return w * h >= 9;
		}

		public ItemStack getRecipeOutput() {
			return ItemStack.field_190927_a;
		}

		public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
			return NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(), ItemStack.field_190927_a);
		}

		public boolean func_192399_d() {
			return true;
		}
	}

	static NBTTagCompound tag() {
		return new NBTTagCompound();
	}
}
