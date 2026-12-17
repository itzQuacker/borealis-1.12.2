package net.minecraft.backport.core;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * 1.13 swimming and 1.14 crawling for 1.12.2 players.
 *
 * Swimming: sprint while your head is under water and you lie flat, steer up and
 * down with where you look, and move faster (water drag 0.9 instead of 0.8).
 * Crawling: when there's no room to stand (a 1-block gap, a trapdoor shut above
 * you) you stay 0.6 blocks tall and move at sneaking speed.
 *
 * The pose itself never touches the network: it's worked out the same way on
 * every side from the sprint flag and water, so nothing new is sent to servers.
 * The physics (smaller hitbox, faster swimming, steering) only runs where this
 * client's own code is the server, i.e. singleplayer and worlds you host. On a
 * normal 1.12 server the server would disagree about where you can go, so there
 * you only get the look of swimming.
 */
public final class SwimPose {

	public static final float SWIM_SIZE = 0.6F;
	/** How fast the lying-down animation blends in and out per tick (1.13 uses 0.09). */
	private static final float BLEND = 0.09F;

	private SwimPose() {
	}

	/** True where swimming/crawling may change the hitbox and movement. */
	public static boolean physicsAllowed(EntityPlayer p) {
		if (p.world == null || !p.world.isRemote) return true; // the server side of singleplayer / a hosted world
		if (!(p instanceof EntityPlayerSP)) return false; // other players: their own game decides
		Minecraft mc = Minecraft.getMinecraft();
		return mc != null && mc.isIntegratedServerRunning();
	}

	/** 1.13 Entity.updateSwimming: keep swimming while sprinting in water; start only with your head under. */
	public static boolean updateSwimming(EntityPlayer p, boolean wasSwimming) {
		if (p.isRiding() || p.capabilities.isFlying || p.isElytraFlying() || p.isSpectator() || p.isPlayerSleeping()) return false;
		if (!p.isSprinting() || !p.isInWater()) return false;
		return wasSwimming || p.isInsideOfMaterial(Material.WATER);
	}

	/**
	 * Where the first-person camera should sit. Normally the real eye height. Where
	 * the physics don't run (normal servers) a swimmer's view still drops to swim
	 * height, like modern Minecraft; only the camera moves, never the hitbox.
	 */
	public static float cameraTarget(EntityPlayer p) {
		if (!physicsAllowed(p) && p.bpSwimming) return 0.4F;
		return p.getEyeHeight();
	}

	/** True when the camera is lowered for looks only (a swimmer on a normal server). */
	public static boolean cameraOnly(EntityPlayer p) {
		return p.bpSwimming && !physicsAllowed(p);
	}

	/** Head under water and in water: the player may start a swim by sprinting (double-tap W works too). */
	public static boolean canStartSwim(EntityPlayer p) {
		return physicsAllowed(p) && p.isInWater() && p.isInsideOfMaterial(Material.WATER);
	}

	/** 1.14 crawling: 0.6 tall without elytra, sleep or a swim. */
	public static boolean isCrawling(EntityPlayer p) {
		return p.height == SWIM_SIZE && !p.isElytraFlying() && !p.isPlayerSleeping() && !p.bpSwimming && !p.isRiding();
	}

	/** Lying flat for the renderer: swimming, or crawling. */
	public static boolean isVisuallySwimming(EntityPlayer p) {
		return !p.isRiding() && (p.bpSwimming || isCrawling(p)); // never lying flat in a boat or on a mount
	}

	/** Advances the 0..1 blend of the lying-down animation; returns the new value. */
	public static float stepAnimation(EntityPlayer p, float amount) {
		return isVisuallySwimming(p) ? Math.min(1.0F, amount + BLEND) : Math.max(0.0F, amount - BLEND);
	}

	/** 1.13 EntityLivingBase.travel: sprinting in water uses 0.9 drag instead of 0.8. */
	public static float waterSlowDown(EntityLivingBase e, float vanilla) {
		if (e instanceof EntityPlayer && e.isSprinting() && physicsAllowed((EntityPlayer) e)) return 0.9F;
		return vanilla;
	}

	/** True when the box (shrunk a hair so touching faces don't count) hits a block. */
	public static boolean collides(EntityPlayer p, AxisAlignedBB box) {
		return p.world.collidesWithAnyBlock(box.contract(1.0E-7D));
	}

	/** 1.13 ModelBiped.rotLerpRad: blends two angles the short way round. */
	public static float lerpAngle(float f, float from, float to) {
		float d = (to - from) % ((float) Math.PI * 2F);
		if (d < -(float) Math.PI) d += (float) Math.PI * 2F;
		if (d >= (float) Math.PI) d -= (float) Math.PI * 2F;
		return from + f * d;
	}

	public static float lerp(float f, float from, float to) {
		return from + f * (to - from);
	}

	/** 1.13 ModelBiped.getArmAngleSq: the curve of the swim stroke. */
	public static float armAngle(float f) {
		return -65.0F * f + f * f;
	}
}
