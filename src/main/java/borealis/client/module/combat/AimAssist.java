package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;

/**
 * Smoothly pulls your crosshair toward the nearest target in front of you.
 *
 * Smooth because: the target is picked once per tick (cheap), but the aim
 * runs every frame against the target's on-screen (interpolated) position;
 * it eases in like a real mouse flick instead of moving at a fixed speed;
 * and it leaves your aim alone once the crosshair is already on them, so it
 * never jitters while you track someone.
 */
public class AimAssist extends Module {

	private final Setting style = addMode("Style", "Normal", "Normal", "Gentle");
	private final Setting target = addMode("Target", "Players", "Players", "Crystals", "Both");
	private final Setting range = addSlider("Range", 4.5, 2.0, 8.0, false);
	private final Setting fov = addSlider("FOV", 70, 10, 180, true);
	private final Setting strength = addSlider("Strength", 5, 1, 10, true);
	private final Setting speed = addSlider("Max speed", 240, 30, 720, true);
	private final Setting vertical = addCheck("Vertical", true);
	private final Setting stopOnTarget = addCheck("Stop when on target", true);
	private final Setting whileClicking = addCheck("Only while clicking", false);
	private final Setting weapon = addCheck("Weapon only", false);
	private final Setting gentleSpeed = addSlider("Gentle: speed", 3, 1, 10, true);
	private final Setting gentleMouse = addCheck("Gentle: only while moving mouse", true);

	private long lastMouseMove;

	private Entity locked;
	private double lastFramePrecise = borealis.client.util.Clock.ms();

	public AimAssist() {
		super("AimAssist", "Smoothly moves your aim toward targets", Category.COMBAT);
	}

	/** Pick the target once per tick; aiming itself happens every frame. */
	@Override
	public void onUpdate() {
		locked = null;
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (weapon.getValBoolean() && !CombatUtil.holdingWeapon()) return;
		String mode = target.getValString();
		if (!mode.equals("Crystals")) locked = CombatUtil.target(range.getValDouble(), (float) fov.getValDouble(), true, false);
		if (locked == null && !mode.equals("Players")) locked = CombatUtil.crystal(range.getValDouble(), (float) fov.getValDouble());
	}

	@Override
	public void onRender2D() {
		long now = System.currentTimeMillis();
		double nowPrecise = borealis.client.util.Clock.ms();
		float dt = (float) Math.max(0, Math.min(0.05, (nowPrecise - lastFramePrecise) / 1000.0));
		lastFramePrecise = nowPrecise;
		Entity t = locked;
		if (t == null || !PlayerUtil.inGame() || mc.currentScreen != null || !t.isEntityAlive()) return;
		if (whileClicking.getValBoolean() && !mc.gameSettings.keyBindAttack.isKeyDown()) return;
		boolean gentle = style.getValString().equals("Gentle");
		if (mc.mouseHelper != null && (mc.mouseHelper.deltaX != 0 || mc.mouseHelper.deltaY != 0)) lastMouseMove = now;
		// Gentle only nudges while you're already aiming with the mouse
		if (gentle && gentleMouse.getValBoolean() && now - lastMouseMove > 300) return;

		float pt = mc.getRenderPartialTicks();
		// where you and the target are on screen this frame
		double ex = mc.player.prevPosX + (mc.player.posX - mc.player.prevPosX) * pt;
		double ey = mc.player.prevPosY + (mc.player.posY - mc.player.prevPosY) * pt + mc.player.getEyeHeight();
		double ez = mc.player.prevPosZ + (mc.player.posZ - mc.player.prevPosZ) * pt;
		double ox = (t.prevPosX + (t.posX - t.prevPosX) * pt) - t.posX;
		double oy = (t.prevPosY + (t.posY - t.prevPosY) * pt) - t.posY;
		double oz = (t.prevPosZ + (t.posZ - t.prevPosZ) * pt) - t.posZ;
		AxisAlignedBB box = t.getEntityBoundingBox().offset(ox, oy, oz);

		// aim at the point of their hitbox closest to where you already look
		float yaw = mc.player.rotationYaw, pitch = mc.player.rotationPitch;
		double cx = (box.minX + box.maxX) / 2, cy = (box.minY + box.maxY) / 2, cz = (box.minZ + box.maxZ) / 2;
		double dist = Math.sqrt((cx - ex) * (cx - ex) + (cy - ey) * (cy - ey) + (cz - ez) * (cz - ez));
		double lx = -MathHelper.sin(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
		double ly = -MathHelper.sin(pitch * 0.017453292F);
		double lz = MathHelper.cos(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
		double px = ex + lx * dist, py = ey + ly * dist, pz = ez + lz * dist;
		double w = (box.maxX - box.minX) * 0.3, h = box.maxY - box.minY;
		double ax = MathHelper.clamp(px, box.minX + w, box.maxX - w);
		double ay = MathHelper.clamp(py, box.minY + h * 0.3, box.maxY - h * 0.12);
		double az = MathHelper.clamp(pz, box.minZ + w, box.maxZ - w);

		boolean onTarget = Math.abs(ax - px) < 1e-3 && Math.abs(ay - py) < 1e-3 && Math.abs(az - pz) < 1e-3;
		if (onTarget && stopOnTarget.getValBoolean()) return; // already on them: don't fight your mouse

		double dx = ax - ex, dy = ay - ey, dz = az - ez;
		float wantYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		float wantPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));

		// ease toward it: covers a fraction of the gap each frame, capped by Max speed
		float k = 1.0F - (float) Math.exp(-strength.getValDouble() * 2.2 * dt);
		float maxStep = (float) speed.getValDouble() * dt;
		if (gentle) { // a slow, steady drift toward them instead of a pull
			double g = gentleSpeed.getValDouble();
			k = 1.0F - (float) Math.exp(-0.25 * g * dt);
			maxStep = (float) Math.min(speed.getValDouble(), 6 + g * 5) * dt;
		}
		float diffYaw = MathHelper.wrapDegrees(wantYaw - yaw);
		float stepYaw = MathHelper.clamp(diffYaw * k, -maxStep, maxStep);
		if (Math.abs(diffYaw) < 0.15F) stepYaw = 0; // dead zone: no micro-shaking
		mc.player.rotationYaw += stepYaw;
		mc.player.prevRotationYaw += stepYaw; // keep interpolation smooth
		if (vertical.getValBoolean()) {
			float diffPitch = wantPitch - pitch;
			float stepPitch = MathHelper.clamp(diffPitch * k * (gentle ? 0.5F : 0.8F), -maxStep * 0.7F, maxStep * 0.7F);
			if (Math.abs(diffPitch) < 0.15F) stepPitch = 0;
			float np = MathHelper.clamp(pitch + stepPitch, -90, 90);
			mc.player.prevRotationPitch += np - pitch;
			mc.player.rotationPitch = np;
		}
	}

	@Override
	public String getInfo() {
		return style.getValString().equals("Gentle") ? "Gentle" : target.getValString();
	}
}
