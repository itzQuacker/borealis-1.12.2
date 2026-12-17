package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

public class AutoArmor extends Module {

	private static final EntityEquipmentSlot[] ARMOR = { EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
			EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET };

	private final Setting delay = addSlider("Delay ticks", 4, 1, 20, true);
	private final Setting prefer = addMode("Prefer", "Protection", "Protection", "Blast protection", "Fire protection", "Projectile protection");
	private final Setting keepElytra = addCheck("Keep elytra on", true);
	private final Setting noBinding = addCheck("Skip Curse of Binding", true);
	private final Setting invOnly = addCheck("Only with inventory open", false);
	private final Setting notMoving = addCheck("Only when standing still", false);

	private int wait;

	public AutoArmor() {
		super("AutoArmor", "Equips the best armour in your inventory", Category.PLAYER);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.player.capabilities.isCreativeMode) return;
		if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiInventory)) return;
		if (invOnly.getValBoolean() && !(mc.currentScreen instanceof GuiInventory)) return;
		if (notMoving.getValBoolean() && PlayerUtil.isMoving()) return;
		if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) return;
		if (wait > 0) {
			wait--;
			return;
		}

		for (int i = 0; i < 4; i++) {
			int armorSlot = 5 + i; // 5 head .. 8 feet
			ItemStack worn = InvUtil.containerStack(armorSlot);
			if (keepElytra.getValBoolean() && !InvUtil.isEmpty(worn) && worn.getItem() instanceof net.minecraft.item.ItemElytra) continue;
			if (!InvUtil.isEmpty(worn) && EnchantmentHelper.func_190938_b(worn)) continue; // can't take it off anyway
			float wornScore = score(worn);

			int bestSlot = -1;
			float bestScore = wornScore;
			for (int slot = 9; slot <= 44; slot++) {
				ItemStack s = InvUtil.containerStack(slot);
				if (InvUtil.isEmpty(s) || !(s.getItem() instanceof ItemArmor)) continue;
				if (((ItemArmor) s.getItem()).armorType != ARMOR[i]) continue;
				if (noBinding.getValBoolean() && EnchantmentHelper.func_190938_b(s)) continue;
				float sc = score(s);
				if (sc > bestScore) {
					bestScore = sc;
					bestSlot = slot;
				}
			}
			if (bestSlot == -1) continue;

			if (!InvUtil.isEmpty(worn)) {
				InvUtil.click(armorSlot, 0, ClickType.QUICK_MOVE); // take the old piece off
			} else {
				InvUtil.click(bestSlot, 0, ClickType.QUICK_MOVE); // shift-click equips it
			}
			wait = (int) delay.getValDouble();
			return; // one action per cycle so the server keeps up
		}
	}

	private float score(ItemStack s) {
		if (InvUtil.isEmpty(s) || !(s.getItem() instanceof ItemArmor)) return 0.0F;
		ItemArmor armor = (ItemArmor) s.getItem();
		String p = prefer.getValString();
		net.minecraft.enchantment.Enchantment fav = p.startsWith("Blast") ? Enchantments.BLAST_PROTECTION
				: p.startsWith("Fire") ? Enchantments.FIRE_PROTECTION
				: p.startsWith("Projectile") ? Enchantments.PROJECTILE_PROTECTION : Enchantments.PROTECTION;
		return armor.damageReduceAmount + armor.toughness * 0.5F
				+ EnchantmentHelper.getEnchantmentLevel(Enchantments.PROTECTION, s) * 0.75F
				+ EnchantmentHelper.getEnchantmentLevel(fav, s) * 0.9F;
	}
}
