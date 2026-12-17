package borealis.client.module.misc;

import java.util.HashMap;
import java.util.Map;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * Spawner hunting (a DonutSMP staple): scans loaded chunks for mob spawners,
 * alerts you in chat the first time each one is seen, and highlights them.
 */
public class SpawnerFinder extends Module {

	private final Setting alerts = addCheck("Chat alerts", true);
	private final Setting tracers = addCheck("Tracers", true);
	private final Setting labels = addCheck("Labels", true);
	private final Setting range = addSlider("Alert within blocks (0 = any)", 0, 0, 256, true);
	private final Setting mobFilter = addMode("Mob", "Any", "Any", "Zombie", "Skeleton", "Spider", "Cave Spider", "Blaze", "Creeper",
			"Pig", "Cow", "Iron Golem", "Silverfish", "Magma Cube");
	private final Setting sound = addCheck("Sound", true);
	private final Setting colour = addMode("Colour", "Red", "Red", "Orange", "Purple", "Green", "Blue", "Custom");
	private final Setting customColour = addColor("Custom colour", 0xFF3030);

	/** Spawners seen this session, with their mob name. */
	private final Map<BlockPos, String> found = new HashMap<BlockPos, String>();
	private int scanTimer;

	public SpawnerFinder() {
		super("SpawnerFinder", "Finds mob spawners in loaded chunks and alerts you", Category.BAGEL);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || ++scanTimer < 10) return; // scan twice a second
		scanTimer = 0;
		for (TileEntity te : mc.world.loadedTileEntityList) {
			if (!(te instanceof TileEntityMobSpawner)) continue;
			BlockPos pos = te.getPos();
			if (found.containsKey(pos)) continue;
			String mob = mobName((TileEntityMobSpawner) te);
			String want = mobFilter.getValString();
			if (!want.equals("Any") && !mob.equalsIgnoreCase(want) && !mob.equals("Unknown")) continue;
			double dist = Math.sqrt(mc.player.getDistanceSq(pos));
			if (range.getValDouble() > 0 && dist > range.getValDouble()) continue; // alert when you get closer
			found.put(pos, mob);
			if (sound.getValBoolean()) {
				mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(
						net.minecraft.init.SoundEvents.BLOCK_NOTE_PLING, 1.2F));
			}
			if (alerts.getValBoolean()) {
				PlayerUtil.chat("§eSpawner found: §f" + mob + " §7at §f" + pos.getX() + " " + pos.getY()
						+ " " + pos.getZ() + " §7(" + (int) Math.sqrt(mc.player.getDistanceSq(pos)) + "m)");
			}
		}
	}

	private static String mobName(TileEntityMobSpawner spawner) {
		try {
			Entity e = spawner.getSpawnerBaseLogic().getCachedEntity();
			return e != null ? e.getName() : "Unknown";
		} catch (Throwable t) {
			return "Unknown";
		}
	}

	@Override
	public void onRender3D(float pt) {
		if (!PlayerUtil.inGame() || found.isEmpty()) return;
		RenderUtil.begin3D(2.0F, pt);
		for (Map.Entry<BlockPos, String> entry : found.entrySet()) {
			BlockPos p = entry.getKey();
			int c = color();
			RenderUtil.box(new AxisAlignedBB(p), c, true);
			if (tracers.getValBoolean()) RenderUtil.tracer(p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D, c);
			if (labels.getValBoolean()) RenderUtil.label(entry.getValue() + " spawner", p.getX() + 0.5D, p.getY() + 1.5D, p.getZ() + 0.5D);
		}
		RenderUtil.end3D();
	}

	private int color() {
		switch (colour.getValString()) {
		case "Custom": return customColour.color();
		case "Orange": return 0xFFFF9A2E;
		case "Purple": return 0xFFB05CFF;
		case "Green": return 0xFF3BD16F;
		case "Blue": return 0xFF3B82F6;
		default: return 0xFFFF3030;
		}
	}

	@Override
	public void onWorldChange() {
		found.clear();
	}

	@Override
	public void onDisable() {
		found.clear();
	}

	@Override
	public String getInfo() {
		return String.valueOf(found.size());
	}
}
