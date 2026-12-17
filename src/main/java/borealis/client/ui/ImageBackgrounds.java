package borealis.client.ui;

import java.util.Random;

import borealis.client.module.render.ClickGUI;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * Picture menu backgrounds (made with Higgsfield) brought to life: a slow
 * zoom and drift over the picture, a light layer of particles that fits each
 * scene (stars, bubbles, dust, rain, embers, fireflies) and a soft vignette
 * so menu text stays readable. Each background has a matching accent theme.
 */
public final class ImageBackgrounds {

	/** Names as shown in Client settings > Menu background. */
	public static final String[] NAMES = { "Nebula", "Ocean", "Sunset", "Neon city", "Lava", "Forest", "Aurora peaks", "Cherry grove",
			"Galaxy", "Crystal cave" };
	private static final String[] FILES = { "nebula", "ocean", "sunset", "neon", "lava", "forest", "peaks", "cherry", "galaxy", "crystal" };

	/** Accent and second gradient colour for each picture. */
	private static final int[][] THEMES = {
			{ 0xB46CFF, 0xFF5FC8 }, // nebula: violet -> pink
			{ 0x2FD8F0, 0x3B6BFF }, // ocean: cyan -> blue
			{ 0xFF9A3C, 0xFF5E8A }, // sunset: orange -> pink
			{ 0xFF3FA4, 0x22E3FF }, // neon city: hot pink -> cyan
			{ 0xFF4A1C, 0xFFB020 }, // lava: red-orange -> amber
			{ 0x3DDC84, 0x7FFFD4 }, // forest: green -> mint
			{ 0x34E89E, 0xA66CFF }, // aurora peaks: green -> violet
			{ 0xFF8FC7, 0xFFD3A5 }, // cherry grove: pink -> peach
			{ 0x2FE6D6, 0xE04DFF }, // galaxy: teal -> magenta
			{ 0x5AA8FF, 0xB57BFF }, // crystal cave: blue -> violet
	};

	private static final ResourceLocation[] TEX = new ResourceLocation[FILES.length];
	static {
		for (int i = 0; i < FILES.length; i++) TEX[i] = new ResourceLocation("textures/borealis/bg/" + FILES[i] + ".png");
	}

	private static final int N = 90;
	private static final float[] px = new float[N], py = new float[N], ps = new float[N], pp = new float[N], pv = new float[N];

	static {
		Random r = new Random(9137L);
		for (int i = 0; i < N; i++) {
			px[i] = r.nextFloat();
			py[i] = r.nextFloat();
			ps[i] = r.nextFloat();
			pp[i] = r.nextFloat() * 6.2832F;
			pv[i] = 0.5F + r.nextFloat();
		}
	}

	private ImageBackgrounds() {
	}

	/** Index of a picture background name, or -1. */
	public static int indexOf(String name) {
		for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
		return -1;
	}

	/** Sets the accent colours to the ones made for picture {@code i}. */
	public static void applyTheme(ClickGUI g, int i) {
		if (i < 0) return;
		int a = THEMES[i][0], b = THEMES[i][1];
		g.accent.setValString("Custom");
		g.customRed.setValDouble((a >> 16) & 255);
		g.customGreen.setValDouble((a >> 8) & 255);
		g.customBlue.setValDouble(a & 255);
		g.accentGradient.setValBoolean(true);
		g.gradientColour.setValString("Custom");
		g.gradRed.setValDouble((b >> 16) & 255);
		g.gradGreen.setValDouble((b >> 8) & 255);
		g.gradBlue.setValDouble(b & 255);
	}

	public static void render(int width, int height, int i) {
		double t = (borealis.client.util.Clock.ms() % 3600000.0) / 1000.0;
		Render2D.rect(0, 0, width, height, 0xFF05060A); // shows while the picture loads
		drawPicture(width, height, i, t);
		particles(width, height, i, t);
		// vignette: darker at the top and bottom so titles and buttons read well
		Render2D.gradient(0, 0, width, height * 0.35F, 0x88000000, 0x00000000);
		Render2D.gradient(0, height * 0.6F, width, height * 0.4F + 1, 0x00000000, 0xAA000000);
		Render2D.rect(0, 0, width, height, 0x22000000);
	}

