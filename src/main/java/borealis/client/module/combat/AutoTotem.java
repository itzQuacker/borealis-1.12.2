package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketPlayerDigging;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * Keeps a Totem of Undying in your offhand.
 *
 * Instant: puts one there the moment the slot is empty, wherever you are.
 *
 * Legit: only does what you could do yourself, at a human pace:
 *  - with your inventory open, it picks a totem up and puts it in the offhand
 *    slot with two normal clicks, a short random pause before each;
 *  - with the inventory closed, it can use a totem kept in a hotbar slot:
 *    selects that slot, presses swap hands, and goes back to your item.
 *  It also tops the hotbar slot up from your inventory while it's open.
 */
public class AutoTotem extends Module {

	private final Setting mode = addMode("Mode", "Instant", "Instant", "Legit");
	private final Setting delay = addSlider("Delay ticks", 2, 0, 20, true);
	private final Setting inInventory = addCheck("Work in inventory", true);
	private final Setting minMs = addSlider("Legit: min pause ms", 90, 30, 400, true);
	private final Setting maxMs = addSlider("Legit: max pause ms", 180, 40, 600, true);
	private final Setting hotbarSlot = addSlider("Legit: hotbar totem slot (0 = off)", 9, 0, 9, true);
	private final Setting hotbarSwap = addCheck("Legit: swap from hotbar when closed", true);
	private final Setting doublehand = addCheck("Doublehand", true);
	private final Setting doubleHealth = addSlider("Doublehand health", 8, 1, 19, true);
	private final Setting predict = addCheck("Predict", true);

	private int wait;
	private boolean wasDangerous;

	// legit: the steps of one move, each after a pause
	private int legitStep, fromSlot = -1, backSlot = -1;
	private long nextAt;

	public AutoTotem() {
		super("AutoTotem", "Keeps a Totem of Undying in your offhand (Instant or Legit)", Category.COMBAT);
	}

	/** Danger the offhand totem alone might not cover: low health, nearby crystals or a lethal fall. */
	private boolean dangerous() {
		if (mc.player.getHealth() <= doubleHealth.getValDouble()) return true;
		if (!predict.getValBoolean()) return false;
		if (mc.player.fallDistance - 3 >= mc.player.getHealth() + mc.player.getAbsorptionAmount()) return true;
		for (net.minecraft.entity.Entity e : mc.world.loadedEntityList) {
			if (e instanceof net.minecraft.entity.item.EntityEnderCrystal && mc.player.getDistanceToEntity(e) < 6) return true;
		}
		return false;
	}

	private static boolean totem(ItemStack s) {
		return !InvUtil.isEmpty(s) && s.getItem() == Items.TOTEM_OF_UNDYING;
	}

	private boolean offhandHasTotem() {
		return totem(mc.player.getHeldItemOffhand());
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		// second totem in the main hand when danger starts (once: you can still switch away)
		boolean danger = doublehand.getValBoolean() && dangerous();
		if (danger && !wasDangerous && mc.currentScreen == null) {
			int slot = InvUtil.findHotbar(Items.TOTEM_OF_UNDYING);
			if (slot != -1) mc.player.inventory.currentItem = slot;
		}
		wasDangerous = danger;
		if (mode.getValString().equals("Legit")) {
			legit();
			return;
		}
		if (mc.currentScreen != null && !(inInventory.getValBoolean() && mc.currentScreen instanceof GuiInventory)) return;
		if (wait > 0) {
			wait--;
			return;
		}
		if (offhandHasTotem()) return;
		if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) return; // holding something on the cursor

