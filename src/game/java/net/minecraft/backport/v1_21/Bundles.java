package net.minecraft.backport.v1_21;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * 1.21.2 bundles: hold up to one stack's worth of mixed items (64 "weight": a 16-stack item
 * counts 4 each, unstackable items fill it). In an inventory: right-click items with the
 * bundle, or right-click the bundle with items, to put them in; right-click with the bundle
 * on an empty slot (or right-click it with an empty hand) to take the last item out.
 * Use it in your hand to tip everything out.
 */
public final class Bundles {

	private Bundles() {
	}

	public static final Item[] BUNDLES = new Item[17]; // plain, then the 16 dye colours

	public static boolean isBundle(ItemStack s) {
		return s.getItem() instanceof Bundle;
	}

	static int weightOf(ItemStack s) {
		if (isBundle(s)) return 4 + weight(s);
		return 64 / Math.max(1, s.getMaxStackSize());
	}

	static NBTTagList items(ItemStack bundle) {
		NBTTagCompound t = bundle.getTagCompound();
		return t != null && t.hasKey("Items", 9) ? t.getTagList("Items", 10) : new NBTTagList();
	}

	static void setItems(ItemStack bundle, NBTTagList l) {
		if (!bundle.hasTagCompound()) bundle.setTagCompound(new NBTTagCompound());
		if (l.hasNoTags()) bundle.getTagCompound().removeTag("Items");
		else bundle.getTagCompound().setTag("Items", l);
	}

	public static int weight(ItemStack bundle) {
		int w = 0;
		NBTTagList l = items(bundle);
		for (int i = 0; i < l.tagCount(); i++) {
			ItemStack s = new ItemStack(l.getCompoundTagAt(i));
			w += weightOf(s) * s.func_190916_E();
		}
		return w;
	}

	/** Puts as much of stack into the bundle as fits; returns how many went in. */
	static int insert(ItemStack bundle, ItemStack stack) {
		if (stack.func_190926_b() || stack.getItem() instanceof net.minecraft.item.ItemShulkerBox || isBundle(stack) && weight(stack) > 0) return 0;
		int per = weightOf(stack), room = (64 - weight(bundle)) / per, n = Math.min(room, stack.func_190916_E());
		if (n <= 0) return 0;
		NBTTagList l = items(bundle);
		boolean merged = false;
		for (int i = 0; i < l.tagCount() && !merged; i++) {
			ItemStack s = new ItemStack(l.getCompoundTagAt(i));
			if (ItemStack.areItemsEqual(s, stack) && ItemStack.areItemStackTagsEqual(s, stack) && s.func_190916_E() + n <= s.getMaxStackSize()) {
				s.func_190917_f(n);
				l.removeTag(i);
				l.appendTag(s.writeToNBT(new NBTTagCompound())); // most recent goes last
				merged = true;
			}
		}
		if (!merged) {
			ItemStack c = stack.copy();
			c.func_190920_e(n);
			l.appendTag(c.writeToNBT(new NBTTagCompound()));
		}
		setItems(bundle, l);
		return n;
	}

	/** Takes the most recently added stack out. */
	static ItemStack removeLast(ItemStack bundle) {
		NBTTagList l = items(bundle);
		if (l.hasNoTags()) return ItemStack.field_190927_a;
		ItemStack s = new ItemStack(l.getCompoundTagAt(l.tagCount() - 1));
		l.removeTag(l.tagCount() - 1);
		setItems(bundle, l);
		return s;
	}

	/** Container.slotClick hook (right-clicks). Returns null to let vanilla handle the click. */
	@Nullable
	public static ItemStack slotClick(Container c, int slotId, int button, ClickType type, EntityPlayer player) {
		if (type != ClickType.PICKUP || button != 1 || slotId < 0 || slotId >= c.inventorySlots.size()) return null;
		Slot slot = c.inventorySlots.get(slotId);
		if (slot == null) return null;
		ItemStack carried = player.inventory.getItemStack(), inSlot = slot.getStack();
		if (isBundle(carried)) {
			if (inSlot.func_190926_b()) { // empty slot: take one stack out into it
				ItemStack out = removeLast(carried);
				if (out.func_190926_b()) return null;
				slot.putStack(out);
				sound(player, "item.bundle.remove_one");
				return ItemStack.field_190927_a;
			}
			if (!slot.canTakeStack(player)) return null;
			int n = insert(carried, inSlot);
			if (n <= 0) return ItemStack.field_190927_a; // doesn't fit: nothing happens (no swap)
			slot.decrStackSize(n);
			slot.onSlotChanged();
			sound(player, "item.bundle.insert");
			return ItemStack.field_190927_a;
		}
		if (isBundle(inSlot)) {
			if (carried.func_190926_b()) { // take one stack out onto the cursor
				ItemStack out = removeLast(inSlot);
				if (out.func_190926_b()) return null;
				player.inventory.setItemStack(out);
				slot.onSlotChanged();
				sound(player, "item.bundle.remove_one");
				return ItemStack.field_190927_a;
			}
			int n = insert(inSlot, carried);
			if (n <= 0) return ItemStack.field_190927_a;
			carried.func_190918_g(n);
			slot.onSlotChanged();
			sound(player, "item.bundle.insert");
			return ItemStack.field_190927_a;
		}
		return null;
	}

	static void sound(EntityPlayer p, String name) {
		p.world.playSound(p, p.posX, p.posY, p.posZ, BPSounds.get(name), SoundCategory.PLAYERS, 0.8F, 0.8F + p.world.rand.nextFloat() * 0.4F);
	}

	public static class Bundle extends Item {
		public Bundle() {
			this.setMaxStackSize(1);
			this.setCreativeTab(CreativeTabs.TOOLS);
			this.addPropertyOverride(new net.minecraft.util.ResourceLocation("filled"), (stack, world, entity) -> weight(stack) > 0 ? 1.0F : 0.0F);
		}

		public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer player, EnumHand hand) {
			ItemStack s = player.getHeldItem(hand);
			if (weight(s) == 0) return new ActionResult<ItemStack>(EnumActionResult.PASS, s);
			if (!w.isRemote) {
				ItemStack out;
				while (!(out = removeLast(s)).func_190926_b()) player.dropItem(out, true);
			}
			w.playSound(player, player.posX, player.posY, player.posZ, BPSounds.get("item.bundle.drop_contents"), SoundCategory.PLAYERS, 0.8F, 1.0F);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s);
		}

		public boolean showDurabilityBar(ItemStack s) {
			return weight(s) > 0;
		}

		public double getDurabilityForDisplay(ItemStack s) {
			return 1.0D - weight(s) / 64.0D;
		}

		public int getRGBDurabilityForDisplay(ItemStack s) {
			return weight(s) >= 64 ? 0xFF5555 : 0x7088FF;
		}

		public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag flag) {
			NBTTagList l = items(s);
			for (int i = l.tagCount() - 1; i >= 0 && i >= l.tagCount() - 8; i--) {
				ItemStack it = new ItemStack(l.getCompoundTagAt(i));
				tip.add(TextFormatting.GRAY + "" + it.func_190916_E() + " x " + it.getDisplayName());
			}
			if (l.tagCount() > 8) tip.add(TextFormatting.GRAY + "and " + (l.tagCount() - 8) + " more...");
			tip.add(TextFormatting.GRAY + "" + weight(s) + "/64");
		}
	}
}
