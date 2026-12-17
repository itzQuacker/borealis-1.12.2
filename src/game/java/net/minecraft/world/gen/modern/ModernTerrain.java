package net.minecraft.world.gen.modern;

/**
 * Shape of the modern overworld for one chunk: land from the climate (continents,
 * mountains with jagged peaks, plateaus, river valleys, oceans), 3D noise for
 * overhangs, and the 1.18 noise caves (cheese caverns, spaghetti tunnels, thin
 * noodle caves and cave entrances), with aquifers flooding caves under the sea
 * and below the water table and lava at the bottom.
 *
 * Heights are the modern game's moved up by 64 so the whole modern underground
 * fits: sea level 127, deepslate from the bottom up to y 64-72 (65 to 73 layers,
 * modern -64 to 0-8), lava below y 10 (modern -54). Mountains are squeezed
 * gently above 60 blocks over the sea so the highest peaks stay under 255.
 */
public final class ModernTerrain {

	public static final byte AIR = 0, STONE = 1, WATER = 2, CAVE_AIR = 3, CAVE_WATER = 4, CAVE_LAVA = 5, DEEPSLATE = 6;
	public static final int SEA = 127, SHIFT = 64, DEEPSLATE_TOP = 64;
	static final int CW = 4, CH = 4, NY = 256 / CH + 1;

	final Climate climate;
	final ModernNoise.Octaves base3d, jagged;
	final ModernNoise.Normal cheese, caveLayer, spag1, spag2, spagRarity, spagThick, ent1, ent2, entRegion, nood1, nood2, noodToggle, aquifer;

	public ModernTerrain(long seed) {
		climate = new Climate(seed);
		base3d = new ModernNoise.Octaves(ModernNoise.random(seed, "base_3d"), -6, 1.0D, 1.0D, 1.0D, 1.0D);
		jagged = new ModernNoise.Octaves(ModernNoise.random(seed, "jagged"), -5, 1.0D, 1.0D, 1.0D, 1.0D, 1.0D, 1.0D);
		cheese = new ModernNoise.Normal(ModernNoise.random(seed, "cave_cheese"), -8, 0.5D, 1.0D, 2.0D, 1.0D, 2.0D, 1.0D);
		caveLayer = new ModernNoise.Normal(ModernNoise.random(seed, "cave_layer"), -8, 1.0D);
		spag1 = new ModernNoise.Normal(ModernNoise.random(seed, "spaghetti_3d_1"), -7, 1.0D);
		spag2 = new ModernNoise.Normal(ModernNoise.random(seed, "spaghetti_3d_2"), -7, 1.0D);
		spagRarity = new ModernNoise.Normal(ModernNoise.random(seed, "spaghetti_3d_rarity"), -11, 1.0D);
		spagThick = new ModernNoise.Normal(ModernNoise.random(seed, "spaghetti_3d_thickness"), -8, 1.0D);
		ent1 = new ModernNoise.Normal(ModernNoise.random(seed, "cave_entrance_1"), -7, 0.4D, 0.5D, 1.0D);
		ent2 = new ModernNoise.Normal(ModernNoise.random(seed, "cave_entrance_2"), -7, 0.4D, 0.5D, 1.0D);
		entRegion = new ModernNoise.Normal(ModernNoise.random(seed, "cave_entrance_region"), -8, 1.0D);
		nood1 = new ModernNoise.Normal(ModernNoise.random(seed, "noodle_ridge_a"), -7, 1.0D);
		nood2 = new ModernNoise.Normal(ModernNoise.random(seed, "noodle_ridge_b"), -7, 1.0D);
		noodToggle = new ModernNoise.Normal(ModernNoise.random(seed, "noodle"), -8, 1.0D);
		aquifer = new ModernNoise.Normal(ModernNoise.random(seed, "aquifer"), -8, 1.0D, 1.0D);
	}

	public Climate climate() {
		return climate;
	}

	// per-chunk corner values
	private final double[] sloped = new double[5 * 5 * NY], fin = new double[5 * 5 * NY];
	private final double[] clim = new double[5], shp = new double[3];

	static double clamp(double v, double lo, double hi) {
		return v < lo ? lo : v > hi ? hi : v;
	}

	private final double[] surfX = new double[7 * 7];
	private final int[] fluidLevel = new int[18 * 18];
	private final boolean[] fluidLava = new boolean[18 * 18];

	/** Rough surface height at a column of this chunk (-1..16), from the 4-block corner grid around it. */
	private double surfaceAt(int lx, int lz) {
		int i = (lx + 4) / CW, j = (lz + 4) / CW; // corner index into surfX (offset by one corner)
		double fx = ((lx + 4) % CW) / (double) CW, fz = ((lz + 4) % CW) / (double) CW;
		return lerp2(fx, fz, surfX[i * 7 + j], surfX[(i + 1) * 7 + j], surfX[i * 7 + j + 1], surfX[(i + 1) * 7 + j + 1]);
	}

