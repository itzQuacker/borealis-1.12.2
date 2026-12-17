package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import net.minecraft.entity.Entity;

/** Hitting while sprinting normally stops your sprint and slows you down; this keeps both. */
public class KeepSprint extends Module {

	public static KeepSprint INSTANCE;

	public KeepSprint() {
		super("KeepSprint", "Keep sprinting and your speed when you hit", Category.COMBAT);
		INSTANCE = this;
	}

	/** EntityPlayer.attackTargetEntityWithCurrentItem. */
	public static boolean keep(Entity self) {
		return INSTANCE != null && INSTANCE.isToggled() && self == mc.player;
	}
}
