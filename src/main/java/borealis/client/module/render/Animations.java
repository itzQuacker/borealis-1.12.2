package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;

/** Your held item: size, position, swing speed, and no lowering animation when you switch or hit. */
public class Animations extends Module {

	public static Animations INSTANCE;

	private final Setting swing = addSlider("Swing speed", 1.0, 0.3, 2.5, false);
	private final Setting size = addSlider("Item size", 1.0, 0.4, 1.5, false);
	private final Setting x = addSlider("Item X", 0, -1, 1, false);
	private final Setting y = addSlider("Item Y", 0, -1, 1, false);
	private final Setting z = addSlider("Item Z", 0, -1, 1, false);
	private final Setting noReequip = addCheck("No re-equip animation", true);
	private final Setting others = addCheck("Swing speed for everyone", false);

	public Animations() {
		super("Animations", "Change how your held item looks and swings", Category.RENDER);
		INSTANCE = this;
	}

	private static boolean on() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	/** ItemRenderer, before each hand is drawn. */
	public static void applyHand(boolean rightHand) {
		if (!on()) return;
		Animations m = INSTANCE;
		GlStateManager.translate((float) m.x.getValDouble() * (rightHand ? 1 : -1), (float) m.y.getValDouble(), (float) m.z.getValDouble());
		float s = (float) m.size.getValDouble();
		if (s != 1.0F) GlStateManager.scale(s, s, s);
	}

	/** ItemRenderer.updateEquippedItem. */
	public static boolean noReequip() {
		return on() && INSTANCE.noReequip.getValBoolean();
	}

	/** EntityLivingBase.getArmSwingAnimationEnd. */
	public static int swingEnd(Entity e, int vanilla) {
		if (!on() || (e != mc.player && !INSTANCE.others.getValBoolean())) return vanilla;
		return Math.max(1, (int) Math.round(vanilla / INSTANCE.swing.getValDouble()));
	}
}
