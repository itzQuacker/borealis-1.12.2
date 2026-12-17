package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/**
 * Marks who you're fighting.
 *  Halo: a glowing ring that glides up and down them with a soft light curtain.
 *  Orbit: three glowing orbs circling them, each with a fading tail.
 *  Spirit: soft lights drifting around them like a ghost.
 *  Ring / Box: the simple outlines.
 * Everything flashes red for a moment when they take a hit.
 */
public class TargetRenderer extends Module {

	private final Setting style = addMode("Style", "Halo", "Halo", "Glowing", "Orbit", "Spirit", "Ring", "Box");
	private final Setting colour = addMode("Colour", "Theme", "Theme", "Rainbow", "Health", "White", "Custom");
	private final Setting customColour = addColor("Custom colour", 0x8B5CF6);
	private final Setting speed = addSlider("Speed", 1.0, 0.3, 3.0, false);
	private final Setting forget = addSlider("Forget after seconds", 4, 1, 15, true);

	private EntityLivingBase target;
	private long lastHit;
	private float fade; // eases in when you start fighting and out when it ends
	private long lastFrame;

	public TargetRenderer() {
		super("TargetRenderer", "Highlights the player you're fighting", Category.RENDER);
	}

	@Override
	public void onAttack(Entity e) {
		if (e instanceof EntityLivingBase) {
			target = (EntityLivingBase) e;
			lastHit = System.currentTimeMillis();
		}
	}

	private int baseColour(EntityLivingBase t, long now) {
		String c = colour.getValString();
		int rgb;
		if (c.equals("Custom")) rgb = customColour.color();
		else if (c.equals("Rainbow")) rgb = RenderUtil.rainbow(0);
		else if (c.equals("White")) rgb = 0xFFFFFF;
		else if (c.equals("Health")) rgb = borealis.client.ui.Render2D.lerpColor(0xFFEF4444, 0xFF22C55E,
				t.getHealth() / Math.max(1, t.getMaxHealth()));
		else rgb = Theme.accent();
		if (t.hurtTime > 0) { // flash red on a hit
			float k = t.hurtTime / 10.0F;
			rgb = borealis.client.ui.Render2D.lerpColor(0xFF000000 | rgb, 0xFFFF3B3B, k);
		}
		return rgb & 0xFFFFFF;
	}

	private static int a(int rgb, float alpha) {
		return ((int) (Math.max(0, Math.min(1, alpha)) * 255) << 24) | rgb;
	}

