package borealis.client.ui;

import java.util.Random;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * "Northern lights" menu background, drawn in game from the aurora page:
 * a night-sky gradient, a breathing green glow, four bands of vertical light
 * rays that sway and stretch (added on top of each other like the page's
 * screen blending), a pine-tree horizon, twinkling stars with soft halos and
 * the odd shooting star.
 */
public final class NorthernLights {

	// ---- the four light bands: top, height (fractions of the screen), opacity, ray spacing and colour stops
	private static final float[][] BAND = { // top, height, opacity, period (of 130% width)
			{ 0.06F, 0.58F, 0.85F, 0.075F }, { 0.12F, 0.52F, 0.60F, 0.08F }, { 0.04F, 0.46F, 0.55F, 0.085F },
			{ 0.18F, 0.40F, 0.45F, 0.05F } };
	/** Colour stops per band across one ray: position (0..1 of the period), r, g, b, alpha. */
	private static final float[][][] STOPS = {
			{ { 0, 90, 255, 170, 0 }, { 0.2933F, 90, 255, 170, 0.62F }, { 0.5333F, 120, 255, 200, 0.25F }, { 1, 90, 255, 170, 0 } },
			{ { 0, 60, 200, 255, 0 }, { 0.375F, 80, 220, 255, 0.5F }, { 1, 60, 200, 255, 0 } },
			{ { 0, 190, 120, 255, 0 }, { 0.3059F, 200, 130, 255, 0.55F }, { 0.5294F, 255, 130, 220, 0.22F }, { 1, 190, 120, 255, 0 } },
			{ { 0, 140, 255, 160, 0 }, { 0.36F, 160, 255, 170, 0.5F }, { 1, 140, 255, 160, 0 } } };
	/** Keyframes per band: seconds per pass, then rows of { at, translateX (fraction), skew (deg), scaleY, opacity (-1 = band's own) }. */
	private static final float[] DURATION = { 17, 23, 29, 20 };
	private static final float[][][] KEYS = {
			{ { 0, -0.05F, -10, 0.85F, -1 }, { 0.5F, 0.02F, 4, 1.2F, -1 }, { 1, 0.06F, 12, 0.95F, -1 } },
			{ { 0, 0.06F, 9, 1.15F, -1 }, { 1, -0.06F, -8, 0.85F, -1 } },
			{ { 0, -0.03F, 6, 0.9F, 0.3F }, { 0.5F, 0.01F, 0, 1.075F, 0.7F }, { 1, 0.05F, -6, 1.25F, 0.5F } },
			{ { 0, 0.04F, -6, 1, -1 }, { 1, -0.05F, 8, 1.2F, -1 } } };
	/** The page fades each band in from the bottom and out toward the top. */
	private static final float[] MASK_AT = { 0, 0.16F, 0.48F, 1 }, MASK_A = { 0, 0.9F, 0.55F, 0 };

