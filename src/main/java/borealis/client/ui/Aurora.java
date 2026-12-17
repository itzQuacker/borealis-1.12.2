package borealis.client.ui;

import java.util.Random;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Animated aurora borealis background: a night-sky gradient, twinkling
 * stars and a few flowing light curtains (bright at the lower edge, fading
 * upward) drawn with additive blending. Everything is generated in code and
 * costs only a handful of draw calls per frame.
 */
public final class Aurora {

	private static final int SKY_TOP = 0xFF02040A, SKY_MID = 0xFF061226, SKY_BOTTOM = 0xFF0B1F33;

	/** Curtain colours: green, teal, violet. */
	private static final int[] COLORS = { 0xFF3DFF9A, 0xFF2FD8E6, 0xFF9C6BFF };

	private static final int STARS = 140;
	private static final float[] sx = new float[STARS], sy = new float[STARS], ss = new float[STARS], sp = new float[STARS];
	private static final float[] dx = new float[STARS], dy = new float[STARS];
	private static final int[] dc = new int[STARS];

	static {
		Random r = new Random(4242L);
		for (int i = 0; i < STARS; i++) {
			sx[i] = r.nextFloat();
			sy[i] = (float) Math.pow(r.nextFloat(), 1.6) * 0.8F; // more stars high up
			ss[i] = 0.25F + r.nextFloat() * (r.nextFloat() < 0.1F ? 0.7F : 0.35F);
			sp[i] = r.nextFloat() * 6.28F;
		}
	}

	private Aurora() {
	}

	public static void render(int width, int height) {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		if (g == null || g.background.getValString().equals("Northern lights")) { // Client settings > Menu background
			NorthernLights.render(width, height);
			return;
		}
		g.checkBackground(); // the menu can be changed before the next tick
		int pic = ImageBackgrounds.indexOf(g.background.getValString());
		if (pic >= 0) {
			ImageBackgrounds.render(width, height, pic);
			return;
		}
		double t = (borealis.client.util.Clock.ms() % 3600000.0) / 1000.0;

		Render2D.gradient(0, 0, width, height * 0.55F, SKY_TOP, SKY_MID);
		Render2D.gradient(0, height * 0.55F, width, height * 0.45F + 1, SKY_MID, SKY_BOTTOM);

		// stars
		for (int i = 0; i < STARS; i++) {
			dx[i] = sx[i] * width;
			dy[i] = sy[i] * height;
			float tw = 0.45F + 0.55F * (float) Math.abs(Math.sin(t * 0.8 + sp[i]));
			dc[i] = Render2D.alpha(0xFFE8F0FF, 0.25F + 0.6F * tw);
		}
		Render2D.dots(dx, dy, ss, dc, STARS);

		// aurora curtains, additive so overlapping light adds up and glows
		GlStateManager.enableBlend();
		GlStateManager.disableTexture2D();
		GlStateManager.disableAlpha();
		GlStateManager.disableCull();
		GlStateManager.blendFunc(770, 1);
		curtain(width, height, t, 0, height * 0.42F, height * 0.30F, 0.0F, 1.0F);
		curtain(width, height, t, 1, height * 0.36F, height * 0.22F, 2.1F, 0.75F);
		curtain(width, height, t, 2, height * 0.30F, height * 0.18F, 4.3F, 0.55F);
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.enableCull();
		GlStateManager.enableAlpha();
		GlStateManager.enableTexture2D();

		// faint glow near the horizon
		Render2D.gradient(0, height * 0.7F, width, height * 0.3F + 1, 0x00000000, Render2D.alpha(COLORS[0], 0.06F));
	}

	/**
	 * One curtain: a strip of vertical quads across the screen. The lower edge
	 * follows layered sine waves; brightness and height ripple along it.
	 */
	private static void curtain(int width, int height, double t, int idx, float baseY, float maxH, float phase,
			float strength) {
		int color = COLORS[idx];
		float r = ((color >> 16) & 255) / 255.0F, g = ((color >> 8) & 255) / 255.0F, b = (color & 255) / 255.0F;
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer buf = tess.getBuffer();
		buf.begin(7, DefaultVertexFormats.POSITION_COLOR);
		float step = Math.max(2.0F, width / 160.0F);
		float prevX = 0, prevY = 0, prevTop = 0, prevA = 0;
		for (float x = 0; x <= width + step; x += step) {
			double u = x / (double) width;
			float y = baseY + (float) (Math.sin(u * 5.3 + t * 0.21 + phase) * height * 0.06
					+ Math.sin(u * 11.7 - t * 0.33 + phase * 1.7) * height * 0.025
					+ Math.sin(u * 23.0 + t * 0.6 + phase) * height * 0.008);
			float h = maxH * (0.55F + 0.45F * (float) Math.sin(u * 7.1 - t * 0.17 + phase * 0.6));
			float a = strength * (0.35F + 0.65F * (float) Math.pow(Math.abs(Math.sin(u * 3.4 + t * 0.12 + phase)), 1.5));
			a *= edgeFade(u);
			if (x > 0) {
				// bright band at the bottom edge...
				buf.pos(prevX, prevY + 1.5F, 0).color(r, g, b, 0.0F).endVertex();
				buf.pos(x, y + 1.5F, 0).color(r, g, b, 0.0F).endVertex();
				buf.pos(x, y, 0).color(r, g, b, a * 0.55F).endVertex();
				buf.pos(prevX, prevY, 0).color(r, g, b, prevA * 0.55F).endVertex();
				// ...fading upward into the night
				buf.pos(prevX, prevY, 0).color(r, g, b, prevA * 0.55F).endVertex();
				buf.pos(x, y, 0).color(r, g, b, a * 0.55F).endVertex();
				buf.pos(x, y - h, 0).color(r * 0.6F, g * 0.6F, b, 0.0F).endVertex();
				buf.pos(prevX, prevTop, 0).color(r * 0.6F, g * 0.6F, b, 0.0F).endVertex();
			}
			prevX = x;
			prevY = y;
			prevTop = y - h;
			prevA = a;
		}
		tess.draw();
	}

	/** Softly fade the curtains out near the left and right screen edges. */
	private static float edgeFade(double u) {
		double e = Math.min(u, 1 - u) / 0.12;
		return (float) Math.max(0, Math.min(1, e));
	}
}
