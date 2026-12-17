package borealis.client.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Works out where Minecraft 1.12 put the ores in a chunk, from the world seed.
 *
 * It follows the order of ChunkGeneratorOverworld.populate: seed the chunk's
 * random generator, (structures), water lake, lava lake, 8 dungeon attempts,
 * then the biome decorator, whose first job is the ores: dirt, gravel,
 * diorite, granite, andesite, coal, iron, gold, redstone, diamond, lapis (and
 * 20 extra gold veins in mesas). Each vein is WorldGenMinable's exact shape.
 *
 * Lakes and dungeons use a different amount of random numbers depending on
 * whether they really generated; that is checked against the blocks the client
 * has. Structures (mineshafts, villages...) also use random numbers and aren't
 * simulated; when ores you can see don't match, {@link #search} tries other
 * starting points until they do.
 */
public final class OreSim {

	public static final int COAL = 0, IRON = 1, GOLD = 2, REDSTONE = 3, DIAMOND = 4, LAPIS = 5;
	public static final String[] NAMES = { "Coal", "Iron", "Gold", "Redstone", "Diamond", "Lapis" };

	/** Size, count, min y, max y of the veins before the ores (only their random numbers matter). */
	private static final int[][] FILLER = { { 33, 10, 0, 256 }, { 33, 8, 0, 256 }, { 33, 10, 0, 80 }, { 33, 10, 0, 80 }, { 33, 10, 0, 80 } };
	/** Size, count, min y, max y for coal, iron, gold, redstone, diamond. */
	private static final int[][] ORES = { { 17, 20, 0, 128 }, { 9, 20, 0, 64 }, { 9, 2, 0, 32 }, { 8, 8, 0, 16 }, { 8, 1, 0, 16 } };

	private OreSim() {
	}

	/** One predicted ore block. */
	public static final class Ore {
		public final int x, y, z, type;