	// ---- the tree line (two layers of pines, from the page's SVG; 1200 x 200 units)
	private static final String[] TREES = {
		"-20 200 -20 170 -20 170 -8 111 4 170 4 170 16 110 27 170 24 170 36 128 48 170 45 170 54 88 62 170 59 170 73 134 87 170 84 170 100 137 115 170 115 170 128 97 140 170 134 170 146 139 158 170 151 170 161 128 170 170 165 170 176 110 187 170 186 170 199 106 212 170 208 170 219 97 231 170 226 170 241 75 257 170 255 170 266 94 276 170 271 170 280 121 288 170 287 170 301 114 315 170 310 170 325 78 339 170 330 170 345 126 360 170 355 170 366 76 377 170 371 170 385 99 399 170 393 170 403 134 414 170 413 170 422 91 431 170 427 170 435 133 443 170 442 170 455 128 467 170 463 170 476 128 490 170 483 170 491 98 500 170 497 170 507 126 517 170 517 170 527 88 537 170 536 170 547 126 558 170 557 170 566 98 574 170 574 170 584 126 594 170 593 170 603 119 613 170 607 170 620 134 632 170 626 170 637 101 648 170 644 170 656 78 667 170 664 170 674 84 683 170 678 170 692 81 706 170 700 170 714 128 727 170 727 170 742 127 757 170 756 170 767 101 778 170 772 170 788 137 803 170 796 170 806 94 816 170 814 170 825 101 835 170 830 170 838 93 846 170 842 170 857 104 871 170 868 170 883 122 898 170 891 170 901 139 911 170 907 170 916 136 926 170 922 170 931 103 940 170 936 170 952 82 967 170 964 170 977 95 989 170 983 170 990 138 998 170 998 170 1013 94 1029 170 1020 170 1031 99 1043 170 1041 170 1056 119 1072 170 1063 170 1077 105 1090 170 1090 170 1103 92 1116 170 1115 170 1125 81 1136 170 1134 170 1148 81 1163 170 1158 170 1172 89 1187 170 1183 170 1194 99 1205 170 1202 170 1210 100 1219 170 1217 170 1232 75 1246 170 1240 200",
		"-20 200 -20 185 -20 185 -9 143 3 185 0 185 12 140 24 185 18 185 24 126 31 185 30 185 38 138 46 185 44 185 55 138 66 185 65 185 72 148 79 185 76 185 84 129 92 185 88 185 99 119 110 185 106 185 115 120 123 185 122 185 131 151 141 185 139 185 152 119 164 185 160 185 168 134 177 185 173 185 185 138 197 185 196 185 209 128 221 185 216 185 225 152 235 185 231 185 240 150 249 185 247 185 256 138 265 185 264 185 274 116 283 185 278 185 290 159 302 185 295 185 306 128 316 185 312 185 319 124 325 185 322 185 329 140 335 185 335 185 342 149 350 185 345 185 355 132 364 185 362 185 374 131 386 185 386 185 394 129 402 185 399 185 406 152 413 185 410 185 418 128 426 185 423 185 434 144 445 185 442 185 453 132 465 185 461 185 473 124 486 185 479 185 490 118 502 185 496 185 507 140 517 185 517 185 527 143 537 185 537 185 550 124 562 185 558 185 566 131 574 185 573 185 584 123 594 185 593 185 605 150 618 185 618 185 628 116 638 185 637 185 649 146 662 185 661 185 668 144 675 185 673 185 684 135 696 185 692 185 704 159 716 185 710 185 717 124 725 185 722 185 729 125 737 185 733 185 745 137 756 185 755 185 768 129 780 185 777 185 784 117 791 185 788 185 796 136 805 185 803 185 813 131 823 185 822 185 831 135 840 185 836 185 849 122 862 185 856 185 869 122 882 185 878 185 886 134 894 185 892 185 902 137 913 185 907 185 917 116 927 185 923 185 933 124 944 185 940 185 947 129 954 185 953 185 965 141 978 185 978 185 987 148 997 185 992 185 1004 140 1016 185 1015 185 1024 139 1033 185 1029 185 1041 132 1054 185 1047 185 1054 125 1061 185 1058 185 1069 150 1080 185 1075 185 1086 144 1097 185 1091 185 1098 127 1106 185 1104 185 1111 149 1119 185 1117 185 1126 140 1135 185 1132 185 1140 136 1147 185 1144 185 1155 132 1165 185 1162 185 1173 122 1184 185 1183 185 1194 150 1206 185 1204 185 1213 119 1222 185 1218 185 1226 118 1234 185 1234 185 1242 120 1249 185 1240 200",
	};
	private static final int[] TREE_COLORS = { 0xFF041019, 0xFF02080F };
	private static final float[][] treeX = new float[2][], treeY = new float[2][];

	// ---- stars
	private static final int MAX_STARS = 220;
	private static final float[] stX = new float[MAX_STARS], stY = new float[MAX_STARS], stZ = new float[MAX_STARS],
			stR = new float[MAX_STARS], stP = new float[MAX_STARS], stS = new float[MAX_STARS], stA = new float[MAX_STARS];
	private static final int[] stK = new int[MAX_STARS];
	private static final int[] STAR_TINT = { 0xB8FFE0, 0xFFFFFF, 0xCFE0FF };
	private static int starCount = -1, starW, starH;
	private static long lastFrame;
	private static final Random rnd = new Random();
	// shooting star
	private static boolean shooting;
	private static float shX, shY, shVX, shVY, shLife;

	static {
		for (int i = 0; i < 2; i++) {
			String[] n = TREES[i].split(" ");
			treeX[i] = new float[n.length / 2];
			treeY[i] = new float[n.length / 2];
			for (int j = 0; j < n.length / 2; j++) {
				treeX[i][j] = Integer.parseInt(n[j * 2]);
				treeY[i][j] = Integer.parseInt(n[j * 2 + 1]);
			}
		}
	}

