package borealis.client.module.misc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.util.InvUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ContainerHopper;
import net.minecraft.inventory.ContainerShulkerBox;
import net.minecraft.inventory.ContainerDispenser;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Buttons on chests and your inventory: Steal (take everything), Dump (put
 * everything from your inventory in), and Sort (by item type). Clicks are
 * spread over a few ticks so servers don't kick you.
 */
public class ChestTools extends Module {

	public static ChestTools INSTANCE;

	private final Setting stealDump = addCheck("Steal / Dump buttons", true);
	private final Setting sortButtons = addCheck("Sort buttons", true);
	private final Setting hotbar = addCheck("Dump hotbar too", false);
	private final Setting delay = addSlider("Click delay (ticks)", 1, 0, 5, true);
	private final Setting perTick = addSlider("Clicks per tick", 2, 1, 10, true);

	/** Queued clicks: slot, button, click type ordinal. */
	private final List<int[]> queue = new ArrayList<int[]>();
	private int windowId = -1, wait;

	public ChestTools() {
		super("ChestTools", "Steal, Dump and Sort buttons on chests and your inventory", Category.MISC);
		INSTANCE = this;
		this.visible = false;
		setToggled(true);
	}

	private static int storageSlots(Container c) {
		if (c instanceof ContainerChest || c instanceof ContainerShulkerBox || c instanceof ContainerHopper || c instanceof ContainerDispenser) {
			return c.inventorySlots.size() - 36;
		}
		return -1;
	}

	private static final String[] LABELS = { "Steal", "Dump", "Sort" };

	/** Buttons to show for this screen: bit 1 steal, 2 dump, 4 sort. */
	private int buttonsFor(GuiContainer g) {
		Container c = g.inventorySlots;
		int mask = 0;
		if (storageSlots(c) > 0) {
			if (stealDump.getValBoolean()) mask |= 3;
			if (sortButtons.getValBoolean() && c instanceof ContainerChest || sortButtons.getValBoolean() && c instanceof ContainerShulkerBox) mask |= 4;
		} else if (g instanceof GuiInventory && c instanceof ContainerPlayer && sortButtons.getValBoolean()) {
			mask |= 4;
		}
		return mask;
	}

	private float[] rect(int i, int count, int left, int top, int xSize) {
		float w = 30, h = 11, gap = 3;
		float x = left + xSize - count * (w + gap) + gap + i * (w + gap);
		return new float[] { x, top - h - 2, w, h };
	}

