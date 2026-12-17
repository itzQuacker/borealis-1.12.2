package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;

/**
 * Hit with whatever you're holding (a totem, pearl, crystal...) and the hit
 * is done with your best sword instead, or an axe on a shielding player.
 * You go back to the item you were holding straight after.
 */
public class SwapHit extends Module {

	private final Setting axeOnShield = addCheck("Axe on a shielding player", true);
	private final Setting back = addCheck("Swap back after the hit", true);
	private final Setting onlyPlayers = addCheck("Only on players", false);

	private int backSlot = -1, backIn;

	public SwapHit() {
		super("SwapHit", "Hits with your best weapon whatever you're holding", Category.COMBAT);
	}

	@Override
	public void onAttack(Entity target) {
		if (!(target instanceof EntityLivingBase)) return;
		if (onlyPlayers.getValBoolean() && !(target instanceof EntityPlayer)) return;
		boolean shielding = target instanceof EntityPlayer && ((EntityPlayer) target).isActiveItemStackBlocking();
		int slot = -1;
		if (shielding && axeOnShield.getValBoolean()) slot = CombatUtil.axeSlot();
		if (slot < 0) {
			if (CombatUtil.holdingWeapon()) return;
			slot = CombatUtil.bestSwordSlot();
			if (slot < 0) slot = CombatUtil.axeSlot();
		}
		if (slot < 0 || slot == mc.player.inventory.currentItem) return;
		if (backSlot < 0) backSlot = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = slot; // the attack syncs the slot before it hits
		backIn = 2;
	}

	@Override
	public void onUpdate() {
		if (backSlot < 0 || mc.player == null) return;
		if (--backIn > 0) return;
		if (back.getValBoolean() && mc.player.getHeldItemMainhand().getItem() != Items.TOTEM_OF_UNDYING) mc.player.inventory.currentItem = backSlot;
		backSlot = -1;
	}

	@Override
	public void onDisable() {
		backSlot = -1;
	}
}