	private NorthernLights() {
	}

	public static void render(int width, int height) {
		long now = System.currentTimeMillis();
		float k = lastFrame == 0 ? 1 : Math.min(50, now - lastFrame) / 16.0F;
		lastFrame = now;
		double t = (now % 3600000L) / 1000.0;

		begin();
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();

		// sky
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		vgrad(b, 0, 0, width, height * 0.38F, 0xFF02060F, 0xFF061529);
		vgrad(b, 0, height * 0.38F, width, height * 0.32F, 0xFF061529, 0xFF0A2A3C);
		vgrad(b, 0, height * 0.70F, width, height * 0.30F + 1, 0xFF0A2A3C, 0xFF0A2630);
		tess.draw();

		GlStateManager.blendFunc(770, 1); // light adds up, like the page's screen blending
		glow(b, width, height, t);
		for (int i = 0; i < 4; i++) band(b, width, height, t, i);
		stars(b, width, height, now, k);
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

		// trees on top of the light
		for (int i = 0; i < 2; i++) {
			b.begin(7, DefaultVertexFormats.POSITION_COLOR);
			float top = height * 0.78F, h = height * 0.22F;
			float[] xs = treeX[i], ys = treeY[i];
			for (int j = 1; j < xs.length; j++) {
				float x1 = xs[j - 1] / 1200.0F * width, x2 = xs[j] / 1200.0F * width;
				float y1 = top + ys[j - 1] / 200.0F * h, y2 = top + ys[j] / 200.0F * h;
				vert(b, x1, y1, TREE_COLORS[i]);
				vert(b, x1, height, TREE_COLORS[i]);
				vert(b, x2, height, TREE_COLORS[i]);
				vert(b, x2, y2, TREE_COLORS[i]);
			}
			tess.draw();
		}
		end();
	}

