package borealis.client.module.misc;

import borealis.client.module.Category;
import borealis.client.module.Module;

/**
 * Servers that force a resource pack think you downloaded it, but nothing is
 * downloaded: no long loading and you keep your own textures.
 */
public class AntiResourcePack extends Module {

	public static AntiResourcePack INSTANCE;

	public AntiResourcePack() {
		super("AntiResourcePack", "Skips server resource packs (the server thinks you loaded it)", Category.MISC);
		INSTANCE = this;
	}

	public static boolean skip() {
		return INSTANCE != null && INSTANCE.isToggled();
	}
}
