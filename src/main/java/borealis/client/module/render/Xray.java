package borealis.client.module.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.OreSim;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import borealis.client.util.WaypointManager;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Finds ores two ways:
 *
 * Known ores: the ore blocks your client has been sent, highlighted through
 * walls (servers with anti-xray only send the ones touching air).
 *
 * Seed prediction: with the world seed (.seed &lt;number&gt;, or found by itself
 * in singleplayer) it works out where Minecraft put every ore when the chunk
 * was made, so it still finds ores the server hides. It checks itself against
 * the ores you can see: chunks where they match are marked confirmed, and where
 * they don't (a mineshaft or village changed the numbers) it searches until
 * they do.
 *
 * X-ray view hides every other block so ores stand out.
 */
public class Xray extends Module implements CommandModule {

	public static Xray INSTANCE;

	private final Setting mode = addMode("Find", "Known + predicted", "Known + predicted", "Known ores only", "Predicted only");
	private final Setting diamond = addCheck("Diamond", true);
	private final Setting gold = addCheck("Gold", true);
	private final Setting iron = addCheck("Iron", true);
	private final Setting redstone = addCheck("Redstone", false);
	private final Setting lapis = addCheck("Lapis", true);
	private final Setting coal = addCheck("Coal", false);
	private final Setting emerald = addCheck("Emerald (known only)", true);
	private final Setting quartz = addCheck("Nether quartz (known only)", false);
	private final Setting netherite = addCheck("Netherite / ancient debris", true);
	private final Setting range = addSlider("Range (blocks)", 48, 16, 128, true);
	private final Setting maxBoxes = addSlider("Max boxes", 1500, 200, 6000, true);
	private final Setting exposedOnly = addCheck("Known: only ores touching air", false);
	private final Setting fakeFilter = addCheck("Spot fake ores (anti-xray)", true);
	private final Setting unconfirmed = addCheck("Show unconfirmed predictions", true);
	private final Setting fill = addCheck("Fill boxes", true);
	private final Setting view = addCheck("X-ray view (hide other blocks)", false);
	private final Setting autoSeed = addCheck("Singleplayer: get the seed by itself", true);

	private static final int EMERALD = 6, QUARTZ = 7, NETHERITE = 8;
	private static final int[] COLORS = { 0x3A3A3A, 0xD8AF93, 0xFCEE4B, 0xFF2020, 0x5DECF5, 0x2A55E5, 0x17DD62, 0xEDE6DF, 0xC75BFF };
	private static final String[] TYPE_NAMES = { "coal", "iron", "gold", "redstone", "diamond", "lapis", "emerald", "quartz", "netherite" };

	private long seed;
	private int fakeChunks;
	private boolean hasSeed, askedSeed;
	private String seedWorld = "";

	/** Known ore blocks by chunk: x, y, z, type. */
	private final Map<Long, int[]> known = new HashMap<Long, int[]>();
	private final Map<Long, Long> knownAt = new HashMap<Long, Long>();
	/** Seed results by chunk. */
	private final Map<Long, OreSim.Result> predicted = new HashMap<Long, OreSim.Result>();
	private OreSim.Search search;
	private long searchChunk;

	/** What gets drawn: rebuilt a few times a second, nearest first. */
	private final List<int[]> boxes = new ArrayList<int[]>();
	private int rebuildTimer;
	private boolean viewApplied;
	private int savedAO = -1;

	public Xray() {
		super("Xray", "Finds ores: ones you can see, and hidden ones worked out from the world seed", Category.BAGEL);
		INSTANCE = this;
	}

	// ---- seed --------------------------------------------------------------------------------

	@Override
	public String command() {
		return "seed";
	}

	@Override
	public String usage() {
		return ".seed <number> - world seed for Xray ore prediction  (.seed clear / .seed)";
	}

