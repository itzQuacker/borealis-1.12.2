package borealis.client.ui;

import borealis.client.module.Category;

/**
 * Small vector icons drawn with Render2D (no image files). Each takes the
 * icon's centre and size in GUI pixels.
 */
public final class Icons {

	private Icons() {
	}

	/** Isometric cube; {@code color} is the lit top face, sides are shaded from it. */
	public static void cube(float cx, float cy, float size, int color) {
		float s = size / 2;
		float h = s * 0.5F;
		int left = Render2D.lerpColor(color, 0xFF000000, 0.25F);
		int right = Render2D.lerpColor(color, 0xFF000000, 0.45F);
		// top
		Render2D.quad(cx, cy - s, cx - s, cy - s + h, cx, cy - s + h * 2, cx + s, cy - s + h, color);
		// left side
		Render2D.quad(cx - s, cy - s + h, cx - s, cy + s - h, cx, cy + s, cx, cy - s + h * 2, left);
		// right side
		Render2D.quad(cx, cy - s + h * 2, cx, cy + s, cx + s, cy + s - h, cx + s, cy - s + h, right);
	}

	/** Gear: a ring with eight teeth. */
	public static void gear(float cx, float cy, float size, int color, int hole) {
		if (ImageIcons.draw("gear", cx, cy, size, color)) return;
		float r = size * 0.32F;
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * 2 * i / 8;
			float tx = cx + (float) Math.cos(a) * size * 0.40F, ty = cy + (float) Math.sin(a) * size * 0.40F;
			Render2D.line(cx, cy, tx, ty, size * 0.16F, color);
		}
		Render2D.circle(cx, cy, r, color);
		Render2D.circle(cx, cy, r * 0.45F, hole);
	}

	/** Sword pointing up-right. */
	public static void sword(float cx, float cy, float size, int color) {
		float s = size / 2;
		Render2D.line(cx - s * 0.55F, cy + s * 0.55F, cx + s * 0.75F, cy - s * 0.75F, size * 0.16F, color);
		Render2D.triangle(cx + s * 0.62F, cy - s * 0.9F, cx + s * 0.9F, cy - s * 0.9F, cx + s * 0.9F, cy - s * 0.62F, color);
		Render2D.line(cx - s * 0.75F, cy + s * 0.05F, cx - s * 0.05F, cy + s * 0.75F, size * 0.14F, color); // guard
		Render2D.line(cx - s * 0.55F, cy + s * 0.55F, cx - s * 0.85F, cy + s * 0.85F, size * 0.18F, color); // grip
	}

	/** Two stacked chevrons (speed / movement). */
	public static void chevrons(float cx, float cy, float size, int color) {
		float s = size / 2, t = size * 0.15F;
		for (int i = 0; i < 2; i++) {
			float ox = (i - 0.5F) * s * 0.7F;
			Render2D.line(cx + ox - s * 0.35F, cy - s * 0.6F, cx + ox + s * 0.3F, cy, t, color);
			Render2D.line(cx + ox + s * 0.3F, cy, cx + ox - s * 0.35F, cy + s * 0.6F, t, color);
		}
	}

	/** Head and shoulders. */
	public static void person(float cx, float cy, float size, int color) {
		if (ImageIcons.draw("player", cx, cy, size, color)) return;
		float s = size / 2;
		Render2D.circle(cx, cy - s * 0.35F, s * 0.38F, color);
		Render2D.roundedRect(cx - s * 0.7F, cy + s * 0.15F, s * 1.4F, s * 0.8F, s * 0.4F, color);
	}

	/** Eye: almond outline with a pupil. */
	public static void eye(float cx, float cy, float size, int color, int bg) {
		float s = size / 2;
		Render2D.roundedRect(cx - s * 0.9F, cy - s * 0.5F, s * 1.8F, s, s * 0.5F, color);
		Render2D.roundedRect(cx - s * 0.75F, cy - s * 0.36F, s * 1.5F, s * 0.72F, s * 0.36F, bg);
		Render2D.circle(cx, cy, s * 0.3F, color);
	}

	/** 2x2 grid of rounded squares (misc / all). */
	public static void grid(float cx, float cy, float size, int color) {
		if (ImageIcons.draw("grid", cx, cy, size, color)) return;
		float g = size * 0.36F, gap = size * 0.1F;
		for (int i = 0; i < 4; i++) {
			float x = cx - g - gap / 2 + (i % 2) * (g + gap), y = cy - g - gap / 2 + (i / 2) * (g + gap);
			Render2D.roundedRect(x, y, g, g, g * 0.3F, color);
		}
	}

	/** Right-pointing triangle (play). */
	public static void play(float cx, float cy, float size, int color) {
		float s = size / 2;
		Render2D.triangle(cx - s * 0.45F, cy - s * 0.6F, cx - s * 0.45F, cy + s * 0.6F, cx + s * 0.6F, cy, color);
	}

	/** Globe: circle with a meridian and equator. */
	public static void globe(float cx, float cy, float size, int color, int bg) {
		if (ImageIcons.draw("globe", cx, cy, size, color)) return;
		float r = size * 0.42F;
		Render2D.circle(cx, cy, r, color);
		Render2D.circle(cx, cy, r - size * 0.1F, bg);
		Render2D.roundedRect(cx - r * 0.38F, cy - r + size * 0.05F, r * 0.76F, (r - size * 0.05F) * 2, r * 0.38F, color);
		Render2D.roundedRect(cx - r * 0.2F, cy - r + size * 0.13F, r * 0.4F, (r - size * 0.13F) * 2, r * 0.2F, bg);
		Render2D.rect(cx - r, cy - size * 0.04F, r * 2, size * 0.08F, color);
	}

	/** Horizontal "..." */
	public static void dots(float cx, float cy, float size, int color) {
		float r = size * 0.11F;
		for (int i = -1; i <= 1; i++) Render2D.circle(cx + i * size * 0.32F, cy, r, color);
	}

	/** Left chevron (back). */
	public static void back(float cx, float cy, float size, int color) {
		float s = size / 2, t = size * 0.16F;
		Render2D.line(cx + s * 0.25F, cy - s * 0.55F, cx - s * 0.3F, cy, t, color);
		Render2D.line(cx - s * 0.3F, cy, cx + s * 0.25F, cy + s * 0.55F, t, color);
	}

	/** Magnifying glass. */
	public static void search(float cx, float cy, float size, int color, int bg) {
		float r = size * 0.28F;
		Render2D.circle(cx - size * 0.08F, cy - size * 0.08F, r, color);
		Render2D.circle(cx - size * 0.08F, cy - size * 0.08F, r - size * 0.09F, bg);
		Render2D.line(cx + size * 0.1F, cy + size * 0.1F, cx + size * 0.34F, cy + size * 0.34F, size * 0.12F, color);
	}

	/** Bagel: a thick ring with a few seeds on top. */
	public static void bagel(float cx, float cy, float size, int color, int bg) {
		float r = size * 0.44F;
		Render2D.circle(cx, cy, r, color);
		Render2D.circle(cx, cy, r * 0.36F, bg);
		int seed = Render2D.alpha(bg, 0.8F);
		Render2D.circle(cx - r * 0.55F, cy - r * 0.45F, size * 0.045F, seed);
		Render2D.circle(cx + r * 0.1F, cy - r * 0.7F, size * 0.045F, seed);
		Render2D.circle(cx + r * 0.62F, cy - r * 0.3F, size * 0.045F, seed);
		Render2D.circle(cx - r * 0.65F, cy + r * 0.3F, size * 0.045F, seed);
	}

	/** Icon for a module category. */
	public static void category(Category c, float cx, float cy, float size, int color, int bg) {
		if (ImageIcons.draw(c.name().toLowerCase(), cx, cy, size, color)) return;
		switch (c) {
		case COMBAT: sword(cx, cy, size, color); break;
		case MOVEMENT: chevrons(cx, cy, size, color); break;
		case PLAYER: person(cx, cy, size, color); break;
		case RENDER: eye(cx, cy, size, color, bg); break;
		case BAGEL: bagel(cx, cy, size, color, bg); break;
		default: grid(cx, cy, size, color); break;
		}
	}

	/** Gradient colours for each category's dock tile. */
	public static int[] tileColors(Category c) {
		switch (c) {
		case COMBAT: return new int[] { 0xFFFF6B6B, 0xFFD63447 };
		case MOVEMENT: return new int[] { 0xFF4FD1C5, 0xFF2B8A9E };
		case PLAYER: return new int[] { 0xFF7AA2FF, 0xFF3D5AFE };
		case RENDER: return new int[] { 0xFFFFC75A, 0xFFF08A24 };
		case BAGEL: return new int[] { 0xFFF6C177, 0xFFC27C2C };
		default: return new int[] { 0xFFB388FF, 0xFF7C4DFF };
		}
	}

	/** Heart (health). */
	public static void heart(float cx, float cy, float size, int color) {
		float s = size / 2;
		Render2D.circle(cx - s * 0.42F, cy - s * 0.22F, s * 0.47F, color);
		Render2D.circle(cx + s * 0.42F, cy - s * 0.22F, s * 0.47F, color);
		Render2D.triangle(cx - s * 0.88F, cy - s * 0.05F, cx + s * 0.88F, cy - s * 0.05F, cx, cy + s * 0.85F, color);
	}

	/** Shield (armour). */
	public static void shield(float cx, float cy, float size, int color) {
		float h = size / 2;
		Render2D.roundedRect(cx - h * 0.7F, cy - h * 0.85F, h * 1.4F, h * 0.95F, h * 0.2F, color);
		Render2D.triangle(cx - h * 0.7F, cy - h * 0.05F, cx + h * 0.7F, cy - h * 0.05F, cx, cy + h * 0.9F, color);
	}

	/** Four-point star (critical hit). */
	public static void spark(float cx, float cy, float size, int color) {
		float s = size / 2;
		Render2D.quad(cx, cy - s, cx - s * 0.25F, cy, cx, cy + s, cx + s * 0.25F, cy, color);
		Render2D.quad(cx - s, cy, cx, cy - s * 0.25F, cx + s, cy, cx, cy + s * 0.25F, color);
	}

	/** Ruler-style double arrow (reach / distance). */
	public static void reach(float cx, float cy, float size, int color) {
		float s = size / 2, t = Math.max(0.9F, size * 0.12F);
		Render2D.rect(cx - s * 0.6F, cy - t / 2, s * 1.2F, t, color);
		Render2D.triangle(cx - s, cy, cx - s * 0.5F, cy - s * 0.45F, cx - s * 0.5F, cy + s * 0.45F, color);
		Render2D.triangle(cx + s, cy, cx + s * 0.5F, cy - s * 0.45F, cx + s * 0.5F, cy + s * 0.45F, color);
	}
}
