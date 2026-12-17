package borealis.client.module.combat;

import java.util.Random;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;

/**
 * Attacks whatever your crosshair is on. Smart timing waits for your swing
 * to recharge, and a random reaction delay (min..max) between the crosshair
 * landing and the hit keeps it human-looking. It waits until the target can
 * take damage again (no swings wasted on their hurt time), skips players
 * blocking with a shield unless you can axe it, and pauses while you eat,
 * drink or draw a bow.
 *
 * Crit timing: a crit needs you falling (not sprinting) with your swing more
 * than 90% charged. The hit is held while you're going up; while you're
 * falling it waits for the charge if that finishes before you land; and
 * "Jump for crits" jumps early, timed so the fall starts just as your swing
 * finishes charging, instead of waiting for a full charge and then jumping.
 */
public class TriggerBot extends Module {

	private final Setting minDelay = addSlider("Min delay ms", 40, 0, 400, true);
	private final Setting maxDelay = addSlider("Max delay ms", 110, 0, 600, true);
	private final Setting cooldown = addSlider("Cooldown", 0.95, 0.5, 1.0, false);
	private final Setting onlyCrits = addCheck("Only crits", false);
	private final Setting critTiming = addMode("Crit timing", "In the air", "Off", "In the air", "Jump for crits");
	private final Setting stopSprint = addCheck("Stop sprint for crits", true);
	private final Setting players = addCheck("Players", true);
	private final Setting mobs = addCheck("Mobs", true);
	private final Setting animals = addCheck("Animals", false);
	private final Setting weapon = addCheck("Weapon only", false);
	private final Setting hurtTiming = addCheck("Hit when they can take damage", true);
	private final Setting skipShields = addCheck("Skip blocking players (no axe)", true);
	private final Setting pauseUsing = addCheck("Pause while using items", true);
	private final Setting holdAttack = addCheck("Only while holding attack", false);

	private final Random rng = new Random();
	private Entity aimed;
	private long fireAt;

	public TriggerBot() {
		super("TriggerBot", "Attacks when your crosshair is on a target", Category.COMBAT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (pauseUsing.getValBoolean() && mc.player.isHandActive()) return; // eating, drinking, drawing a bow, blocking
		if (holdAttack.getValBoolean() && !mc.gameSettings.keyBindAttack.isKeyDown()) {
			aimed = null;
			return;
		}
		RayTraceResult hit = mc.objectMouseOver;
		Entity e = hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY ? hit.entityHit : null;
		if (!valid(e)) {
			aimed = null;
			return;
		}
		if (e != aimed) { // crosshair just landed: pick a reaction delay
			aimed = e;
			double lo = minDelay.getValDouble(), hi = Math.max(lo, maxDelay.getValDouble());
			fireAt = System.currentTimeMillis() + (long) (lo + rng.nextDouble() * (hi - lo));
		}
		if (System.currentTimeMillis() < fireAt) return;
		// right after a hit they can't take full damage for half a second: a swing now is wasted and resets your charge
		if (hurtTiming.getValBoolean() && ((EntityLivingBase) e).hurtTime > 1) return;
		if (skipShields.getValBoolean() && blockingWithoutAnswer(e)) return;
		String timing = critTiming.getValString();
		boolean timed = !timing.equals("Off");
		// the server only crits above 90% charge
		double need = timed || onlyCrits.getValBoolean() ? Math.max(cooldown.getValDouble(), CRIT_CHARGE) : cooldown.getValDouble();
		int chargeIn = ticksUntilCharged(need);
		if (timed && inAir()) {
			if (!CombatUtil.canCrit()) return; // still going up: wait for the fall
			// falling: if the charge finishes before you land, wait for it and crit; if you'd land
			// first, the hit waits for the charge on the ground like a normal one
			if (chargeIn > 0) return;
		}
		if (timing.equals("Jump for crits") && canJumpForCrit()) {
			// jump so the fall begins as the swing finishes charging (the hit lands on the first falling tick)
			if (chargeIn <= ticksToFall()) mc.player.jump();
			return;
		}
		if (chargeIn > 0) return;
		boolean crit = CombatUtil.canCrit();
		if (onlyCrits.getValBoolean() && !crit) return;

		if (crit && stopSprint.getValBoolean() && mc.player.isSprinting()) {
			// 1.12 never crits a sprinting hit: stop sprinting for it (sprint comes back when you keep running)
			mc.player.setSprinting(false);
			mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketEntityAction(mc.player,
					net.minecraft.network.play.client.CPacketEntityAction.Action.STOP_SPRINTING));
		}
		mc.playerController.attackEntity(mc.player, e);
		mc.player.swingArm(EnumHand.MAIN_HAND);
		aimed = null; // next hit gets a fresh reaction delay
	}

