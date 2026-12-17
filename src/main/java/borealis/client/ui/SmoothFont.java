package borealis.client.ui;

import net.lax1dude.eaglercraft.Base64;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Anti-aliased text using the Inter typeface (SIL OFL 1.1, see licenses/),
 * baked into {@link FontDataInter} as a high-resolution alpha atlas and drawn
 * with linear filtering, so text stays smooth instead of blocky.
 *
 * Sizes are in GUI pixels: size 9 matches the vanilla font's line height.
 * Understands the usual section-sign colour codes (0-9, a-f, r).
 */
public final class SmoothFont {

	/** Line height in GUI pixels at size 1.0 relative to vanilla (9px). */
	public static final float DEFAULT_SIZE = 9.0F;
	/** Em size (GUI px) that makes Inter look as big as the vanilla font at size 9. */
	private static final float EM_AT_DEFAULT = 9.4F;
	/** Baseline position below the top of the line box at size 9. */
	private static final float BASELINE_AT_DEFAULT = 7.4F;

	private static final int[] CODE_COLORS = { 0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00,
			0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF };

	private static DynamicTexture texture;
	private static boolean failed;

	private SmoothFont() {
	}

	private static boolean ensureLoaded() {
		if (texture != null) return true;
		if (failed) return false;
		try {
			byte[] rle = Base64.decodeBase64(FontDataInter.data());
			int w = FontDataInter.ATLAS_W, h = FontDataInter.ATLAS_H;
			DynamicTexture tex = new DynamicTexture(w, h);
			int[] px = tex.getTextureData();
			int p = 0;
			for (int i = 0; i + 1 < rle.length && p < px.length; i += 2) {
				int a = rle[i] & 255, n = rle[i + 1] & 255;
				int argb = (a << 24) | 0xFFFFFF;
				for (int k = 0; k < n && p < px.length; k++) px[p++] = argb;
			}
			tex.updateDynamicTexture();
			GlStateManager.bindTexture(tex.getGlTextureId());
			EaglercraftGPU.glTexParameteri(3553, 10241, 9729); // MIN_FILTER = LINEAR
			EaglercraftGPU.glTexParameteri(3553, 10240, 9729); // MAG_FILTER = LINEAR
			EaglercraftGPU.glTexParameteri(3553, 10242, 33071); // WRAP_S = CLAMP_TO_EDGE
			EaglercraftGPU.glTexParameteri(3553, 10243, 33071); // WRAP_T = CLAMP_TO_EDGE
			texture = tex;
			return true;
		} catch (Throwable t) {
			failed = true; // fall back to the vanilla font
			System.err.println("[Borealis] Smooth font failed to load: " + t);
			return false;
		}
	}

	public static boolean available() {
		return ensureLoaded();
	}

	/** Width in GUI pixels of a string at the given size (colour codes skipped). */
	public static float width(String s, float size) {
		if (s == null) return 0;
		float scale = scale(size);
		float wsum = 0;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§' && i + 1 < s.length()) {
				i++;
				continue;
			}
			int g = glyph(c);
			if (g >= 0) wsum += FontDataInter.METRICS[g * 7 + 6] / 64.0F;
		}
		return wsum * scale;
	}

	/** Draws text with its line box's top-left at (x, y). */
	public static void draw(String s, float x, float y, int color, float size, boolean shadow) {
		if (s == null || s.isEmpty() || !ensureLoaded()) return;
		if ((color & 0xFC000000) == 0) color |= 0xFF000000;
		if (shadow) {
			int a = (color >>> 24) * 2 / 5;
			drawRun(s, x + size * 0.06F, y + size * 0.07F, (a << 24) | 0x000000, size, true);
		}
		drawRun(s, x, y, color, size, false);
	}

	private static void drawRun(String s, float x, float y, int color, float size, boolean isShadow) {
		float scale = scale(size);
		float baseline = y + BASELINE_AT_DEFAULT * (size / DEFAULT_SIZE);
		int alpha = color >>> 24;
		int rgb = color & 0xFFFFFF;

		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.disableCull();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.bindTexture(texture.getGlTextureId());

		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
		float aw = FontDataInter.ATLAS_W, ah = FontDataInter.ATLAS_H;
		float pen = x;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§' && i + 1 < s.length()) {
				int code = "0123456789abcdef".indexOf(Character.toLowerCase(s.charAt(i + 1)));
				if (!isShadow) {
					if (code >= 0) rgb = CODE_COLORS[code];
					else if (Character.toLowerCase(s.charAt(i + 1)) == 'r') rgb = color & 0xFFFFFF;
				}
				i++;
				continue;
			}
			int g = glyph(c);
			if (g < 0) continue;
			int o = g * 7;
			int gx = FontDataInter.METRICS[o], gy = FontDataInter.METRICS[o + 1];
			int gw = FontDataInter.METRICS[o + 2], gh = FontDataInter.METRICS[o + 3];
			float x0 = pen + FontDataInter.METRICS[o + 4] * scale;
			float y0 = baseline + FontDataInter.METRICS[o + 5] * scale;
			float x1 = x0 + gw * scale, y1 = y0 + gh * scale;
			if (c != ' ') {
				float u0 = gx / aw, v0 = gy / ah, u1 = (gx + gw) / aw, v1 = (gy + gh) / ah;
				int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, bl = rgb & 255;
				b.pos(x1, y0, 0).tex(u1, v0).color(r, gr, bl, alpha).endVertex();
				b.pos(x0, y0, 0).tex(u0, v0).color(r, gr, bl, alpha).endVertex();
				b.pos(x0, y1, 0).tex(u0, v1).color(r, gr, bl, alpha).endVertex();
				b.pos(x1, y1, 0).tex(u1, v1).color(r, gr, bl, alpha).endVertex();
			}
			pen += FontDataInter.METRICS[o + 6] / 64.0F * scale;
		}
		tess.draw();

		GlStateManager.enableCull();
		GlStateManager.enableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	private static float scale(float size) {
		return EM_AT_DEFAULT * (size / DEFAULT_SIZE) / FontDataInter.EM;
	}

	private static int glyph(char c) {
		int g = c - FontDataInter.FIRST;
		if (g < 0 || g >= FontDataInter.METRICS.length / 7) g = '?' - FontDataInter.FIRST;
		return g;
	}
}