	/** Called by GuiContainer after it draws. */
	public static void draw(GuiContainer g, int left, int top, int xSize, int mx, int my) {
		ChestTools t = INSTANCE;
		if (t == null || !t.isToggled()) return;
		int mask = t.buttonsFor(g);
		if (mask == 0) return;
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		int count = Integer.bitCount(mask), k = 0;
		for (int i = 0; i < 3; i++) {
			if ((mask & (1 << i)) == 0) continue;
			float[] r = t.rect(k++, count, left, top, xSize);
			boolean hov = mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3];
			boolean busy = !t.queue.isEmpty();
			Render2D.roundedRect(r[0], r[1], r[2], r[3], 3, busy ? Theme.CARD : hov ? Theme.accent() : 0xE0202430);
			Render2D.textScaled(LABELS[i], r[0] + r[2] / 2 - Render2D.widthF(LABELS[i]) * 0.36F, r[1] + 2.4F, 0.72F, 0xFFFFFFFF);
		}
		GlStateManager.enableDepth();
	}

	/** Called by GuiContainer on a click; true if one of our buttons took it. */
	public static boolean click(GuiContainer g, int left, int top, int xSize, int mx, int my) {
		ChestTools t = INSTANCE;
		if (t == null || !t.isToggled()) return false;
		int mask = t.buttonsFor(g);
		int count = Integer.bitCount(mask), k = 0;
		for (int i = 0; i < 3; i++) {
			if ((mask & (1 << i)) == 0) continue;
			float[] r = t.rect(k++, count, left, top, xSize);
			if (mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3]) {
				if (t.queue.isEmpty()) t.start(g.inventorySlots, i);
				return true;
			}
		}
		return false;
	}

	private void start(Container c, int action) {
		queue.clear();
		windowId = c.windowId;
		int n = storageSlots(c);
		if (action == 0) { // steal: shift-click every chest slot
			for (int s = 0; s < n; s++) if (c.getSlot(s).getHasStack()) queue.add(new int[] { s, 0, ClickType.QUICK_MOVE.ordinal() });
		} else if (action == 1) { // dump: shift-click your inventory
			int end = c.inventorySlots.size() - (hotbar.getValBoolean() ? 0 : 9);
			for (int s = n; s < end; s++) if (c.getSlot(s).getHasStack()) queue.add(new int[] { s, 0, ClickType.QUICK_MOVE.ordinal() });
		} else { // sort
			if (n > 0) sort(c, 0, n);
			else sort(c, 9, 36); // player inventory: main slots, not hotbar or armour
		}
		wait = 0;
	}

	/** Plans clicks that put slots [from, to) in order: by item, then most first. Empty slots last. */
	private void sort(Container c, int from, int to) {
		if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) return; // holding something
		List<ItemStack> cur = new ArrayList<ItemStack>();
		for (int s = from; s < to; s++) cur.add(c.getSlot(s).getStack().copy());
		List<ItemStack> want = new ArrayList<ItemStack>(cur);
		Collections.sort(want, new Comparator<ItemStack>() {
			public int compare(ItemStack a, ItemStack b) {
				boolean ea = InvUtil.isEmpty(a), eb = InvUtil.isEmpty(b);
				if (ea != eb) return ea ? 1 : -1;
				if (ea) return 0;
				int ia = Item.getIdFromItem(a.getItem()), ib = Item.getIdFromItem(b.getItem());
				if (ia != ib) return ia - ib;
				if (a.getMetadata() != b.getMetadata()) return a.getMetadata() - b.getMetadata();
				int n = a.getDisplayName().compareTo(b.getDisplayName());
				if (n != 0) return n;
				return b.func_190916_E() - a.func_190916_E();
			}
		});
		for (int i = 0; i < want.size(); i++) {
			ItemStack target = want.get(i);
			if (same(cur.get(i), target)) continue;
			int j = -1;
			for (int k = i + 1; k < cur.size(); k++) {
				if (same(cur.get(k), target)) {
					j = k;
					break;
				}
			}
			if (j < 0) continue;
			boolean iEmpty = InvUtil.isEmpty(cur.get(i));
			queue.add(new int[] { from + j, 0, ClickType.PICKUP.ordinal() });
			queue.add(new int[] { from + i, 0, ClickType.PICKUP.ordinal() });
			if (!iEmpty) queue.add(new int[] { from + j, 0, ClickType.PICKUP.ordinal() });
			ItemStack tmp = cur.get(i);
			cur.set(i, cur.get(j));
			cur.set(j, tmp);
		}
	}

	private static boolean same(ItemStack a, ItemStack b) {
		boolean ea = InvUtil.isEmpty(a), eb = InvUtil.isEmpty(b);
		if (ea || eb) return ea && eb;
		return a.getItem() == b.getItem() && a.getMetadata() == b.getMetadata() && a.func_190916_E() == b.func_190916_E()
				&& ItemStack.areItemStackTagsEqual(a, b);
	}

	@Override
	public void onUpdate() {
		if (queue.isEmpty()) return;
		GuiScreen s = mc.currentScreen;
		if (!(s instanceof GuiContainer) || mc.player.openContainer.windowId != windowId) {
			queue.clear(); // closed: stop
			return;
		}
		if (wait-- > 0) return;
		wait = (int) delay.getValDouble();
		for (int i = 0; i < perTick.getValDouble() && !queue.isEmpty(); i++) {
			int[] q = queue.remove(0);
			mc.playerController.windowClick(windowId, q[0], q[1], ClickType.values()[q[2]], mc.player);
		}
	}
}
