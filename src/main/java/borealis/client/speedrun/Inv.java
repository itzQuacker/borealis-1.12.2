package borealis.client.speedrun;

import borealis.client.util.InvUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** What the bot carries: counting, finding and holding items. Inventory index 0-8 hotbar, 9-35 the rest. */
final class Inv {

	private static final Minecraft mc = Minecraft.getMinecraft();

	interface Match {
		boolean is(ItemStack s);
	}

	static Match item(final Item i) {
		return new Match() {
			public boolean is(ItemStack s) {
				return s.getItem() == i;
			}
		};
	}

	static Match block(final Block b) {
		return item(Item.getItemFromBlock(b));
	}

	static final Match LOG = new Match() {
		public boolean is(ItemStack s) {
			return isLog(blockOf(s));
		}
	};
	static final Match PLANKS = new Match() {
		public boolean is(ItemStack s) {
			Block b = blockOf(s);
			return b instanceof BlockPlanks || named(b, "_planks");
		}
	};
	static final Match BUILD = new Match() {
		public boolean is(ItemStack s) {
			Block b = blockOf(s);
			return b == Blocks.COBBLESTONE || b == Blocks.DIRT || b == Blocks.NETHERRACK || b == Blocks.STONE || b == Blocks.END_STONE;
		}
	};
	static final Match FOOD = new Match() {
		public boolean is(ItemStack s) {
			Item i = s.getItem();
			return i instanceof ItemFood && i != Items.ROTTEN_FLESH && i != Items.SPIDER_EYE && i != Items.CHICKEN
					&& i != Items.POISONOUS_POTATO && i != Items.CHORUS_FRUIT && i != Items.FISH;
		}
	};

	/** A fire resistance potion you drink (not a splash one). */
	static final Match FIRE_RES_DRINK = new Match() {
		public boolean is(ItemStack s) {
			return s.getItem() == Items.POTIONITEM && FIRE_RES.is(s);
		}
	};
	/** A fire resistance potion (piglins trade them). */
	static final Match FIRE_RES = new Match() {
		public boolean is(ItemStack s) {
			if (s.getItem() != Items.POTIONITEM && s.getItem() != Items.SPLASH_POTION) return false; // a splash one thrown straight up lands on you
			net.minecraft.potion.PotionType t = net.minecraft.potion.PotionUtils.getPotionFromItem(s);
			return t == net.minecraft.init.PotionTypes.FIRE_RESISTANCE || t == net.minecraft.init.PotionTypes.LONG_FIRE_RESISTANCE;
		}
	};

	/** Wool of one colour (a bed takes three of the same). */
	static Match wool(final int meta) {
		return new Match() {
			public boolean is(ItemStack s) {
				return blockOf(s) == Blocks.WOOL && s.getMetadata() == meta;
			}
		};
	}

	static final Match WOOL = block(Blocks.WOOL);

	static Block blockOf(ItemStack s) {
		return s.getItem() instanceof ItemBlock ? ((ItemBlock) s.getItem()).getBlock() : null;
	}

	static boolean isLog(Block b) {
		// the nether's crimson and warped stems, but not melon, pumpkin or dripleaf stems
		return b instanceof BlockLog || named(b, "_log") || named(b, "crimson_stem") || named(b, "warped_stem");
	}

	private static boolean named(Block b, String end) {
		if (end.indexOf('_') < 0) { // a plain word: anywhere in the name
			if (b == null) return false;
			ResourceLocation r = Block.REGISTRY.getNameForObject(b);
			return r != null && r.getResourcePath().indexOf(end) >= 0 && !r.getResourcePath().endsWith("_ore");
		}
		if (b == null) return false;
		ResourceLocation r = Block.REGISTRY.getNameForObject(b);
		return r != null && r.getResourcePath().endsWith(end) && !r.getResourcePath().startsWith("stripped_");
	}

	ItemStack stack(int i) {
		return mc.player.inventory.getStackInSlot(i);
	}

