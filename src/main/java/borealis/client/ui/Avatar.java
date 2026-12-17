package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.DefaultSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;

/**
 * A player's face for the Friends screen: the face (and hat layer) of their preset
 * skin, or a coloured square with the first letter of their name when the skin is
 * custom or not known yet.
 */
public final class Avatar {

	private static final int[] COLORS = { 0xFF5865F2, 0xFF3BA55C, 0xFFED4245, 0xFFFAA61A, 0xFFEB459E, 0xFF1ABC9C, 0xFF9B59B6, 0xFF607D8B };

	private Avatar() {
	}

	/** Draws a face at x, y. skin: preset skin number, -1 custom, -2 unknown. */
	public static void draw(String name, int skin, float x, float y, float size) {
		if (skin >= 0 && skin < DefaultSkins.defaultSkinsMap.length && DefaultSkins.defaultSkinsMap[skin] != null) {
			Minecraft.getMinecraft().getTextureManager().bindTexture(DefaultSkins.getSkinFromId(skin).location);
			GlStateManager.enableBlend();
			GlStateManager.color(1F, 1F, 1F, 1F);
			int ix = Math.round(x), iy = Math.round(y), is = Math.round(size);
			Gui.drawScaledCustomSizeModalRect(ix, iy, 8.0F, 8.0F, 8, 8, is, is, 64.0F, 64.0F);
			Gui.drawScaledCustomSizeModalRect(ix, iy, 40.0F, 8.0F, 8, 8, is, is, 64.0F, 64.0F);
			return;
		}
		String n = name == null || name.isEmpty() ? "?" : name;
		int c = COLORS[(n.toLowerCase().hashCode() & 0x7FFFFFFF) % COLORS.length];
		Render2D.roundedRect(x, y, size, size, size * 0.28F, c);
		String l = n.substring(0, 1).toUpperCase();
		float sc = size / 13F;
		Render2D.textScaled(l, x + size / 2 - Render2D.widthF(l) * sc / 2, y + size / 2 - 3.6F * sc, sc, 0xFFFFFFFF);
	}

	/** A face with an online / away / offline dot in its corner. bg is the colour behind it. */
	public static void draw(String name, int skin, float x, float y, float size, int dot, int bg) {
		draw(name, skin, x, y, size);
		if (dot == 0) return;
		float r = Math.max(2.2F, size * 0.17F);
		Render2D.circle(x + size - r * 0.6F, y + size - r * 0.6F, r + 1.1F, bg);
		Render2D.circle(x + size - r * 0.6F, y + size - r * 0.6F, r, dot);
	}
}
