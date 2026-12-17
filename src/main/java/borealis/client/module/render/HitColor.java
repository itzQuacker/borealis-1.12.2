package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/** Players (or all mobs) flash your chosen colour instead of red when they get hit. */
public class HitColor extends Module {

	public static HitColor INSTANCE;

	private final Setting colour = addMode("Colour", "Accent", "Accent", "Red", "Orange", "Yellow", "Green", "Aqua", "Blue",
			"Purple", "Pink", "White", "Custom");
	private final Setting customColour = addColor("Custom colour", 0xFF50C8);
	private final Setting strength = addSlider("Strength", 0.45, 0.1, 1.0, false);
	private final Setting playersOnly = addCheck("Players only", true);

	public HitColor() {
		super("HitColor", "Hit players flash your own colour instead of red", Category.RENDER);
		INSTANCE = this;
	}

	private int rgb() {
		String c = colour.getValString();
		if (c.equals("Accent")) return Theme.accent() & 0xFFFFFF;
		if (c.equals("Red")) return 0xFF3030;
		if (c.equals("Orange")) return 0xFF8A1F;
		if (c.equals("Yellow")) return 0xFFE14D;
		if (c.equals("Green")) return 0x3DFF6E;
		if (c.equals("Aqua")) return 0x3DE8FF;
		if (c.equals("Blue")) return 0x3D7BFF;
		if (c.equals("Purple")) return 0xA855F7;
		if (c.equals("Pink")) return 0xFF5BC8;
		if (c.equals("White")) return 0xFFFFFF;
		return customColour.color() & 0xFFFFFF;
	}

	/** ARGB tint for a hurt entity, or 0 for the normal red flash. */
	public static int tint(EntityLivingBase e) {
		HitColor h = INSTANCE;
		if (h == null || !h.isToggled()) return 0;
		if (h.playersOnly.getValBoolean() && !(e instanceof EntityPlayer)) return 0;
		int a = (int) (h.strength.getValDouble() * 255);
		return a << 24 | h.rgb();
	}
}
