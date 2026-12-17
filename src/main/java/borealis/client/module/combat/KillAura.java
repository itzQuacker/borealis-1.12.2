package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import borealis.client.util.ServerHit;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;

public class KillAura extends Module {

	private final Setting range = addSlider("Range", 3.8, 2.0, 6.0, false);
	private final Setting timing = addMode("Timing", "Cooldown", "Cooldown", "CPS");
	private final Setting cps = addSlider("CPS", 10, 1, 20, true);
	private final Setting players = addCheck("Players", true);
	private final Setting mobs = addCheck("Mobs", true);
	private final Setting animals = addCheck("Animals", false);
	private final Setting invisibles = addCheck("Invisibles", false);
	private final Setting rotation = addMode("Rotation", "Silent", "Silent", "Camera", "None");
	private final Setting fov = addSlider("FOV", 360, 30, 360, true);
	private final Setting sort = addMode("Sort", "Closest", "Closest", "Lowest health", "Nearest crosshair");
	private final Setting stay = addCheck("Stay on target", true);
	private final Setting counts = addCheck("Only hits that count", true);
	private final Setting walls = addCheck("Through walls", false);
	private final Setting notUsing = addCheck("Not while using items", true);
	private final Setting weaponOnly = addCheck("Weapon only", false);

	private long lastAttack;
	private EntityLivingBase target;

	public KillAura() {
		super("KillAura", "Attacks nearby entities", Category.COMBAT);
	}

	@Override
	public void onDisable() {
		target = null;
	}

	@Override
	public void onWorldChange() {
		target = null;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) {
			target = null;
			return;
		}
		if (weaponOnly.getValBoolean() && !CombatUtil.holdingWeapon()) {
			target = null;
			return;
		}
		target = findTarget();
		if (target == null) return;

		float[] rot = PlayerUtil.rotationsTo(target);
		if (rotation.getValString().equals("Silent")) {
			borealis.client.util.RotationManager.set(rot[0], rot[1], 5);
		} else if (rotation.getValString().equals("Camera")) {
			mc.player.rotationYaw = rot[0];
			mc.player.rotationPitch = rot[1];
		}

		// vanilla never attacks while you eat, drink, draw a bow or block
		if (notUsing.getValBoolean() && mc.player.isHandActive()) return;
		if (!readyToAttack()) return;
		mc.playerController.attackEntity(mc.player, target);
		mc.player.swingArm(EnumHand.MAIN_HAND);
		lastAttack = System.currentTimeMillis();
	}

	private boolean readyToAttack() {
		if (timing.getValString().equalsIgnoreCase("Cooldown")) {
			return mc.player.getCooledAttackStrength(0.5F) >= 1.0F;
		}
		return System.currentTimeMillis() - lastAttack >= 1000L / Math.max(1, (long) cps.getValDouble());
	}

	private EntityLivingBase findTarget() {
		// keep hitting the same one while it's still fair game
		if (stay.getValBoolean() && target != null && target.world == mc.world && canHit(target)) return target;
		EntityLivingBase best = null;
		double bestScore = Double.MAX_VALUE;
		String by = sort.getValString();
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityLivingBase) || !canHit((EntityLivingBase) e)) continue;
			EntityLivingBase living = (EntityLivingBase) e;
			double score = by.equals("Lowest health") ? living.getHealth() + living.getAbsorptionAmount()
					: by.equals("Nearest crosshair") ? CombatUtil.angleTo(living) : mc.player.getDistanceToEntity(living);
			if (score < bestScore) {
				bestScore = score;
				best = living;
			}
		}
		return best;
	}

	/** In range, in view, a kind you attack, and a hit the server would take. */
	private boolean canHit(EntityLivingBase e) {
		if (e == mc.player || !e.isEntityAlive() || e.getHealth() <= 0.0F) return false;
		if (!isValid(e)) return false;
		if (mc.player.getDistanceToEntity(e) > range.getValDouble()) return false;
		if (CombatUtil.angleTo(e) > fov.getValDouble() / 2) return false;
		if (!walls.getValBoolean() && !ServerHit.seen(e.posX, e.posY, e.posZ, e.getEyeHeight())) return false;
		if (counts.getValBoolean() && !ServerHit.wouldCount(e)) return false;
		return true;
	}

	private boolean isValid(EntityLivingBase e) {
		if (e.isInvisible() && !invisibles.getValBoolean()) return false;
		if (e instanceof EntityPlayer) {
			// friends, your team and bots are left alone, like every other combat module
			return players.getValBoolean() && CombatUtil.validTarget(e, true, invisibles.getValBoolean());
		}
		if (e instanceof IMob) return mobs.getValBoolean();
		if (e instanceof EntityAnimal) return animals.getValBoolean();
		return false;
	}

	@Override
	public String getInfo() {
		if (target == null || mc.player == null) return null;
		return target.getName() + " " + Math.round(mc.player.getDistanceToEntity(target) * 10) / 10.0;
	}
}
