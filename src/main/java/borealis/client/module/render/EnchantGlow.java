package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.ItemStack;

/**
 * Makes enchanted items look better: your own colour (and speed) for the
 * enchantment shimmer on items and armour, and a soft glow behind enchanted
 * items in your hotbar and inventories. Looks only.
 */
public class EnchantGlow extends Module {

	public static EnchantGlow INSTANCE;

	private static final int VANILLA = 0x8040CC;

	private final Setting colour = addColor("Shimmer colour", VANILLA);
	private final Setting speed = addSlider("Shimmer speed", 1.0, 0.25, 3.0, false);
	private final Setting armour = addCheck("Armour shimmer too", true);
	private final Setting guiGlow = addCheck("Glow behind items", true);
	private final Setting glowColour = addColor("Glow colour", 0xA855F7);
	private final Setting glowSize = addSlider("Glow size", 1.0, 0.5, 1.6, false);
	private final Setting glowStrength = addSlider("Glow strength", 0.75, 0.15, 1.0, false);
	private final Setting pulse = addCheck("Glow pulses", true);

	public EnchantGlow() {
		super("EnchantGlow", "Custom enchant shimmer colour and a glow behind enchanted items", Category.RENDER);
		INSTANCE = this;
	}

	private static boolean on() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	/** ARGB colour for the item shimmer (vanilla: -8372020). */
	public static int glintColor(int vanilla) {
		return on() ? 0xFF000000 | (INSTANCE.colour.color() & 0xFFFFFF) : vanilla;
	}

	/** The clock the shimmer scrolls with. */
	public static long glintTime() {
		long t = Minecraft.getSystemTime();
		return on() ? (long) (t * INSTANCE.speed.getValDouble()) : t;
	}

	/** Armour shimmer: sets the colour LayerArmorBase uses. Returns false to keep vanilla. */
	public static boolean armourColor() {
		if (!on() || !INSTANCE.armour.getValBoolean()) return false;
		int c = INSTANCE.colour.color();
		GlStateManager.color(((c >> 16) & 255) / 255F * 0.76F, ((c >> 8) & 255) / 255F * 0.76F, (c & 255) / 255F * 0.76F, 1F);
		return true;
	}

	/** Armour shimmer speed multiplier. */
	public static float armourSpeed() {
		return on() && INSTANCE.armour.getValBoolean() ? (float) INSTANCE.speed.getValDouble() : 1F;
	}

	/** RenderItem.renderItemAndEffectIntoGUI: a soft round glow behind enchanted items. */
	public static void drawGuiGlow(ItemStack stack, int x, int y, float z) {
		if (!on() || !INSTANCE.guiGlow.getValBoolean() || stack == null || !stack.hasEffect()) return;
		EnchantGlow g = INSTANCE;
		int c = g.glowColour.color();
		float a = (float) g.glowStrength.getValDouble();
		if (g.pulse.getValBoolean()) a *= 0.72F + 0.28F * (float) Math.sin(Minecraft.getSystemTime() / 420.0);
		float r = 10.5F * (float) g.glowSize.getValDouble();
		float cx = x + 8, cy = y + 8;
		float red = ((c >> 16) & 255) / 255F, green = ((c >> 8) & 255) / 255F, blue = (c & 255) / 255F;

		boolean lighting = GlStateManager.isLightingEnabled();
		GlStateManager.disableLighting();
		GlStateManager.disableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.depthMask(false);
		GlStateManager.shadeModel(7425);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		int n = 20;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
			b.pos(cx, cy, z).color(red, green, blue, a).endVertex();
			b.pos(cx, cy, z).color(red, green, blue, a).endVertex();
			b.pos(cx + Math.cos(a1) * r, cy + Math.sin(a1) * r, z).color(red, green, blue, 0F).endVertex();
			b.pos(cx + Math.cos(a0) * r, cy + Math.sin(a0) * r, z).color(red, green, blue, 0F).endVertex();
		}
		tess.draw();
		GlStateManager.shadeModel(7424);
		GlStateManager.depthMask(true);
		GlStateManager.enableAlpha();
		GlStateManager.enableTexture2D();
		if (lighting) GlStateManager.enableLighting();
	}
}
