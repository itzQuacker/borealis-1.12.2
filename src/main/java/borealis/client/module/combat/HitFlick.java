package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;

/**
 * Precision flick for criticals: while you are falling it snaps your aim to a
 * nearby target at the chosen speed, lands the hit, and (optionally) flicks
 * back to where you were looking.
 */
public class HitFlick extends Module {

	private final Setting range = addSlider("Range", 3.6, 2.5, 6.0, false);
	private final Setting speed = addSlider("Flick speed", 60, 10, 180, true);
	private final Setting direction = addMode("Direction", "Return", "Return", "Stay");
	private final Setting horizontalOnly = addCheck("Horizontal only", false);
	private final Setting onlyCrits = addCheck("Only crits", true);
	private final Setting players = addCheck("Players only", true);

	private enum State { IDLE, FLICK, RETURN }

	private State state = State.IDLE;
	private EntityLivingBase target;
	private float homeYaw, homePitch;

	public HitFlick() {
		super("HitFlick", "Flicks onto targets for critical hits", Category.COMBAT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) {
			state = State.IDLE;
			return;
		}
		float step = (float) speed.getValDouble();
		switch (state) {
		case IDLE:
			if (onlyCrits.getValBoolean() && !CombatUtil.canCrit()) return;
			if (mc.player.getCooledAttackStrength(0.5F) < 0.95F) return;
			target = CombatUtil.target(range.getValDouble(), 120, players.getValBoolean(), false);
			if (target == null) return;
			homeYaw = mc.player.rotationYaw;
			homePitch = mc.player.rotationPitch;
			state = State.FLICK;
			// fall through to start flicking this tick
		case FLICK:
			if (target == null || !target.isEntityAlive() || mc.player.getDistanceToEntity(target) > range.getValDouble() + 1) {
				state = State.IDLE;
				return;
			}
			float[] rot = PlayerUtil.rotationsTo(target);
			mc.player.rotationYaw = CombatUtil.approach(mc.player.rotationYaw, rot[0], step);
			if (!horizontalOnly.getValBoolean()) {
				mc.player.rotationPitch = MathHelper.clamp(CombatUtil.approach(mc.player.rotationPitch, rot[1], step), -90, 90);
			}
			if (Math.abs(MathHelper.wrapDegrees(rot[0] - mc.player.rotationYaw)) < 6) {
				mc.playerController.attackEntity(mc.player, target);
				mc.player.swingArm(EnumHand.MAIN_HAND);
				state = direction.getValString().equals("Return") ? State.RETURN : State.IDLE;
			}
			break;
		case RETURN:
			mc.player.rotationYaw = CombatUtil.approach(mc.player.rotationYaw, homeYaw, step);
			mc.player.rotationPitch = CombatUtil.approach(mc.player.rotationPitch, homePitch, step);
			if (Math.abs(MathHelper.wrapDegrees(homeYaw - mc.player.rotationYaw)) < 0.5F) state = State.IDLE;
			break;
		default:
			break;
		}
	}

	@Override
	public void onDisable() {
		state = State.IDLE;
	}
}
