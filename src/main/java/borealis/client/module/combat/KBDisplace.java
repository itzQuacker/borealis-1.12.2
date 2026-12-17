package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * KB displacement: the PvP technique of flicking your camera just before a knockback hit, so the
 * hit's extra knockback (from sprinting or the Knockback enchantment, which goes the way you face)
 * sends them where you choose instead of straight away from you. The base knockback of a hit always
 * pushes them away from you; only the extra part follows your facing.
 *
 * It's a real flick: your camera turns, the turn goes to the server just before the hit (as it does
 * when you flick by hand), and then turns back. With Silent aim on, only the server gets the turn
 * (just before the hit, then straight back) and your camera stays still. Directions:
 *  - Off the edge: towards the nearest drop near them (a ledge, a hole, the void),
 *  - Left / Right: a fixed angle to one side,
 * never further than "Max flick" from where you're looking.
 */
public class KBDisplace extends Module {

	private final Setting direction = addMode("Direction", "Off the edge", "Off the edge", "Left", "Right");
	private final Setting maxFlick = addSlider("Max flick (degrees)", 60, 15, 120, true);
	private final Setting minDrop = addSlider("Off the edge: min drop (blocks)", 3, 2, 10, true);
	private final Setting search = addSlider("Off the edge: look up to (blocks)", 4, 2, 8, false);
	private final Setting needKb = addCheck("Only sprint / Knockback hits", true);
	private final Setting players = addCheck("Players only", true);
	/** How often a hit gets displaced (the rest are plain hits). */
	private final Setting chance = addSlider("Chance %", 100, 1, 100, true);
	private final Setting flickBack = addMode("Flick back", "Smooth", "Smooth", "Instant", "Stay");
	/** The turn only goes to the server for the hit; your camera stays where it is. */
	private final Setting silent = addCheck("Silent aim (camera stays still)", false);

	private boolean silentPending;

	private float homeYaw;
	private int backTicks = -1;

	public KBDisplace() {
		super("KBDisplace", "Flicks your camera just before knockback hits so they fly where you choose (off edges)", Category.COMBAT);
	}

	/** Their extra knockback comes from sprinting or the Knockback enchantment. */
	private boolean extraKnockback() {
		return mc.player.isSprinting()
				|| net.minecraft.enchantment.EnchantmentHelper.getKnockbackModifier(mc.player) > 0;
	}

	@Override
	public void onAttack(Entity target) {
		if (!PlayerUtil.inGame() || backTicks >= 0) return;
		if (players.getValBoolean() && !(target instanceof EntityPlayer)) return;
		if (needKb.getValBoolean() && !extraKnockback()) return;
		if (Math.random() * 100 >= chance.getValDouble()) return; // this hit stays a plain one
		Float yaw = wantedYaw(target);
		if (yaw == null) return;
		if (silent.getValBoolean()) {
			// silent: the server gets the turn just before the hit, your camera doesn't move
			PlayerUtil.sendRotation(yaw.floatValue(), mc.player.rotationPitch);
			silentPending = true;
			return;
		}
		homeYaw = mc.player.rotationYaw;
		// the flick: the camera really turns, and the turn reaches the server before the hit
		mc.player.rotationYaw = yaw.floatValue();
		PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
		backTicks = flickBack.getValString().equals("Instant") ? 0 : flickBack.getValString().equals("Smooth") ? 3 : -1;
	}

	@Override
	public void onAttackSent(Entity target) {
		if (silentPending) {
			// straight back to where you're really looking (the game only resends it when you turn)
			silentPending = false;
			PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
			return;
		}
		if (backTicks == 0) {
			mc.player.rotationYaw = homeYaw;
			backTicks = -1;
		}
	}

	@Override
	public void onUpdate() {
		if (backTicks <= 0 || mc.player == null) return;
		// turn back over a few ticks
		float diff = MathHelper.wrapDegrees(homeYaw - mc.player.rotationYaw);
		mc.player.rotationYaw += diff / backTicks;
		if (--backTicks == 0) backTicks = -1;
	}

	@Override
	public void onDisable() {
		backTicks = -1;
	}

	/** Where to face for this hit, or null to leave it. */
	private Float wantedYaw(Entity t) {
		float now = mc.player.rotationYaw, max = (float) maxFlick.getValDouble();
		String mode = direction.getValString();
		if (mode.equals("Left")) return now - max;
		if (mode.equals("Right")) return now + max;
		// Off the edge: the direction from them to the nearest drop, inside the flick limit
		Float best = null;
		double bestDist = Double.MAX_VALUE;
		for (int i = 0; i < 24; i++) {
			float yaw = now - max + (2 * max) * i / 23.0F;
			double rad = Math.toRadians(yaw);
			double dx = -Math.sin(rad), dz = Math.cos(rad); // where knockback facing this way pushes them
			double drop = dropAlong(t, dx, dz);
			if (drop < bestDist) {
				bestDist = drop;
				best = yaw;
			}
		}
		return bestDist <= search.getValDouble() ? best : null;
	}

	/** How far from them along (dx,dz) the ground drops away (no floor within min drop), or MAX. */
	private double dropAlong(Entity t, double dx, double dz) {
		int need = (int) minDrop.getValDouble();
		for (double d = 0.6; d <= search.getValDouble(); d += 0.4) {
			BlockPos feet = new BlockPos(t.posX + dx * d, t.posY + 0.1, t.posZ + dz * d);
			if (mc.world.getBlockState(feet).getMaterial().blocksMovement()) return Double.MAX_VALUE; // a wall first
			boolean floor = false;
			for (int y = 1; y <= need; y++) {
				if (mc.world.getBlockState(feet.down(y)).getMaterial().blocksMovement()) {
					floor = true;
					break;
				}
			}
			if (!floor) return d;
		}
		return Double.MAX_VALUE;
	}

	@Override
	public String getInfo() {
		int c = (int) chance.getValDouble();
		return direction.getValString() + (c < 100 ? " " + c + "%" : "");
	}
}
