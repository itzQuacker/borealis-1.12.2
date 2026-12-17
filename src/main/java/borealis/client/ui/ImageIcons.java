package borealis.client.ui;

import borealis.client.module.render.ClickGUI;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * Glowing line icons made with Higgsfield, always used instead of the drawn ones
 * (the drawn ones are only for icons with no picture). They are white with
 * transparency, so they take on whatever colour the menu asks for.
 */
public final class ImageIcons {

	private static final java.util.Map<String, ResourceLocation> LOCS = new java.util.HashMap<String, ResourceLocation>();

	private ImageIcons() {
	}

	public static boolean on() {
		return true;
	}

	private static final java.util.Map<String, Boolean> EXISTS = new java.util.HashMap<String, Boolean>();

	/** Like {@link #draw}, but only when a picture with that name is in the game files. */
	public static boolean drawIfExists(String name, float cx, float cy, float size, int color) {
		if (!on()) return false;
		Boolean ok = EXISTS.get(name);
		if (ok == null) {
			try {
				Minecraft.getMinecraft().getResourceManager()
						.getResource(new ResourceLocation("textures/borealis/icons/" + name + ".png"));
				ok = Boolean.TRUE;
			} catch (Exception e) {
				ok = Boolean.FALSE;
			}
			EXISTS.put(name, ok);
		}
		return ok && draw(name, cx, cy, size, color);
	}

	/** Draws icon {@code name} if picture icons are on; false = draw the normal one. */
	public static boolean draw(String name, float cx, float cy, float size, int color) {
		if (!on()) return false;
		Minecraft mc = Minecraft.getMinecraft();
		ResourceLocation loc = LOCS.get(name);
		if (loc == null) LOCS.put(name, loc = new ResourceLocation("textures/borealis/icons/" + name + ".png"));
		mc.getTextureManager().bindTexture(loc);
		ITextureObject tex = mc.getTextureManager().getTexture(loc);
		if (tex != null) tex.setBlurMipmap(true, false);
		float h = size * 0.58F; // the pictures have a soft glow around the drawing
		int a = (color >>> 24) & 255;
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F,
				(a == 0 ? 255 : a) / 255F);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		b.pos(cx - h, cy + h, 0).tex(0, 1).endVertex();
		b.pos(cx + h, cy + h, 0).tex(1, 1).endVertex();
		b.pos(cx + h, cy - h, 0).tex(1, 0).endVertex();
		b.pos(cx - h, cy - h, 0).tex(0, 0).endVertex();
		tess.draw();
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableAlpha();
		return true;
	}
}
