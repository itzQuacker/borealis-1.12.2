package borealis.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;

public final class PlayerUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();

	public static final String PREFIX = "§3[§bBorealis§3]§r ";

	private PlayerUtil() {
	}

	public static boolean inGame() {
		return mc.player != null && mc.world != null;
	}

	/** Prints a client-side chat line (never sent to the server). */
	public static void chat(String msg) {
		if (mc.ingameGUI != null) {
			mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString(PREFIX + msg));
		}
	}

	/** {yaw, pitch} needed to look at a point from the player's eyes. */
	public static float[] rotationsTo(Vec3d target) {
		double dx = target.xCoord - mc.player.posX;
		double dy = target.yCoord - (mc.player.posY + mc.player.getEyeHeight());
		double dz = target.zCoord - mc.player.posZ;
		double flat = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, flat));
		return new float[] { mc.player.rotationYaw + MathHelper.wrapDegrees(yaw - mc.player.rotationYaw),
				MathHelper.clamp(pitch, -90.0F, 90.0F) };
	}

	public static float[] rotationsTo(Entity e) {
		double y = e.posY + e.getEyeHeight() * 0.85D;
		return rotationsTo(new Vec3d(e.posX, y, e.posZ));
	}

	/** Tell the server we are looking somewhere without moving the camera. */
	public static void sendRotation(float yaw, float pitch) {
		mc.player.connection.sendPacket(new CPacketPlayer.Rotation(yaw, pitch, mc.player.onGround));
	}

	/** Throws/uses the item in a hotbar slot while looking straight down. */
	public static void useHotbarItemLookingDown(int hotbarSlot) {
		int prev = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = hotbarSlot;
		sendRotation(mc.player.rotationYaw, 90.0F);
		mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
		mc.player.inventory.currentItem = prev;
		sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
	}

	public static boolean isMoving() {
		// field_192832_b is the forward/back input in this mapping
		return mc.player.movementInput.field_192832_b != 0.0F || mc.player.movementInput.moveStrafe != 0.0F;
	}
}