	/** The picture, covering the screen, slowly zooming and drifting. */
	private static void drawPicture(int width, int height, int i, double t) {
		Minecraft mc = Minecraft.getMinecraft();
		mc.getTextureManager().bindTexture(TEX[i]);
		ITextureObject tex = mc.getTextureManager().getTexture(TEX[i]);
		if (tex != null) tex.setBlurMipmap(true, false); // smooth when scaled up
		// the 1024x512 texture holds a 16:9 picture: crop it to the screen's shape
		float imgAspect = 16F / 9F, scr = width / (float) Math.max(1, height);
		float uw = 1, vh = 1;
		if (scr > imgAspect) vh = imgAspect / scr;
		else uw = scr / imgAspect;
		float zoom = 1.06F + 0.04F * (float) Math.sin(t * 0.045);
		uw /= zoom;
		vh /= zoom;
		float cu = 0.5F + (1 - uw) * 0.45F * (float) Math.sin(t * 0.031);
		float cv = 0.5F + (1 - vh) * 0.45F * (float) Math.cos(t * 0.027);
		float u0 = cu - uw / 2, v0 = cv - vh / 2;

		GlStateManager.enableTexture2D();
		GlStateManager.disableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.color(1, 1, 1, 1);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		b.pos(0, height, 0).tex(u0, v0 + vh).endVertex();
		b.pos(width, height, 0).tex(u0 + uw, v0 + vh).endVertex();
		b.pos(width, 0, 0).tex(u0 + uw, v0).endVertex();
		b.pos(0, 0, 0).tex(u0, v0).endVertex();
		tess.draw();
		GlStateManager.enableAlpha();
	}

