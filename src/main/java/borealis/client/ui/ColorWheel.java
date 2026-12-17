package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * A hue / saturation colour wheel with a brightness bar, used to pick the
 * client's accent colours. Hue goes around the wheel, saturation grows from
 * white in the middle to full colour at the rim.
 */
public final class ColorWheel {

	private static final int SEGMENTS = 72, RINGS = 6;

	private ColorWheel() {
	}

	/** The wheel at brightness {@code v} (0..1). */
	public static void draw(float cx, float cy, float r, float v) {
		Render2D.circle(cx, cy, r + 1.2F, 0x50FFFFFF); // thin rim so the wheel stands out on the dark panel
		begin();
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (int ring = 0; ring < RINGS; ring++) {
			float s0 = ring / (float) RINGS, s1 = (ring + 1) / (float) RINGS;
			for (int i = 0; i < SEGMENTS; i++) {
				float h0 = i / (float) SEGMENTS, h1 = (i + 1) / (float) SEGMENTS;
				vert(b, cx, cy, r, h0, s0, v);
				vert(b, cx, cy, r, h1, s0, v);
				vert(b, cx, cy, r, h1, s1, v);
				vert(b, cx, cy, r, h0, s1, v);
			}
		}
		tess.draw();
		end();
	}

	/** Where the marker for hue {@code h} / saturation {@code s} goes. */
	public static float markerX(float cx, float r, float h, float s) {
		return cx + (float) Math.cos(h * Math.PI * 2) * s * r;
	}

	public static float markerY(float cy, float r, float h, float s) {
		return cy + (float) Math.sin(h * Math.PI * 2) * s * r;
	}

	/** Hue and saturation (0..1 each) at a point, clamped to the wheel. */
	public static float[] pick(float cx, float cy, float r, float mx, float my) {
		float dx = mx - cx, dy = my - cy;
		float s = Math.min(1, (float) Math.sqrt(dx * dx + dy * dy) / r);
		float h = (float) (Math.atan2(dy, dx) / (Math.PI * 2));
		if (h < 0) h += 1;
		return new float[] { h, s };
	}

	public static int hsv(float h, float s, float v) {
		h = (h % 1 + 1) % 1;
		int i = (int) (h * 6);
		float f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		float r, g, b;
		switch (i % 6) {
		case 0: r = v; g = t; b = p; break;
		case 1: r = q; g = v; b = p; break;
		case 2: r = p; g = v; b = t; break;
		case 3: r = p; g = q; b = v; break;
		case 4: r = t; g = p; b = v; break;
		default: r = v; g = p; b = q; break;
		}
		return 0xFF000000 | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	/** {h, s, v} of an RGB colour. */
	public static float[] toHsv(int c) {
		float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		float h = 0;
		if (d > 0) {
			if (max == r) h = ((g - b) / d) / 6;
			else if (max == g) h = ((b - r) / d + 2) / 6;
			else h = ((r - g) / d + 4) / 6;
			if (h < 0) h += 1;
		}
		return new float[] { h, max == 0 ? 0 : d / max, max };
	}

	private static void vert(WorldRenderer b, float cx, float cy, float r, float h, float s, float v) {
		int c = hsv(h, s, v);
		b.pos(markerX(cx, r, h, s), markerY(cy, r, h, s), 0).color((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)
				.endVertex();
	}

	private static void begin() {
		GlStateManager.disableCull();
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
}
