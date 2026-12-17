package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * Shortens the pause between right-clicks while you hold the use button.
 * Vanilla waits 4 ticks; "Delay" sets how many ticks it waits instead.
 */
public class FastPlace extends Module {

	private final Setting delay = addSlider("Delay (ticks)", 0, 0, 4, true);
	private final Setting blocks = addCheck("Blocks", true);
	private final Setting crystals = addCheck("End crystals", true);
	private final Setting xp = addCheck("XP bottles", true);
	private final Setting other = addCheck("Other items", false);

	public FastPlace() {
		super("FastPlace", "Shorter delay between placing/using (choose items and delay)", Category.PLAYER);
	}

	private boolean applies(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		Item i = s.getItem();
		if (i instanceof ItemBlock) return blocks.getValBoolean();
		if (i == Items.END_CRYSTAL) return crystals.getValBoolean();
		if (i == Items.EXPERIENCE_BOTTLE) return xp.getValBoolean();
		return other.getValBoolean();
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (!applies(mc.player.getHeldItemMainhand()) && !applies(mc.player.getHeldItemOffhand())) return;
		int d = (int) delay.getValDouble();
		if (mc.rightClickDelayTimer > d) mc.rightClickDelayTimer = d;
	}

	@Override
	public String getInfo() {
		return (int) delay.getValDouble() + "t";
	}
}
