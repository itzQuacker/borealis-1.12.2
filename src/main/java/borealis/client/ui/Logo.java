package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/** The Borealis logo (textures/borealis/logo.png): an aurora badge with a B. */
public final class Logo {

	private static final ResourceLocation LOC = new ResourceLocation("textures/borealis/logo.png");

	private Logo() {
	}

	/** Draws the logo with its top-left corner at x, y. */
	public static void draw(float x, float y, float size, float alpha) {
		Minecraft mc = Minecraft.getMinecraft();
		mc.getTextureManager().bindTexture(LOC);
		ITextureObject tex = mc.getTextureManager().getTexture(LOC);
		if (tex != null) tex.setBlurMipmap(true, false);
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1, 1, 1, alpha);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		b.pos(x, y + size, 0).tex(0, 1).endVertex();
		b.pos(x + size, y + size, 0).tex(1, 1).endVertex();
		b.pos(x + size, y, 0).tex(1, 0).endVertex();
		b.pos(x, y, 0).tex(0, 0).endVertex();
		tess.draw();
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableAlpha();
	}
}
