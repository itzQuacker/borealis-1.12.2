package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.math.BlockPos;

/**
 * Tells the server you're on the ground while falling, so you take no fall
 * damage.
 *  - Packet: every tick once you've fallen far enough (most reliable).
 *  - Before landing: one packet just before you hit the ground (fewer packets).
 */
public class NoFall extends Module {

	private final Setting mode = addMode("Mode", "Packet", "Packet", "Before landing");
	private final Setting minFall = addSlider("Min fall distance", 2.5, 2, 10, false);
	private final Setting elytra = addCheck("Also while gliding", false);
	private final Setting notCreative = addCheck("Skip in creative", true);

	public NoFall() {
		super("NoFall", "Tells the server you are on the ground while falling", Category.MOVEMENT);
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (mc.player.isElytraFlying() && !elytra.getValBoolean()) return;
		if (notCreative.getValBoolean() && mc.player.capabilities.isCreativeMode) return;
		if (mc.player.fallDistance <= minFall.getValDouble() || mc.player.motionY >= 0) return;
		if (mode.getValString().equals("Before landing")) {
			// ground within the next tick or two of falling?
			double reach = Math.max(1.5, -mc.player.motionY * 2.5);
			BlockPos feet = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
			boolean near = false;
			for (int i = 1; i <= (int) Math.ceil(reach); i++) {
				if (!mc.world.isAirBlock(feet.down(i))) {
					near = true;
					break;
				}
			}
			if (!near) return;
		}
		mc.player.connection.sendPacket(new CPacketPlayer(true));
		if (mode.getValString().equals("Before landing")) mc.player.fallDistance = 0;
	}
}