	/** Additive glowing particles that fit the scene. */
	private static void particles(int w, int h, int i, double t) {
		GlStateManager.disableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.disableCull();
		GlStateManager.blendFunc(770, 1);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		float u = Math.max(w, h) / 480F; // particle size follows the screen size
		for (int k = 0; k < N; k++) {
			float x, y, s, a;
			int c;
			switch (i) {
			case 0: { // nebula: twinkling stars
				x = px[k] * w;
				y = py[k] * h;
				a = 0.25F + 0.75F * (float) Math.pow(Math.abs(Math.sin(t * 0.9 * pv[k] + pp[k])), 3);
				s = (0.5F + ps[k] * 0.9F) * u;
				c = ps[k] > 0.8F ? 0xFFC9A6 : 0xE6E0FF;
				glow(b, x, y, s, c, a);
				break;
			}
			case 1: { // ocean: bubbles / plankton drifting up
				float f = frac(py[k] - (float) (t * 0.018 * pv[k]));
				x = px[k] * w + (float) Math.sin(t * 0.7 + pp[k]) * 6 * u;
				y = f * h;
				a = 0.55F * edge(f);
				s = (0.5F + ps[k] * 1.1F) * u;
				glow(b, x, y, s, 0x7FF4FF, a);
				break;
			}
			case 2: { // sunset: warm dust motes drifting sideways
				float f = frac(px[k] + (float) (t * 0.006 * pv[k]));
				x = f * w;
				y = (0.25F + py[k] * 0.75F) * h + (float) Math.sin(t * 0.4 + pp[k]) * 10 * u;
				a = 0.35F * edge(f) * (0.6F + 0.4F * (float) Math.sin(t * 1.3 + pp[k]));
				s = (0.4F + ps[k] * 0.8F) * u;
				glow(b, x, y, s, 0xFFC27A, a);
				break;
			}
			case 3: { // neon city: rain streaks
				float f = frac(py[k] + (float) (t * 0.55 * pv[k]));
				x = frac(px[k] - f * 0.06F) * w;
				y = f * h;
				float len = (10 + ps[k] * 14) * u;
				c = k % 5 == 0 ? 0xFF7AC8 : 0x9FEFFF;
				streak(b, x, y, x - len * 0.18F, y - len, 0.35F * u, c, 0.22F + ps[k] * 0.2F);
				break;
			}
			case 4: { // lava: embers rising and flickering out
				float f = frac(py[k] - (float) (t * 0.05 * pv[k]));
				x = px[k] * w + (float) Math.sin(t * 1.1 + pp[k]) * 10 * u * (1 - f);
				y = (0.15F + f * 0.85F) * h;
				a = f * (0.6F + 0.4F * (float) Math.sin(t * 7 + pp[k] * 3));
				s = (0.4F + ps[k] * 0.8F) * u * (0.5F + f * 0.5F);
				glow(b, x, y, s, ps[k] > 0.6F ? 0xFFB347 : 0xFF5A1F, Math.max(0, a));
				break;
			}
			case 6: { // aurora peaks: gentle snowfall
				float f = frac(py[k] + (float) (t * 0.03 * pv[k]));
				x = frac(px[k] + (float) Math.sin(t * 0.5 * pv[k] + pp[k]) * 0.01F) * w;
				y = f * h;
				a = 0.7F * edge(f);
				s = (0.35F + ps[k] * 0.75F) * u;
				glow(b, x, y, s, 0xF2F8FF, a);
				break;
			}
			case 7: { // cherry grove: petals drifting down and sideways
				float f = frac(py[k] + (float) (t * 0.04 * pv[k]));
				x = frac(px[k] + f * 0.25F + (float) Math.sin(t * 0.9 * pv[k] + pp[k]) * 0.015F) * w;
				y = f * h;
				a = 0.75F * edge(f);
				s = (0.5F + ps[k] * 0.7F) * u;
				petal(b, x, y, s * 2.2F, (float) (t * 1.5 * pv[k] + pp[k]), ps[k] > 0.5F ? 0xFFB7D5 : 0xFFD9E8, a);
				break;
			}
			case 8: { // galaxy: twinkling stars, and now and then a shooting star
				x = px[k] * w;
				y = py[k] * h;
				a = 0.2F + 0.8F * (float) Math.pow(Math.abs(Math.sin(t * 0.7 * pv[k] + pp[k])), 4);
				s = (0.4F + ps[k] * 0.8F) * u;
				glow(b, x, y, s, ps[k] > 0.7F ? 0xB8FFF6 : 0xF4E6FF, a);
				if (k < 3) { // three shooting stars on long, different cycles
					double cyc = 7.0 + k * 3.3;
					float f = (float) ((t + k * 2.1) % cyc / cyc) * 6; // only visible in the first sixth
					if (f < 1) {
						float sx = (0.15F + px[k] * 0.7F) * w + f * w * 0.35F, sy = (0.05F + py[k] * 0.3F) * h + f * h * 0.22F;
						streak(b, sx, sy, sx - 60 * u, sy - 38 * u, 0.6F * u, 0xFFFFFF, 0.8F * (1 - f));
					}
				}
				break;
			}
			case 9: { // crystal cave: sparkles flaring on and off
				x = px[k] * w;
				y = (0.2F + py[k] * 0.8F) * h;
				float flare = (float) Math.pow(Math.max(0, Math.sin(t * 1.2 * pv[k] + pp[k] * 3)), 6);
				a = flare;
				s = (0.5F + ps[k] * 0.9F) * u;
				int c2 = ps[k] > 0.5F ? 0x8FD3FF : 0xD2A8FF;
				glow(b, x, y, s, c2, a);
				if (flare > 0.3F) {
					streak(b, x - s * 4, y, x + s * 4, y, 0.25F * u, c2, a * 0.6F);
					streak(b, x, y - s * 4, x, y + s * 4, 0.25F * u, c2, a * 0.6F);
				}
				break;
			}
			default: { // forest: fireflies wandering and pulsing
				x = (px[k] + 0.03F * (float) Math.sin(t * 0.21 * pv[k] + pp[k])) * w;
				y = (0.35F + py[k] * 0.65F) * h + (float) Math.sin(t * 0.33 * pv[k] + pp[k] * 2) * 14 * u;
				float pulse = (float) Math.sin(t * 1.6 * pv[k] + pp[k]);
				a = Math.max(0, pulse) * 0.9F;
				s = (0.5F + ps[k] * 0.7F) * u;
				glow(b, x, y, s, 0xD8FF6A, a);
				break;
			}
			}
		}
		tess.draw();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.enableCull();
		GlStateManager.enableAlpha();
		GlStateManager.enableTexture2D();
	}

