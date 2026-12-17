package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/** Makes other players' (and optionally mobs') hit boxes bigger for your crosshair, so hits land more easily. */
public class Hitboxes extends Module {

	public static Hitboxes INSTANCE;

	private final Setting size = addSlider("Extra size", 0.2, 0.05, 1.0, false);
	private final Setting mobs = addCheck("Mobs too", false);

	public Hitboxes() {
		super("Hitboxes", "Bigger hit boxes on other players", Category.COMBAT);
		INSTANCE = this;
	}

	/** EntityRenderer.getMouseOver: how much to grow this entity's box. */
	public static double extra(Entity e) {
		Hitboxes m = INSTANCE;
		if (m == null || !m.isToggled() || mc.player == null) return 0;
		if (e instanceof EntityPlayer ? !CombatUtil.validTarget(e, true, true) : !(m.mobs.getValBoolean() && CombatUtil.validTarget(e, false, true))) return 0;
		return m.size.getValDouble();
	}

	@Override
	public String getInfo() {
		return String.valueOf(Math.round(size.getValDouble() * 100) / 100.0);
	}
}
