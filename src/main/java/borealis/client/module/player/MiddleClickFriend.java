package borealis.client.module.player;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.player.EntityPlayer;

/** Middle-click a player to add them to your friends (or remove them). */
public class MiddleClickFriend extends Module {

	public static MiddleClickFriend INSTANCE;
	private boolean wasDown;

	public MiddleClickFriend() {
		super("MiddleClickFriend", "Middle-click a player to friend or unfriend them", Category.PLAYER);
		INSTANCE = this;
	}

	@Override
	public void onUpdate() {
		boolean down = Setting.isDown(-3);
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (!pressed || !PlayerUtil.inGame() || mc.currentScreen != null || mc.objectMouseOver == null) return;
		if (!(mc.objectMouseOver.entityHit instanceof EntityPlayer)) return;
		String name = mc.objectMouseOver.entityHit.getName();
		if (Borealis.instance.friends.isFriend(name)) {
			Borealis.instance.friends.remove(name);
			PlayerUtil.chat("§c" + name + " is no longer your friend");
		} else {
			Borealis.instance.friends.add(name);
			PlayerUtil.chat("§a" + name + " is now your friend");
		}
	}
}
