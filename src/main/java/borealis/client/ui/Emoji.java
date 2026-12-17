package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * Colour emoji in chat text. Messages carry real emoji characters (so they read
 * fine anywhere); here the ones we know are drawn from a picture sheet made from
 * Noto Color Emoji (SIL OFL 1.1, see licenses/), everything else as normal text.
 */
public final class Emoji {

	/** Code points in the order they sit on the sheet (8 per row, 64px cells, 512x512). */
	public static final int[] CODES = { 0x1F600, 0x1F602, 0x1F60A, 0x1F60D, 0x1F60E, 0x1F622, 0x1F62D, 0x1F621, 0x1F62E,
			0x1F914, 0x1F634, 0x1F973, 0x1F605, 0x1F60F, 0x1F644, 0x1F92F, 0x1F44D, 0x1F44E, 0x1F44B, 0x1F44F, 0x1F64F,
			0x1F4AA, 0x1F91D, 0x1F440, 0x2764, 0x1F525, 0x2B50, 0x2728, 0x1F480, 0x1F48E, 0x1F451, 0x2694, 0x1F6E1,
			0x1F3C6, 0x1F389, 0x2705, 0x274C, 0x1F4AF, 0x1F4B0, 0x1F3AE };

	/** Quick reactions offered on a message. */
	public static final int[] REACTIONS = { 0x1F44D, 0x2764, 0x1F602, 0x1F62E, 0x1F622, 0x1F525 };

	private static final ResourceLocation TEX = new ResourceLocation("textures/borealis/emoji.png");
	private static final float LINE = 9F; // vanilla line height at scale 1

	private Emoji() {
	}

	public static int index(int cp) {
		for (int i = 0; i < CODES.length; i++) if (CODES[i] == cp) return i;
		return -1;
	}

	public static String str(int cp) {
		return new String(Character.toChars(cp));
	}

	private static boolean invisible(int cp) {
		return cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D;
	}

	/** Text emoticons turned into emoji when a message is sent. */
	public static String shortcodes(String s) {
		String[][] map = { { ":)", str(0x1F60A) }, { ":D", str(0x1F600) }, { "xD", str(0x1F602) }, { ":(", str(0x1F622) },
				{ ";)", str(0x1F60F) }, { "<3", str(0x2764) }, { ":o", str(0x1F62E) }, { ":fire:", str(0x1F525) },
				{ ":skull:", str(0x1F480) }, { ":gg:", str(0x1F3C6) }, { ":+1:", str(0x1F44D) } };
		for (String[] m : map) s = s.replace(m[0], m[1]);
		return s;
	}

	/** Width at text scale {@code scale}, emoji included. */
	public static float width(String s, float scale) {
		if (s == null) return 0;
		float w = 0;
		StringBuilder run = new StringBuilder();
		for (int i = 0; i < s.length();) {
			int cp = s.codePointAt(i);
			i += Character.charCount(cp);
			if (invisible(cp)) continue;
			if (index(cp) >= 0) {
				w += Render2D.widthF(run.toString()) * scale;
				run.setLength(0);
				w += (LINE + 1) * scale;
			} else {
				run.append(cp > 0xFFFF ? "?" : String.valueOf((char) cp));
			}
		}
		return w + Render2D.widthF(run.toString()) * scale;
	}

	/** Draws text at scale {@code scale} with emoji pictures in place of the characters we know. */
	public static void draw(String s, float x, float y, float scale, int color) {
		if (s == null || s.isEmpty()) return;
		StringBuilder run = new StringBuilder();
		float pen = x;
		for (int i = 0; i < s.length();) {
			int cp = s.codePointAt(i);
			i += Character.charCount(cp);
			if (invisible(cp)) continue;
			int idx = index(cp);
			if (idx >= 0) {
				if (run.length() > 0) {
					Render2D.textScaled(run.toString(), pen, y, scale, color);
					pen += Render2D.widthF(run.toString()) * scale;
					run.setLength(0);
				}
				icon(idx, pen + 0.5F * scale, y - 0.5F * scale, LINE * scale, ((color >>> 24) & 255) / 255F);
				pen += (LINE + 1) * scale;
			} else {
				run.append(cp > 0xFFFF ? "?" : String.valueOf((char) cp));
			}
		}
		if (run.length() > 0) Render2D.textScaled(run.toString(), pen, y, scale, color);
	}

	public static boolean contains(String s) {
		for (int i = 0; i < s.length();) {
			int cp = s.codePointAt(i);
			if (index(cp) >= 0) return true;
			i += Character.charCount(cp);
		}
		return false;
	}

	/** Draws emoji number {@code idx} (see {@link #CODES}) in a size x size box. */
	public static void icon(int idx, float x, float y, float size, float alpha) {
		Minecraft mc = Minecraft.getMinecraft();
		mc.getTextureManager().bindTexture(TEX);
		ITextureObject tex = mc.getTextureManager().getTexture(TEX);
		if (tex != null) tex.setBlurMipmap(true, false);
		float u = (idx % 8) / 8F, v = (idx / 8) / 8F, d = 1 / 8F;
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1, 1, 1, alpha <= 0 ? 1 : alpha);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		b.pos(x, y + size, 0).tex(u, v + d).endVertex();
		b.pos(x + size, y + size, 0).tex(u + d, v + d).endVertex();
		b.pos(x + size, y, 0).tex(u + d, v).endVertex();
		b.pos(x, y, 0).tex(u, v).endVertex();
		tess.draw();
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableAlpha();
	}

	public static void icon(int idx, float x, float y, float size) {
		icon(idx, x, y, size, 1);
	}
}
