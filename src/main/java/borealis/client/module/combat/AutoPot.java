package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;

public class AutoPot extends Module {

	private final Setting health = addSlider("Health", 10, 2, 19, true);
	private final Setting delay = addSlider("Delay ms", 500, 100, 2000, true);
	private final Setting regen = addCheck("Regeneration potions too", true);
	private final Setting speed = addCheck("Speed potions when you have none", false);
	private final Setting groundOnly = addCheck("Only on the ground", false);
	private final Setting countAbsorption = addCheck("Count absorption hearts", false);

	private long lastThrow;

	public AutoPot() {
		super("AutoPot", "Throws splash healing potions when you are low", Category.COMBAT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (System.currentTimeMillis() - lastThrow < (long) delay.getValDouble()) return;
		if (groundOnly.getValBoolean() && !mc.player.onGround) return;
		float hp = mc.player.getHealth() + (countAbsorption.getValBoolean() ? mc.player.getAbsorptionAmount() : 0);
		int slot = -1;
		if (hp <= health.getValDouble()) {
			slot = findPotion(MobEffects.INSTANT_HEALTH);
			if (slot == -1 && regen.getValBoolean() && !mc.player.isPotionActive(MobEffects.REGENERATION)) slot = findPotion(MobEffects.REGENERATION);
		}
		if (slot == -1 && speed.getValBoolean() && !mc.player.isPotionActive(MobEffects.SPEED)) slot = findPotion(MobEffects.SPEED);
		if (slot == -1) return;
		PlayerUtil.useHotbarItemLookingDown(slot);
		lastThrow = System.currentTimeMillis();
	}

	private int findPotion(net.minecraft.potion.Potion want) {
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(s) || s.getItem() != Items.SPLASH_POTION) continue;
			for (PotionEffect effect : PotionUtils.getEffectsFromStack(s)) {
				if (effect.getPotion() == want) return i;
			}
		}
		return -1;
	}
}
