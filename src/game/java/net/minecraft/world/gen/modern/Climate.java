package net.minecraft.world.gen.modern;

/**
 * The climate of the modern (1.18 to 1.21.11) overworld: five noises
 * (temperature, humidity, continentalness, erosion and weirdness) decide both
 * the shape of the land and the biome, the way the modern game's multi-noise
 * biome source and terrain splines do. Values are sampled every 4 blocks.
 */
public final class Climate {

	final ModernNoise.Normal temperature, humidity, continentalness, erosion, weirdness, shift;
	final long seed;

	public Climate(long seed) {
		this.seed = seed;
		temperature = new ModernNoise.Normal(ModernNoise.random(seed, "temperature"), -10, 1.5D, 0.0D, 1.0D, 0.0D, 0.0D, 0.0D);
		humidity = new ModernNoise.Normal(ModernNoise.random(seed, "vegetation"), -8, 1.0D, 1.0D, 0.0D, 0.0D, 0.0D, 0.0D);
		continentalness = new ModernNoise.Normal(ModernNoise.random(seed, "continentalness"), -9, 1.0D, 1.0D, 2.0D, 2.0D, 2.0D, 1.0D, 1.0D, 1.0D, 1.0D);
		erosion = new ModernNoise.Normal(ModernNoise.random(seed, "erosion"), -9, 1.0D, 1.0D, 0.0D, 1.0D, 1.0D);
		weirdness = new ModernNoise.Normal(ModernNoise.random(seed, "ridge"), -7, 1.0D, 2.0D, 1.0D, 0.0D, 0.0D, 0.0D);
		shift = new ModernNoise.Normal(ModernNoise.random(seed, "offset"), -3, 1.0D, 1.0D, 1.0D, 0.0D);
	}

	/** The climate at a quart (4x4 block column); out = {T, H, C, E, W}. */
	public void sample(int qx, int qz, double[] out) {
		double sx = shift.get(qx, 0.0D, qz) * 4.0D;
		double sz = shift.get(qz, qx, 0.0D) * 4.0D;
		double x = (qx * 4 + sx) * 0.25D, z = (qz * 4 + sz) * 0.25D;
		out[0] = temperature.get(x, 0.0D, z);
		out[1] = humidity.get(x, 0.0D, z);
		out[2] = continentalness.get(x, 0.0D, z);
		out[3] = erosion.get(x, 0.0D, z);
		out[4] = weirdness.get(x, 0.0D, z);
	}

	/** Peaks and valleys: -1 in a valley (rivers), 1 on a ridge. */
	public static double peaksAndValleys(double w) {
		return 1.0D - 3.0D * Math.abs(Math.abs(w) - 0.6666667D);
	}

	// ------------------------------------------------------------------ terrain shape

	static double clamp01(double v) {
		return v < 0.0D ? 0.0D : v > 1.0D ? 1.0D : v;
	}

	/** 0 below a, 1 above b, smooth between. */
	static double smooth(double a, double b, double v) {
		double t = clamp01((v - a) / (b - a));
		return t * t * (3.0D - 2.0D * t);
	}

	/** Linear through points {x0, y0, x1, y1, ...}. */
	static double pl(double v, double... pts) {
		if (v <= pts[0]) return pts[1];
		for (int i = 2; i < pts.length; i += 2) {
			if (v <= pts[i]) {
				double t = (v - pts[i - 2]) / (pts[i] - pts[i - 2]);
				return pts[i - 1] + t * (pts[i + 1] - pts[i - 1]);
			}
		}
		return pts[pts.length - 1];
	}

	/** 1 between b and c, falling to 0 at a and d. */
	static double bump(double v, double a, double b, double c, double d) {
		return smooth(a, b, v) * (1.0D - smooth(c, d, v));
	}

