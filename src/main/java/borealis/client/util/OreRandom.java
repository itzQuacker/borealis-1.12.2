package borealis.client.util;

/**
 * The same random number generator Minecraft (java.util.Random) uses, with
 * the raw 48-bit state readable and settable so the ore simulator can try
 * "what if world generation used N more random numbers before the ores".
 *
 * Kept as three 16-bit limbs (like EaglercraftRandom), because long maths is
 * slow in the browser.
 */
public final class OreRandom {

	private int s0, s1, s2;
	/** How many steps have been taken (each next() is one). */
	public int steps;

	public OreRandom(long seed) {
		setSeed(seed);
	}

	/** Like Random.setSeed (scrambles with the multiplier). */
	public void setSeed(long seed) {
		setState((seed ^ 0x5DEECE66DL) & ((1L << 48) - 1));
	}

	public void setState(long state) {
		s0 = (int) (state & 0xFFFFL);
		s1 = (int) ((state >>> 16) & 0xFFFFL);
		s2 = (int) ((state >>> 32) & 0xFFFFL);
	}

	public long getState() {
		return ((long) s2 << 32) | ((long) s1 << 16) | s0;
	}

	public void copyFrom(OreRandom o) {
		steps = o.steps;
		s0 = o.s0;
		s1 = o.s1;
		s2 = o.s2;
	}

	private int next(int bits) {
		steps++;
		double p0 = s0 * 58989.0 + 11.0;
		double c0 = Math.floor(p0 / 65536.0);
		double p1 = s0 * 57068.0 + s1 * 58989.0 + c0;
		double c1 = Math.floor(p1 / 65536.0);
		double p2 = s0 * 5.0 + s1 * 57068.0 + s2 * 58989.0 + c1;
		s0 = (int) (p0 - c0 * 65536.0);
		s1 = (int) (p1 - c1 * 65536.0);
		s2 = (int) (p2 - Math.floor(p2 / 65536.0) * 65536.0);
		return ((s2 << 16) | s1) >>> (32 - bits);
	}

	/** Advances the generator by one step (one next() call). */
	public void step() {
		next(32);
	}

	public int nextInt(int bound) {
		int r = next(31);
		int m = bound - 1;
		if ((bound & m) == 0) {
			r = r >> (31 - Integer.numberOfTrailingZeros(bound));
		} else {
			for (int u = r; u - (r = u % bound) + m < 0; u = next(31))
				;
		}
		return r;
	}

	public long nextLong() {
		return ((long) (next(32)) << 32) + next(32);
	}

	public float nextFloat() {
		return next(24) / ((float) (1 << 24));
	}

	public double nextDouble() {
		return (next(26) * 134217728.0 + next(27)) * 0x1.0p-53;
	}
}
