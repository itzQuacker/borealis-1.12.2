package borealis.client.module.render;

import java.util.ArrayList;
import java.util.HashMap;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.player.EntityPlayer;

/** A ring spreads out on the ground wherever someone jumps. */
public class JumpCircles extends Module {

	private final Setting everyone = addCheck("Everyone, not just you", false);
	private final Setting radius = addSlider("Size", 1.2, 0.4, 3.0, false);
	private final Setting time = addSlider("Seconds", 1.0, 0.3, 3.0, false);
	private final Setting colour = addMode("Colour", "Theme", "Theme", "Rainbow", "White", "Custom");
	private final Setting customColour = addColor("Custom colour", 0x8B5CF6);
	private final Setting look = addMode("Look", "Glow", "Glow", "Lines");

	private final ArrayList<double[]> circles = new ArrayList<double[]>(); // x, y, z, start ms
	private final HashMap<Integer, Boolean> ground = new HashMap<Integer, Boolean>();

	public JumpCircles() {
		super("JumpCircles", "Rings on the ground where players jump", Category.RENDER);
	}

	@Override
	public void onUpdate() {
		if (mc.world == null) return;
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p != mc.player && !everyone.getValBoolean()) continue;
			Boolean was = ground.get(p.getEntityId());
			boolean on = p.onGround;
			if (was != null && was && !on && p.posY > p.prevPosY) circles.add(new double[] { p.posX, p.prevPosY + 0.02, p.posZ, System.currentTimeMillis() });
			ground.put(p.getEntityId(), on);
		}
		if (ground.size() > 500) ground.clear();
	}

	@Override
	public void onRender3D(float pt) {
		if (circles.isEmpty()) return;
		long now = System.currentTimeMillis();
		double life = time.getValDouble() * 1000;
		RenderUtil.begin3D(2.0F, pt);
		for (int i = circles.size() - 1; i >= 0; i--) {
			double[] c = circles.get(i);
			double t = (now - c[3]) / life;
			if (t >= 1) {
				circles.remove(i);
				continue;
			}
			double ease = 1 - (1 - t) * (1 - t) * (1 - t);
			int alpha = (int) ((1 - t) * 255) & 255;
			int rgb = colour.getValString().equals("Custom") ? customColour.color((long) (c[3] % 4000)) : colour.getValString().equals("Rainbow") ? RenderUtil.rainbow((long) (c[3] % 4000)) : colour.getValString().equals("White") ? 0xFFFFFF : Theme.accent();
			int col = (alpha << 24) | (rgb & 0xFFFFFF);
			if (alpha == 0) continue;
			double rad = radius.getValDouble() * ease;
			if (look.getValString().equals("Glow")) {
				// a bright edge that glows outwards and softly inwards, like a ripple of light
				int clear = rgb & 0xFFFFFF;
				RenderUtil.band(c[0], c[1], c[2], rad, rad + 0.18, col, clear, 48);
				RenderUtil.band(c[0], c[1], c[2], Math.max(0, rad - 0.35), rad, clear, col, 48);
				RenderUtil.band(c[0], c[1], c[2], 0, rad, ((alpha / 4) << 24) | clear, clear, 48);
			} else {
				RenderUtil.ring(c[0], c[1], c[2], rad, col, 40);
				RenderUtil.ring(c[0], c[1], c[2], rad * 0.7, (alpha / 2 << 24) | (rgb & 0xFFFFFF), 32);
			}
		}
		RenderUtil.end3D();
	}

	@Override
	public void onWorldChange() {
		circles.clear();
		ground.clear();
	}
}
