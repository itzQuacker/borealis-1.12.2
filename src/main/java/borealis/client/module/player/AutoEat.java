package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;

public class AutoEat extends Module {

	private final Setting hunger = addSlider("Eat at hunger", 14, 1, 19, true);
	private final Setting lowHealth = addSlider("Also eat below health", 0, 0, 20, true);
	private final Setting gapples = addMode("Golden apples", "When low health", "Never", "When low health", "Always");
	private final Setting prefer = addMode("Prefer", "Most hunger", "Most hunger", "Most saturation", "Least valuable");
	private final Setting notInCombat = addCheck("Not while attacking", false);

	private boolean eating;
	private int prevSlot = -1;

	public AutoEat() {
		super("AutoEat", "Eats the best food in your hotbar when you get hungry", Category.PLAYER);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;

		if (eating) {
			ItemStack held = mc.player.inventory.getStackInSlot(mc.player.inventory.currentItem);
			boolean stillFood = !InvUtil.isEmpty(held) && held.getItem() instanceof ItemFood;
			if (!mc.player.getFoodStats().needFood() || !stillFood || mc.currentScreen != null) {
				stop();
			} else {
				KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), true);
			}
			return;
		}

		if (mc.currentScreen != null || mc.player.capabilities.isCreativeMode) return;
		boolean low = lowHealth.getValDouble() > 0 && mc.player.getHealth() <= lowHealth.getValDouble()
				&& mc.player.getFoodStats().needFood();
		if (mc.player.getFoodStats().getFoodLevel() > hunger.getValDouble() && !low) return;
		if (notInCombat.getValBoolean() && mc.gameSettings.keyBindAttack.isKeyDown()) return;
		if (mc.player.isHandActive()) return; // already using something (bow, shield...)

		int slot = bestFood(low);
		if (slot == -1) return;
		prevSlot = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = slot;
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), true);
		eating = true;
	}

	private void stop() {
		KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), false);
		if (prevSlot != -1 && PlayerUtil.inGame()) mc.player.inventory.currentItem = prevSlot;
		prevSlot = -1;
		eating = false;
	}

	private int bestFood(boolean lowHealthNow) {
		int best = -1;
		float bestScore = -Float.MAX_VALUE;
		String g = gapples.getValString(), pref = prefer.getValString();
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(s) || !(s.getItem() instanceof ItemFood) || isBad(s.getItem())) continue;
			boolean gapple = s.getItem() == Items.GOLDEN_APPLE;
			if (gapple && (g.equals("Never") || (g.equals("When low health") && !lowHealthNow))) continue;
			ItemFood food = (ItemFood) s.getItem();
			float heal = food.getHealAmount(s), sat = food.getSaturationModifier(s) * heal * 2;
			float score = pref.equals("Most saturation") ? sat : pref.equals("Least valuable") ? -heal - sat : heal;
			if (gapple && lowHealthNow) score += 1000; // low health: the apple's effects matter most
			if (score > bestScore) {
				bestScore = score;
				best = i;
			}
		}
		return best;
	}

	private static boolean isBad(Item item) {
		return item == Items.ROTTEN_FLESH || item == Items.SPIDER_EYE || item == Items.POISONOUS_POTATO
				|| item == Items.CHORUS_FRUIT || item == Items.CHICKEN || item == Items.FISH;
	}

	@Override
	public void onDisable() {
		if (eating) stop();
	}

	@Override
	public void onWorldChange() {
		eating = false;
		prevSlot = -1;
	}
}
