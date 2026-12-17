package net.minecraft.world.gen.modern;

/**
 * The noise of the modern (1.18+) world generator: improved Perlin noise, octave
 * stacks with per-octave amplitudes ("PerlinNoise") and the doubled, normalised
 * "NormalNoise" the climate and cave noises are built from.
 */
public final class ModernNoise {

	private ModernNoise() {
	}

	/** One octave of improved Perlin noise with a random offset. */
	static final class Perlin {
		final int[] p = new int[512];
		final double xo, yo, zo;

		Perlin(Rng r) {
			xo = r.nextDouble() * 256.0D;
			yo = r.nextDouble() * 256.0D;
			zo = r.nextDouble() * 256.0D;
			for (int i = 0; i < 256; i++) p[i] = i;
			for (int i = 0; i < 256; i++) {
				int j = r.nextInt(256 - i) + i;
				int t = p[i];
				p[i] = p[j];
				p[j] = t;
			}
			for (int i = 0; i < 256; i++) p[i + 256] = p[i];
		}

		private static double grad(int h, double x, double y, double z) {
			switch (h & 15) {
			case 0: return x + y;
			case 1: return -x + y;
			case 2: return x - y;
			case 3: return -x - y;
			case 4: return x + z;
			case 5: return -x + z;
			case 6: return x - z;
			case 7: return -x - z;
			case 8: return y + z;
			case 9: return -y + z;
			case 10: return y - z;
			case 11: return -y - z;
			case 12: return y + x;
			case 13: return -y + z;
			case 14: return y - x;
			default: return -y - z;
			}
		}

		private static double fade(double t) {
			return t * t * t * (t * (t * 6.0D - 15.0D) + 10.0D);
		}

		double noise(double x, double y, double z) {
			x += xo;
			y += yo;
			z += zo;
			int X = floor(x), Y = floor(y), Z = floor(z);
			x -= X;
			y -= Y;
			z -= Z;
			X &= 255;
			Y &= 255;
			Z &= 255;
			double u = fade(x), v = fade(y), w = fade(z);
			int A = p[X] + Y, AA = p[A] + Z, AB = p[A + 1] + Z, B = p[X + 1] + Y, BA = p[B] + Z, BB = p[B + 1] + Z;
			return lerp(w,
					lerp(v, lerp(u, grad(p[AA], x, y, z), grad(p[BA], x - 1, y, z)), lerp(u, grad(p[AB], x, y - 1, z), grad(p[BB], x - 1, y - 1, z))),
					lerp(v, lerp(u, grad(p[AA + 1], x, y, z - 1), grad(p[BA + 1], x - 1, y, z - 1)),
							lerp(u, grad(p[AB + 1], x, y - 1, z - 1), grad(p[BB + 1], x - 1, y - 1, z - 1))));
		}
	}

	static int floor(double d) {
		int i = (int) d;
		return d < i ? i - 1 : i;
	}

	static double lerp(double t, double a, double b) {
		return a + t * (b - a);
	}

	/** Octaves starting at 2^firstOctave blocks^-1, each twice as fine and half as strong. */
	public static final class Octaves {
		final Perlin[] levels;
		final double[] amps;
		final double inFactor, valFactor;

		public Octaves(Rng r, int firstOctave, double... amps) {
			this.amps = amps;
			levels = new Perlin[amps.length];
			for (int i = 0; i < amps.length; i++) {
				Perlin p = new Perlin(r);
				if (amps[i] != 0.0D) levels[i] = p;
			}
			inFactor = Math.pow(2.0D, firstOctave);
			int n = amps.length;
			valFactor = Math.pow(2.0D, n - 1) / (Math.pow(2.0D, n) - 1.0D);
		}

		public double get(double x, double y, double z) {
			double v = 0.0D, fi = inFactor, fv = valFactor;
			for (int i = 0; i < levels.length; i++) {
				Perlin p = levels[i];
				if (p != null) v += amps[i] * p.noise(x * fi, y * fi, z * fi) * fv;
				fi *= 2.0D;
				fv *= 0.5D;
			}
			return v;
		}
	}

	/** Two octave stacks added together and scaled so values mostly fall in -1..1. */
	public static final class Normal {
		final Octaves a, b;
		final double factor;

		public Normal(Rng r, int firstOctave, double... amps) {
			a = new Octaves(r, firstOctave, amps);
			b = new Octaves(r, firstOctave, amps);
			int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
			for (int i = 0; i < amps.length; i++) {
				if (amps[i] != 0.0D) {
					lo = Math.min(lo, i);
					hi = Math.max(hi, i);
				}
			}
			factor = 0.16666666666666666D / (0.1D * (1.0D + 1.0D / (hi - lo + 1)));
		}

		public double get(double x, double y, double z) {
			final double k = 1.0181268882175227D;
			return (a.get(x, y, z) + b.get(x * k, y * k, z * k)) * factor;
		}
	}

	/**
	 * A random generator for one named noise of a world seed. Our own SplitMix64,
	 * not java.util.Random: it has to give exactly the same numbers in the browser
	 * build as on the desktop, every time, or chunks and biomes wouldn't line up.
	 */
	public static Rng random(long seed, String name) {
		long h = 1125899906842597L;
		for (int i = 0; i < name.length(); i++) h = 31 * h + name.charAt(i);
		return new Rng(seed * 0x5DEECE66DL ^ h * 0x9E3779B97F4A7C15L);
	}

	public static final class Rng {
		private long state;

		Rng(long seed) {
			this.state = seed;
		}

		long nextLong() {
			long z = (this.state += 0x9E3779B97F4A7C15L);
			z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
			z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
			return z ^ (z >>> 31);
		}

		double nextDouble() {
			return (nextLong() >>> 11) * 0x1.0p-53;
		}

		int nextInt(int bound) {
			return (int) ((nextLong() >>> 33) % bound);
		}
	}
}
