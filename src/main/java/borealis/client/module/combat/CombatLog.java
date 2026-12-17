package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.util.PlayerUtil;
import net.lax1dude.eaglercraft.HString;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;

/**
 * After each fight with a player, posts a short recap in chat: who won,
 * how long it lasted, hits given and taken, your best combo and your reach.
 */
public class CombatLog extends Module {

	private final borealis.client.settings.Setting timeout = addSlider("Fight ends after (seconds)", 10, 3, 30, true);
	private final borealis.client.settings.Setting minHits = addSlider("Only report fights with hits", 1, 1, 10, true);
	private final borealis.client.settings.Setting showReach = addCheck("Show reach", true);
	private final borealis.client.settings.Setting showHealth = addCheck("Show health", true);
	private final borealis.client.settings.Setting popup = addCheck("Popup with the result", true);
	private final borealis.client.settings.Setting record = addCheck("Keep a win / loss record", true);

	private int wins, losses;

	private EntityPlayer opponent;
	private long start, lastAction;
	private int given, taken, combo, bestCombo, lastHurt, reachCount;
	private double reachSum, reachMax;
	private float myStartHp, theirStartHp;

	public CombatLog() {
		super("CombatLog", "Recap in chat after each fight: hits, combo, reach", Category.COMBAT);
	}

	private void begin(EntityPlayer p) {
		opponent = p;
		start = lastAction = System.currentTimeMillis();
		given = taken = combo = bestCombo = reachCount = 0;
		reachSum = reachMax = 0;
		myStartHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
		theirStartHp = p.getHealth() + p.getAbsorptionAmount();
	}

	@Override
	public void onAttack(Entity target) {
		if (!(target instanceof EntityPlayer) || mc.player == null) return;
		EntityPlayer p = (EntityPlayer) target;
		if (opponent != p) {
			if (opponent != null) finish("switched target");
			begin(p);
		}
		given++;
		combo++;
		bestCombo = Math.max(bestCombo, combo);
		double r = eyeReach(p);
		reachSum += r;
		reachCount++;
		reachMax = Math.max(reachMax, r);
		lastAction = System.currentTimeMillis();
	}

	private double eyeReach(Entity e) {
		double ex = mc.player.posX, ey = mc.player.posY + mc.player.getEyeHeight(), ez = mc.player.posZ;
		AxisAlignedBB b = e.getEntityBoundingBox();
		double dx = ex - MathHelper.clamp(ex, b.minX, b.maxX), dy = ey - MathHelper.clamp(ey, b.minY, b.maxY),
				dz = ez - MathHelper.clamp(ez, b.minZ, b.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	@Override
	public void onUpdate() {
		if (mc.player == null || mc.world == null) {
			opponent = null;
			return;
		}
		// we got hit: count it, and start a fight with the closest player if none is going
		if (mc.player.hurtTime > lastHurt) {
			if (opponent == null) {
				EntityPlayer near = null;
				double best = 6 * 6;
				for (EntityPlayer p : mc.world.playerEntities) {
					if (p == mc.player || !p.isEntityAlive()) continue;
					double d = mc.player.getDistanceSqToEntity(p);
					if (d < best) {
						best = d;
						near = p;
					}
				}
				if (near != null) begin(near);
			}
			if (opponent != null) {
				taken++;
				combo = 0;
				lastAction = System.currentTimeMillis();
			}
		}
		lastHurt = mc.player.hurtTime;
		if (opponent == null) return;
		if (mc.player.getHealth() <= 0) finish("LOST");
		else if (!opponent.isEntityAlive() || opponent.getHealth() <= 0) finish("WON");
		else if (opponent.world != mc.world || !mc.world.playerEntities.contains(opponent)) finish("they left");
		else if (System.currentTimeMillis() - lastAction > timeout.getValDouble() * 1000) finish("ended");
	}

	private void finish(String result) {
		EntityPlayer p = opponent;
		opponent = null;
		if (p == null || given + taken < (int) minHits.getValDouble()) return;
		if (result.equals("WON")) wins++;
		else if (result.equals("LOST")) losses++;
		float secs = (System.currentTimeMillis() - start) / 1000.0F;
		String res = result.equals("WON") ? "§aWON" : result.equals("LOST") ? "§cLOST" : "§7" + result;
		float myHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
		float theirHp = Math.max(0, p.getHealth() + p.getAbsorptionAmount());
		PlayerUtil.chat("§6Fight vs §f" + p.getName() + " §7(" + HString.format("%.1f", secs) + "s): " + res);
		PlayerUtil.chat("§7Hits §a" + given + " given §7/ §c" + taken + " taken§7, best combo §e" + bestCombo
				+ (showReach.getValBoolean() ? "§7, reach §f" + (reachCount > 0 ? HString.format("%.2f", reachSum / reachCount) : "-")
						+ "§7 avg / §f" + HString.format("%.2f", reachMax) + "§7 max" : ""));
		if (showHealth.getValBoolean()) {
			PlayerUtil.chat("§7Health: you §f" + HString.format("%.1f", myStartHp / 2) + " > " + HString.format("%.1f", myHp / 2)
					+ "§7, them §f" + HString.format("%.1f", theirStartHp / 2) + " > " + HString.format("%.1f", theirHp / 2));
		}
		if (record.getValBoolean() && (wins + losses) > 0) PlayerUtil.chat("§7Record this session: §a" + wins + "W §7/ §c" + losses + "L");
		if (popup.getValBoolean()) {
			borealis.client.ui.Notifications.push("Fight vs " + p.getName(),
					(result.equals("WON") ? "Won" : result.equals("LOST") ? "Lost" : result) + ", " + given + " hits / " + taken + " taken",
					!result.equals("LOST"));
		}
	}

	@Override
	public String getInfo() {
		return record.getValBoolean() && wins + losses > 0 ? wins + "W " + losses + "L" : null;
	}

	@Override
	public void onWorldChange() {
		opponent = null;
	}
}
