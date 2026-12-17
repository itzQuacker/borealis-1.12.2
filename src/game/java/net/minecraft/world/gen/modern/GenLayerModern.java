package net.minecraft.world.gen.modern;

import net.minecraft.world.gen.layer.GenLayer;

/**
 * Biomes of the modern world type, in place of 1.12's layer stack. Scale 4 gives
 * one biome per quart (what the structure finders and spawn search use); scale 1
 * gives one per block, with a slight fuzz at borders like the modern game.
 */
public final class GenLayerModern extends GenLayer {

	private final Climate climate;
	private final int scale;
	private final double[] tmp = new double[5];

	public GenLayerModern(long seed, int scale) {
		super(seed);
		this.climate = new Climate(seed);
		this.scale = scale;
	}

	private final long[] cacheKeys = new long[8192];
	private final int[] cacheVals = new int[8192];

	public int biomeAtQuart(int qx, int qz) {
		long key = ((long) qx << 32) ^ (qz & 0xFFFFFFFFL);
		int slot = (int) ((key * 0x9E3779B97F4A7C15L) >>> 51);
		if (cacheKeys[slot] == key && cacheVals[slot] != 0) return cacheVals[slot] - 1;
		climate.sample(qx, qz, tmp);
		int b = Climate.biome(tmp[0], tmp[1], tmp[2], tmp[3], tmp[4]);
		cacheKeys[slot] = key;
		cacheVals[slot] = b + 1;
		return b;
	}

	public int[] getInts(int areaX, int areaY, int w, int h) {
		int[] out = new int[w * h];
		if (scale == 4) {
			// big areas (structure and spawn searches): every 2nd or 4th quart is plenty
			int s = w * h > 1024 ? 4 : w * h > 256 ? 2 : 1;
			for (int j = 0; j < h; j++)
				for (int i = 0; i < w; i++) {
					int x = areaX + i, z = areaY + j;
					out[i + j * w] = biomeAtQuart(x & -s, z & -s);
				}
			return out;
		}
		// block scale: each block takes the biome of its (slightly jittered) quart
		int qx0 = (areaX - 1) >> 2, qz0 = (areaY - 1) >> 2, qx1 = (areaX + w) >> 2, qz1 = (areaY + h) >> 2;
		int qw = qx1 - qx0 + 1, qh = qz1 - qz0 + 1;
		int[] q = new int[qw * qh];
		for (int j = 0; j < qh; j++)
			for (int i = 0; i < qw; i++) q[i + j * qw] = biomeAtQuart(qx0 + i, qz0 + j);
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				int x = areaX + i, z = areaY + j;
				int r = jitter(x, z);
				int qx = (x + (r & 1) - ((r >> 1) & 1)) >> 2, qz = (z + ((r >> 2) & 1) - ((r >> 3) & 1)) >> 2;
				out[i + j * w] = q[(qx - qx0) + (qz - qz0) * qw];
			}
		}
		return out;
	}

	private int jitter(int x, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ climate.seed;
		h = h * h * 42317861L + h * 11L;
		return (int) (h >> 16) & 15;
	}
}
