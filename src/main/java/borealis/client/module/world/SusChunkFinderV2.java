package borealis.client.module.world;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Deep block scan for signs of players: blocks that never (or rarely)
 * generate naturally - beds, hoppers, concrete, pistons, anvils, beacons...
 * Rescans chunks every minute and flags chunks whose score passes the threshold.
 *
 * Kept light: a section whose palette (the list of blocks it contains) has
 * nothing suspicious is skipped without reading its 4096 blocks, which is
 * almost every section; only nearby flagged chunks are drawn, and only the
 * closest get a label.
 */
public class SusChunkFinderV2 extends Module implements borealis.client.util.CommandModule {

	public static SusChunkFinderV2 INSTANCE;
	/** Chunks that passed the threshold, remembered per world (shown on the minimap). */
	private final Map<Long, Integer> remembered = new HashMap<Long, Integer>();
	private String rememberedFor = "";

	private final Setting threshold = addSlider("Min score", 10, 3, 80, true);
	private final Setting alerts = addCheck("Chat alerts", true);
	private final Setting render = addCheck("Highlight", true);
	private final Setting sectionsPerTick = addSlider("Sections per tick", 3, 1, 16, true);

	private final Map<Long, Integer> scores = new HashMap<Long, Integer>();
	private final Map<Long, String> reasons = new HashMap<Long, String>();
	private final Map<Long, Long> scannedAt = new HashMap<Long, Long>();
	private final Set<Long> alerted = new HashSet<Long>();
	private final ArrayDeque<long[]> queue = new ArrayDeque<long[]>();

	// chunk currently being scanned, a few 16x16x16 sections per tick
	private Chunk current;
	private int curX, curZ, curSection, curScore;
	private Map<Block, Integer> curFound = new HashMap<Block, Integer>();

	public SusChunkFinderV2() {
		super("SusChunkFinderV2", "Deep-scans chunks for player-made blocks", Category.BAGEL);
		INSTANCE = this;
	}

	/** Points per block; 0 = natural / ignored. */
	private static int weight(Block b) {
		if (b instanceof BlockShulkerBox) return 8;
		if (b == Blocks.BEACON) return 10;
		if (b == Blocks.CONCRETE || b == Blocks.CONCRETE_POWDER) return 2;
		if (b == Blocks.HOPPER || b == Blocks.OBSERVER) return 3;
		if (b == Blocks.PISTON || b == Blocks.STICKY_PISTON || b == Blocks.DROPPER) return 2;
		if (b == Blocks.ANVIL || b == Blocks.ENCHANTING_TABLE || b == Blocks.ENDER_CHEST) return 4;
		if (b == Blocks.BED) return 3;
		if (b == Blocks.CRAFTING_TABLE) return 2;
		if (b == Blocks.LIT_FURNACE) return 2;
		if (b == Blocks.STAINED_GLASS || b == Blocks.GLASS) return 1;
		if (b == Blocks.WOOL) return 1;
		return 0;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		int budget = (int) sectionsPerTick.getValDouble();
		int looked = 0; // sections checked this tick, skipped ones included
		while (budget > 0 && looked++ < 96) {
			if (current == null) {
				if (queue.isEmpty()) refillQueue();
				if (queue.isEmpty()) return;
				long[] c = queue.poll();
				startChunk((int) c[0], (int) c[1]);
				continue;
			}
			ExtendedBlockStorage[] sections = current.getBlockStorageArray();
			if (curSection >= sections.length) {
				finishChunk();
				continue;
			}
			ExtendedBlockStorage section = sections[curSection++];
			if (section == null || section.isEmpty()) continue; // empty sections are free
			if (!mayHaveSusBlocks(section)) continue; // the palette says nothing here is player-made
			scanSection(section);
			budget--;
		}
	}

