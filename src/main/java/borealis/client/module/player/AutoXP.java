package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

public class AutoXP extends Module {

	private final Setting sneakOnly = addCheck("Only while sneaking", true);
	private final Setting delay = addSlider("Delay ticks", 2, 1, 10, true);
	private final Setting mendTo = addSlider("Mend until %", 100, 10, 100, true);
	private final Setting held = addCheck("Also mend held items", true);
	private final Setting perThrow = addSlider("Bottles per throw", 1, 1, 4, true);
	private final Setting groundOnly = addCheck("Only on the ground", true);

	private int wait;

	public AutoXP() {
		super("AutoXP", "Throws XP bottles at your feet to mend damaged armour", Category.PLAYER);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (sneakOnly.getValBoolean() && !mc.player.isSneaking()) return;
		if (groundOnly.getValBoolean() && !mc.player.onGround) return;
		if (wait > 0) {
			wait--;
			return;
		}
		if (!armorDamaged()) return;
		int slot = InvUtil.findHotbar(Items.EXPERIENCE_BOTTLE);
		if (slot == -1) return;
		for (int i = 0; i < (int) perThrow.getValDouble(); i++) PlayerUtil.useHotbarItemLookingDown(slot);
		wait = (int) delay.getValDouble();
	}

	private boolean needsMending(ItemStack s) {
		if (InvUtil.isEmpty(s) || !s.isItemDamaged() || s.getMaxDamage() <= 0) return false;
		double left = 100.0 * (s.getMaxDamage() - s.getItemDamage()) / s.getMaxDamage();
		return left < mendTo.getValDouble();
	}

	private boolean armorDamaged() {
		for (int slot = 5; slot <= 8; slot++) {
			if (needsMending(InvUtil.containerStack(slot))) return true;
		}
		return held.getValBoolean() && (needsMending(mc.player.getHeldItemMainhand()) || needsMending(mc.player.getHeldItemOffhand()));
	}
}
