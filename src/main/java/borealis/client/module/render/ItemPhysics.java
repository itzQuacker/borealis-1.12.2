package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.item.EntityItem;

/** Dropped items lie flat on the ground (and tumble while falling) instead of floating and spinning. */
public class ItemPhysics extends Module {

	public static ItemPhysics INSTANCE;

	private final Setting tumble = addCheck("Tumble while falling", true);
	private final Setting tumbleSpeed = addSlider("Tumble speed", 1.0, 0.2, 3.0, false);

	public ItemPhysics() {
		super("ItemPhysics", "Dropped items lie flat instead of floating", Category.RENDER);
		INSTANCE = this;
	}

	public static boolean on() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	/** Replaces the floating/spinning transform for a dropped item (called by RenderEntityItem). */
	public static void transform(EntityItem item, double x, double y, double z, float pt, boolean block, float groundScaleY) {
		float yaw = item.hoverStart * (180F / (float) Math.PI); // a fixed random direction per item
		if (block) {
			GlStateManager.translate((float) x, (float) y + 0.5F * groundScaleY, (float) z);
			GlStateManager.rotate(yaw, 0, 1, 0);
		} else {
			GlStateManager.translate((float) x, (float) y + 0.03F, (float) z);
			GlStateManager.rotate(yaw, 0, 1, 0);
			GlStateManager.rotate(90, 1, 0, 0);
		}
		if (!item.onGround && INSTANCE.tumble.getValBoolean()) {
			float spin = (item.getAge() + pt) * 18F * (float) INSTANCE.tumbleSpeed.getValDouble();
			GlStateManager.rotate(spin, 1, 0, 0);
		}
	}
}