	/**
	 * Terrain shape at a column: out = {offset, factor, jaggedness}. Offset is the
	 * surface height in units of 128 blocks above sea level (0 = sea level);
	 * factor is how sharply the ground turns solid below it (low = rougher);
	 * jaggedness is how tall the sharp peaks of jagged mountains are.
	 */
	public static void shape(double c, double e, double w, double[] out) {
		double pv = peaksAndValleys(w);
		// the sea floor: mushroom islands far out, deep ocean, ocean, then the coast
		double ocean = pl(c, -1.1D, 0.044D, -1.02D, -0.2222D, -0.51D, -0.2222D, -0.44D, -0.12D, -0.18D, -0.12D);
		double inland = smooth(-0.11D, 0.3D, c);
		// how mountainous: low erosion is rugged, high erosion is flat
		double rugged = pl(e, -1.0D, 1.15D, -0.78D, 1.05D, -0.375D, 0.66D, -0.2225D, 0.38D, 0.05D, 0.14D, 0.45D, 0.04D, 0.55D, 0.03D, 1.0D, 0.0D);
		double amp = rugged * (0.25D + 0.75D * inland);
		double h = (pv + 1.0D) * 0.5D;
		double base = 0.012D + 0.07D * inland;
		double land = base + amp * 1.08D * Math.pow(h, 1.6D);
		// plateaus: flat high ground inland at medium-low erosion
		double plateau = bump(e, -0.5D, -0.375D, -0.2225D, -0.1D) * smooth(0.0D, 0.3D, c);
		land = Math.max(land, base + plateau * (0.27D + 0.08D * h));
		// windswept hills: bumpy ground at erosion 0.45 to 0.55
		land += bump(e, 0.36D, 0.45D, 0.55D, 0.64D) * (0.06D + 0.22D * h) * (0.4D + 0.6D * inland);
		// swamps: near sea level on eroded land
		land -= smooth(0.55D, 0.75D, e) * (land - 0.004D) * 0.7D;
		// river valleys: cut down to below sea level, except between high mountains
		double river = 1.0D - smooth(-0.92D, -0.62D, pv);
		double keep = smooth(0.0D, 0.3D, c) * (1.0D - smooth(-0.45D, -0.375D, e));
		river *= 1.0D - keep;
		land = land + (-0.045D - land) * river;
		double t = smooth(-0.19D, -0.11D, c);
		double offset = ocean + (land - ocean) * t;
		// steepness: smooth flat land, rough mountains
		double factor = 6.0D - 3.2D * clamp01(amp * 1.4D);
		factor = 4.4D + (factor - 4.4D) * t;
		double jag = 0.6D * inland * (1.0D - smooth(-0.6D, -0.3D, e)) * smooth(0.15D, 0.8D, pv) * (1.0D - river);
		out[0] = offset;
		out[1] = factor;
		out[2] = jag;
	}

	// ------------------------------------------------------------------ biomes

	public static final int OCEAN = 0, PLAINS = 1, DESERT = 2, WINDSWEPT_HILLS = 3, FOREST = 4, TAIGA = 5, SWAMP = 6, RIVER = 7, FROZEN_OCEAN = 10,
			FROZEN_RIVER = 11, SNOWY_PLAINS = 12, MUSHROOM_FIELDS = 14, BEACH = 16, JUNGLE = 21, SPARSE_JUNGLE = 23, DEEP_OCEAN = 24, STONY_SHORE = 25,
			SNOWY_BEACH = 26, BIRCH_FOREST = 27, DARK_FOREST = 29, SNOWY_TAIGA = 30, OLD_GROWTH_PINE_TAIGA = 32, WINDSWEPT_FOREST = 34, SAVANNA = 35,
			SAVANNA_PLATEAU = 36, BADLANDS = 37, WOODED_BADLANDS = 38, SUNFLOWER_PLAINS = 129, WINDSWEPT_GRAVELLY_HILLS = 131, FLOWER_FOREST = 132,
			ICE_SPIKES = 140, OLD_GROWTH_BIRCH_FOREST = 155, OLD_GROWTH_SPRUCE_TAIGA = 160, WINDSWEPT_SAVANNA = 163, ERODED_BADLANDS = 165;
	public static final int MEADOW = 40, GROVE = 41, SNOWY_SLOPES = 42, JAGGED_PEAKS = 43, FROZEN_PEAKS = 44, STONY_PEAKS = 45, WARM_OCEAN = 46,
			LUKEWARM_OCEAN = 47, COLD_OCEAN = 48, DEEP_LUKEWARM_OCEAN = 49, DEEP_COLD_OCEAN = 50, DEEP_FROZEN_OCEAN = 51, MANGROVE_SWAMP = 52,
			CHERRY_GROVE = 53, PALE_GARDEN = 54, BAMBOO_JUNGLE = 55;
	static final int NONE = -1;

