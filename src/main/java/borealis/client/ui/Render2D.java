package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Float-precision 2D drawing for the client UI: rounded rectangles, pills,
 * circles and gradients, built from quads (the primitive every Eaglercraft
 * renderer path supports). Corner arcs are drawn as degenerate quads.
 */
public final class Render2D {


	private Render2D() {
	}

	// ---- colour helpers ---------------------------------------------------

	public static int alpha(int color, float alpha) {
		int a = (int) (((color >>> 24) & 255) * clamp01(alpha));
		return (a << 24) | (color & 0xFFFFFF);
	}

	public static int lerpColor(int from, int to, float t) {
		t = clamp01(t);
		int a = (int) (((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * t);
		int r = (int) (((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
		int g = (int) (((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
		int b = (int) ((from & 255) + ((to & 255) - (from & 255)) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	public static float clamp01(float v) {
		return v < 0.0F ? 0.0F : v > 1.0F ? 1.0F : v;
	}

	// ---- shapes -----------------------------------------------------------

	public static void rect(float x, float y, float w, float h, int color) {
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		quad(b, x, y, x + w, y + h, color);
		Tessellator.getInstance().draw();
		end();
	}

	/** Vertical gradient. */
	public static void gradient(float x, float y, float w, float h, int top, int bottom) {
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		vert(b, x + w, y, top);
		vert(b, x, y, top);
		vert(b, x, y + h, bottom);
		vert(b, x + w, y + h, bottom);
		Tessellator.getInstance().draw();
		end();
	}

	/** Horizontal gradient. */
	public static void gradientH(float x, float y, float w, float h, int left, int right) {
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		vert(b, x + w, y, right);
		vert(b, x, y, left);
		vert(b, x, y + h, left);
		vert(b, x + w, y + h, right);
		Tessellator.getInstance().draw();
		end();
	}

	public static void roundedRect(float x, float y, float w, float h, float r, int color) {
		if (w <= 0 || h <= 0) return;
		r = Math.min(r, Math.min(w, h) / 2.0F);
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		quad(b, x + r, y, x + w - r, y + h, color); // centre column
		quad(b, x, y + r, x + r, y + h - r, color); // left edge
		quad(b, x + w - r, y + r, x + w, y + h - r, color); // right edge
		corner(b, x + r, y + r, r, 180, color);
		corner(b, x + w - r, y + r, r, 270, color);
		corner(b, x + w - r, y + h - r, r, 0, color);
		corner(b, x + r, y + h - r, r, 90, color);
		Tessellator.getInstance().draw();
		end();
	}

	/** Rounded rect with a left-to-right colour gradient. */
	public static void roundedGradientH(float x, float y, float w, float h, float r, int left, int right) {
		if (w <= 0 || h <= 0) return;
		if (left == right) {
			roundedRect(x, y, w, h, r, left);
			return;
		}
		r = Math.min(r, Math.min(w, h) / 2.0F);
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		gquad(b, x + r, y, x + w - r, y + h, x, w, left, right);
		gquad(b, x, y + r, x + r, y + h - r, x, w, left, right);
		gquad(b, x + w - r, y + r, x + w, y + h - r, x, w, left, right);
		gcorner(b, x + r, y + r, r, 180, x, w, left, right);
		gcorner(b, x + w - r, y + r, r, 270, x, w, left, right);
		gcorner(b, x + w - r, y + h - r, r, 0, x, w, left, right);
		gcorner(b, x + r, y + h - r, r, 90, x, w, left, right);
		Tessellator.getInstance().draw();
		end();
	}

	/** Accent-coloured rounded rect: a gradient when "Accent gradient" is on. */
	public static void accentRect(float x, float y, float w, float h, float r) {
		if (Theme.gradient()) roundedGradientH(x, y, w, h, r, Theme.gradientStart(), Theme.gradientEnd());
		else roundedRect(x, y, w, h, r, Theme.accent());
	}

	private static void gvert(WorldRenderer b, float vx, float vy, float x0, float w, int left, int right) {
		vert(b, vx, vy, lerpColor(left, right, clamp01((vx - x0) / w)));
	}

	private static void gquad(WorldRenderer b, float x1, float y1, float x2, float y2, float x0, float w, int l, int r) {
		gvert(b, x2, y1, x0, w, l, r);
		gvert(b, x1, y1, x0, w, l, r);
		gvert(b, x1, y2, x0, w, l, r);
		gvert(b, x2, y2, x0, w, l, r);
	}

	private static void gcorner(WorldRenderer b, float cx, float cy, float rad, int startDeg, float x0, float w, int l, int r) {
		int seg = rad < 2.5F ? 2 : rad < 5 ? 4 : 6;
		for (int i = 0; i < seg; i++) {
			double a1 = Math.toRadians(startDeg + 90.0D * i / seg);
			double a2 = Math.toRadians(startDeg + 90.0D * (i + 1) / seg);
			float x1 = cx + (float) Math.cos(a1) * rad, y1 = cy + (float) Math.sin(a1) * rad;
			float x2 = cx + (float) Math.cos(a2) * rad, y2 = cy + (float) Math.sin(a2) * rad;
			gvert(b, cx, cy, x0, w, l, r);
			gvert(b, x1, y1, x0, w, l, r);
			gvert(b, x2, y2, x0, w, l, r);
			gvert(b, cx, cy, x0, w, l, r);
		}
	}

	/** Rounded outline made of an outer rounded rect minus an inner one. */
	public static void roundedOutline(float x, float y, float w, float h, float r, float thickness, int color, int inner) {
		roundedRect(x, y, w, h, r, color);
		roundedRect(x + thickness, y + thickness, w - thickness * 2, h - thickness * 2, Math.max(0, r - thickness), inner);
	}

	public static void circle(float cx, float cy, float radius, int color) {
		roundedRect(cx - radius, cy - radius, radius * 2, radius * 2, radius, color);
	}

	/** Any four-cornered shape, corners given in drawing order. */
	public static void quad(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int color) {
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		vert(b, x1, y1, color);
		vert(b, x2, y2, color);
		vert(b, x3, y3, color);
		vert(b, x4, y4, color);
		Tessellator.getInstance().draw();
		end();
	}

	public static void triangle(float x1, float y1, float x2, float y2, float x3, float y3, int color) {
		quad(x1, y1, x2, y2, x3, y3, x3, y3, color);
	}

	/** Straight line with thickness, drawn as a rotated quad. */
	public static void line(float x1, float y1, float x2, float y2, float thickness, int color) {
		float dx = x2 - x1, dy = y2 - y1;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len == 0) return;
		float nx = -dy / len * thickness / 2, ny = dx / len * thickness / 2;
		quad(x1 + nx, y1 + ny, x1 - nx, y1 - ny, x2 - nx, y2 - ny, x2 + nx, y2 + ny, color);
	}

	/** Soft drop shadow: a few expanding translucent rounded rects. */
	public static void shadow(float x, float y, float w, float h, float r, int strength) {
		for (int i = 1; i <= 2; i++) {
			roundedRect(x - i * 2.5F, y - i * 2.5F + 1, w + i * 5, h + i * 5, r + i * 2.5F, (strength / (i + 1)) << 24);
		}
	}

	/** Many small squares in a single draw call (particles, sparkles). */
	public static void dots(float[] xs, float[] ys, float[] sizes, int[] colors, int count) {
		begin();
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (int i = 0; i < count; i++) {
			float s = sizes[i];
			quad(b, xs[i] - s, ys[i] - s, xs[i] + s, ys[i] + s, colors[i]);
		}
		Tessellator.getInstance().draw();
		end();
	}

	// ---- text -------------------------------------------------------------

	public static FontRenderer font() {
		return Minecraft.getMinecraft().fontRendererObj;
	}

	/** True when UI text should use the anti-aliased Inter font (ClickGUI > Smooth font). */
	public static boolean smooth() {
		borealis.client.module.render.ClickGUI gui = borealis.client.module.render.ClickGUI.INSTANCE;
		return (gui == null || gui.smoothFont.getValBoolean()) && SmoothFont.available();
	}

	public static void text(String s, float x, float y, int color) {
		if (smooth()) {
			SmoothFont.draw(s, x, y, color, SmoothFont.DEFAULT_SIZE, false);
			return;
		}
		GlStateManager.enableTexture2D();
		font().drawString(s, x, y, color, false);
	}

	public static void textShadow(String s, float x, float y, int color) {
		if (smooth()) {
			SmoothFont.draw(s, x, y, color, SmoothFont.DEFAULT_SIZE, true);
			return;
		}
		GlStateManager.enableTexture2D();
		font().drawString(s, x, y, color, true);
	}

	/** Text drawn at a fraction of normal size (e.g. 0.75 for captions). */
	public static void textScaled(String s, float x, float y, float scale, int color) {
		if (smooth()) {
			SmoothFont.draw(s, x, y, color, SmoothFont.DEFAULT_SIZE * scale, false);
			return;
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		text(s, 0, 0, color);
		GlStateManager.popMatrix();
	}

	/** Large text (titles) at {@code scale} times normal size, with a soft shadow. */
	public static void textBig(String s, float x, float y, float scale, int color) {
		if (smooth()) {
			SmoothFont.draw(s, x, y, color, SmoothFont.DEFAULT_SIZE * scale, true);
			return;
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		textShadow(s, 0, 0, color);
		GlStateManager.popMatrix();
	}

	public static int width(String s) {
		if (smooth()) return (int) Math.ceil(SmoothFont.width(s, SmoothFont.DEFAULT_SIZE));
		return font().getStringWidth(s);
	}

	/** Width with fractional precision (smooth font) for tight layouts. */
	public static float widthF(String s) {
		if (smooth()) return SmoothFont.width(s, SmoothFont.DEFAULT_SIZE);
		return font().getStringWidth(s);
	}

	/** Cuts a string to fit a width, adding "..." when shortened. */
	public static String trim(String s, float maxWidth, float scale) {
		if (width(s) * scale <= maxWidth) return s;
		String dots = "...";
		while (s.length() > 0 && (width(s) + width(dots)) * scale > maxWidth) {
			s = s.substring(0, s.length() - 1);
		}
		return s + dots;
	}

	// ---- internals --------------------------------------------------------

	private static void begin() {
		GlStateManager.disableCull(); // icons/arcs use either winding
		GlStateManager.enableBlend();
		GlStateManager.disableTexture2D();
		GlStateManager.disableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private static void end() {
		GlStateManager.enableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.enableAlpha();
		GlStateManager.disableBlend();
	}

	private static void vert(WorldRenderer b, float x, float y, int c) {
		b.pos(x, y, 0.0D).color((c >> 16) & 255, (c >> 8) & 255, c & 255, (c >>> 24) & 255).endVertex();
	}

	private static void quad(WorldRenderer b, float x1, float y1, float x2, float y2, int c) {
		vert(b, x2, y1, c);
		vert(b, x1, y1, c);
		vert(b, x1, y2, c);
		vert(b, x2, y2, c);
	}

	/** Quarter circle starting at {@code startDeg}, as degenerate quads. */
	private static void corner(WorldRenderer b, float cx, float cy, float r, int startDeg, int c) {
		// fewer segments for small corners: they are only a few pixels across anyway
		int seg = r < 2.5F ? 2 : r < 5 ? 4 : 6;
		for (int i = 0; i < seg; i++) {
			double a1 = Math.toRadians(startDeg + 90.0D * i / seg);
			double a2 = Math.toRadians(startDeg + 90.0D * (i + 1) / seg);
			float x1 = cx + (float) Math.cos(a1) * r, y1 = cy + (float) Math.sin(a1) * r;
			float x2 = cx + (float) Math.cos(a2) * r, y2 = cy + (float) Math.sin(a2) * r;
			vert(b, cx, cy, c);
			vert(b, x1, y1, c);
			vert(b, x2, y2, c);
			vert(b, cx, cy, c);
		}
	}
}
