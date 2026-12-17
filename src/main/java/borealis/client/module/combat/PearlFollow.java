package borealis.client.module.combat;

import java.util.HashSet;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * An enemy pearls away? Works out where their pearl will land and throws
 * one of yours to the same spot, so you arrive right after them.
 */
public class PearlFollow extends Module {

	private final Setting range = addSlider("Enemy within", 12, 3, 30, true);
	private final Setting accuracy = addSlider("Max miss (blocks)", 3, 1, 8, false);
	private final Setting delay = addSlider("Wait ms before throwing", 0, 0, 600, true);
	private final Setting back = addCheck("Switch back", true);
	private final Setting show = addCheck("Show where it lands", true);

	private final HashSet<Integer> seen = new HashSet<Integer>();
	private Vec3d target;
	private long throwAt, shownUntil;
	private Vec3d shown;

	public PearlFollow() {
		super("PearlFollow", "Throws your pearl where an enemy's pearl will land", Category.COMBAT);
	}

	/** Where a pearl starting here lands (null if it flies off). */
	private static Vec3d land(Vec3d pos, double vx, double vy, double vz) {
		for (int i = 0; i < 400; i++) {
			Vec3d next = new Vec3d(pos.xCoord + vx, pos.yCoord + vy, pos.zCoord + vz);
			RayTraceResult r = mc.world.rayTraceBlocks(pos, next, false, true, false);
			if (r != null && r.hitVec != null) return r.hitVec;
			pos = next;
			vx *= 0.99;
			vy *= 0.99;
			vz *= 0.99;
			vy -= 0.03;
			if (pos.yCoord < -64) return null;
		}
		return null;
	}

	/** Which player threw this pearl: the thrower if the game knows, else whoever it started next to. */
	private EntityPlayer thrower(EntityEnderPearl p) {
		EntityLivingBase t = p.getThrower();
		if (t instanceof EntityPlayer) return (EntityPlayer) t;
		EntityPlayer best = null;
		double bestD = 2.5;
		for (EntityPlayer pl : mc.world.playerEntities) {
			if (pl == mc.player) continue;
			double d = new Vec3d(pl.posX, pl.posY + pl.getEyeHeight() - 0.1, pl.posZ).distanceTo(new Vec3d(p.prevPosX, p.prevPosY, p.prevPosZ));
			if (d < bestD) {
				bestD = d;
				best = pl;
			}
		}
		return best;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityEnderPearl) || !seen.add(e.getEntityId())) continue;
			EntityEnderPearl p = (EntityEnderPearl) e;
			EntityPlayer who = thrower(p);
			if (who == null || !CombatUtil.validTarget(who, true, true) || mc.player.getDistanceToEntity(who) > range.getValDouble()) continue;
			Vec3d at = land(new Vec3d(p.posX, p.posY, p.posZ), p.motionX, p.motionY, p.motionZ);
			if (at == null) continue;
			target = at;
			throwAt = System.currentTimeMillis() + (long) delay.getValDouble();
			shown = at;
			shownUntil = System.currentTimeMillis() + 3000;
		}
		if (seen.size() > 300) seen.clear();
		if (target != null && System.currentTimeMillis() >= throwAt) {
			if (mc.currentScreen != null && System.currentTimeMillis() - throwAt < 1000) return; // wait for chat etc. to close
			Vec3d t = target;
			target = null;
			throwAt(t);
		}
	}

	private void throwAt(Vec3d t) {
		if (mc.currentScreen != null || mc.player.getCooldownTracker().hasCooldown(Items.ENDER_PEARL)) return;
		boolean offhand = mc.player.getHeldItemOffhand().getItem() == Items.ENDER_PEARL;
		int slot = offhand ? -1 : InvUtil.findHotbar(Items.ENDER_PEARL);
		if (!offhand && slot < 0) return;
		Vec3d eye = new Vec3d(mc.player.posX, mc.player.posY + mc.player.getEyeHeight() - 0.1, mc.player.posZ);
		float yaw = (float) (Math.toDegrees(Math.atan2(t.zCoord - eye.zCoord, t.xCoord - eye.xCoord)) - 90.0);
		double mx = mc.player.motionX, my = mc.player.onGround ? 0 : mc.player.motionY, mz = mc.player.motionZ;
		// coarse pass from aiming down to aiming up (low arcs first, they land sooner), then refine
		float bestPitch = 0;
		double bestMiss = Double.MAX_VALUE;
		for (float pitch = 88; pitch >= -88; pitch -= 2) {
			double miss = miss(eye, yaw, pitch, mx, my, mz, t);
			if (miss < bestMiss - 0.3) {
				bestMiss = miss;
				bestPitch = pitch;
			}
		}
		float c = bestPitch;
		for (float pitch = c - 2; pitch <= c + 2; pitch += 0.25F) {
			double miss = miss(eye, yaw, pitch, mx, my, mz, t);
			if (miss < bestMiss) {
				bestMiss = miss;
				bestPitch = pitch;
			}
		}
		if (bestMiss > accuracy.getValDouble()) {
			PlayerUtil.chat("§7PearlFollow: can't reach where their pearl lands");
			return;
		}
		int old = mc.player.inventory.currentItem;
		if (!offhand) mc.player.inventory.currentItem = slot;
		PlayerUtil.sendRotation(yaw, bestPitch);
		mc.playerController.processRightClick(mc.player, mc.world, offhand ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND);
		if (!offhand && back.getValBoolean()) mc.player.inventory.currentItem = old;
		PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
	}

	private static double miss(Vec3d eye, float yaw, float pitch, double mx, double my, double mz, Vec3d t) {
		double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
		double dx = -Math.sin(yr) * Math.cos(pr), dy = -Math.sin(pr), dz = Math.cos(yr) * Math.cos(pr);
		Vec3d l = land(eye, dx * 1.5 + mx, dy * 1.5 + my, dz * 1.5 + mz);
		return l == null ? Double.MAX_VALUE : l.distanceTo(t);
	}

	@Override
	public void onRender3D(float pt) {
		if (!show.getValBoolean() || shown == null || System.currentTimeMillis() > shownUntil) return;
		RenderUtil.begin3D(2.0F, pt);
		RenderUtil.box(new AxisAlignedBB(shown.xCoord - 0.4, shown.yCoord, shown.zCoord - 0.4, shown.xCoord + 0.4, shown.yCoord + 0.1, shown.zCoord + 0.4), 0xC0B44BFF, true);
		RenderUtil.end3D();
	}

	@Override
	public void onWorldChange() {
		seen.clear();
		target = null;
		shown = null;
	}
}
