package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.Maces;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RotationManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;

/**
 * Breaks shields. When someone has really been blocking (a raised shield
 * only starts blocking after 5 ticks; an axe hit before that isn't blocked,
 * so it disables nothing), it swaps to a real axe for one hit, which stuns
 * their shield for five seconds, then swaps back to your weapon and bursts
 * follow-up hits while the shield is down.
 *
 * On click: does this when you attack someone blocking.
 * Auto: finds the nearest blocking player in range and does it by itself,
 * turning toward them server-side if you let it.
 */
public class ShieldBreaker extends Module {

	private final Setting mode = addMode("Mode", "Auto", "On click", "Auto");
	private final Setting range = addSlider("Range", 3.5, 2.5, 6.0, false);
	private final Setting fov = addSlider("Auto: field of view", 120, 30, 360, true);
	private final Setting rotate = addCheck("Auto: turn toward them", true);
	private final Setting followUp = addCheck("Follow-up hits", true);
	private final Setting followCount = addSlider("Follow-up hits count", 2, 1, 5, true);
	private final Setting fastReturn = addCheck("Swap back instantly", true);
	private final Setting anyBreak = addCheck("Follow up every shield break", true);
	private final Setting followChance = addSlider("Follow-up chance %", 100, 0, 100, true);

	private Entity target;
	private int restoreSlot = -1, followIn, restoreIn, followsLeft;
	private boolean swapping;
	private long lastStunCheck = System.currentTimeMillis();


	public ShieldBreaker() {
		super("ShieldBreaker", "Axes shields down, then bursts hits while they're stunned", Category.COMBAT);
	}

	static boolean shieldUp(Entity t) {
		if (!(t instanceof EntityLivingBase)) return false;
		EntityLivingBase e = (EntityLivingBase) t;
		EnumHand h = borealis.client.module.render.ShieldView.blockingHand(e);
		return h != null && e.getHeldItem(h).getItem() instanceof ItemShield;
	}

	/** Their shield is up and really blocking (see ShieldView), so an axe hit will disable it. */
	private boolean blockingNow(Entity t) {
		return shieldUp(t) && borealis.client.module.render.ShieldView.readyToStun((EntityLivingBase) t);
	}

	/** A real axe in the hotbar (maces arrive as stand-in axes: not those), or -1. */
	private int axeSlot() {
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!InvUtil.isEmpty(s) && s.getItem() instanceof ItemAxe && !Maces.isMace(s)
					&& !s.getDisplayName().toLowerCase().contains("mace")) return i;
		}
		return -1;
	}

	/** Swaps to the axe for a hit on t; true if an axe hit is ready to send. */
	private boolean axeFor(Entity t) {
		if (!blockingNow(t)) return false;
		int axe = axeSlot();
		if (axe < 0) return false;
		if (restoreSlot < 0) restoreSlot = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = axe;
		target = t;
		restoreIn = 2;
		followIn = 40; // wait up to 2 s for a charged swing before giving up
		followsLeft = (int) followCount.getValDouble();
		return true;
	}

	@Override
	public void onAttack(Entity t) {
		if (swapping || mode.getValString().equals("Auto") || !PlayerUtil.inGame()) return;
		if (valid(t)) axeFor(t);
	}

	private boolean valid(Entity t) {
		return CombatUtil.validTarget(t, true, false);
	}


	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (restoreSlot >= 0 && (fastReturn.getValBoolean() || --restoreIn <= 0)) {
			mc.player.inventory.currentItem = restoreSlot;
			restoreSlot = -1;
		}
		// any shield break near you (your axe or a teammate's) is a stun: use it
		if (anyBreak.getValBoolean()) {
			long now = System.currentTimeMillis();
			for (Entity s : borealis.client.module.render.ShieldView.stunsSince(lastStunCheck)) {
				if (s == target || !valid(s) || mc.player.getDistanceToEntity(s) > range.getValDouble() + 1) continue;
				if (Math.random() * 100 >= followChance.getValDouble()) continue;
				target = s;
				followsLeft = (int) followCount.getValDouble();
				followIn = 40;
			}
			lastStunCheck = now;
		}
		// follow-up burst while the shield is down
		if (target != null && restoreSlot < 0) {
			boolean gone = !target.isEntityAlive() || mc.player.getDistanceToEntity(target) > range.getValDouble() + 1;
			// their shield is back up and the stun has run out: hits would just be blocked
			// (half a second of grace first: the server's "shield broke" news takes a ping to arrive)
			boolean shieldBack = followIn < 30 && shieldUp(target)
					&& borealis.client.module.render.ShieldView.stunLeftMs(target) <= 0;
			if (!followUp.getValBoolean() || gone || followsLeft <= 0 || --followIn <= 0 || shieldBack) {
				target = null;
			} else if (mc.player.getCooledAttackStrength(0.5F) >= 0.95F) {
				if (rotate.getValBoolean()) face(target);
				hit(target);
				followsLeft--;
				followIn = 40;
				if (followsLeft <= 0) target = null;
			}
			return;
		}
		if (!mode.getValString().equals("Auto") || mc.currentScreen != null || target != null || axeSlot() < 0) return;
		Entity t = nearestBlocking();
		if (t == null) return;
		if (mc.player.getCooledAttackStrength(0.5F) < 0.9F) return; // a weak hit still disables, but wait for a real swing
		if (rotate.getValBoolean()) face(t);
		if (axeFor(t)) hit(t);
	}

	/** The closest player really blocking, within range and view. */
	private Entity nearestBlocking() {
		Entity best = null;
		double bestD = range.getValDouble();
		for (Entity e : mc.world.loadedEntityList) {
			if (!valid(e) || !blockingNow(e)) continue;
			double d = mc.player.getDistanceToEntity(e);
			if (d > bestD || CombatUtil.angleTo(e) > fov.getValDouble() / 2) continue;
			bestD = d;
			best = e;
		}
		return best;
	}

	private void face(Entity t) {
		float[] r = PlayerUtil.rotationsTo(t);
		RotationManager.set(r[0], r[1], 5);
	}

	private void hit(Entity t) {
		swapping = true;
		try {
			mc.playerController.attackEntity(mc.player, t);
			mc.player.swingArm(EnumHand.MAIN_HAND);
		} finally {
			swapping = false;
		}
	}

	@Override
	public void onWorldChange() {
		target = null;
		restoreSlot = -1;
	}

	@Override
	public void onDisable() {
		if (restoreSlot >= 0 && mc.player != null) mc.player.inventory.currentItem = restoreSlot;
		restoreSlot = -1;
		target = null;
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}
}
