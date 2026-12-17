package borealis.client.module.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.module.render.Xray;
import borealis.client.settings.Setting;
import borealis.client.util.Clock;
import borealis.client.util.CommandModule;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import borealis.client.util.WaypointManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;

/**
 * Works out a server's world seed from where its structures are.
 *
 * Temples (desert, jungle, witch hut, igloo) and villages are placed one per
 * 32x32-chunk region, at a spot picked by a random generator seeded with the
 * region and the world seed. So every structure you find tells something about
 * the seed:
 *  1. each one fixes 6 of the lowest 20 bits: try all 2^20 and keep the fits;
 *  2. for those, try all 2^28 higher bits: this gives the 48-bit structure seed;
 *  3. the last 16 bits: worlds made with a random seed can only have one
 *     value (Minecraft makes the seed with Random.nextLong); typed seeds are
 *     checked by generating biomes and comparing them with the ones you saw.
 *
 * Find about 6 structures (it spots them by itself as you fly around). The
 * seed goes straight to Xray for ore prediction.
 */
public class SeedCracker extends Module implements CommandModule {

	public static SeedCracker INSTANCE;

	private final Setting version = addMode("World made in", "1.12", "1.12", "1.13 - 1.17", "1.18 +");
	private final Setting scan = addCheck("Find structures by itself", true);
	private final Setting autoStart = addCheck("Start when enough are found", true);
	private final Setting needed = addSlider("Structures to start with", 6, 3, 10, true);
	private final Setting show = addCheck("Mark found structures", true);
	private final Setting toXray = addCheck("Give the seed to Xray", true);

	static final int DESERT = 0, JUNGLE = 1, SWAMP = 2, IGLOO = 3, VILLAGE = 4;
	static final String[] NAMES = { "desert temple", "jungle temple", "witch hut", "igloo", "village" };

	/** A structure: type and the chunk it started in. */
	static final class Found {
		final int type, cx, cz;

		Found(int type, int cx, int cz) {
			this.type = type;
			this.cx = cx;
			this.cz = cz;
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof Found && ((Found) o).type == type && ((Found) o).cx == cx && ((Found) o).cz == cz;
		}

		@Override
		public int hashCode() {
			return (type * 31 + cx) * 31 + cz;
		}
	}

	private final Set<Found> found = new LinkedHashSet<Found>();
	private final Set<Long> scanned = new HashSet<Long>();
	private String world = "";

	public SeedCracker() {
		super("SeedCracker", "Finds the server's world seed from where its structures are", Category.BAGEL);
		INSTANCE = this;
	}

	// ---- placement rules by version -------------------------------------------------------------

	private int salt(int type) {
		String v = version.getValString();
		if (type == VILLAGE) return 10387312;
		if (v.equals("1.12")) return 14357617; // 1.12: all temples share one
		return type == DESERT ? 14357617 : type == IGLOO ? 14357618 : type == JUNGLE ? 14357619 : 14357620;
	}

	private int spacing(int type) {
		return type == VILLAGE && version.getValString().equals("1.18 +") ? 34 : 32;
	}

	private static int floorDiv(int a, int b) {
		return a >= 0 ? a / b : -((-a + b - 1) / b);
	}

