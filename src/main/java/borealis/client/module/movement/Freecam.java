package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.CPacketPlayer;

/**
 * Fly the camera around (through walls too) while your body stays where it
 * was. The server sees you standing still; turning it off puts you back.
 */
public class Freecam extends Module {

	public static Freecam INSTANCE;
	private static final int FAKE_ID = -1001337;

	private final Setting speed = addSlider("Speed", 1.0, 0.2, 5.0, false);

	private double x, y, z;
	private float yaw, pitch;
	private boolean wasFlying;
	private EntityOtherPlayerMP body;

	public Freecam() {
		super("Freecam", "Fly the camera around while your body stays put", Category.MOVEMENT);
		INSTANCE = this;
	}

	/** EntityPlayer.onUpdate / EntityPlayerSP.pushOutOfBlocks. */
	public static boolean noClip(Entity e) {
		return INSTANCE != null && INSTANCE.isToggled() && INSTANCE.body != null && e == mc.player;
	}

	@Override
	public void onEnable() {
		if (!PlayerUtil.inGame()) {
			resetToggleSilently();
			return;
		}
		x = mc.player.posX;
		y = mc.player.posY;
		z = mc.player.posZ;
		yaw = mc.player.rotationYaw;
		pitch = mc.player.rotationPitch;
		wasFlying = mc.player.capabilities.isFlying;
		body = new EntityOtherPlayerMP(mc.world, mc.player.getGameProfile());
		body.copyLocationAndAnglesFrom(mc.player);
		body.rotationYawHead = mc.player.rotationYawHead;
		body.inventory.copyInventory(mc.player.inventory);
		mc.world.addEntityToWorld(FAKE_ID, body);
	}

	@Override
	public void onUpdate() {
		if (body == null || mc.player == null) return;
		mc.player.capabilities.isFlying = true;
		mc.player.capabilities.setFlySpeed((float) (0.05 * speed.getValDouble()));
		mc.player.onGround = false;
		mc.player.fallDistance = 0;
		if (!PlayerUtil.isMoving() && !mc.gameSettings.keyBindJump.isKeyDown() && !mc.gameSettings.keyBindSneak.isKeyDown()) {
			mc.player.motionX = mc.player.motionY = mc.player.motionZ = 0;
		}
	}

	@Override
	public boolean onSendPacket(Packet<?> packet) {
		return body != null && packet instanceof CPacketPlayer;
	}

	@Override
	public void onDisable() {
		if (body == null) return;
		if (mc.world != null) mc.world.removeEntityFromWorld(FAKE_ID);
		body = null;
		if (mc.player != null) {
			mc.player.setPositionAndRotation(x, y, z, yaw, pitch);
			mc.player.motionX = mc.player.motionY = mc.player.motionZ = 0;
			mc.player.capabilities.isFlying = wasFlying;
			mc.player.capabilities.setFlySpeed(0.05F);
			mc.player.noClip = false;
		}
	}

	@Override
	public void onWorldChange() {
		body = null; // the old world (and the body in it) is gone
		if (isToggled()) setToggled(false);
	}
}
