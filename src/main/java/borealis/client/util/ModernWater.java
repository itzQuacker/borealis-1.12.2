package borealis.client.util;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Modern packs ship grey water that the modern game tints with the biome's
 * water colour (#3F76E4 almost everywhere). 1.12 expects ready-coloured blue
 * water, so a grey water texture would show up grey. When the loaded water
 * texture is grey this applies the modern tint on top of 1.12's biome colour.
 */
public final class ModernWater {

	private static final int MODERN = 0x3F76E4;
	private static boolean grey;

	private ModernWater() {
	}

	/** TextureMap: the water texture was just loaded; is it grey? */
	public static void check(TextureAtlasSprite s) {
		int[] px = s.getFrameTextureData(0)[0];
		long sat = 0;
		int n = 0;
		for (int c : px) {
			if ((c >>> 24) < 16) continue;
			int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
			sat += Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
			n++;
		}
		grey = n > 0 && sat / n < 24;
	}

	/** BlockColors (water): 1.12 biome water colour, plus the modern tint for grey water. */
	public static int tint(int biome) {
		if (!grey) return biome;
		int r = ((biome >> 16) & 255) * ((MODERN >> 16) & 255) / 255;
		int g = ((biome >> 8) & 255) * ((MODERN >> 8) & 255) / 255;
		int b = (biome & 255) * (MODERN & 255) / 255;
		return (r << 16) | (g << 8) | b;
	}
}