	/** The game's crit check: charge above 0.9 (with a little margin for timing). */
	private static final double CRIT_CHARGE = 0.92;

	/** Ticks until your swing is charged to {@code need} (0 = now), measured like the server does. */
	private int ticksUntilCharged(double need) {
		float delay = mc.player.getCooldownPeriod();
		double have = mc.player.getCooledAttackStrength(0.5F);
		if (have >= need) return 0;
		return (int) Math.ceil((need - have) * delay);
	}

	/** Ticks from jumping until the first tick you're falling (when a hit can crit). */
	private int ticksToFall() {
		double vy = 0.42;
		net.minecraft.potion.PotionEffect jb = mc.player.getActivePotionEffect(net.minecraft.init.MobEffects.JUMP_BOOST);
		if (jb != null) vy += 0.1 * (jb.getAmplifier() + 1);
		int t = 0;
		while (vy >= 0 && t < 40) {
			t++;
			vy = (vy - 0.08) * 0.98;
		}
		return t;
	}

	/** On the ground with room to jump, and not sneaking, swimming or climbing. */
	private boolean canJumpForCrit() {
		if (!mc.player.onGround || mc.player.isInWater() || mc.player.isInLava() || mc.player.isOnLadder() || mc.gameSettings.keyBindSneak.isKeyDown()
				|| mc.player.getRidingEntity() != null) return false;
		// a ceiling right above would cut the jump short and there'd be no fall to crit with
		return mc.world.getCollisionBoxes(mc.player, mc.player.getEntityBoundingBox().offset(0, 1.2, 0)).isEmpty();
	}

	/** Off the ground in a way that can turn into a crit (not swimming, climbing or riding). */
	private boolean inAir() {
		return !mc.player.onGround && !mc.player.isInWater() && !mc.player.isInLava() && !mc.player.isOnLadder()
				&& mc.player.getRidingEntity() == null && !mc.player.capabilities.isFlying;
	}

	@Override
	public String getInfo() {
		return critTiming.getValString().equals("Off") ? null : "Crits";
	}

	/** They're blocking with a shield and you have nothing to break it with: the hit would do nothing. */
	private boolean blockingWithoutAnswer(Entity e) {
		if (!(e instanceof EntityPlayer) || !ShieldBreaker.shieldUp(e)) return false;
		if (mc.player.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemAxe) return false;
		Module sb = Borealis.instance.moduleManager.getModule("ShieldBreaker");
		return sb == null || !sb.isToggled() || CombatUtil.axeSlot() < 0; // ShieldBreaker swaps to the axe for this hit
	}

	private boolean valid(Entity e) {
		if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || ((EntityLivingBase) e).getHealth() <= 0) return false;
		if (e instanceof EntityPlayer) {
			// friends, teammates and bots are left alone (AntiBot / Teams settings)
			if (!players.getValBoolean() || !CombatUtil.validTarget(e, true, true)) return false;
		} else if (e instanceof net.minecraft.entity.monster.IMob) {
			if (!mobs.getValBoolean()) return false;
		} else if (e instanceof net.minecraft.entity.passive.EntityAnimal || e instanceof net.minecraft.entity.passive.EntityAmbientCreature
				|| e instanceof net.minecraft.entity.passive.EntityWaterMob) {
			if (!animals.getValBoolean()) return false;
		} else {
			return false; // villagers, armour stands, golems...
		}
		return !weapon.getValBoolean() || CombatUtil.holdingWeapon();
	}
}