	@Override
	public void onRender3D(float pt) {
		long now = System.currentTimeMillis();
		EntityLivingBase t = target;
		boolean active = t != null && t.isEntityAlive() && t.world == mc.world && now - lastHit <= forget.getValDouble() * 1000
				&& mc.player.getDistanceToEntity(t) <= 30;
		float dt = Math.min(0.25F, (now - lastFrame) / 1000.0F); // time-based, so it looks the same at any fps
		lastFrame = now;
		fade = active ? Math.min(1, fade + dt * 5) : Math.max(0, fade - dt * 3);
		if (t == null || fade < 0.02F) {
			if (!active) target = null;
			return;
		}
		double[] p = RenderUtil.interp(t, pt);
		double time = (now % 100000L) / 1000.0 * speed.getValDouble();
		int rgb = baseColour(t, now);
		double r = t.width * 0.75 + 0.1;
		String s = style.getValString();
		if (s.equals("Glowing")) { // the spectral-arrow outline, in your colour
			net.lax1dude.eaglercraft.opengl.GlowOutlines.request(t, rgb);
			return;
		}
		RenderUtil.begin3D(2.0F, pt);
		if (s.equals("Halo")) {
			double h = (Math.sin(time * 2.2) + 1) / 2 * t.height;
			double moving = Math.cos(time * 2.2); // which way it's going: the light trails behind
			RenderUtil.band(p[0], p[1] + h, p[2], r, r + 0.14, a(rgb, 0.95F * fade), a(rgb, 0), 48);
			RenderUtil.band(p[0], p[1] + h, p[2], r - 0.08, r, a(rgb, 0), a(rgb, 0.9F * fade), 48);
			RenderUtil.curtain(p[0], p[1] + h, p[2], r, moving > 0 ? 0.45 : -0.45, a(rgb, 0.55F * fade), a(rgb, 0), 48);
		} else if (s.equals("Orbit")) {
			for (int o = 0; o < 3; o++) {
				double off = o * Math.PI * 2 / 3;
				for (int k = 10; k >= 0; k--) { // the tail: older positions, smaller and dimmer
					double tt = time * 2.6 - k * 0.06;
					double ang = tt + off;
					double y = p[1] + t.height * (0.5 + 0.38 * Math.sin(tt * 1.3 + off * 2));
					float life = 1 - k / 11.0F;
					double ox = p[0] + Math.cos(ang) * r, oz = p[2] + Math.sin(ang) * r;
					orb(ox, y, oz, 0.08 + 0.14 * life, a(rgb, (k == 0 ? 1.0F : 0.7F * life) * fade));
					if (k == 0) orb(ox, y, oz, 0.07, a(0xFFFFFF, 0.95F * fade)); // bright centre
				}
			}
		} else if (s.equals("Spirit")) {
			for (int o = 0; o < 9; o++) {
				double seed = o * 1.618;
				double ang = time * (0.6 + (o % 3) * 0.25) + seed * 2.4;
				double y = p[1] + ((time * 0.35 + seed) % 1.0) * (t.height + 0.3); // drifting upwards, then starting again
				double rise = ((time * 0.35 + seed) % 1.0);
				float alpha = (float) Math.sin(rise * Math.PI) * 0.9F * fade;
				double rr = r * (0.8 + 0.3 * Math.sin(time + seed));
				double ox = p[0] + Math.cos(ang) * rr, oz = p[2] + Math.sin(ang) * rr;
				orb(ox, y, oz, 0.26, a(rgb, alpha));
				orb(ox, y, oz, 0.08, a(0xFFFFFF, alpha * 0.9F)); // bright centre
			}
			RenderUtil.band(p[0], p[1] + 0.02, p[2], 0, r + 0.25, a(rgb, 0.35F * fade), a(rgb, 0), 40); // soft light on the ground
		} else if (s.equals("Ring")) {
			double phase = time * 2.2;
			double h = (Math.sin(phase) + 1) / 2 * t.height;
			RenderUtil.ring(p[0], p[1] + h, p[2], r, a(rgb, fade), 48);
		} else {
			RenderUtil.box(RenderUtil.interpBox(t, pt), a(rgb, fade), true);
		}
		RenderUtil.end3D();
	}

	/** A soft round light that always faces the camera. */
	private void orb(double x, double y, double z, double size, int col) {
		float yaw = mc.getRenderManager().playerViewY, pitch = mc.getRenderManager().playerViewX;
		double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
		// camera right and up directions in the world
		double rx = Math.cos(yr), rz = Math.sin(yr);
		double ux = -Math.sin(yr) * Math.sin(pr), uy = Math.cos(pr), uz = Math.cos(yr) * Math.sin(pr);
		int clear = col & 0xFFFFFF;
		int seg = 12;
		for (int i = 0; i < seg; i++) {
			double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
			double c0 = Math.cos(a0) * size, s0 = Math.sin(a0) * size, c1 = Math.cos(a1) * size, s1 = Math.sin(a1) * size;
			RenderUtil.quad(x, y, z, col, x + rx * c0 + ux * s0, y + uy * s0, z + rz * c0 + uz * s0, clear, x + rx * c1 + ux * s1, y + uy * s1,
					z + rz * c1 + uz * s1, clear, x, y, z, col);
		}
	}

	@Override
	public void onWorldChange() {
		target = null;
		fade = 0;
	}
}