	static final int[][] OCEANS = { { DEEP_FROZEN_OCEAN, DEEP_COLD_OCEAN, DEEP_OCEAN, DEEP_LUKEWARM_OCEAN, WARM_OCEAN },
			{ FROZEN_OCEAN, COLD_OCEAN, OCEAN, LUKEWARM_OCEAN, WARM_OCEAN } };
	static final int[][] MIDDLE = { { SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_TAIGA, TAIGA },
			{ PLAINS, PLAINS, FOREST, TAIGA, OLD_GROWTH_SPRUCE_TAIGA }, { FLOWER_FOREST, PLAINS, FOREST, BIRCH_FOREST, DARK_FOREST },
			{ SAVANNA, SAVANNA, FOREST, JUNGLE, JUNGLE }, { DESERT, DESERT, DESERT, DESERT, DESERT } };
	static final int[][] MIDDLE_VARIANT = { { ICE_SPIKES, NONE, SNOWY_TAIGA, NONE, NONE }, { NONE, NONE, NONE, NONE, OLD_GROWTH_PINE_TAIGA },
			{ SUNFLOWER_PLAINS, NONE, NONE, OLD_GROWTH_BIRCH_FOREST, NONE }, { NONE, NONE, PLAINS, SPARSE_JUNGLE, BAMBOO_JUNGLE },
			{ NONE, NONE, NONE, NONE, NONE } };
	static final int[][] PLATEAU = { { SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_TAIGA, SNOWY_TAIGA },
			{ MEADOW, MEADOW, FOREST, TAIGA, OLD_GROWTH_SPRUCE_TAIGA }, { MEADOW, MEADOW, MEADOW, MEADOW, DARK_FOREST },
			{ SAVANNA_PLATEAU, SAVANNA_PLATEAU, FOREST, FOREST, JUNGLE }, { BADLANDS, BADLANDS, BADLANDS, WOODED_BADLANDS, WOODED_BADLANDS } };
	static final int[][] PLATEAU_VARIANT = { { ICE_SPIKES, NONE, NONE, NONE, NONE }, { CHERRY_GROVE, NONE, MEADOW, MEADOW, OLD_GROWTH_PINE_TAIGA },
			{ CHERRY_GROVE, CHERRY_GROVE, FOREST, BIRCH_FOREST, PALE_GARDEN }, { NONE, NONE, NONE, NONE, NONE },
			{ ERODED_BADLANDS, ERODED_BADLANDS, NONE, NONE, NONE } };
	static final int[][] SHATTERED = { { WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_FOREST },
			{ WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_FOREST },
			{ WINDSWEPT_HILLS, WINDSWEPT_HILLS, WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_FOREST }, { NONE, NONE, NONE, NONE, NONE },
			{ NONE, NONE, NONE, NONE, NONE } };

	static int idx(double v, double... bounds) {
		int i = 0;
		while (i < bounds.length && v >= bounds[i]) i++;
		return i;
	}

	static int middle(int t, int h, double w) {
		if (w < 0.0D) return MIDDLE[t][h];
		int v = MIDDLE_VARIANT[t][h];
		return v == NONE ? MIDDLE[t][h] : v;
	}

	static int badlands(int h, double w) {
		if (h < 2) return w < 0.0D ? BADLANDS : ERODED_BADLANDS;
		return h < 3 ? BADLANDS : WOODED_BADLANDS;
	}

	static int middleOrBadlands(int t, int h, double w) {
		return t == 4 ? badlands(h, w) : middle(t, h, w);
	}

	static int middleOrBadlandsOrSlope(int t, int h, double w) {
		return t == 0 ? slope(t, h, w) : middleOrBadlands(t, h, w);
	}

	static int plateau(int t, int h, double w) {
		if (w >= 0.0D) {
			int v = PLATEAU_VARIANT[t][h];
			if (v != NONE) return v;
		}
		return PLATEAU[t][h];
	}

	static int peak(int t, int h, double w) {
		if (t <= 2) return w < 0.0D ? JAGGED_PEAKS : FROZEN_PEAKS;
		return t == 3 ? STONY_PEAKS : badlands(h, w);
	}

	static int slope(int t, int h, double w) {
		if (t >= 3) return plateau(t, h, w);
		return h <= 1 ? SNOWY_SLOPES : GROVE;
	}

	static int shattered(int t, int h, double w) {
		int v = SHATTERED[t][h];
		return v == NONE ? middle(t, h, w) : v;
	}

	static int windsweptSavanna(int t, int h, double w, int fallback) {
		return t > 1 && h < 4 && w >= 0.0D ? WINDSWEPT_SAVANNA : fallback;
	}

	static int beach(int t) {
		return t == 0 ? SNOWY_BEACH : t == 4 ? DESERT : BEACH;
	}

	static int shatteredCoast(int t, int h, double w) {
		int b = w >= 0.0D ? middle(t, h, w) : beach(t);
		return windsweptSavanna(t, h, w, b);
	}

	static int swamp(int t, int h, double w) {
		return t == 0 ? middle(t, h, w) : t >= 3 ? MANGROVE_SWAMP : SWAMP;
	}

