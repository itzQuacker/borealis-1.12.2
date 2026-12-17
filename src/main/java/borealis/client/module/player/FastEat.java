package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketPlayer;

/**
 * Fast eat: on 1.8 servers (most Eaglercraft servers) eating moves on once per movement packet, so
 * sending extra ones while you eat finishes the food in a few ticks instead of 1.6 seconds.
 *
 * 1.9 and newer servers (and this game's singleplayer, which is 1.12) count eating by server
 * ticks, so it changes nothing there. Anticheats usually notice the extra packets.
 */
public class FastEat extends Module {

	private final Setting speed = addSlider("Extra packets per tick", 10, 1, 32, true);
	private final Setting gapplesOnly = addCheck("Golden apples only", false);
	private final Setting drinks = addCheck("Potions and milk too", true);

	public FastEat() {
		super("FastEat", "Eats faster on 1.8 servers (extra movement packets while eating)", Category.PLAYER);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || !mc.player.isHandActive()) return;
		ItemStack s = mc.player.getActiveItemStack();
		EnumAction a = s.getItemUseAction();
		boolean eat = a == EnumAction.EAT, drink = a == EnumAction.DRINK;
		if (!eat && !(drink && drinks.getValBoolean())) return;
		if (gapplesOnly.getValBoolean() && s.getItem() != Items.GOLDEN_APPLE) return;
		int n = (int) speed.getValDouble();
		for (int i = 0; i < n; i++) mc.player.connection.sendPacket(new CPacketPlayer(mc.player.onGround));
	}

	@Override
	public String getInfo() {
		return String.valueOf((int) speed.getValDouble());
	}
}
