package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemElytra;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketEntityAction;

/**
 * Falling? Puts your elytra on and opens it. Landed? Swaps your chestplate
 * back on.
 */
public class AutoElytra extends Module {

	private final Setting fall = addSlider("Fall distance", 4, 2, 20, true);
	private final Setting open = addCheck("Open it by itself", true);
	private final Setting chestBack = addCheck("Chestplate back on landing", true);

	private static final int CHEST = 6;
	private boolean swapped;
	private int cooldown;

	public AutoElytra() {
		super("AutoElytra", "Puts an elytra on when you fall, chestplate back when you land", Category.MOVEMENT);
	}

	private static boolean usableElytra(ItemStack s) {
		// careful: in this version ItemElytra.isBroken means the opposite, "still usable"
		return !InvUtil.isEmpty(s) && s.getItem() == Items.ELYTRA && ItemElytra.isBroken(s);
	}

	private int find(boolean elytra) {
		for (int slot = 9; slot <= 44; slot++) {
			ItemStack s = InvUtil.containerStack(slot);
			if (elytra ? usableElytra(s) : (!InvUtil.isEmpty(s) && s.getItem() instanceof ItemArmor
					&& ((ItemArmor) s.getItem()).armorType == EntityEquipmentSlot.CHEST)) return slot;
		}
		return -1;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiInventory)) return;
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) return;
		ItemStack chest = mc.player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
		if (!mc.player.onGround && !mc.player.isInWater() && mc.player.fallDistance >= fall.getValDouble() && mc.player.motionY < -0.3
				&& !mc.player.capabilities.isFlying) {
			if (!usableElytra(chest)) {
				int slot = find(true);
				if (slot < 0) return;
				InvUtil.swapSlots(slot, CHEST);
				swapped = true;
				cooldown = 2;
				return;
			}
			if (open.getValBoolean() && !mc.player.isElytraFlying()) {
				mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.START_FALL_FLYING));
				cooldown = 5;
			}
			return;
		}
		if (swapped && mc.player.onGround && chestBack.getValBoolean() && usableElytra(chest)) {
			int slot = find(false);
			if (slot >= 0) InvUtil.swapSlots(slot, CHEST);
			swapped = false;
			cooldown = 2;
		}
	}
}