		int slot = InvUtil.findContainerSlot(Items.TOTEM_OF_UNDYING);
		if (slot == -1) return;
		InvUtil.swapSlots(slot, InvUtil.OFFHAND_SLOT);
		wait = (int) delay.getValDouble();
	}

	// ---- legit ----------------------------------------------------------------------------------

	private long pause() {
		double lo = Math.min(minMs.getValDouble(), maxMs.getValDouble()), hi = Math.max(minMs.getValDouble(), maxMs.getValDouble());
		return (long) (lo + Math.random() * (hi - lo));
	}

	private boolean ready() {
		return System.currentTimeMillis() >= nextAt;
	}

	private void later() {
		nextAt = System.currentTimeMillis() + pause();
	}

	/** Container slot (inventory screen numbering) of a totem, hotbar last; or -1. */
	private int findTotemSlot(boolean includeHotbar) {
		for (int s = 9; s <= 35; s++) if (totem(InvUtil.containerStack(s))) return s;
		if (includeHotbar) for (int s = 36; s <= 44; s++) if (totem(InvUtil.containerStack(s))) return s;
		return -1;
	}

	private void legit() {
		boolean invOpen = mc.currentScreen instanceof GuiInventory;
		if (invOpen) {
			if (legitStep >= 10) legitStep = 0; // a hotbar swap was interrupted by opening the inventory
			legitInventory();
			return;
		}
		if (legitStep > 0 && legitStep < 10) legitStep = 0; // inventory closed half way: start again next time
		if (mc.currentScreen != null) return;
		legitHotbar();
	}

	/** With the inventory open: click the totem, click the offhand slot (and keep the hotbar slot stocked). */
	private void legitInventory() {
		if (!ready()) return;
		boolean cursorEmpty = InvUtil.isEmpty(mc.player.inventory.getItemStack());
		switch (legitStep) {
		case 0: {
			if (!cursorEmpty) return; // you're moving something yourself
			if (!offhandHasTotem()) {
				fromSlot = findTotemSlot(true);
				if (fromSlot < 0) return;
				legitStep = 1;
				later(); // "reaction time" before the first click
				return;
			}
			// offhand is fine: top up the hotbar totem slot
			int hb = (int) hotbarSlot.getValDouble();
			if (hb > 0 && !totem(mc.player.inventory.getStackInSlot(hb - 1))) {
				fromSlot = findTotemSlot(false);
				if (fromSlot < 0) return;
				legitStep = 5;
				later();
			}
			return;
		}
		case 1: // pick it up
			if (!totem(InvUtil.containerStack(fromSlot))) {
				legitStep = 0;
				return;
			}
			InvUtil.click(fromSlot, 0, ClickType.PICKUP);
			legitStep = 2;
			later();
			return;
		case 2: // put it in the offhand (whatever was there ends up on the cursor)
			InvUtil.click(InvUtil.OFFHAND_SLOT, 0, ClickType.PICKUP);
			legitStep = InvUtil.isEmpty(mc.player.inventory.getItemStack()) ? 0 : 3;
			later();
			return;
		case 3: // put the old offhand item where the totem was
			InvUtil.click(fromSlot, 0, ClickType.PICKUP);
			legitStep = 0;
			later();
			return;
		case 5: { // hotbar refill: number-key swap of the totem into the hotbar slot, like pressing 1-9 over it
			int hb = (int) hotbarSlot.getValDouble();
			if (hb > 0 && totem(InvUtil.containerStack(fromSlot))) InvUtil.click(fromSlot, hb - 1, ClickType.SWAP);
			legitStep = 0;
			later();
			return;
		}
		default:
			legitStep = 0;
		}
	}

	/** Inventory closed: select the hotbar totem, press swap hands, go back to your item. */
	private void legitHotbar() {
		if (!hotbarSwap.getValBoolean() || !ready()) return;
		switch (legitStep) {
		case 0: {
			if (offhandHasTotem() || mc.player.isHandActive()) return;
			int hb = (int) hotbarSlot.getValDouble();
			int slot = hb > 0 && totem(mc.player.inventory.getStackInSlot(hb - 1)) ? hb - 1 : InvUtil.findHotbar(Items.TOTEM_OF_UNDYING);
			if (slot < 0) return;
			backSlot = mc.player.inventory.currentItem;
			fromSlot = slot;
			legitStep = 10;
			later();
			return;
		}
		case 10: // select the totem
			mc.player.inventory.currentItem = fromSlot;
			legitStep = 11;
			later();
			return;
		case 11: // swap hands (the F key)
			if (totem(mc.player.getHeldItemMainhand())) {
				mc.player.connection.sendPacket(new CPacketPlayerDigging(CPacketPlayerDigging.Action.SWAP_HELD_ITEMS, BlockPos.ORIGIN, EnumFacing.DOWN));
			}
			legitStep = 12;
			later();
			return;
		case 12: // back to what you were holding
			if (backSlot >= 0 && backSlot != fromSlot) mc.player.inventory.currentItem = backSlot;
			legitStep = 0;
			later();
			return;
		default:
			legitStep = 0;
		}
	}

	@Override
	public void onDisable() {
		legitStep = 0;
	}

	@Override
	public String getInfo() {
		if (!PlayerUtil.inGame()) return null;
		int count = 0;
		for (int slot = 9; slot <= 45; slot++) {
			ItemStack s = InvUtil.containerStack(slot);
			if (!InvUtil.isEmpty(s) && s.getItem() == Items.TOTEM_OF_UNDYING) count += s.func_190916_E(); // stack size
		}
		return (mode.getValString().equals("Legit") ? "Legit " : "") + count;
	}
}
