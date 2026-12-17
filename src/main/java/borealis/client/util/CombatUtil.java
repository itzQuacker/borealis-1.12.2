package borealis.client.util;

import borealis.client.Borealis;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.math.MathHelper;

/** Target selection and weapon helpers shared by the combat modules. */
public final class CombatUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();

	private CombatUtil() {
	}

	/** Angle in degrees between where you look and the entity (0 = dead centre). */
	public static float angleTo(Entity e) {
		float[] rot = PlayerUtil.rotationsTo(e);
		float dy = Math.abs(MathHelper.wrapDegrees(rot[0] - mc.player.rotationYaw));
		float dp = Math.abs(rot[1] - mc.player.rotationPitch);
		return (float) Math.sqrt(dy * dy + dp * dp);
	}

	public static boolean validTarget(Entity e, boolean playersOnly, boolean invisibles) {
		if (e == mc.player || !(e instanceof EntityLivingBase) || !e.isEntityAlive()) return false;
		if (((EntityLivingBase) e).getHealth() <= 0) return false;
		if (e.isInvisible() && !invisibles) return false;
		if (e instanceof EntityPlayer) {
			if (borealis.client.module.combat.AntiBot.isBot(e)) return false;
			if (borealis.client.module.combat.Teams.sameTeam(e)) return false;
			return !Borealis.instance.friends.isFriend(e.getName());
		}
		return !playersOnly && e instanceof IMob;
	}

	/** Best target by angle within range and field of view (fov = full cone in degrees). */
	public static EntityLivingBase target(double range, float fov, boolean playersOnly, boolean invisibles) {
		EntityLivingBase best = null;
		float bestScore = Float.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!validTarget(e, playersOnly, invisibles)) continue;
			double d = mc.player.getDistanceToEntity(e);
			if (d > range) continue;
			float a = angleTo(e);
			if (a > fov / 2) continue;
			float score = a + (float) d * 2; // prefer centred, then close
			if (score < bestScore) {
				bestScore = score;
				best = (EntityLivingBase) e;
			}
		}
		return best;
	}

	/** Nearest end crystal within range and fov, or null. */
	public static EntityEnderCrystal crystal(double range, float fov) {
		EntityEnderCrystal best = null;
		float bestScore = Float.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityEnderCrystal) || !e.isEntityAlive()) continue;
			double d = mc.player.getDistanceToEntity(e);
			if (d > range) continue;
			float a = angleTo(e);
			if (a > fov / 2) continue;
			if (a + d * 2 < bestScore) {
				bestScore = a + (float) d * 2;
				best = (EntityEnderCrystal) e;
			}
		}
		return best;
	}

	public static boolean isWeapon(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		Item i = s.getItem();
		return i instanceof ItemSword || i instanceof ItemAxe;
	}

	public static boolean holdingWeapon() {
		return isWeapon(mc.player.getHeldItemMainhand());
	}

	/** Hotbar slot of the strongest sword, or -1. */
	public static int bestSwordSlot() {
		int best = -1;
		float dmg = -1;
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(s) || !(s.getItem() instanceof ItemSword)) continue;
			float d = ((ItemSword) s.getItem()).getDamageVsEntity();
			if (d > dmg) {
				dmg = d;
				best = i;
			}
		}
		return best;
	}

	public static int axeSlot() {
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!InvUtil.isEmpty(s) && s.getItem() instanceof ItemAxe) return i;
		}
		return -1;
	}

	/** Falling fast enough that a hit now would be a critical. */
	public static boolean canCrit() {
		return !mc.player.onGround && mc.player.fallDistance > 0.0F && mc.player.motionY < 0
				&& !mc.player.isInWater() && !mc.player.isOnLadder() && mc.player.getRidingEntity() == null;
	}

	/** Moves an angle toward a target angle by at most {@code step} degrees. */
	public static float approach(float current, float target, float step) {
		float diff = MathHelper.wrapDegrees(target - current);
		if (Math.abs(diff) <= step) return current + diff;
		return current + Math.signum(diff) * step;
	}
}