	/**
	 * Aquifers: each column has a fluid level; caves are water (or lava at the very
	 * bottom) up to it. Caves under the sea and near rivers and coasts are flooded up
	 * to the sea; elsewhere a water table sometimes floods them lower down. Where a
	 * neighbouring column holds fluid at a height this one doesn't, the cave gets a
	 * stone wall (the modern game's aquifer barriers), so nothing flows when the world
	 * loads.
	 */
	private void fluids(int cx, int cz) {
		for (int i = 0; i < 7; i++) {
			for (int j = 0; j < 7; j++) {
				climate.sample((cx * 16 + (i - 1) * CW) >> 2, (cz * 16 + (j - 1) * CW) >> 2, clim);
				Climate.shape(clim[2], clim[3], clim[4], shp);
				surfX[i * 7 + j] = SEA + 0.5D + shp[0] * 128.0D;
			}
		}
		for (int lx = -1; lx <= 16; lx++) {
			for (int lz = -1; lz <= 16; lz++) {
				double s = surfaceAt(lx, lz);
				int wx = cx * 16 + lx, wz = cz * 16 + lz, k = (lx + 1) * 18 + lz + 1;
				int level = -1;
				boolean lava = false;
				if (s < SEA + 6.0D) level = SEA - 1;
				else {
					double aq = aquifer.get(wx, 0.0D, wz);
					if (aq > 0.25D) level = Math.min((int) (10 + SHIFT + 40 * clamp((aq - 0.25D) * 2.5D, 0.0D, 1.0D)), (int) (s - 10));
					if (level < 9 && aq < 0.1D) {
						level = 9;
						lava = true;
					}
				}
				fluidLevel[k] = level;
				fluidLava[k] = lava;
			}
		}
	}

	/** What a cave cell holds: fluid below the column's level, a stone barrier beside other fluid, else air. */
	private byte caveCell(int x, int y, int z) {
		int k = (x + 1) * 18 + z + 1;
		boolean fluid = y <= fluidLevel[k], lava = fluidLava[k];
		for (int d = 0; d < 4; d++) {
			int n = d == 0 ? k - 18 : d == 1 ? k + 18 : d == 2 ? k - 1 : k + 1;
			if (y <= fluidLevel[n] && (!fluid || fluidLava[n] != lava)) return BARRIER;
		}
		return fluid ? (lava ? CAVE_LAVA : CAVE_WATER) : CAVE_AIR;
	}

	static final byte BARRIER = -1;

	/** Fills out[x << 12 | z << 8 | y] for the chunk with the codes above; heights[x + z * 16] gets the rough surface height. */
	public void fill(int cx, int cz, byte[] out, int[] heights) {
		for (int i = 0; i < 5; i++) {
			for (int j = 0; j < 5; j++) {
				int bx = cx * 16 + i * CW, bz = cz * 16 + j * CW;
				climate.sample(bx >> 2, bz >> 2, clim);
				Climate.shape(clim[2], clim[3], clim[4], shp);
				column(bx, bz, shp[0], shp[1], shp[2], (i * 5 + j) * NY);
			}
		}
		fluids(cx, cz);
		for (int x = 0; x < 16; x++) {
			int i = x / CW;
			double fx = (x % CW) / (double) CW;
			for (int z = 0; z < 16; z++) {
				int j = z / CW;
				double fz = (z % CW) / (double) CW;
				int c00 = (i * 5 + j) * NY, c10 = ((i + 1) * 5 + j) * NY, c01 = (i * 5 + j + 1) * NY, c11 = ((i + 1) * 5 + j + 1) * NY;
				int wx = cx * 16 + x, wz = cz * 16 + z;
				int top = 0;
				for (int y = 0; y < 256; y++) {
					int k = y / CH;
					double fy = (y % CH) / (double) CH;
					double sl, fv;
					if (k + 1 >= NY) {
						sl = sloped[c00 + k];
						fv = fin[c00 + k];
					} else {
						sl = lerp3(fx, fy, fz, sloped, c00 + k, c10 + k, c01 + k, c11 + k);
						fv = lerp3(fx, fy, fz, fin, c00 + k, c10 + k, c01 + k, c11 + k);
					}
					byte b;
					if (sl > 0.0D) {
						b = fv > 0.0D ? STONE : caveCell(x, y, z);
						if (b == STONE || b == BARRIER) {
							b = y < DEEPSLATE_TOP || y < DEEPSLATE_TOP + 8 && deep(wx, y, wz) ? DEEPSLATE : STONE;
							top = y;
						}
					} else b = y < SEA ? WATER : AIR;
					out[x << 12 | z << 8 | y] = b;
				}
				if (heights != null) heights[x + z * 16] = top;
			}
		}
	}