	private static float frac(float v) {
		return v - (float) Math.floor(v);
	}

	/** Fades a particle in and out near the ends of its path. */
	private static float edge(float f) {
		return Math.min(1, Math.min(f, 1 - f) * 6);
	}

	private static final float[] RX = new float[9], RY = new float[9];
	static {
		for (int j = 0; j <= 8; j++) {
			RX[j] = (float) Math.cos(j * Math.PI / 4);
			RY[j] = (float) Math.sin(j * Math.PI / 4);
		}
	}

	/** A soft round dot: a wide faint halo plus a small bright core, both fading to the edge. */
	private static void glow(WorldRenderer b, float x, float y, float s, int rgb, float a) {
		if (a <= 0.01F) return;
		radial(b, x, y, s * 3.2F, rgb, a * 0.3F);
		radial(b, x, y, s, rgb, a);
	}

	private static void radial(WorldRenderer b, float x, float y, float rad, int rgb, float a) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255, al = Math.min(255, (int) (a * 255));
		for (int j = 0; j < 8; j++) { // each slice is a quad with two corners at the centre
			b.pos(x, y, 0).color(r, g, bl, al).endVertex();
			b.pos(x + RX[j] * rad, y + RY[j] * rad, 0).color(r, g, bl, 0).endVertex();
			b.pos(x + RX[j + 1] * rad, y + RY[j + 1] * rad, 0).color(r, g, bl, 0).endVertex();
			b.pos(x, y, 0).color(r, g, bl, al).endVertex();
		}
	}

	/** A small rotated petal: two triangles making a soft diamond. */
	private static void petal(WorldRenderer b, float x, float y, float size, float angle, int rgb, float a) {
		if (a <= 0.01F) return;
		float cs = (float) Math.cos(angle), sn = (float) Math.sin(angle);
		float lx = cs * size, ly = sn * size, wx = -sn * size * 0.45F, wy = cs * size * 0.45F;
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255, al = (int) (a * 255);
		b.pos(x - lx, y - ly, 0).color(r, g, bl, al).endVertex();
		b.pos(x + wx, y + wy, 0).color(r, g, bl, al).endVertex();
		b.pos(x + lx, y + ly, 0).color(r, g, bl, al).endVertex();
		b.pos(x - wx, y - wy, 0).color(r, g, bl, al).endVertex();
	}

	private static void streak(WorldRenderer b, float x1, float y1, float x2, float y2, float th, int rgb, float a) {
		float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len == 0) return;
		float nx = -dy / len * th, ny = dx / len * th;
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255, al = (int) (a * 255);
		b.pos(x1 + nx, y1 + ny, 0).color(r, g, bl, al).endVertex();
		b.pos(x1 - nx, y1 - ny, 0).color(r, g, bl, al).endVertex();
		b.pos(x2 - nx, y2 - ny, 0).color(r, g, bl, 0).endVertex();
		b.pos(x2 + nx, y2 + ny, 0).color(r, g, bl, 0).endVertex();
	}
}