		Ore(int x, int y, int z, int type) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.type = type;
		}
	}

	/** The result for one chunk's population. */
	public static final class Result {
		public final int cx, cz;
		public final List<Ore> ores = new ArrayList<Ore>();
		/** Ores the client can see that this chunk's area should explain, and how many it does. */
		public int seen, matched;
		/** 0 not checked yet, 1 matches what you can see, 2 doesn't match (search running/failed), 3 nothing to check against. */
		public int status;
		/** Random steps before the ores: what the simulation worked out, and what's in use. */
		public int baseSteps, steps;

		Result(int cx, int cz) {
			this.cx = cx;
			this.cz = cz;
		}
	}

	// ---- world checks -----------------------------------------------------------------------

	private static boolean solid(World w, BlockPos p) {
		return w.getBlockState(p).getMaterial().isSolid();
	}

	private static boolean air(World w, BlockPos p) {
		return w.isAirBlock(p);
	}

	/** Type of an ore block (lit redstone too), or -1. */
	public static int oreType(Block b) {
		if (b == Blocks.COAL_ORE) return COAL;
		if (b == Blocks.IRON_ORE) return IRON;
		if (b == Blocks.GOLD_ORE) return GOLD;
		if (b == Blocks.REDSTONE_ORE || b == Blocks.LIT_REDSTONE_ORE) return REDSTONE;
		if (b == Blocks.DIAMOND_ORE) return DIAMOND;
		if (b == Blocks.LAPIS_ORE) return LAPIS;
		return -1;
	}

	/** Could an ore have been placed here: natural stone, or an ore now (anti-xray may show either). */
	private static boolean wasStone(World w, int x, int y, int z) {
		Block b = w.getBlockState(new BlockPos(x, y, z)).getBlock();
		return b == Blocks.STONE || oreType(b) >= 0 || b == Blocks.EMERALD_ORE || b == Blocks.MONSTER_EGG;
	}

	// ---- populate, up to the ores -------------------------------------------------------------

	/** The chunk's random generator, seeded the way populate() does. */
	public static OreRandom chunkRandom(long worldSeed, int cx, int cz) {
		OreRandom r = new OreRandom(worldSeed);
		long k = r.nextLong() / 2L * 2L + 1L;
		long l = r.nextLong() / 2L * 2L + 1L;
		r.setSeed((long) cx * k + (long) cz * l ^ worldSeed);
		r.steps = 0;
		return r;
	}

	/** Lakes and dungeons: uses random numbers the way they did when the chunk was made. */
	private static void beforeOres(World w, OreRandom r, int cx, int cz, Biome biome) {
		BlockPos base = new BlockPos(cx * 16, 0, cz * 16);
		// water lake
		if (biome != Biomes.DESERT && biome != Biomes.DESERT_HILLS && r.nextInt(4) == 0) {
			int x = r.nextInt(16) + 8, y = r.nextInt(256), z = r.nextInt(16) + 8;
			lake(w, r, base.add(x, y, z), false);
		}
		// lava lake
		if (r.nextInt(8) == 0) {
			int x = r.nextInt(16) + 8;
			int y = r.nextInt(r.nextInt(248) + 8);
			int z = r.nextInt(16) + 8;
			if (y < 63 || r.nextInt(10) == 0) lake(w, r, base.add(x, y, z), true);
		}
		// dungeons
		for (int i = 0; i < 8; i++) {
			int x = r.nextInt(16) + 8, y = r.nextInt(256), z = r.nextInt(16) + 8;
			dungeon(w, r, base.add(x, y, z));
		}
	}

	/** WorldGenLakes: the shape always uses the same amount; lava lakes use more if they really generated. */
	private static void lake(World w, OreRandom r, BlockPos pos, boolean lava) {
		for (pos = pos.add(-8, 0, -8); pos.getY() > 5 && air(w, pos); pos = pos.down())
			;
		if (pos.getY() <= 4) return;
		pos = pos.down(4);
		boolean[] shape = new boolean[2048];
		int n = r.nextInt(4) + 4;
		for (int j = 0; j < n; ++j) {
			double d0 = r.nextDouble() * 6.0D + 3.0D;
			double d1 = r.nextDouble() * 4.0D + 2.0D;
			double d2 = r.nextDouble() * 6.0D + 3.0D;
			double d3 = r.nextDouble() * (16.0D - d0 - 2.0D) + 1.0D + d0 / 2.0D;
			double d4 = r.nextDouble() * (8.0D - d1 - 4.0D) + 2.0D + d1 / 2.0D;
			double d5 = r.nextDouble() * (16.0D - d2 - 2.0D) + 1.0D + d2 / 2.0D;
			if (!lava) continue; // water lakes never use more random numbers: the shape isn't needed
			for (int a = 1; a < 15; ++a) {
				for (int b = 1; b < 15; ++b) {
					for (int c = 1; c < 7; ++c) {
						double e0 = (a - d3) / (d0 / 2.0D), e1 = (c - d4) / (d1 / 2.0D), e2 = (b - d5) / (d2 / 2.0D);
						if (e0 * e0 + e1 * e1 + e2 * e2 < 1.0D) shape[(a * 16 + b) * 8 + c] = true;
					}
				}
			}
		}
		if (!lava) return;
		// was it allowed here? (same checks as the game; the world now stands in for the world then)
		for (int x = 0; x < 16; ++x) {
			for (int z = 0; z < 16; ++z) {
				for (int y = 0; y < 8; ++y) {
					if (!edge(shape, x, z, y)) continue;
					IBlockState s = w.getBlockState(pos.add(x, y, z));
					Material m = s.getMaterial();
					if (y >= 4 && m.isLiquid()) return;
					if (y < 4 && !m.isSolid() && s.getBlock() != Blocks.LAVA && s.getBlock() != Blocks.FLOWING_LAVA) return;
				}
			}
		}
		// lava lakes turn some of their edge into stone, one coin flip per upper edge block
		for (int x = 0; x < 16; ++x) {
			for (int z = 0; z < 16; ++z) {
				for (int y = 4; y < 8; ++y) {
					if (edge(shape, x, z, y)) r.nextInt(2);
				}
			}
		}
	}

	private static boolean edge(boolean[] a, int x, int z, int y) {
		return !a[(x * 16 + z) * 8 + y] && (x < 15 && a[((x + 1) * 16 + z) * 8 + y] || x > 0 && a[((x - 1) * 16 + z) * 8 + y]
				|| z < 15 && a[(x * 16 + z + 1) * 8 + y] || z > 0 && a[(x * 16 + (z - 1)) * 8 + y]
				|| y < 7 && a[(x * 16 + z) * 8 + y + 1] || y > 0 && a[(x * 16 + z) * 8 + (y - 1)]);
	}

	/** WorldGenDungeons: 2 numbers always; walls, chests and the spawner only when it really generated. */
	private static void dungeon(World w, OreRandom r, BlockPos pos) {
		int j = r.nextInt(2) + 2;
		int k = -j - 1, l = j + 1;
		int k1 = r.nextInt(2) + 2;
		int l1 = -k1 - 1, i2 = k1 + 1;
		int openings = 0;
		for (int x = k; x <= l; ++x) {
			for (int y = -1; y <= 4; ++y) {
				for (int z = l1; z <= i2; ++z) {
					BlockPos p = pos.add(x, y, z);
					boolean s = solid(w, p);
					if (y == -1 && !s) return;
					if (y == 4 && !s) return;
					if ((x == k || x == l || z == l1 || z == i2) && y == 0 && air(w, p) && air(w, p.up())) ++openings;
				}
			}
		}
		if (openings < 1 || openings > 5) return;
		// it generated: one number per floor block (mossy or plain cobblestone)
		for (int x = k; x <= l; ++x) {
			for (int z = l1; z <= i2; ++z) {
				BlockPos floor = pos.add(x, -1, z);
				if (floor.getY() >= 0 && !solid(w, floor.down())) continue;
				if (solid(w, floor) && w.getBlockState(floor).getBlock() != Blocks.CHEST) r.nextInt(4);
			}
		}
		// up to two chests, three tries each
		Set<BlockPos> chests = new HashSet<BlockPos>();
		for (int c = 0; c < 2; ++c) {
			for (int t = 0; t < 3; ++t) {
				BlockPos p = new BlockPos(pos.getX() + r.nextInt(j * 2 + 1) - j, pos.getY(), pos.getZ() + r.nextInt(k1 * 2 + 1) - k1);
				boolean wasChest = w.getBlockState(p).getBlock() == Blocks.CHEST;
				if (chests.contains(p) || !(air(w, p) || wasChest)) continue;
				int walls = 0;
				for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
					BlockPos n = p.offset(f);
					if (solid(w, n) && !(w.getBlockState(n).getBlock() == Blocks.CHEST && !chests.contains(n))) ++walls;
				}
				if (walls == 1 || wasChest) {
					chests.add(p);
					r.nextLong(); // loot table seed
					break;
				}
			}
		}
		r.nextInt(4); // spawner mob
	}

	// ---- the ores ------------------------------------------------------------------------------

	/** Moves the generator past one filler vein (dirt, gravel, stone types) without working out its shape. */
	private static void skipVein(OreRandom r, int size, int minY, int maxY) {
		r.nextInt(16);
		r.nextInt(maxY - minY);
		r.nextInt(16);
		r.nextFloat();
		r.nextInt(3);
		r.nextInt(3);
		for (int i = 0; i < size; i++) r.nextDouble();
	}

	/** Receives each block of a vein. */
	interface Sink {
		void block(int x, int y, int z, int type);
	}

	/** WorldGenMinable.generate, block for block. */
	private static void vein(OreRandom r, int px, int py, int pz, int size, int type, Sink out) {
		float f = r.nextFloat() * (float) Math.PI;
		double d0 = (double) ((float) (px + 8) + MathHelper.sin(f) * (float) size / 8.0F);
		double d1 = (double) ((float) (px + 8) - MathHelper.sin(f) * (float) size / 8.0F);
		double d2 = (double) ((float) (pz + 8) + MathHelper.cos(f) * (float) size / 8.0F);
		double d3 = (double) ((float) (pz + 8) - MathHelper.cos(f) * (float) size / 8.0F);
		double d4 = (double) (py + r.nextInt(3) - 2);
		double d5 = (double) (py + r.nextInt(3) - 2);
		for (int i = 0; i < size; ++i) {
			float f1 = (float) i / (float) size;
			double d6 = d0 + (d1 - d0) * (double) f1;
			double d7 = d4 + (d5 - d4) * (double) f1;
			double d8 = d2 + (d3 - d2) * (double) f1;
			double d9 = r.nextDouble() * (double) size / 16.0D;
			double d10 = (double) (MathHelper.sin((float) Math.PI * f1) + 1.0F) * d9 + 1.0D;
			double d11 = (double) (MathHelper.sin((float) Math.PI * f1) + 1.0F) * d9 + 1.0D;
			int j = MathHelper.floor(d6 - d10 / 2.0D), k = MathHelper.floor(d7 - d11 / 2.0D), l = MathHelper.floor(d8 - d10 / 2.0D);
			int i1 = MathHelper.floor(d6 + d10 / 2.0D), j1 = MathHelper.floor(d7 + d11 / 2.0D), k1 = MathHelper.floor(d8 + d10 / 2.0D);
			for (int x = j; x <= i1; ++x) {
				double e12 = ((double) x + 0.5D - d6) / (d10 / 2.0D);
				if (e12 * e12 >= 1.0D) continue;
				for (int y = k; y <= j1; ++y) {
					double e13 = ((double) y + 0.5D - d7) / (d11 / 2.0D);
					if (e12 * e12 + e13 * e13 >= 1.0D) continue;
					for (int z = l; z <= k1; ++z) {
						double e14 = ((double) z + 0.5D - d8) / (d10 / 2.0D);
						if (e12 * e12 + e13 * e13 + e14 * e14 < 1.0D && y >= 0 && y < 256) out.block(x, y, z, type);
					}
				}
			}
		}
	}

	/** BiomeDecorator.generateOres, starting from {@code r}. Filler veins only move the generator. */
	private static void ores(OreRandom r, int cx, int cz, boolean mesa, Sink out) {
		int bx = cx * 16, bz = cz * 16;
		for (int[] v : FILLER) {
			for (int i = 0; i < v[1]; i++) skipVein(r, v[0], v[2], v[3]);
		}
		for (int t = 0; t < ORES.length; t++) {
			int[] v = ORES[t];
			for (int i = 0; i < v[1]; i++) {
				int x = bx + r.nextInt(16), y = r.nextInt(v[3] - v[2]) + v[2], z = bz + r.nextInt(16);
				vein(r, x, y, z, v[0], t, out);
			}
		}
		// lapis: centred around y 16
		int x = bx + r.nextInt(16), y = r.nextInt(16) + r.nextInt(16) + 16 - 16, z = bz + r.nextInt(16);
		vein(r, x, y, z, 7, LAPIS, out);
		if (mesa) { // mesas: 20 extra gold veins between y 32 and 80
			for (int i = 0; i < 20; i++) {
				int gx = bx + r.nextInt(16), gy = r.nextInt(48) + 32, gz = bz + r.nextInt(16);
				vein(r, gx, gy, gz, 9, GOLD, out);
			}
		}
	}

	private static long key(int x, int y, int z) {
		return ((long) (x & 0x3FFFFFF) << 34) | ((long) (z & 0x3FFFFFF) << 8) | (y & 0xFF);
	}

	// ---- running it --------------------------------------------------------------------------

	/** Biome the game used for this chunk's decoration. */
	private static Biome biomeOf(World w, int cx, int cz) {
		return w.getBiome(new BlockPos(cx * 16 + 16, 0, cz * 16 + 16));
	}

	/**
	 * The ores the client knows about that only this chunk's population can explain. With
	 * anti-xray only ores touching air are real; when there are too few of those and the area
	 * doesn't look filled with fake ores, every known ore is used.
	 */
	private static Map<Long, Integer> seenCore(World w, int cx, int cz) {
		Map<Long, Integer> exposed = new HashMap<Long, Integer>(), all = new HashMap<Long, Integer>();
		scanCore(w, cx, cz, exposed, all);
		if (exposed.size() >= 6 || all.size() > 400) return exposed; // enough to go on, or fake-ore anti-xray
		return all;
	}

	private static void scanCore(World w, int cx, int cz, Map<Long, Integer> m, Map<Long, Integer> all) {
		int x0 = cx * 16 + 11, z0 = cz * 16 + 11;
		for (int x = x0; x < x0 + 10; x++) {
			for (int z = z0; z < z0 + 10; z++) {
				for (int y = 1; y < 128; y++) {
					BlockPos p = new BlockPos(x, y, z);
					int t = oreType(w.getBlockState(p).getBlock());
					if (t < 0) continue;
					all.put(key(x, y, z), t);
					boolean open = false;
					for (EnumFacing f : EnumFacing._VALUES) {
						Material mt = w.getBlockState(p.offset(f)).getMaterial();
						if (mt == Material.AIR || mt.isLiquid()) {
							open = true;
							break;
						}
					}
					if (open) m.put(key(x, y, z), t);
				}
			}
		}
	}

	private static boolean inCore(int x, int z, int cx, int cz) {
		int lx = x - cx * 16 - 11, lz = z - cz * 16 - 11;
		return lx >= 0 && lx < 10 && lz >= 0 && lz < 10;
	}

	/**
	 * Simulates chunk (cx, cz)'s population. Needs chunks cx..cx+1, cz..cz+1 loaded.
	 * {@code steps} below 0 = work it out; otherwise start the ores after that many random steps.
	 */
	public static Result simulate(final World w, long seed, final int cx, final int cz, int steps) {
		final Result res = new Result(cx, cz);
		Biome biome = biomeOf(w, cx, cz);
		OreRandom r = chunkRandom(seed, cx, cz);
		beforeOres(w, r, cx, cz, biome);
		res.baseSteps = r.steps;
		if (steps >= 0 && steps != r.steps) {
			r = chunkRandom(seed, cx, cz);
			for (int i = 0; i < steps; i++) r.step();
		}
		res.steps = r.steps;
		final Map<Long, Integer> seen = seenCore(w, cx, cz);
		final Set<Long> placed = new HashSet<Long>();
		ores(r, cx, cz, biome instanceof net.minecraft.world.biome.BiomeMesa, new Sink() {
			public void block(int x, int y, int z, int type) {
				long k = key(x, y, z);
				if (placed.contains(k)) return; // an earlier vein already took this block
				if (!wasStone(w, x, y, z)) return; // air, dirt, gravel... (or mined since)
				placed.add(k);
				res.ores.add(new Ore(x, y, z, type));
				Integer s = seen.get(k);
				if (s != null && s == type) res.matched++;
			}
		});
		res.seen = seen.size();
		res.status = res.seen < 3 ? 3 : res.matched * 10 >= res.seen * 6 ? 1 : 2;
		return res;
	}

	/** Searches for the starting point that explains the ores you can see. */
	public static final class Search {
		final long seed;
		final int cx, cz, end;
		final Map<Long, Integer> seen;
		final boolean mesa;
		final OreRandom cursor;
		final OreRandom work = new OreRandom(0);
		public int best = -1, bestScore = -1;
		public boolean done;

		public Search(World w, long seed, int cx, int cz, int around) {
			this.seed = seed;
			this.cx = cx;
			this.cz = cz;
			this.seen = seenCore(w, cx, cz);
			this.mesa = biomeOf(w, cx, cz) instanceof net.minecraft.world.biome.BiomeMesa;
			int from = Math.max(0, around - 400);
			this.end = around + 4000;
			cursor = chunkRandom(seed, cx, cz);
			for (int i = 0; i < from; i++) cursor.step();
		}

		/** Tries starting points until {@code budgetMs} is used up. True when finished. */
		public boolean run(double budgetMs) {
			double until = Clock.ms() + budgetMs;
			final int[] score = new int[1];
			final Set<Long> placed = new HashSet<Long>();
			while (!done && Clock.ms() < until) {
				if (cursor.steps > end || seen.size() < 3) {
					done = true;
					break;
				}
				for (int n = 0; n < 8 && cursor.steps <= end; n++) {
					work.copyFrom(cursor);
					score[0] = 0;
					placed.clear();
					ores(work, cx, cz, mesa, new Sink() {
						public void block(int x, int y, int z, int type) {
							if (!inCore(x, z, cx, cz)) return;
							long k = key(x, y, z);
							if (!placed.add(k)) return;
							Integer s = seen.get(k);
							if (s != null && s == type) score[0]++;
						}
					});
					if (score[0] > bestScore) {
						bestScore = score[0];
						best = cursor.steps;
						if (bestScore == seen.size()) done = true; // explains everything
					}
					cursor.step();
				}
			}
			return done;
		}

		/** Good enough to trust. */
		public boolean found() {
			return best >= 0 && bestScore >= 3 && bestScore * 10 >= seen.size() * 6;
		}
	}
}
