package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import net.minecraft.entity.Entity;

/** Cobwebs don't slow you down. */
public class AntiWeb extends Module {

	public static AntiWeb INSTANCE;

	public AntiWeb() {
		super("AntiWeb", "Walk through cobwebs at full speed", Category.MOVEMENT);
		INSTANCE = this;
	}

	/** Entity.setInWeb. */
	public static boolean ignore(Entity e) {
		return INSTANCE != null && INSTANCE.isToggled() && e == mc.player;
	}
}
