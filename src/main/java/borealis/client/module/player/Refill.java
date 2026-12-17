package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;

/**
 * Keeps your hotbar stocked: when a stack there runs low or runs out, the
 * same item (same potion too) is moved in from your inventory.
 */
public class Refill extends Module {

	private final Setting what = addMode("Refill", "Combat items", "Combat items", "Everything");
	private final Setting below = addSlider("Refill below", 16, 1, 63, true);
	private final Setting delay = addSlider("Delay ticks", 3, 0, 20, true);
	private final Setting onlyOpen = addCheck("Only with inventory open", false);

	private final ItemStack[] last = new ItemStack[9];
	private int wait;

	public Refill() {
		super("Refill", "Moves items from your inventory into your hotbar as they run out", Category.PLAYER);
	}

	private boolean wanted(ItemStack s) {
		if (what.getValString().equals("Everything")) return true;
		Item i = s.getItem();
		return i == Items.SPLASH_POTION || i == Items.POTIONITEM || i == Items.LINGERING_POTION || i == Items.ENDER_PEARL
				|| i == Items.GOLDEN_APPLE || i == Items.END_CRYSTAL || i == Items.TOTEM_OF_UNDYING || i == Items.EXPERIENCE_BOTTLE
				|| i == Item.getItemFromBlock(Blocks.OBSIDIAN) || i == Item.getItemFromBlock(Blocks.WEB) || i == Items.ARROW
				|| i instanceof ItemFood;
	}

	private static boolean same(ItemStack a, ItemStack b) {
		return a.getItem() == b.getItem() && a.getMetadata() == b.getMetadata() && ItemStack.areItemStackTagsEqual(a, b);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		boolean invOpen = mc.currentScreen instanceof GuiInventory;
		if (mc.currentScreen != null && !invOpen) return;
		if (onlyOpen.getValBoolean() && !invOpen) return;
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!InvUtil.isEmpty(s)) last[i] = s.copy();
		}
		if (wait > 0) {
			wait--;
			return;
		}
		if (!InvUtil.isEmpty(mc.player.inventory.getItemStack()) || mc.player.isHandActive()) return;
		for (int i = 0; i < 9; i++) {
			ItemStack want = last[i];
			if (want == null || !wanted(want)) continue;
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			boolean empty = InvUtil.isEmpty(s);
			if (!empty && (!same(s, want) || !s.isStackable() || s.func_190916_E() >= Math.min(below.getValDouble(), s.getMaxStackSize()))) continue;
			int from = -1;
			for (int slot = 9; slot <= 35; slot++) {
				ItemStack c = InvUtil.containerStack(slot);
				if (!InvUtil.isEmpty(c) && same(c, want)) {
					from = slot;
					break;
				}
			}
			if (from < 0) {
				if (empty) last[i] = null; // nothing left to refill with
				continue;
			}
			if (empty) {
				InvUtil.click(from, i, ClickType.SWAP); // like pressing the number key over it
			} else {
				InvUtil.click(from, 0, ClickType.PICKUP);
				InvUtil.click(36 + i, 0, ClickType.PICKUP);
				if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) InvUtil.click(from, 0, ClickType.PICKUP);
			}
			wait = (int) delay.getValDouble();
			return;
		}
	}
}
