package borealis.client.module.combat;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.CPacketPlayer;

/**
 * Turns hits into critical hits. Packet: tells the server you're a tiny bit
 * up in the air for the hit. Jump: hops before the hit when you're standing
 * still on the ground (works on stricter servers, but you move).
 */
public class Criticals extends Module {

	private final Setting mode = addMode("Mode", "Packet", "Packet", "Jump");
	private final Setting onlyCharged = addCheck("Only fully charged hits", true);

	public Criticals() {
		super("Criticals", "Makes your hits critical hits", Category.COMBAT);
	}

	private boolean canCrit() {
		return mc.player.onGround && !mc.player.isInWater() && !mc.player.isInLava() && !mc.player.isOnLadder()
				&& !mc.player.isRiding() && !mc.player.capabilities.isFlying;
	}

	@Override
	public void onAttack(Entity target) {
		if (!(target instanceof EntityLivingBase) || !canCrit()) return;
		if (onlyCharged.getValBoolean() && mc.player.getCooledAttackStrength(0.5F) < 0.9F) return;
		if (mode.getValString().equals("Jump")) {
			mc.player.jump();
			return;
		}
		double x = mc.player.posX, y = mc.player.posY, z = mc.player.posZ;
		Borealis.sendDirect(new CPacketPlayer.Position(x, y + 0.0625, z, false));
		Borealis.sendDirect(new CPacketPlayer.Position(x, y, z, false));
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}
}