	@Override
	public void onCommand(String[] args) {
		if (args.length == 0) {
			PlayerUtil.chat(hasSeed ? "Xray seed for this world: §f" + seed : "No seed set. Type §f.seed <number>§7 (in singleplayer Xray finds it by itself)");
			return;
		}
		if (args[0].equalsIgnoreCase("stats")) { // how well the predictions match the blocks this client has
			int[] st = new int[5], right = new int[5], total = new int[5];
			for (OreSim.Result r : predicted.values()) {
				int k = Math.min(4, r.status);
				st[k]++;
				for (OreSim.Ore o : r.ores) {
					Block b = mc.world.getBlockState(new BlockPos(o.x, o.y, o.z)).getBlock();
					total[k]++;
					if (typeOf(b) == o.type) right[k]++;
				}
			}
			String[] nm = { "new", "confirmed", "searching", "nothing to check", "unexplained" };
			StringBuilder sb = new StringBuilder("Xray: " + predicted.size() + " chunks.");
			for (int k = 0; k < 5; k++) {
				if (st[k] > 0) sb.append(" ").append(nm[k]).append(" ").append(st[k]).append(": ").append(right[k]).append("/").append(total[k]).append(" right;");
			}
			PlayerUtil.chat(sb.toString());
			return;
		}
		if (args[0].equalsIgnoreCase("clear")) {
			Borealis.instance.extra.remove("xray.seed." + WaypointManager.currentWorldKey());
			hasSeed = false;
			predicted.clear();
			search = null;
			PlayerUtil.chat("Xray seed cleared");
			return;
		}
		try {
			setSeed(Long.parseLong(args[0].trim()));
			PlayerUtil.chat("Xray seed set to §f" + seed + "§7 for this world. Predictions start now.");
		} catch (NumberFormatException e) {
			// a text seed: the game turns it into a number with hashCode
			setSeed(args[0].hashCode());
			PlayerUtil.chat("Text seed \"" + args[0] + "\" = §f" + seed);
		}
	}

	/** The seed in use for this world, or null. */
	public Long currentSeed() {
		return hasSeed ? seed : null;
	}

	/** SeedCracker hands over the seed it found. */
	public void useSeed(long s) {
		setSeed(s);
	}

	private void setSeed(long s) {
		seed = s;
		hasSeed = true;
		seedWorld = WaypointManager.currentWorldKey();
		Borealis.instance.extra.put("xray.seed." + seedWorld, Long.toString(s));
		predicted.clear();
		search = null;
	}

	private void loadSeed() {
		String key = WaypointManager.currentWorldKey();
		if (key.equals(seedWorld)) return;
		seedWorld = key;
		predicted.clear();
		known.clear();
		knownAt.clear();
		search = null;
		askedSeed = false;
		String v = Borealis.instance.extra.get("xray.seed." + key);
		hasSeed = false;
		if (v != null) {
			try {
				seed = Long.parseLong(v);
				hasSeed = true;
			} catch (NumberFormatException ignored) {
			}
		}
	}

	@Override
	public void onChatReceived(String text) {
		// the answer to /seed: "Seed: [-123456789]" (vanilla) or "Seed: -123456789" (Eaglercraft)
		String t = borealis.client.util.GuiUtil.strip(text).trim();
		if (!t.startsWith("Seed:")) return;
		String num = t.substring(5).replace("[", "").replace("]", "").trim();
		try {
			long s = Long.parseLong(num);
			if (!hasSeed || s != seed) {
				setSeed(s);
				PlayerUtil.chat("§bXray: §7got the world seed, predicting ores");
			}
		} catch (NumberFormatException ignored) {
		}
	}

	@Override
	public String getInfo() {
		String m = mode.getValString();
		if (m.equals("Known ores only")) return "Known";
		if (!hasSeed) return "no seed";
		int ok = 0;
		for (OreSim.Result r : predicted.values()) if (r.status == 1) ok++;
		return ok + "/" + predicted.size() + " confirmed";
	}

	// ---- which ores ---------------------------------------------------------------------------

	private boolean wanted(int type) {
		switch (type) {
		case OreSim.COAL: return coal.getValBoolean();
		case OreSim.IRON: return iron.getValBoolean();
		case OreSim.GOLD: return gold.getValBoolean();
		case OreSim.REDSTONE: return redstone.getValBoolean();
		case OreSim.DIAMOND: return diamond.getValBoolean();
		case OreSim.LAPIS: return lapis.getValBoolean();
		case EMERALD: return emerald.getValBoolean();
		case QUARTZ: return quartz.getValBoolean();
		case NETHERITE: return netherite.getValBoolean();
		default: return false;
		}
	}

	private static int typeOf(Block b) {
		int t = OreSim.oreType(b);
		if (t >= 0) return t;
		if (b == Blocks.EMERALD_ORE) return EMERALD;
		if (b == Blocks.QUARTZ_ORE) return QUARTZ;
		// Ancient debris (1.16+) reaches 1.12 as obsidian (ViaBackwards maps it that way), so in the
		// Nether obsidian is a debris candidate; scanKnown then drops portals and builds
		if (b == Blocks.OBSIDIAN && mc.player != null && mc.player.dimension == -1) return NETHERITE;
		return -1;
	}