	/** Deepslate thins out over y 64 to 72 like the modern game's 0 to 8. */
	static boolean deep(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 7319L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 7) < DEEPSLATE_TOP + 8 - y;
	}

	/** Height above the sea in the modern game for a height above the sea here (undoes the squeeze). */
	static double unsqueeze(double t) {
		if (t <= 60.0D) return t;
		double f = (t - 60.0D) / 66.0D;
		if (f > 0.97D) f = 0.97D;
		return 60.0D - 66.0D * Math.log(1.0D - f);
	}

	static double lerp2(double fx, double fz, double a, double b, double c, double d) {
		double ab = a + (b - a) * fx, cd = c + (d - c) * fx;
		return ab + (cd - ab) * fz;
	}

	static double lerp3(double fx, double fy, double fz, double[] v, int c00, int c10, int c01, int c11) {
		double a = v[c00] + (v[c00 + 1] - v[c00]) * fy;
		double b = v[c10] + (v[c10 + 1] - v[c10]) * fy;
		double c = v[c01] + (v[c01 + 1] - v[c01]) * fy;
		double d = v[c11] + (v[c11 + 1] - v[c11]) * fy;
		return lerp2(fx, fz, a, b, c, d);
	}

	/** Density at the NY corner heights of one corner column. */
	private void column(int bx, int bz, double offset, double factor, double jag, int base) {
		double jn = 0.0D;
		if (jag > 0.0D) {
			jn = jagged.get(bx, 0.0D, bz) * 1.6D;
			if (jn < 0.0D) jn *= 0.5D;
		}
		double region = entRegion.get(bx, 0.0D, bz);
		double toggle = noodToggle.get(bx, 0.0D, bz);
		double rarity = spagRarity.get(bx * 2.0D, 0.0D, bz * 2.0D);
		double r = rarity < -0.5D ? 0.75D : rarity < 0.0D ? 1.0D : rarity < 0.5D ? 1.5D : 2.0D;
		for (int k = 0; k < NY; k++) {
			int y = k * CH;
			double ym = y > SEA ? SEA + unsqueeze(y - SEA) : y; // the height in the (shifted) modern world
			double depth = (SEA + 0.5D - ym) / 128.0D + offset + jag * jn;
			double v = depth * factor;
			double raw = 4.0D * (v > 0.0D ? v : v * 0.25D);
			double s = raw;
			if (raw > -1.6D && raw < 1.6D) s += base3d.get(bx, ym * 0.5D, bz) * 1.4D;
			if (y > 244) s += (-2.5D - s) * Choose.smooth(244, 256, y);
			if (y < 5) s = Math.max(s, 3.0D);
			double f = s;
			if (s > 0.0D && y >= 5) {
				int my = (int) ym - SHIFT; // modern y for the cave noises
				double cave = entrance(bx, my, bz, region);
				if (s >= 1.5625D) {
					cave = Math.min(cave, cheese(bx, my, bz));
					cave = Math.min(cave, spaghetti(bx, my, bz, r));
					if (toggle > -0.1D && my < 130) cave = Math.min(cave, noodle(bx, my, bz));
				}
				f = Math.min(s, cave);
			}
			sloped[base + k] = s;
			fin[base + k] = f;
		}
	}

	/** Big caverns, more common in layers. */
	double cheese(int x, int y, int z) {
		double l = caveLayer.get(x, y * 8.0D, z);
		return 0.27D + cheese.get(x, y * 0.6667D, z) + 0.9D * l * l;
	}

	/** Long winding tunnels where two noises are both near zero. */
	double spaghetti(int x, int y, int z, double r) {
		double a = Math.abs(spag1.get(x / r, y / r, z / r)) * r, b = Math.abs(spag2.get(x / r, y / r, z / r)) * r;
		double thick = 0.09D + 0.025D * spagThick.get(x, y, z);
		return (Math.max(a, b) - thick) * 9.0D;
	}

	/** Cave entrances: wider tunnels that may reach the surface. */
	double entrance(int x, int y, int z, double region) {
		if (region < 0.15D || y < -40) return 10.0D;
		double a = Math.abs(ent1.get(x, y * 1.4D, z)), b = Math.abs(ent2.get(x, y * 1.4D, z));
		return (Math.max(a, b) - 0.09D * Math.min(1.0D, (region - 0.15D) * 4.0D)) * 9.0D;
	}

	/** Thin noodle caves. */
	double noodle(int x, int y, int z) {
		double a = Math.abs(nood1.get(x * 2.0D, y * 2.0D, z * 2.0D)), b = Math.abs(nood2.get(x * 2.0D, y * 2.0D, z * 2.0D));
		return (Math.max(a, b) - 0.05D) * 9.0D;
	}

	static final class Choose {
		static double smooth(double a, double b, double v) {
			return Climate.smooth(a, b, v);
		}
	}
}