	/** The surface biome id for a climate, like the modern overworld biome table. */
	public static int biome(double temp, double hum, double c, double e, double w) {
		if (c < -1.05D) return MUSHROOM_FIELDS;
		int t = idx(temp, -0.45D, -0.15D, 0.2D, 0.55D);
		int h = idx(hum, -0.35D, -0.1D, 0.1D, 0.3D);
		if (c < -0.19D) return OCEANS[c < -0.455D ? 0 : 1][t];
		int ci = idx(c, -0.11D, 0.03D, 0.3D); // 0 coast, 1 near inland, 2 mid inland, 3 far inland
		int ei = idx(e, -0.78D, -0.375D, -0.2225D, 0.05D, 0.45D, 0.55D);
		double aw = Math.abs(w);
		boolean coast = ci == 0, near = ci == 1, mid = ci == 2, far = ci == 3, midFar = ci >= 2;
		if (aw < 0.05D) { // valleys
			boolean frozen = t == 0;
			int river = frozen ? FROZEN_RIVER : RIVER;
			if (ei <= 1) {
				if (coast) return w < 0.0D ? STONY_SHORE : river;
				if (near) return river;
				return middleOrBadlands(t, h, w);
			}
			if (ei <= 5) return river;
			if (coast) return river;
			return frozen ? FROZEN_RIVER : swamp(t, h, w);
		}
		if (aw < 0.26666D) { // low slice
			if (ei <= 1) return coast ? middleOrBadlands(t, h, w) : middleOrBadlandsOrSlope(t, h, w);
			if (ei <= 3) return coast ? (ei == 3 ? beach(t) : middleOrBadlands(t, h, w)) : middle(t, h, w);
			if (ei == 4) return coast ? beach(t) : middle(t, h, w);
			if (ei == 5) return coast ? shatteredCoast(t, h, w) : near ? windsweptSavanna(t, h, w, shattered(t, h, w)) : shattered(t, h, w);
			return coast ? beach(t) : swamp(t, h, w);
		}
		if (aw < 0.4D || aw >= 0.93333D) { // mid slice
			switch (ei) {
			case 0:
				return coast ? STONY_SHORE : slope(t, h, w);
			case 1:
				return coast ? STONY_SHORE : near ? middleOrBadlandsOrSlope(t, h, w) : t == 0 ? slope(t, h, w) : plateau(t, h, w);
			case 2:
				return coast ? STONY_SHORE : near ? middle(t, h, w) : mid ? middleOrBadlands(t, h, w) : plateau(t, h, w);
			case 3:
				return coast || near ? middle(t, h, w) : middleOrBadlands(t, h, w);
			case 4:
				return coast && w < 0.0D ? beach(t) : middle(t, h, w);
			case 5:
				return coast ? shatteredCoast(t, h, w) : near ? windsweptSavanna(t, h, w, shattered(t, h, w)) : shattered(t, h, w);
			default:
				if (coast) return w < 0.0D ? beach(t) : middle(t, h, w);
				return swamp(t, h, w);
			}
		}
		boolean peaks = aw >= 0.56666D && aw < 0.76666D;
		if (!peaks) { // high slice
			switch (ei) {
			case 0:
				return coast ? middle(t, h, w) : near ? slope(t, h, w) : peak(t, h, w);
			case 1:
				return coast ? middle(t, h, w) : near ? middleOrBadlandsOrSlope(t, h, w) : slope(t, h, w);
			case 2:
				return coast || near ? middle(t, h, w) : plateau(t, h, w);
			case 3:
				return coast || near ? middle(t, h, w) : mid ? middleOrBadlands(t, h, w) : plateau(t, h, w);
			case 4:
				return middle(t, h, w);
			case 5:
				return midFar ? shattered(t, h, w) : windsweptSavanna(t, h, w, shattered(t, h, w));
			default:
				return middle(t, h, w);
			}
		}
		switch (ei) { // peaks
		case 0:
			return peak(t, h, w);
		case 1:
			return midFar ? peak(t, h, w) : middleOrBadlandsOrSlope(t, h, w);
		case 2:
			return midFar ? plateau(t, h, w) : middle(t, h, w);
		case 3:
			return far ? plateau(t, h, w) : mid ? middleOrBadlands(t, h, w) : middle(t, h, w);
		case 4:
			return middle(t, h, w);
		case 5:
			return midFar ? shattered(t, h, w) : windsweptSavanna(t, h, w, shattered(t, h, w));
		default:
			return middle(t, h, w);
		}
	}
}