	/**
	 * Is this Nether obsidian really ancient debris? Debris sits alone or in twos and threes
	 * between y 8 and 119; portals, ruined portals and builds are lines and walls of it, or next
	 * to a portal block.
	 */
	private boolean debrisLike(int x, int y, int z) {
		if (y < 8 || y > 119) return false;
		int obsidian = 0;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -2; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) continue;
					Block b = mc.world.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).getBlock();
					if (b == Blocks.PORTAL) return false;
					if (b == Blocks.OBSIDIAN && Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && Math.abs(dz) <= 1 && ++obsidian > 2) return false;
				}
			}
		}
		return true;
	}

	// ---- scanning -----------------------------------------------------------------------------

	private static long ck(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	private boolean loaded(int cx, int cz) {
		Chunk c = mc.world.getChunkProvider().getLoadedChunk(cx, cz);
		return c != null && !c.isEmpty();
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		loadSeed();
		applyView();
		String m = mode.getValString();
		boolean wantKnown = !m.equals("Predicted only"), wantPred = !m.equals("Known ores only") && mc.player.dimension == 0;
		if (wantPred && !hasSeed && !askedSeed && autoSeed.getValBoolean() && mc.isSingleplayer()) {
			askedSeed = true;
			mc.player.sendChatMessage("/seed"); // the answer comes back as a chat line
		}
		int r = (int) Math.ceil(range.getValDouble() / 16.0);
		int pcx = mc.player.chunkCoordX, pcz = mc.player.chunkCoordZ;
		long now = System.currentTimeMillis();
		double until = borealis.client.util.Clock.ms() + 6; // at most ~6 ms per tick
		// nearest chunks first
		for (int ring = 0; ring <= r && borealis.client.util.Clock.ms() < until; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					if (borealis.client.util.Clock.ms() >= until) break;
					int cx = pcx + dx, cz = pcz + dz;
					long k = ck(cx, cz);
					if (wantKnown && loaded(cx, cz)) {
						Long at = knownAt.get(k);
						// re-scan: every 1.5 s right around you (servers reveal hidden ores as you dig), else every 8 s
						if (at == null || now - at > (ring <= 1 ? 1500 : 8000)) {
							scanKnown(cx, cz);
							knownAt.put(k, now);
						}
					}
					if (wantPred && hasSeed && !predicted.containsKey(k) && loaded(cx, cz) && loaded(cx + 1, cz) && loaded(cx, cz + 1)
							&& loaded(cx + 1, cz + 1)) {
						OreSim.Result res = OreSim.simulate(mc.world, seed, cx, cz, -1);
						predicted.put(k, res);
					}
				}
			}
		}
		if (wantPred && hasSeed) runSearch(pcx, pcz);
		forgetFar(pcx, pcz, r + 3);
		if (++rebuildTimer >= 5) {
			rebuildTimer = 0;
			rebuildBoxes();
		}
	}

	/** Reads the ore blocks of one chunk straight from its storage (fast). */
	private void scanKnown(int cx, int cz) {
		Chunk c = mc.world.getChunkProvider().getLoadedChunk(cx, cz);
		if (c == null) return;
		List<Integer> out = new ArrayList<Integer>();
		ExtendedBlockStorage[] secs = c.getBlockStorageArray();
		boolean nether = mc.player.dimension == -1;
		for (int si = 0; si < secs.length; si++) {
			ExtendedBlockStorage s = secs[si];
			if (s == null || s.isEmpty()) continue;
			if (!nether && si >= 8) break; // overworld ores are all below y 128
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						int t = typeOf(s.get(x, y, z).getBlock());
						if (t < 0) continue;
						int wx = cx * 16 + x, wy = si * 16 + y, wz = cz * 16 + z;
						if (t == NETHERITE && !debrisLike(wx, wy, wz)) continue;
						if (exposedOnly.getValBoolean() && !exposed(wx, wy, wz)) continue;
						out.add(wx);
						out.add(wy);
						out.add(wz);
						out.add(t);
					}
				}
			}
		}
		// anti-xray that fills hidden stone with fake ores: far more ore than a chunk can have.
		// Only the ores touching air are real there.
		if (fakeFilter.getValBoolean() && !exposedOnly.getValBoolean() && out.size() / 4 > (nether ? 400 : 700)) {
			List<Integer> real = new ArrayList<Integer>();
			for (int i = 0; i < out.size(); i += 4) {
				if (!exposed(out.get(i), out.get(i + 1), out.get(i + 2))) continue;
				for (int j = 0; j < 4; j++) real.add(out.get(i + j));
			}
			out = real;
			fakeChunks++;
		}
		int[] a = new int[out.size()];
		for (int i = 0; i < a.length; i++) a[i] = out.get(i);
		known.put(ck(cx, cz), a);
	}

	private boolean exposed(int x, int y, int z) {
		BlockPos p = new BlockPos(x, y, z);
		for (EnumFacing f : EnumFacing._VALUES) {
			Material m = mc.world.getBlockState(p.offset(f)).getMaterial();
			if (m == Material.AIR || m.isLiquid()) return true;
		}
		return false;
	}

	/** Chunks whose prediction doesn't match the ores you can see: look for the right starting point. */
	private void runSearch(int pcx, int pcz) {
		if (search == null) {
			OreSim.Result worst = null;
			double best = Double.MAX_VALUE;
			for (Map.Entry<Long, OreSim.Result> e : predicted.entrySet()) {
				OreSim.Result r = e.getValue();
				if (r.status != 2) continue;
				double d = (r.cx - pcx) * (r.cx - pcx) + (r.cz - pcz) * (r.cz - pcz);
				if (d < best) {
					best = d;
					worst = r;
				}
			}
			if (worst == null) return;
			search = new OreSim.Search(mc.world, seed, worst.cx, worst.cz, worst.baseSteps);
			searchChunk = ck(worst.cx, worst.cz);
		}
		if (search.run(4)) {
			OreSim.Result old = predicted.get(searchChunk);
			if (search.found() && old != null) {
				OreSim.Result fixed = OreSim.simulate(mc.world, seed, old.cx, old.cz, search.best);
				fixed.status = 1;
				predicted.put(searchChunk, fixed);
			} else if (old != null) {
				old.status = 4; // couldn't explain it: hide its guesses
			}
			search = null;
		}
	}

	private void forgetFar(int pcx, int pcz, int keep) {
		for (Iterator<Long> it = known.keySet().iterator(); it.hasNext();) {
			long k = it.next();
			int cx = (int) (k >> 32), cz = (int) k;
			if (Math.abs(cx - pcx) > keep || Math.abs(cz - pcz) > keep) {
				it.remove();
				knownAt.remove(k);
			}
		}
		for (Iterator<Map.Entry<Long, OreSim.Result>> it = predicted.entrySet().iterator(); it.hasNext();) {
			OreSim.Result r = it.next().getValue();
			if (Math.abs(r.cx - pcx) > keep + 4 || Math.abs(r.cz - pcz) > keep + 4) it.remove();
		}
	}

	/** Nearest boxes first, up to the limit. Each: x, y, z, type, kind (0 known, 1 confirmed, 2 guess). */
	private void rebuildBoxes() {
		boxes.clear();
		double px = mc.player.posX, py = mc.player.posY, pz = mc.player.posZ, r2 = range.getValDouble() * range.getValDouble();
		String m = mode.getValString();
		java.util.Set<Long> seen = new java.util.HashSet<Long>();
		if (!m.equals("Predicted only")) {
			for (int[] a : known.values()) {
				for (int i = 0; i < a.length; i += 4) {
					if (!wanted(a[i + 3])) continue;
					double dx = a[i] + 0.5 - px, dy = a[i + 1] + 0.5 - py, dz = a[i + 2] + 0.5 - pz;
					if (dx * dx + dy * dy + dz * dz > r2) continue;
					boxes.add(new int[] { a[i], a[i + 1], a[i + 2], a[i + 3], 0 });
					seen.add(key(a[i], a[i + 1], a[i + 2]));
				}
			}
		}
		if (!m.equals("Known ores only")) {
			for (OreSim.Result r : predicted.values()) {
				if (r.status == 4 || (r.status != 1 && !unconfirmed.getValBoolean())) continue;
				for (OreSim.Ore o : r.ores) {
					if (!wanted(o.type) || seen.contains(key(o.x, o.y, o.z))) continue;
					double dx = o.x + 0.5 - px, dy = o.y + 0.5 - py, dz = o.z + 0.5 - pz;
					if (dx * dx + dy * dy + dz * dz > r2) continue;
					IBlockState st = mc.world.getBlockState(new BlockPos(o.x, o.y, o.z));
					if (st.getBlock() != Blocks.STONE && typeOf(st.getBlock()) < 0) continue; // mined since
					boxes.add(new int[] { o.x, o.y, o.z, o.type, r.status == 1 ? 1 : 2 });
				}
			}
		}
		final double fx = px, fy = py, fz = pz;
		int max = (int) maxBoxes.getValDouble();
		if (boxes.size() > max) {
			Collections.sort(boxes, new Comparator<int[]>() {
				public int compare(int[] a, int[] b) {
					double da = (a[0] - fx) * (a[0] - fx) + (a[1] - fy) * (a[1] - fy) + (a[2] - fz) * (a[2] - fz);
					double db = (b[0] - fx) * (b[0] - fx) + (b[1] - fy) * (b[1] - fy) + (b[2] - fz) * (b[2] - fz);
					return Double.compare(da, db);
				}
			});
			while (boxes.size() > max) boxes.remove(boxes.size() - 1);
		}
	}

	private static long key(int x, int y, int z) {
		return ((long) (x & 0x3FFFFFF) << 34) | ((long) (z & 0x3FFFFFF) << 8) | (y & 0xFF);
	}

	@Override
	public void onRender3D(float pt) {
		if (boxes.isEmpty()) return;
		RenderUtil.begin3D(1.5F, pt);
		boolean f = fill.getValBoolean();
		for (int i = 0, n = boxes.size(); i < n; i++) {
			int[] b = boxes.get(i);
			int rgb = COLORS[b[3]];
			// known and confirmed: solid; unconfirmed guesses: fainter, outline only
			int a = b[4] == 2 ? 0x70 : 0xFF;
			double in = b[4] == 0 ? 0.002 : 0.06;
			RenderUtil.box(new AxisAlignedBB(b[0] + in, b[1] + in, b[2] + in, b[0] + 1 - in, b[1] + 1 - in, b[2] + 1 - in), (a << 24) | rgb,
					f && b[4] != 2);
		}
		RenderUtil.end3D();
	}

	// ---- X-ray view -----------------------------------------------------------------------------

	/** True while the see-through view is on. */
	public static boolean viewOn() {
		Xray x = INSTANCE;
		return x != null && x.viewApplied;
	}

	/** Blocks still drawn in the X-ray view: ores, and things you'd want to see (spawners, chests, lava). */
	private static boolean shown(Block b) {
		return typeOf(b) >= 0 || b == Blocks.MOB_SPAWNER || b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.ENDER_CHEST
				|| b == Blocks.LAVA || b == Blocks.FLOWING_LAVA || b == Blocks.BEDROCK;
	}

	/** BlockRendererDispatcher: skip this block in the X-ray view. */
	public static boolean hideBlock(IBlockState s) {
		return viewOn() && !shown(s.getBlock());
	}

	/** BlockStateContainer: draw every face of the blocks that are shown. */
	public static boolean forceSides(IBlockState s) {
		return viewOn() && shown(s.getBlock());
	}

	private void applyView() {
		boolean want = isToggled() && view.getValBoolean() && mc.world != null;
		if (want == viewApplied) return;
		viewApplied = want;
		if (mc.gameSettings != null) {
			if (want) { // smooth lighting darkens faces next to (now hidden) stone
				savedAO = mc.gameSettings.ambientOcclusion;
				mc.gameSettings.ambientOcclusion = 0;
			} else if (savedAO >= 0) {
				mc.gameSettings.ambientOcclusion = savedAO;
				savedAO = -1;
			}
		}
		if (mc.renderGlobal != null && mc.world != null) mc.renderGlobal.loadRenderers();
	}

	@Override
	public void onDisable() {
		applyView();
		boxes.clear();
		search = null;
	}

	@Override
	public void onWorldChange() {
		known.clear();
		knownAt.clear();
		predicted.clear();
		boxes.clear();
		search = null;
		seedWorld = "";
		if (viewApplied && mc.world == null) {
			viewApplied = false;
			if (savedAO >= 0 && mc.gameSettings != null) {
				mc.gameSettings.ambientOcclusion = savedAO;
				savedAO = -1;
			}
		}
	}

	/** For the chunk renderer's see-through check. */
	public static boolean treatAsClear() {
		return viewOn();
	}

	/** Full brightness for every block in the X-ray view. */
	public static int light(int vanilla) {
		return viewOn() ? 0xF000F0 : vanilla;
	}

	static String typeName(int t) {
		return TYPE_NAMES[t];
	}
}