	// ---- finding structures --------------------------------------------------------------------

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		String w = WaypointManager.currentWorldKey();
		if (!w.equals(world)) {
			world = w;
			load();
		}
		if (mc.player.dimension == 0 && scan.getValBoolean() && job == null) scanSome();
		if (job != null) {
			job.run(14);
			if (job.done) finishJob();
		} else if (autoStart.getValBoolean() && result == null && usable() >= needed.getValDouble() && !failedWith(usable())) {
			start(false);
		}
	}

	private int lastFailedCount = -1;

	private boolean failedWith(int n) {
		return n == lastFailedCount;
	}

	private int usable() {
		int n = 0;
		for (Found f : found) if (f.type != VILLAGE || !version.getValString().equals("1.18 +")) n++;
		return n;
	}

	/** Looks through a few new chunks for structure blocks (y 48 to 111). */
	private void scanSome() {
		int pcx = mc.player.chunkCoordX, pcz = mc.player.chunkCoordZ, r = 8, done = 0;
		double until = Clock.ms() + 3;
		for (int ring = 0; ring <= r && done < 4 && Clock.ms() < until; ring++) {
			for (int dx = -ring; dx <= ring && done < 4; dx++) {
				for (int dz = -ring; dz <= ring && done < 4; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					long k = ((long) (pcx + dx) << 32) ^ ((pcz + dz) & 0xFFFFFFFFL);
					if (scanned.contains(k)) continue;
					Chunk c = mc.world.getChunkProvider().getLoadedChunk(pcx + dx, pcz + dz);
					if (c == null || c.isEmpty()) continue;
					scanned.add(k);
					scanChunk(c);
					done++;
				}
			}
		}
		if (scanned.size() > 20000) scanned.clear();
	}

	private void scanChunk(Chunk c) {
		ExtendedBlockStorage[] secs = c.getBlockStorageArray();
		for (int si = 3; si <= 6; si++) {
			ExtendedBlockStorage s = secs[si];
			if (s == null || s.isEmpty()) continue;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						IBlockState st = s.get(x, y, z);
						Block b = st.getBlock();
						int wx = c.xPosition * 16 + x, wy = si * 16 + y, wz = c.zPosition * 16 + z;
						if (b == Blocks.STAINED_HARDENED_CLAY && st.getValue(BlockColored.COLOR) == EnumDyeColor.BLUE) desert(wx, wy, wz);
						else if (b == Blocks.DISPENSER) jungle(wx, wy, wz);
						else if (b == Blocks.CAULDRON) swamp(wx, wy, wz);
						else if (b == Blocks.FURNACE) igloo(wx, wy, wz);
						else if (b == Blocks.WATER || b == Blocks.FLOWING_WATER) well(wx, wy, wz);
					}
				}
			}
		}
	}

	private Block at(int x, int y, int z) {
		return mc.world.getBlockState(new BlockPos(x, y, z)).getBlock();
	}

	private int count(int x, int y, int z, int r, Block want) {
		int n = 0;
		for (int dx = -r; dx <= r; dx++)
			for (int dy = -r; dy <= r; dy++)
				for (int dz = -r; dz <= r; dz++)
					if (at(x + dx, y + dy, z + dz) == want) n++;
		return n;
	}

	/** The blue terracotta in the middle of the floor sits 10 blocks in from the chunk corner. */
	private void desert(int x, int y, int z) {
		if (((x - 10) & 15) != 0 || ((z - 10) & 15) != 0) return;
		int orange = 0;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				IBlockState s = mc.world.getBlockState(new BlockPos(x + dx, y, z + dz));
				if (s.getBlock() == Blocks.STAINED_HARDENED_CLAY && s.getValue(BlockColored.COLOR) == EnumDyeColor.ORANGE) orange++;
			}
		}
		if (orange >= 4) add(new Found(DESERT, floorDiv(x - 10, 16), floorDiv(z - 10, 16)));
	}

	/** Dispenser traps, mossy cobblestone and tripwire: the whole temple fits in its start chunk. */
	private void jungle(int x, int y, int z) {
		if (count(x, y, z, 3, Blocks.MOSSY_COBBLESTONE) < 3) return;
		if (count(x, y, z, 6, Blocks.TRIPWIRE_HOOK) + count(x, y, z, 6, Blocks.LEVER) == 0) return;
		add(new Found(JUNGLE, x >> 4, z >> 4));
	}

	/** The witch's cauldron, in a spruce hut with a flower pot. */
	private void swamp(int x, int y, int z) {
		boolean spruce = false;
		for (int dx = -1; dx <= 1 && !spruce; dx++) {
			for (int dz = -1; dz <= 1 && !spruce; dz++) {
				IBlockState s = mc.world.getBlockState(new BlockPos(x + dx, y - 1, z + dz));
				spruce = s.getBlock() == Blocks.PLANKS && s.getValue(BlockPlanks.VARIANT) == BlockPlanks.EnumType.SPRUCE;
			}
		}
		if (!spruce || count(x, y, z, 4, Blocks.FLOWER_POT) == 0) return;
		add(new Found(SWAMP, x >> 4, z >> 4));
	}

	/** Furnace, crafting table and bed under a snow dome. */
	private void igloo(int x, int y, int z) {
		if (count(x, y, z, 4, Blocks.CRAFTING_TABLE) == 0 || count(x, y, z, 4, Blocks.BED) == 0) return;
		if (count(x, y + 2, z, 3, Blocks.SNOW) < 6) return;
		add(new Found(IGLOO, x >> 4, z >> 4));
	}

	/** A village well (1.12): 2x2 water ringed with cobblestone, 4 blocks in from the chunk corner. */
	private void well(int x, int y, int z) {
		if (!version.getValString().equals("1.12")) return; // newer villages have no fixed well
		if (((x - 4) & 15) != 0 || ((z - 4) & 15) != 0) return;
		for (int dx = 0; dx <= 1; dx++)
			for (int dz = 0; dz <= 1; dz++)
				if (mc.world.getBlockState(new BlockPos(x + dx, y, z + dz)).getMaterial() != Material.WATER) return;
		int[][] ring = { { -1, 0 }, { -1, 1 }, { 2, 0 }, { 2, 1 }, { 0, -1 }, { 1, -1 }, { 0, 2 }, { 1, 2 } };
		for (int[] r : ring) if (at(x + r[0], y, z + r[1]) != Blocks.COBBLESTONE) return;
		add(new Found(VILLAGE, floorDiv(x - 4, 16), floorDiv(z - 4, 16)));
	}

	private void add(Found f) {
		int sp = spacing(f.type), off = 24 + (sp - 32);
		int ox = f.cx - floorDiv(f.cx, sp) * sp, oz = f.cz - floorDiv(f.cz, sp) * sp;
		if (ox >= off || oz >= off) return; // can't be a structure start there: a false match
		for (Found o : found) {
			// one temple per region (in 1.12 they share it); keep the first
			if (o.type != VILLAGE && f.type != VILLAGE && floorDiv(o.cx, 32) == floorDiv(f.cx, 32) && floorDiv(o.cz, 32) == floorDiv(f.cz, 32)
					&& version.getValString().equals("1.12")) return;
		}
		if (found.add(f)) {
			PlayerUtil.chat("§bSeedCracker: §7found a §f" + NAMES[f.type] + "§7 (chunk " + f.cx + ", " + f.cz + "). " + found.size()
					+ " so far" + (found.size() < needed.getValDouble() ? ", " + ((int) needed.getValDouble() - found.size()) + " more to go" : ""));
			save();
		}
	}

	// ---- saving -----------------------------------------------------------------------------------

	private void save() {
		StringBuilder sb = new StringBuilder();
		for (Found f : found) sb.append(f.type).append(',').append(f.cx).append(',').append(f.cz).append(';');
		Borealis.instance.extra.put("crack.found." + world, sb.toString());
	}

	private void load() {
		found.clear();
		scanned.clear();
		job = null;
		result = null;
		lastFailedCount = -1;
		String v = Borealis.instance.extra.get("crack.found." + world);
		if (v == null) return;
		for (String p : v.split(";")) {
			String[] a = p.split(",");
			if (a.length != 3) continue;
			try {
				found.add(new Found(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])));
			} catch (NumberFormatException ignored) {
			}
		}
		String r = Borealis.instance.extra.get("crack.seed." + world);
		if (r != null) {
			try {
				result = Long.parseLong(r);
			} catch (NumberFormatException ignored) {
			}
		}
	}

	// ---- cracking -----------------------------------------------------------------------------------

	private Crack job;
	private Long result;

	private void start(boolean loud) {
		List<int[]> rules = new ArrayList<int[]>(); // salt, spacing, region x, region z, offset x, offset z
		for (Found f : found) {
			if (f.type == VILLAGE && version.getValString().equals("1.18 +")) continue;
			int sp = spacing(f.type);
			int rx = floorDiv(f.cx, sp), rz = floorDiv(f.cz, sp);
			rules.add(new int[] { salt(f.type), sp, rx, rz, f.cx - rx * sp, f.cz - rz * sp });
		}
		if (rules.size() < 3) {
			if (loud) PlayerUtil.chat("§cSeedCracker: find at least 3 structures first (about 6 for one answer)");
			return;
		}
		job = new Crack(rules);
		PlayerUtil.chat("§bSeedCracker: §7working it out from " + rules.size() + " structures. This can take a minute.");
	}

	private void finishJob() {
		Crack c = job;
		job = null;
		if (c.full.size() == 1) {
			long seed = c.full.get(0);
			result = seed;
			Borealis.instance.extra.put("crack.seed." + world, Long.toString(seed));
			PlayerUtil.chat("§aSeedCracker: the seed is §f" + seed + (c.verified ? " §7(checked against the biomes you saw)"
					: " §7(most likely: it's the only one Minecraft could have picked by itself; a typed seed can't be checked for " + version.getValString() + ")"));
			if (toXray.getValBoolean() && version.getValString().equals("1.12") && Xray.INSTANCE != null) {
				Xray.INSTANCE.useSeed(seed);
				PlayerUtil.chat("§7Sent to Xray: hidden ores are being predicted now.");
			}
		} else if (c.full.size() > 1) {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < c.full.size() && i < 5; i++) sb.append(i > 0 ? ", " : "").append(c.full.get(i));
			PlayerUtil.chat("§eSeedCracker: " + c.full.size() + " possible seeds: §f" + sb + "§e. Find another structure to narrow it down"
					+ (version.getValString().equals("1.12") ? "." : " (newer worlds need about 12 to be sure)."));
			lastFailedCount = usable();
		} else if (!c.structureSeeds.isEmpty()) {
			PlayerUtil.chat("§eSeedCracker: structure seed (lowest 48 bits) §f" + c.structureSeeds.get(0)
					+ (c.structureSeeds.size() > 1 ? " §e(+" + (c.structureSeeds.size() - 1) + " more)" : "")
					+ "§e, but the full seed couldn't be pinned down" + (version.getValString().equals("1.12") ? "" : " (biome check only works for 1.12 worlds)") + ".");
			lastFailedCount = usable();
		} else {
			PlayerUtil.chat("§cSeedCracker: no seed fits these structures. Check \"World made in\", or one of them was a lookalike (.crack list / .crack remove).");
			lastFailedCount = usable();
		}
	}

	/** The whole search, a slice at a time so the game keeps running. */
	final class Crack {
		final int n;
		final int[] salt, sp, rx, rz, ox, oz;
		final List<Integer> lows = new ArrayList<Integer>();
		final List<Long> structureSeeds = new ArrayList<Long>();
		final List<Long> full = new ArrayList<Long>();
		boolean done, verified;
		int stage = 1, low, lowIndex, high;
		int[] baseLo, baseMid, baseHi; // structure constants + low bits, as 16-bit limbs
		int structIndex, upper;
		int[][] samples;

		Crack(List<int[]> rules) {
			n = rules.size();
			salt = new int[n];
			sp = new int[n];
			rx = new int[n];
			rz = new int[n];
			ox = new int[n];
			oz = new int[n];
			for (int i = 0; i < n; i++) {
				int[] r = rules.get(i);
				salt[i] = r[0];
				sp[i] = r[1];
				rx[i] = r[2];
				rz[i] = r[3];
				ox[i] = r[4];
				oz[i] = r[5];
			}
		}

		/** (region x * A + region z * B + salt) mod 2^48 for structure i. */
		private long constant(int i) {
			return ((long) rx[i] * 341873128712L + (long) rz[i] * 132897987541L + salt[i]) & 0xFFFFFFFFFFFFL;
		}

		int progress() {
			if (stage == 1) return low * 25 / (1 << 20);
			if (stage == 2) return 25 + (int) ((lowIndex + high / (double) (1 << 28)) * 60 / Math.max(1, lows.size()));
			if (quickIndex < structureSeeds.size()) return 85 + quickIndex * 14 / Math.max(1, structureSeeds.size());
			return 99;
		}

		void run(double ms) {
			double until = Clock.ms() + ms;
			while (!done && Clock.ms() < until) {
				if (stage == 1) stage1(until);
				else if (stage == 2) stage2(until);
				else stage3(until);
			}
		}

		// stage 1: the low 20 bits decide each offset modulo 8 (the bound 24 is a multiple of 8)
		void stage1(double until) {
			int[] cst = new int[n];
			for (int i = 0; i < n; i++) cst[i] = (int) (constant(i) & 0xFFFFF);
			// low 20 bits of the multiplier; the products fit exactly in a double
			final double mul = 0xCE66D, two20 = 1 << 20;
			while (low < (1 << 20) && Clock.ms() < until) {
				for (int k = 0; k < 4096 && low < (1 << 20); k++, low++) {
					boolean ok = true;
					for (int i = 0; i < n && ok; i++) {
						if (sp[i] - 8 != 24) continue; // only bound-24 placements can be checked this way
						int s = ((low + cst[i]) & 0xFFFFF) ^ 0xCE66D; // low 20 bits of the scrambled seed
						double p1 = s * mul + 11;
						int s1 = (int) (p1 - Math.floor(p1 / two20) * two20);
						double p2 = s1 * mul + 11;
						int s2 = (int) (p2 - Math.floor(p2 / two20) * two20);
						ok = ((s1 >>> 17) & 7) == (ox[i] & 7) && ((s2 >>> 17) & 7) == (oz[i] & 7);
					}
					if (ok) lows.add(low);
				}
			}
			if (low >= (1 << 20)) {
				stage = 2;
				lowIndex = 0;
				high = 0;
				if (lows.isEmpty()) done = true;
				else prepareLow();
			}
		}

		void prepareLow() {
			baseLo = new int[n];
			baseMid = new int[n];
			baseHi = new int[n];
			int l = lows.get(lowIndex);
			for (int i = 0; i < n; i++) {
				long c = (constant(i) + l) & 0xFFFFFFFFFFFFL;
				baseLo[i] = (int) (c & 0xFFFF);
				baseMid[i] = (int) ((c >>> 16) & 0xFFFF);
				baseHi[i] = (int) ((c >>> 32) & 0xFFFF);
			}
		}

		/** Does structure i land on its offsets for this choice of high bits? (limb maths: fast in the browser) */
		private boolean fits(int i, int h) {
			int a0 = baseLo[i];
			int a1 = baseMid[i] + ((h & 0xFFF) << 4);
			int a2 = (baseHi[i] + (h >>> 12) + (a1 >>> 16)) & 0xFFFF;
			a1 &= 0xFFFF;
			// Random.setSeed scrambles with the multiplier
			int s0 = a0 ^ 0xE66D, s1 = a1 ^ 0xDEEC, s2 = a2 ^ 0x0005;
			int bound = sp[i] - 8;
			for (int step = 0; step < 2; step++) {
				double p0 = s0 * 58989.0 + 11.0;
				double c0 = Math.floor(p0 / 65536.0);
				double p1 = s0 * 57068.0 + s1 * 58989.0 + c0;
				double c1 = Math.floor(p1 / 65536.0);
				double p2 = s0 * 5.0 + s1 * 57068.0 + s2 * 58989.0 + c1;
				s0 = (int) (p0 - c0 * 65536.0);
				s1 = (int) (p1 - c1 * 65536.0);
				s2 = (int) (p2 - Math.floor(p2 / 65536.0) * 65536.0);
				int r = ((s2 << 16) | s1) >>> 1;
				if (r % bound != (step == 0 ? ox[i] : oz[i])) return false;
			}
			return true;
		}

		// stage 2: the other 28 bits, for every low part that fitted
		void stage2(double until) {
			while (Clock.ms() < until) {
				int end = Math.min(1 << 28, high + 65536);
				for (int h = high; h < end; h++) {
					boolean ok = true;
					for (int i = 0; i < n && ok; i++) ok = fits(i, h);
					if (ok && structureSeeds.size() < 200000) structureSeeds.add(((long) h << 20) | lows.get(lowIndex));
				}
				high = end;
				if (high >= (1 << 28)) {
					lowIndex++;
					high = 0;
					if (lowIndex >= lows.size()) {
						stage = 3;
						structIndex = 0;
						upper = 0;
						if (structureSeeds.isEmpty()) done = true;
						else quickUpper();
						return;
					}
					prepareLow();
				}
			}
		}

		/**
		 * Stage 3, part 1: the top 16 bits the quick way, for every structure seed. A seed Minecraft
		 * picked itself is Random.nextLong(), and only one top part fits that; a word typed as the
		 * seed becomes a 32-bit number. In 1.12 each guess is checked against the biomes you saw.
		 */
		boolean canCheck;
		int quickIndex;

		void quickUpper() {
			samples = biomeSamples();
			canCheck = version.getValString().equals("1.12") && samples.length >= 4;
			System.out.println("[SeedCracker] " + structureSeeds.size() + " structure seeds, " + samples.length + " biome samples");
			quickIndex = 0;
		}

		private void guesses(long s48, List<Long> out) {
			int b = (int) s48;
			// bits 32-47 of the seed are a's low 16 bits (minus one if b is negative), and those are
			// bits 16-31 of the state before: checkable with 32-bit maths alone (fast in the browser)
			int want = (int) (((s48 >>> 32) + (b < 0 ? 1 : 0)) & 0xFFFF);
			int hi16 = (b & 0xFFFF) << 16;
			for (int t = 0; t < 65536; t++) {
				int s1low = ((hi16 | t) - 11) * 0x5BCB1365; // the inverse multiplier, mod 2^32
				if (((s1low >>> 16) & 0xFFFF) != want) continue;
				long state2 = (((long) b & 0xFFFFFFFFL) << 16) | t;
				long state1 = ((state2 - 0xBL) * 0xDFE05BCB1365L) & 0xFFFFFFFFFFFFL;
				int a = (int) (state1 >>> 16);
				long seed = ((long) a << 32) + b;
				if ((seed & 0xFFFFFFFFFFFFL) == s48 && !out.contains(seed)) out.add(seed);
			}
			long asInt = (long) (int) s48;
			if ((asInt & 0xFFFFFFFFFFFFL) == s48 && !out.contains(asInt)) out.add(asInt);
		}

		void stage3(double until) {
			if (quickIndex < structureSeeds.size()) { // part 1: quick guesses
				List<Long> g = new ArrayList<Long>();
				while (quickIndex < structureSeeds.size() && Clock.ms() < until) {
					g.clear();
					guesses(structureSeeds.get(quickIndex++), g);
					for (long seed : g) {
						if (!canCheck) {
							if (full.size() < 5000) full.add(seed);
						} else if (biomesMatch(seed)) {
							full.add(seed);
							verified = true;
						}
					}
				}
				if (quickIndex < structureSeeds.size()) return;
				System.out.println("[SeedCracker] quick guesses done: " + full.size() + (verified ? " verified" : " unverified"));
				// typed numeric seeds: try every top part, if there are few enough structure seeds to do that
				if (!canCheck || verified || structureSeeds.size() > 4) {
					done = true;
					return;
				}
				structIndex = 0;
				upper = 0;
			}
			// part 2 (1.12, typed seed): all 65536 top parts for each structure seed
			while (Clock.ms() < until) {
				long s48 = structureSeeds.get(structIndex);
				long seed = ((long) (short) upper << 48) | s48;
				if (biomesMatch(seed)) {
					full.add(seed);
					verified = true;
				}
				if (++upper >= 65536) {
					upper = 0;
					if (++structIndex >= structureSeeds.size() || full.size() >= 5) {
						done = true;
						return;
					}
				}
			}
		}

		boolean biomesMatch(long seed) {
			GenLayer[] layers = GenLayer.initializeAllBiomeGenerators(seed, WorldType.DEFAULT, null);
			for (int[] p : samples) {
				IntCache.resetIntCache();
				int id = layers[1].getInts(p[0], p[1], 1, 1)[0];
				if (id != p[2]) return false;
			}
			return true;
		}
	}

	/** Biome ids the server sent for spread-out spots in loaded chunks: x, z, biome id. */
	private int[][] biomeSamples() {
		List<int[]> out = new ArrayList<int[]>();
		int pcx = mc.player.chunkCoordX, pcz = mc.player.chunkCoordZ, loaded = 0;
		int[][] spots = { { 3, 5 }, { 12, 10 }, { 7, 14 }, { 14, 2 } };
		for (int dx = -10; dx <= 10; dx++) {
			for (int dz = -10; dz <= 10; dz++) {
				if (((dx + dz) & 1) != 0) continue; // every other chunk: spread out
				Chunk c = mc.world.getChunkProvider().getLoadedChunk(pcx + dx, pcz + dz);
				if (c == null || c.isEmpty()) continue;
				loaded++;
				byte[] bio = c.getBiomeArray();
				int[] sp = spots[(dx * 3 + dz * 7) & 3];
				int id = bio[sp[1] << 4 | sp[0]] & 255;
				if (id == 255) continue;
				out.add(new int[] { c.xPosition * 16 + sp[0], c.zPosition * 16 + sp[1], id });
			}
		}
		System.out.println("[SeedCracker] biome samples: " + out.size() + " from " + loaded + " loaded chunks");
		// a dozen spread over the area is plenty (each one is a 1-in-several chance for a wrong seed)
		while (out.size() > 24) out.remove(out.size() / 2);
		return out.toArray(new int[0][]);
	}

	// ---- command, display -------------------------------------------------------------------------

	@Override
	public String command() {
		return "crack";
	}

	@Override
	public String usage() {
		return ".crack [start|list|clear|remove <n>|add <desert|jungle|hut|igloo|village> <chunkX> <chunkZ>] - find the world seed";
	}

	@Override
	public void onCommand(String[] a) {
		String sub = a.length > 0 ? a[0].toLowerCase() : "";
		if (sub.equals("start")) {
			result = null;
			lastFailedCount = -1;
			start(true);
		} else if (sub.equals("clear")) {
			found.clear();
			result = null;
			job = null;
			Borealis.instance.extra.remove("crack.seed." + world);
			save();
			PlayerUtil.chat("SeedCracker: cleared");
		} else if (sub.equals("remove") && a.length > 1) {
			try {
				int i = Integer.parseInt(a[1]) - 1, k = 0;
				Found gone = null;
				for (Found f : found) if (k++ == i) gone = f;
				if (gone != null) found.remove(gone);
				save();
				PlayerUtil.chat(gone == null ? "§cNo structure " + a[1] : "Removed " + NAMES[gone.type] + " at chunk " + gone.cx + ", " + gone.cz);
			} catch (NumberFormatException e) {
				PlayerUtil.chat("§cUse a number from .crack list");
			}
		} else if (sub.equals("add") && a.length > 3) {
			String t = a[1].toLowerCase();
			int type = t.startsWith("des") ? DESERT : t.startsWith("jun") ? JUNGLE : t.startsWith("hut") || t.startsWith("wit") || t.startsWith("swa") ? SWAMP
					: t.startsWith("ig") ? IGLOO : t.startsWith("vil") ? VILLAGE : -1;
			try {
				if (type < 0) throw new NumberFormatException();
				add(new Found(type, Integer.parseInt(a[2]), Integer.parseInt(a[3])));
			} catch (NumberFormatException e) {
				PlayerUtil.chat("§c" + usage());
			}
		} else if (sub.equals("list")) {
			int i = 1;
			for (Found f : found) PlayerUtil.chat("§f" + (i++) + ". §7" + NAMES[f.type] + " at chunk " + f.cx + ", " + f.cz);
			if (found.isEmpty()) PlayerUtil.chat("No structures found yet");
		} else {
			PlayerUtil.chat(result != null ? "Seed: §f" + result
					: job != null ? "Working: " + job.progress() + "%" : found.size() + " structures found. " + usage());
		}
	}

	@Override
	public String getInfo() {
		if (result != null) return "seed found";
		if (job != null) return job.progress() + "%";
		return found.size() + "/" + (int) needed.getValDouble();
	}

	@Override
	public void onRender3D(float pt) {
		if (!show.getValBoolean() || found.isEmpty() || mc.player.dimension != 0) return;
		RenderUtil.begin3D(2F, pt);
		for (Found f : found) {
			double x = f.cx * 16, z = f.cz * 16;
			RenderUtil.box(new AxisAlignedBB(x, 60, z, x + 16, 61, z + 16), 0xFF22E3FF, false);
		}
		RenderUtil.flushBoxes();
		for (Found f : found) RenderUtil.label("§b" + NAMES[f.type], f.cx * 16 + 8, 64, f.cz * 16 + 8);
		RenderUtil.end3D();
	}

	@Override
	public void onWorldChange() {
		world = "";
	}
}