	/** The soft green glow behind the bands: an ellipse that slowly breathes. */
	private static void glow(WorldRenderer b, int width, int height, double t) {
		float p = ease(pingPong(t, 12));
		float scale = 0.96F + 0.09F * p, op = 0.55F + 0.45F * p;
		float cx = width / 2.0F, cy = height * (0.06F + 0.35F);
		float rx = width * 1.2F * 0.6F * scale, ry = height * 0.7F * 0.5F * scale;
		int inner = argb(80, 255, 170, 0.20F * op), mid = argb(60, 200, 220, 0.08F * op), out = 0;
		Tessellator tess = Tessellator.getInstance();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		int seg = 48;
		for (int i = 0; i < seg; i++) {
			double a1 = i * Math.PI * 2 / seg, a2 = (i + 1) * Math.PI * 2 / seg;
			float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1), c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
			// centre -> 55%
			vert(b, cx, cy, inner);
			vert(b, cx, cy, inner);
			vert(b, cx + c2 * rx * 0.55F, cy + s2 * ry * 0.55F, mid);
			vert(b, cx + c1 * rx * 0.55F, cy + s1 * ry * 0.55F, mid);
			// 55% -> 75%
			vert(b, cx + c1 * rx * 0.55F, cy + s1 * ry * 0.55F, mid);
			vert(b, cx + c2 * rx * 0.55F, cy + s2 * ry * 0.55F, mid);
			vert(b, cx + c2 * rx * 0.75F, cy + s2 * ry * 0.75F, out);
			vert(b, cx + c1 * rx * 0.75F, cy + s1 * ry * 0.75F, out);
		}
		tess.draw();
	}

	/** One band of rays: repeating vertical stripes, faded top and bottom, swaying from its bottom edge. */
	private static void band(WorldRenderer b, int width, int height, double t, int i) {
		float[] bd = BAND[i];
		float[] kf = keyframe(KEYS[i], ease01(pingPong(t, DURATION[i])));
		float bandW = width * 1.3F, left = -width * 0.15F + kf[1] * bandW;
		float h = height * bd[1] * kf[3], bottom = height * (bd[0] + bd[1]);
		float skew = (float) Math.tan(Math.toRadians(kf[2]));
		// x0.6: the page blurs its rays by 7px, which softens and dims them
		float opacity = (kf[4] >= 0 ? kf[4] : bd[2]) * 0.6F;
		float period = bd[3] * bandW;
		float[][] stops = STOPS[i];
		Tessellator tess = Tessellator.getInstance();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (float px = 0; px < bandW; px += period) {
			for (int s = 1; s < stops.length; s++) {
				float xa = left + px + stops[s - 1][0] * period, xb = left + px + stops[s][0] * period;
				for (int m = 1; m < MASK_AT.length; m++) {
					float ya = MASK_AT[m - 1] * h, yb = MASK_AT[m] * h; // height above the bottom
					int ca0 = stopColor(stops[s - 1], opacity * MASK_A[m - 1]), cb0 = stopColor(stops[s], opacity * MASK_A[m - 1]);
					int ca1 = stopColor(stops[s - 1], opacity * MASK_A[m]), cb1 = stopColor(stops[s], opacity * MASK_A[m]);
					// skewX around the bottom: higher points lean sideways
					vert(b, xa - skew * ya, bottom - ya, ca0);
					vert(b, xb - skew * ya, bottom - ya, cb0);
					vert(b, xb - skew * yb, bottom - yb, cb1);
					vert(b, xa - skew * yb, bottom - yb, ca1);
				}
			}
		}
		tess.draw();
	}

	/** Twinkling stars with a soft halo, a cross on the brightest few, and now and then a shooting star. */
	private static void stars(WorldRenderer b, int width, int height, long now, float k) {
		float px = pixel(); // GUI units per screen pixel
		if (starCount < 0 || width != starW || height != starH) seedStars(width, height, px);
		Tessellator tess = Tessellator.getInstance();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (int i = 0; i < starCount; i++) {
			stX[i] += 0.012F * stZ[i] * k * px;
			if (stX[i] > width + 4) stX[i] = -4;
			double w = 0.5 + 0.5 * Math.sin(now / 900.0 * stS[i] + stP[i]);
			float tw = 0.4F + 0.6F * (float) (w * w), a = stA[i] * tw * 0.75F;
			float size = stR[i] * (stZ[i] > 0.82F ? 9 : 6) * px; // the page's glow sprite
			int tint = STAR_TINT[stK[i]];
			halo(b, stX[i], stY[i], size / 2, tint, a);
			if (stZ[i] > 0.9F) { // the brightest get a little cross
				float L = stR[i] * 4.5F * tw * px, th = 0.3F * px;
				int c = argb(255, 255, 255, a * 0.4F);
				rect(b, stX[i] - L, stY[i] - th, stX[i] + L, stY[i] + th, c);
				rect(b, stX[i] - th, stY[i] - L, stX[i] + th, stY[i] + L, c);
			}
		}
		if (!shooting && rnd.nextFloat() < 0.0025F * k) {
			double ang = 0.25 + rnd.nextDouble() * 0.35;
			shooting = true;
			shX = rnd.nextFloat() * width * 0.7F;
			shY = rnd.nextFloat() * height * 0.35F;
			shVX = (float) Math.cos(ang) * 13 * px;
			shVY = (float) Math.sin(ang) * 13 * px;
			shLife = 1;
		}
		if (shooting) {
			shX += shVX * k;
			shY += shVY * k;
			shLife -= 0.02F * k;
			if (shLife <= 0 || shX > width + 50) {
				shooting = false;
			} else {
				float tx = shX - shVX * 9, ty = shY - shVY * 9;
				float len = (float) Math.sqrt((shX - tx) * (shX - tx) + (shY - ty) * (shY - ty));
				float nx = -(shY - ty) / len * 0.9F * px, ny = (shX - tx) / len * 0.9F * px;
				vert(b, shX + nx, shY + ny, argb(255, 255, 255, shLife));
				vert(b, tx + nx, ty + ny, 0);
				vert(b, tx - nx, ty - ny, 0);
				vert(b, shX - nx, shY - ny, argb(255, 255, 255, shLife));
				halo(b, shX, shY, 9 * px, 0xFFFFFF, shLife);
			}
		}
		tess.draw();
	}

	private static void seedStars(int width, int height, float px) {
		starW = width;
		starH = height;
		float W = width / px, H = height / px; // in screen pixels, like the page
		starCount = Math.max(60, Math.min(MAX_STARS, Math.round(W * H / 6500)));
		Random r = new Random(1234L);
		for (int i = 0; i < starCount; i++) {
			float z = (float) Math.pow(r.nextFloat(), 0.8), t = r.nextFloat();
			stX[i] = r.nextFloat() * width;
			stY[i] = r.nextFloat() * height * 0.8F;
			stZ[i] = z;
			stR[i] = 0.35F + z * z * 1.6F;
			stP[i] = r.nextFloat() * 6.28F;
			stS[i] = 0.4F + r.nextFloat() * 1.2F;
			stA[i] = 0.3F + z * 0.65F;
			stK[i] = t < 0.62F ? 0 : t < 0.85F ? 1 : 2;
		}
	}

	/** The page's star sprite: white core, tinted glow fading out. */
	private static void halo(WorldRenderer b, float x, float y, float r, int tint, float a) {
		int tr = (tint >> 16) & 255, tg = (tint >> 8) & 255, tb = tint & 255;
		float[] rad = { 0, 0.12F, 0.32F, 0.6F, 1 };
		int[] col = { argb(255, 255, 255, a), argb(tr, tg, tb, a), argb(tr, tg, tb, a * 0.45F), argb(tr, tg, tb, a * 0.12F), 0 };
		int seg = 8;
		for (int ring = 1; ring < rad.length; ring++) {
			float r0 = rad[ring - 1] * r, r1 = rad[ring] * r;
			for (int i = 0; i < seg; i++) {
				double a1 = i * Math.PI * 2 / seg, a2 = (i + 1) * Math.PI * 2 / seg;
				float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1), c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
				vert(b, x + c1 * r0, y + s1 * r0, col[ring - 1]);
				vert(b, x + c2 * r0, y + s2 * r0, col[ring - 1]);
				vert(b, x + c2 * r1, y + s2 * r1, col[ring]);
				vert(b, x + c1 * r1, y + s1 * r1, col[ring]);
			}
		}
	}

	// ---- animation helpers (CSS "ease-in-out", "alternate")

	/** 0 -> 1 -> 0 over two passes of {@code seconds}. */
	private static float pingPong(double t, float seconds) {
		double p = (t / seconds) % 2.0;
		return (float) (p <= 1 ? p : 2 - p);
	}

	/** Ease-in-out for a whole pass (the glow has only two keyframes). */
	private static float ease(float p) {
		return p * p * (3 - 2 * p);
	}

	private static float ease01(float p) {
		return p;
	}

	/** Values between keyframes, eased per segment like CSS. */
	private static float[] keyframe(float[][] keys, float p) {
		for (int i = 1; i < keys.length; i++) {
			if (p <= keys[i][0] || i == keys.length - 1) {
				float[] a = keys[i - 1], c = keys[i];
				float u = ease(Math.max(0, Math.min(1, (p - a[0]) / (c[0] - a[0]))));
				float[] o = new float[5];
				for (int j = 1; j < 5; j++) o[j] = a[j] + (c[j] - a[j]) * u;
				if (a[4] < 0) o[4] = -1;
				return o;
			}
		}
		return keys[0];
	}

	private static float pixel() {
		Minecraft mc = Minecraft.getMinecraft();
		return mc.scaledResolution == null ? 0.5F : 1.0F / mc.scaledResolution.getScaleFactor();
	}

	// ---- drawing

	private static int stopColor(float[] s, float alpha) {
		return argb((int) s[1], (int) s[2], (int) s[3], s[4] * alpha);
	}

	private static int argb(int r, int g, int b, float a) {
		int ai = (int) (Math.max(0, Math.min(1, a)) * 255 + 0.5F);
		return (ai << 24) | (r << 16) | (g << 8) | b;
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

	private static void vgrad(WorldRenderer b, float x, float y, float w, float h, int top, int bottom) {
		vert(b, x + w, y, top);
		vert(b, x, y, top);
		vert(b, x, y + h, bottom);
		vert(b, x + w, y + h, bottom);
	}

	private static void rect(WorldRenderer b, float x1, float y1, float x2, float y2, int c) {
		vert(b, x2, y1, c);
		vert(b, x1, y1, c);
		vert(b, x1, y2, c);
		vert(b, x2, y2, c);
	}

	private static void vert(WorldRenderer b, float x, float y, int c) {
		b.pos(x, y, 0.0D).color((c >> 16) & 255, (c >> 8) & 255, c & 255, (c >>> 24) & 255).endVertex();
	}
}
