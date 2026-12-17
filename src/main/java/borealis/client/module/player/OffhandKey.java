package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;

/**
 * Modern Minecraft's inventory shortcut: with your inventory open, hover any
 * item and press your swap-hands key (F by default) to swap it with your
 * offhand. Done with ordinary inventory clicks, the same ones you'd make by hand.
 */
public class OffhandKey extends Module {

	public static OffhandKey INSTANCE;

	public OffhandKey() {
		super("OffhandKey", "Hover an item in your inventory and press F to put it in your offhand, like modern Minecraft", Category.PLAYER);
		INSTANCE = this;
		setToggled(true);
	}

	public static boolean on() {
		return INSTANCE != null && INSTANCE.isToggled();
	}
}
