package borealis.client.module.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Lines from your crosshair to players (and optionally mobs).
 *
 * Kept cheap: who gets a line (range, type, friend check, nearest N) is worked
 * out once per tick, not every frame, and all lines go to the GPU in a single
 * draw call. Each frame only moves the line ends to where the entities are drawn.
 */
public class Tracers extends Module {

	private final Setting targets = addMode("Targets", "Players", "Players", "Players + mobs", "All living");
	private final Setting friends = addCheck("Friends", true);
	private final Setting colorMode = addMode("Colour", "Distance", "Distance", "Accent", "White", "Custom");
	private final Setting customColorMode = addColor("Custom colour", 0x8B5CF6);
	private final Setting width = addSlider("Line width", 1.5, 0.5, 4.0, false);
	private final Setting range = addSlider("Range", 128, 16, 256, true);
	private final Setting maxLines = addSlider("Max lines (nearest)", 40, 5, 200, true);
	private final Setting fade = addCheck("Fade far lines", true);

	/** One target picked this tick. */
	private static final class Target {
		Entity e;
		boolean friend;
		double distSq;
	}

	private final List<Target> picked = new ArrayList<Target>();
	private final List<Target> pool = new ArrayList<Target>(); // reused, so no garbage every tick
	private static final Comparator<Target> NEAREST = new Comparator<Target>() {
		public int compare(Target a, Target b) {
			return Double.compare(a.distSq, b.distSq);
		}
	};

	public Tracers() {
		super("Tracers", "Draws lines to players (and optionally mobs)", Category.RENDER);
	}

	@Override
	public void onDisable() {
		picked.clear();
	}

	private boolean wanted(Entity e, String t) {
		if (e == mc.player || !e.isEntityAlive() || !(e instanceof EntityLivingBase)) return false;
		if (e instanceof EntityPlayer) return true;
		if (t.equals("Players")) return false;
		return t.equals("All living") || e instanceof IMob;
	}

	private Target slot(int i) {
		while (pool.size() <= i) pool.add(new Target());
		return pool.get(i);
	}

	/** Picks who gets a line, 20 times a second. */
	@Override
	public void onUpdate() {
		picked.clear();
		if (!PlayerUtil.inGame()) return;
		double r2 = range.getValDouble() * range.getValDouble();
		String t = targets.getValString();
		boolean showFriends = friends.getValBoolean();
		// players only: walk the (short) player list instead of every entity in the world
		List<? extends Entity> list = t.equals("Players") ? mc.world.playerEntities : mc.world.loadedEntityList;
		int n = 0;
		for (int i = 0, size = list.size(); i < size; i++) {
			Entity e = list.get(i);
			if (!wanted(e, t)) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			if (d > r2) continue;
			boolean friend = e instanceof EntityPlayer && Borealis.instance.friends.isFriend(e.getName());
			if (friend && !showFriends) continue;
			Target tg = slot(n++);
			tg.e = e;
			tg.friend = friend;
			tg.distSq = d;
			picked.add(tg);
		}
		int max = (int) maxLines.getValDouble();
		if (picked.size() > max) {
			Collections.sort(picked, NEAREST);
			while (picked.size() > max) picked.remove(picked.size() - 1);
		}
	}

	@Override
	public void onRender3D(float pt) {
		if (picked.isEmpty() || !PlayerUtil.inGame()) return;
		RenderUtil.begin3D((float) width.getValDouble(), pt);
		double rangeV = range.getValDouble();
		boolean fadeFar = fade.getValBoolean();
		String mode = colorMode.getValString();
		for (int i = 0, size = picked.size(); i < size; i++) {
			Target tg = picked.get(i);
			Entity e = tg.e;
			if (e.isDead || e.world != mc.world) continue;
			float dist = (float) Math.sqrt(tg.distSq);
			int c = tg.friend ? 0xFF55FF55 : mode.equals("Custom") ? customColorMode.color((long) (dist * 40)) : color(mode, dist);
			if (fadeFar) {
				int a = (int) (255 * Math.max(0.25, 1 - dist / rangeV * 0.75));
				c = (a << 24) | (c & 0xFFFFFF);
			}
			double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
			double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt + e.height * 0.5D;
			double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
			RenderUtil.tracer(x, y, z, c);
		}
		RenderUtil.end3D(); // all lines go out here, in one draw
	}

	private static int color(String mode, float dist) {
		if (mode.equals("Accent")) return Theme.accent();
		if (mode.equals("White")) return 0xFFFFFFFF;
		float t = Math.min(dist / 64.0F, 1.0F); // red when close, green when far
		return 0xFF000000 | ((int) (255 * (1.0F - t)) << 16) | ((int) (255 * t) << 8) | 0x40;
	}
}