	int count(Match m) {
		int n = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = stack(i);
			if (!InvUtil.isEmpty(s) && m.is(s)) n += s.func_190916_E();
		}
		ItemStack off = mc.player.getHeldItemOffhand();
		if (!InvUtil.isEmpty(off) && m.is(off)) n += off.func_190916_E();
		return n;
	}

	int count(Item i) {
		return count(item(i));
	}

	boolean has(Item i) {
		return count(i) > 0;
	}

	int blockCount() {
		return count(BUILD);
	}

	/** Inventory index of the biggest matching stack, or -1. */
	int find(Match m) {
		int best = -1, most = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = stack(i);
			if (!InvUtil.isEmpty(s) && m.is(s) && s.func_190916_E() > most) {
				most = s.func_190916_E();
				best = i;
			}
		}
		return best;
	}

	int emptySlots() {
		int n = 0;
		for (int i = 0; i < 36; i++) if (InvUtil.isEmpty(stack(i))) n++;
		return n;
	}

	/** Puts a matching stack in your hand. @return false if you have none. */
	boolean hold(Match m) {
		ItemStack cur = stack(mc.player.inventory.currentItem);
		if (!InvUtil.isEmpty(cur) && m.is(cur)) return true;
		int i = find(m);
		if (i < 0) return false;
		if (i < 9) {
			mc.player.inventory.currentItem = i;
			return true;
		}
		int to = 8; // the last hotbar slot is the bot's spare hand
		mc.playerController.windowClick(mc.player.inventoryContainer.windowId, i, to, ClickType.SWAP, mc.player);
		mc.player.inventory.currentItem = to;
		return true;
	}

	boolean hold(Item i) {
		return hold(item(i));
	}

	boolean holdBlocks() {
		return hold(BUILD);
	}

	/** Container slot number of inventory index i in the open container, or -1. */
	static int slotIn(Container c, int invIndex) {
		for (int k = 0; k < c.inventorySlots.size(); k++) {
			Slot sl = c.inventorySlots.get(k);
			if (sl.isHere(mc.player.inventory, invIndex)) return k;
		}
		return -1;
	}

	/** Things the run never needs (thrown away when full, never picked up). */
	static boolean isJunk(ItemStack s) {
		Item it = s.getItem();
		Block b = blockOf(s);
		return b == Blocks.DIRT || b == Blocks.GRAVEL || b == Blocks.SAND || b == Blocks.SANDSTONE || b == Blocks.RED_FLOWER
				|| b == Blocks.YELLOW_FLOWER || b == Blocks.SAPLING || it == Items.WHEAT_SEEDS || it == Items.ROTTEN_FLESH || it == Items.BONE
				|| it == Items.ARROW || it == Items.STRING || it == Items.GUNPOWDER || it == Items.SPIDER_EYE || b == Blocks.LEAVES
				|| b == Blocks.LEAVES2 || b == Blocks.TALLGRASS || b == Blocks.GRASS || b == Blocks.STONE && s.getMetadata() != 0
				|| it == Items.FEATHER || it == Items.EGG || named(b, "deepslate") || named(b, "tuff") || named(b, "calcite");
	}

	/** Puts on armor you carry into empty armor slots (shift-click). @return true if it did one */
	boolean wearArmor() {
		for (int i = 0; i < 36; i++) {
			ItemStack s = stack(i);
			if (InvUtil.isEmpty(s) || !(s.getItem() instanceof net.minecraft.item.ItemArmor)) continue;
			net.minecraft.inventory.EntityEquipmentSlot slot = ((net.minecraft.item.ItemArmor) s.getItem()).armorType;
			if (!InvUtil.isEmpty(mc.player.getItemStackFromSlot(slot))) continue;
			mc.playerController.windowClick(mc.player.inventoryContainer.windowId, i < 9 ? 36 + i : i, 0, ClickType.QUICK_MOVE, mc.player);
			return true;
		}
		return false;
	}

	/**
	 * Picks a stack of this item up and puts it back. If the server sees that slot differently (a block
	 * it refused to place under lag still counts as used here) it answers with the whole inventory.
	 */
	void resync(Item it) {
		if (mc.player.openContainer != mc.player.inventoryContainer || !InvUtil.isEmpty(mc.player.inventory.getItemStack())) return;
		int i = find(item(it));
		if (i < 0) return;
		int slot = i < 9 ? 36 + i : i;
		mc.playerController.windowClick(mc.player.inventoryContainer.windowId, slot, 0, ClickType.PICKUP, mc.player);
		mc.playerController.windowClick(mc.player.inventoryContainer.windowId, slot, 0, ClickType.PICKUP, mc.player);
	}

	/** Throws away junk when the inventory is full (dirt, gravel, flowers, seeds...). */
	void dropJunk() {
		if (emptySlots() > 2) return;
		for (int i = 9; i < 36; i++) {
			ItemStack s = stack(i);
			if (InvUtil.isEmpty(s)) continue;
			boolean junk = isJunk(s);
			if (junk) {
				mc.playerController.windowClick(mc.player.inventoryContainer.windowId, i, 1, ClickType.THROW, mc.player);
				return;
			}
		}
	}
}
