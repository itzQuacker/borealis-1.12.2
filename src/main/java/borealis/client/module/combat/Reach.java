package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.util.ServerHit;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;

/**
 * Longer reach for hitting entities and for blocks. With "Only hits that count"
 * a target past normal reach is only picked when the server would take the hit
 * (feet to feet, 6 blocks or 3 through walls, judged a ping later), so swings
 * aren't wasted on hits it would ignore. Blocks follow the server's break rule.
 */
public class Reach extends Module {

	public static Reach INSTANCE;

	private final Setting entity = addSlider("Hit reach", 3.2, 3.0, 6.0, false);
	private final Setting block = addSlider("Block reach", 4.5, 4.5, 6.0, false);
	private final Setting count = addCheck("Only hits that count", true);
	private final Setting showDist = addCheck("Show distance", false);

	/** What the crosshair last aimed at (for the distance readout). */
	private static Entity aimed;
	private static double aimedDist;
	private static boolean aimedOk;
	private static long aimedAt;

	public Reach() {
		super("Reach", "Hit and place from further away", Category.COMBAT);
		INSTANCE = this;
	}

	public static double entityReach() {
		Reach m = INSTANCE;
		return m != null && m.isToggled() ? m.entity.getValDouble() : 3.0;
	}

	public static float blockReach(float vanilla) {
		Reach m = INSTANCE;
		return m != null && m.isToggled() ? Math.max(vanilla, (float) m.block.getValDouble()) : vanilla;
	}

	/**
	 * EntityRenderer: may the entity under the crosshair, dist blocks from your eyes, be
	 * targeted? Past normal reach only when the server would take the hit.
	 */
	public static boolean accept(Entity e, double dist) {
		Reach m = INSTANCE;
		if (m == null || !m.isToggled() || mc.player == null || mc.world == null) return true;
		boolean ok = dist <= 3.0 || !m.count.getValBoolean() || ServerHit.wouldCount(e);
		aimed = e;
		aimedDist = dist;
		aimedOk = dist <= 3.0 || ServerHit.wouldCount(e);
		aimedAt = System.currentTimeMillis();
		return ok;
	}

	/** PlayerControllerMP: would the server let you break this block? (6 blocks from your eyes to its centre) */
	public static boolean canBreak(BlockPos p) {
		Reach m = INSTANCE;
		if (m == null || !m.isToggled() || !m.count.getValBoolean() || mc.player == null) return true;
		double dx = mc.player.posX - (p.getX() + 0.5), dy = mc.player.posY - (p.getY() + 0.5) + 1.5, dz = mc.player.posZ - (p.getZ() + 0.5);
		return dx * dx + dy * dy + dz * dz <= 36.0;
	}

	@Override
	public void onRender2D() {
		if (!showDist.getValBoolean() || aimed == null || mc.currentScreen != null) return;
		if (System.currentTimeMillis() - aimedAt > 150 || !aimed.isEntityAlive()) return;
		ScaledResolution sr = new ScaledResolution(mc);
		String s = String.valueOf(Math.round(aimedDist * 10) / 10.0);
		// green: normal reach, yellow: extra reach that counts, red: the server wouldn't take it
		int c = aimedDist <= 3.0 ? 0xFF4CFF7A : aimedOk ? 0xFFFFD54C : 0xFFFF5050;
		Render2D.textScaled(s, sr.getScaledWidth() / 2.0F - Render2D.widthF(s) * 0.35F, sr.getScaledHeight() / 2.0F + 7, 0.7F, c);
	}

	@Override
	public void onWorldChange() {
		aimed = null;
	}

	@Override
	public String getInfo() {
		return String.valueOf(Math.round(entity.getValDouble() * 10) / 10.0);
	}
}
