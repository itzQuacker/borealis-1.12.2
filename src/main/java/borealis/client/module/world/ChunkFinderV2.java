package borealis.client.module.world;

import java.util.HashMap;
import java.util.Map;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.chunk.Chunk;

/**
 * Rates every loaded chunk by the storage and utility blocks in it (chests,
 * shulkers, hoppers, beacons...) and highlights the busy ones, which usually
 * means a base, stash or farm. Fast: it only looks at block entities.
 */
public class ChunkFinderV2 extends Module {

	private final Setting threshold = addSlider("Min score", 8, 2, 60, true);
	private final Setting alerts = addCheck("Chat alerts", true);
	private final Setting render = addCheck("Highlight", true);
	private final Setting labels = addCheck("Score labels", true);
	private final Setting signs = addCheck("Count signs", true);
	private final Setting furnaces = addCheck("Count furnaces / dispensers", true);
	private final Setting sound = addCheck("Sound on find", false);

	private final Map<Long, Integer> scores = new HashMap<Long, Integer>();
	private final Map<Long, Boolean> alerted = new HashMap<Long, Boolean>();
	private int timer;

	public ChunkFinderV2() {
		super("ChunkFinderV2", "Highlights chunks full of storage (bases, stashes)", Category.BAGEL);
	}

	static int weight(TileEntity te) {
		if (te instanceof TileEntityShulkerBox) return 5;
		if (te instanceof TileEntityBeacon) return 8;
		if (te instanceof TileEntityEnderChest) return 3;
		if (te instanceof TileEntityHopper) return 3;
		if (te instanceof TileEntityChest) return 2;
		if (te instanceof TileEntityEnchantmentTable || te instanceof TileEntityBrewingStand) return 3;
		if (te instanceof TileEntityFurnace || te instanceof TileEntityDispenser) return 1;
		if (te instanceof TileEntitySign) return 1;
		return 0;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || ++timer < 20) return;
		timer = 0;
		scores.clear();
		int cx = (int) Math.floor(mc.player.posX) >> 4, cz = (int) Math.floor(mc.player.posZ) >> 4;
		int r = mc.gameSettings.renderDistanceChunks + 1;
		for (int x = cx - r; x <= cx + r; x++) {
			for (int z = cz - r; z <= cz + r; z++) {
				Chunk c = mc.world.getChunkProvider().getLoadedChunk(x, z);
				if (c == null) continue;
				int score = 0;
				for (TileEntity te : c.getTileEntityMap().values()) {
					if (!signs.getValBoolean() && te instanceof TileEntitySign) continue;
					if (!furnaces.getValBoolean() && (te instanceof TileEntityFurnace || te instanceof TileEntityDispenser)) continue;
					score += weight(te);
				}
				if (score <= 0) continue;
				long key = key(x, z);
				scores.put(key, score);
				if (score >= threshold.getValDouble() && alerts.getValBoolean() && !alerted.containsKey(key)) {
					alerted.put(key, true);
					if (sound.getValBoolean()) mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord
							.getMasterRecord(net.minecraft.init.SoundEvents.BLOCK_NOTE_PLING, 1.4F));
					PlayerUtil.chat("§bBusy chunk §7at §f" + (x * 16 + 8) + ", " + (z * 16 + 8)
							+ " §7(score " + score + ")");
				}
			}
		}
	}

	static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	@Override
	public void onRender3D(float pt) {
		if (!render.getValBoolean() || scores.isEmpty()) return;
		double y = Math.floor(mc.player.posY) - 0.98;
		RenderUtil.begin3D(1.5F, pt);
		for (Map.Entry<Long, Integer> e : scores.entrySet()) {
			if (e.getValue() < threshold.getValDouble()) continue;
			int x = (int) (e.getKey() >> 32), z = (int) e.getKey().longValue(); // low 32 bits = z
			float heat = Math.min(1, e.getValue() / 40.0F);
			int color = 0xFF000000 | ((int) (80 + 175 * heat) << 16) | ((int) (200 * (1 - heat)) << 8) | 0xFF;
			RenderUtil.box(new AxisAlignedBB(x * 16, y, z * 16, x * 16 + 16, y + 0.05, z * 16 + 16), color, true);
			if (labels.getValBoolean()) RenderUtil.label("Score " + e.getValue(), x * 16 + 8, y + 2, z * 16 + 8);
		}
		RenderUtil.end3D();
	}

	@Override
	public void onWorldChange() {
		scores.clear();
		alerted.clear();
	}

	@Override
	public String getInfo() {
		int n = 0;
		for (int s : scores.values()) if (s >= threshold.getValDouble()) n++;
		return String.valueOf(n);
	}
}
