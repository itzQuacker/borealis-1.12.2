package borealis.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Inventory helpers. Slot numbers are player-container slots:
 * 5-8 armour (head..feet), 9-35 main inventory, 36-44 hotbar, 45 offhand.
 */
public final class InvUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();

	public static final int OFFHAND_SLOT = 45;

	private InvUtil() {
	}

	public static boolean isEmpty(ItemStack stack) {
		return stack == null || stack.func_190926_b();
	}

	public static ItemStack containerStack(int slot) {
		return mc.player.inventoryContainer.inventorySlots.get(slot).getStack();
	}

	/** Hotbar index 0-8 of the first stack of {@code item}, or -1. */
	public static int findHotbar(Item item) {
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!isEmpty(s) && s.getItem() == item) return i;
		}
		return -1;
	}

	/** Container slot (9-44) holding {@code item}, main inventory first, or -1. */
	public static int findContainerSlot(Item item) {
		for (int slot = 9; slot <= 44; slot++) {
			ItemStack s = containerStack(slot);
			if (!isEmpty(s) && s.getItem() == item) return slot;
		}
		return -1;
	}

	public static void click(int slot, int button, ClickType type) {
		mc.playerController.windowClick(mc.player.inventoryContainer.windowId, slot, button, type, mc.player);
	}

	/** Swap the contents of two player-container slots using the cursor. */
	public static void swapSlots(int from, int to) {
		click(from, 0, ClickType.PICKUP);
		click(to, 0, ClickType.PICKUP);
		if (!isEmpty(mc.player.inventory.getItemStack())) {
			click(from, 0, ClickType.PICKUP);
		}
	}
}