	/** Queue loaded chunks around the player, nearest first, skipping fresh scans. */
	private void refillQueue() {
		int cx = (int) Math.floor(mc.player.posX) >> 4, cz = (int) Math.floor(mc.player.posZ) >> 4;
		int r = mc.gameSettings.renderDistanceChunks + 1;
		long now = System.currentTimeMillis();
		for (int ring = 0; ring <= r; ring++) {
			for (int x = cx - ring; x <= cx + ring; x++) {
				for (int z = cz - ring; z <= cz + ring; z++) {
					if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != ring) continue;
					Long t = scannedAt.get(ChunkFinderV2.key(x, z));
					if (t != null && now - t < 60000L) continue;
					queue.add(new long[] { x, z });
				}
			}
		}
	}

	private void startChunk(int cx, int cz) {
		current = mc.world.getChunkProvider().getLoadedChunk(cx, cz);
		curX = cx;
		curZ = cz;
		curSection = 0;
		curScore = 0;
		curFound = new HashMap<Block, Integer>();
	}

	/** False when none of the blocks this section can hold scores anything. */
	private static boolean mayHaveSusBlocks(ExtendedBlockStorage section) {
		net.minecraft.block.state.IBlockState[] states = section.getData().bcPaletteStates();
		if (states == null) return true; // big mixed section: have to look
		for (net.minecraft.block.state.IBlockState s : states) {
			if (s != null && weight(s.getBlock()) > 0) return true;
		}
		return false;
	}

	private void scanSection(ExtendedBlockStorage section) {
		for (int y = 0; y < 16; y++) {
			for (int z = 0; z < 16; z++) {
				for (int x = 0; x < 16; x++) {
					Block b = section.get(x, y, z).getBlock();
					int w = weight(b);
					if (w == 0) continue;
					curScore += w;
					Integer n = curFound.get(b);
					curFound.put(b, n == null ? 1 : n + 1);
				}
			}
		}
	}

	private void finishChunk() {
		long key = ChunkFinderV2.key(curX, curZ);
		current = null;
		scannedAt.put(key, System.currentTimeMillis());
		if (curScore <= 0) {
			scores.remove(key);
			countFlagged();
			return;
		}
		scores.put(key, curScore);
		countFlagged();
		StringBuilder why = new StringBuilder();
		int shown = 0;
		for (Map.Entry<Block, Integer> e : curFound.entrySet()) {
			if (shown++ == 3) break;
			if (why.length() > 0) why.append(", ");
			why.append(e.getValue()).append(" ").append(e.getKey().getLocalizedName());
		}
		reasons.put(key, why.toString());
		if (curScore >= threshold.getValDouble()) remember(key, curScore);
		if (curScore >= threshold.getValDouble() && alerts.getValBoolean() && alerted.add(key)) {
			PlayerUtil.chat("\u00a7dSus chunk \u00a77at \u00a7f" + (curX * 16 + 8) + ", " + (curZ * 16 + 8) + " \u00a77(score "
					+ curScore + ": " + why + ")");
		}
	}

	private int flaggedCount;

	private void countFlagged() {
		int n = 0;
		for (int s : scores.values()) if (s >= threshold.getValDouble()) n++;
		flaggedCount = n;
	}

	/** Chunks drawn at most this far away (in chunks); labels only on the closest few. */
	private static final int DRAW_CHUNKS = 12, LABELS = 8;
	private final long[] labelKey = new long[LABELS];
	private final int[] labelDist = new int[LABELS];

	@Override
	public void onRender3D(float pt) {
		if (!render.getValBoolean()) return;
		Map<Long, Integer> all = flagged(); // every flagged chunk lands here (remember), old visits too
		if (all.isEmpty()) return;
		int pcx = (int) Math.floor(mc.player.posX) >> 4, pcz = (int) Math.floor(mc.player.posZ) >> 4;
		double y = Math.floor(mc.player.posY) - 0.96, min = threshold.getValDouble();
		int labels = 0;
		RenderUtil.begin3D(1.5F, pt);
		for (Map.Entry<Long, Integer> e : all.entrySet()) {
			if (e.getValue() < min) continue;
			long k = e.getKey();
			int x = (int) (k >> 32), z = (int) k;
			int d = Math.max(Math.abs(x - pcx), Math.abs(z - pcz));
			if (d > DRAW_CHUNKS) continue; // far away: not worth drawing (the minimap still shows it)
			RenderUtil.box(new AxisAlignedBB(x * 16, y, z * 16, x * 16 + 16, y + 0.05, z * 16 + 16), 0xFFE040FB, true);
			// keep the closest few for labels
			if (labels < LABELS) {
				labelKey[labels] = k;
				labelDist[labels++] = d;
			} else {
				int far = 0;
				for (int i = 1; i < LABELS; i++) if (labelDist[i] > labelDist[far]) far = i;
				if (d < labelDist[far]) {
					labelKey[far] = k;
					labelDist[far] = d;
				}
			}
		}
		for (int i = 0; i < labels; i++) {
			long k = labelKey[i];
			int x = (int) (k >> 32), z = (int) k;
			RenderUtil.label("Sus " + all.get(k), x * 16 + 8, y + 3, z * 16 + 8);
		}
		RenderUtil.end3D();
	}

	// ---- remembering flagged chunks ------------------------------------------------------

	/** Flagged chunks in this world (remembered ones included). */
	public Map<Long, Integer> flagged() {
		syncWorld();
		return remembered;
	}

	private long syncedAt;

	private void syncWorld() {
		long now = System.currentTimeMillis();
		if (now - syncedAt < 1000L) return; // the world can't change many times a second
		syncedAt = now;
		String key = borealis.client.util.WaypointManager.currentWorldKey();
		if (key.equals(rememberedFor)) return;
		rememberedFor = key;
		remembered.clear();
		String v = borealis.client.Borealis.instance.extra.get("sus." + key);
		if (v == null || v.isEmpty()) return;
		for (String part : v.split(";")) {
			String[] p = part.split(",");
			try {
				long k = ((long) Integer.parseInt(p[0]) << 32) | (Integer.parseInt(p[1]) & 0xFFFFFFFFL);
				remembered.put(k, Integer.parseInt(p[2]));
			} catch (RuntimeException ignored) {
			}
		}
	}

	private void remember(long key, int score) {
		syncWorld();
		Integer old = remembered.put(key, score);
		if (old != null && old == score) return;
		StringBuilder sb = new StringBuilder();
		int n = 0;
		for (Map.Entry<Long, Integer> e : remembered.entrySet()) {
			if (n++ >= 500) break;
			if (sb.length() > 0) sb.append(';');
			sb.append((int) (e.getKey() >> 32)).append(',').append((int) e.getKey().longValue()).append(',').append(e.getValue());
		}
		borealis.client.Borealis.instance.extra.put("sus." + rememberedFor, sb.toString());
	}

	public String command() {
		return "sus";
	}

	public String usage() {
		return ".sus list | clear | wp (waypoints for every remembered sus chunk)";
	}

	public void onCommand(String[] a) {
		syncWorld();
		String sub = a.length > 0 ? a[0].toLowerCase() : "list";
		if (sub.equals("clear")) {
			remembered.clear();
			borealis.client.Borealis.instance.extra.remove("sus." + rememberedFor);
			PlayerUtil.chat("Forgot the sus chunks for this world");
		} else if (sub.equals("wp")) {
			int n = 0;
			for (Map.Entry<Long, Integer> e : remembered.entrySet()) {
				int x = (int) (e.getKey() >> 32) * 16 + 8, z = (int) e.getKey().longValue() * 16 + 8;
				borealis.client.util.WaypointManager.Waypoint w = new borealis.client.util.WaypointManager.Waypoint(
						"Sus " + e.getValue(), x, 64, z, mc.player.dimension);
				w.color = 0xFFE040FB;
				borealis.client.Borealis.instance.waypoints.add(w);
				n++;
			}
			PlayerUtil.chat("Added " + n + " sus chunk waypoints");
		} else {
			if (remembered.isEmpty()) PlayerUtil.chat("No sus chunks remembered in this world yet");
			int n = 0;
			for (Map.Entry<Long, Integer> e : remembered.entrySet()) {
				if (n++ >= 10) break;
				PlayerUtil.chat("\u00a7dSus\u00a77 at \u00a7f" + ((int) (e.getKey() >> 32) * 16 + 8) + ", " + ((int) e.getKey().longValue() * 16 + 8)
						+ " \u00a77(score " + e.getValue() + ")");
			}
			if (remembered.size() > 10) PlayerUtil.chat("\u00a77...and " + (remembered.size() - 10) + " more");
		}
	}

	@Override
	public void onWorldChange() {
		scores.clear();
		reasons.clear();
		scannedAt.clear();
		alerted.clear();
		queue.clear();
		current = null;
		flaggedCount = 0;
		syncedAt = 0; // look up the new world's remembered chunks right away
	}

	@Override
	public String getInfo() {
		return String.valueOf(flaggedCount);
	}
}
