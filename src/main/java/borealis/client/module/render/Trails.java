package borealis.client.module.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.player.EntityPlayer;

/** A fading line behind you (and other players if you like) showing where you've been. */
public class Trails extends Module {

	private final Setting length = addSlider("Length (ticks)", 40, 5, 200, true);
	private final Setting everyone = addCheck("Everyone, not just you", false);
	private final Setting colour = addMode("Colour", "Rainbow", "Rainbow", "Theme", "White", "Custom");
	private final Setting customColour = addColor("Custom colour", 0x8B5CF6);
	private final Setting firstPerson = addCheck("Show in first person", false);
	private final Setting width = addSlider("Line width", 2.5, 1, 6, false);
	private final Setting look = addMode("Look", "Ribbon", "Ribbon", "Line");
	private final Setting ribbonHeight = addSlider("Ribbon height", 0.6, 0.1, 1.8, false);

	private final HashMap<Integer, ArrayList<double[]>> trails = new HashMap<Integer, ArrayList<double[]>>();

	public Trails() {
		super("Trails", "A line behind you showing where you've been", Category.RENDER);
	}

	@Override
	public void onUpdate() {
		if (mc.world == null) return;
		int max = (int) length.getValDouble();
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p != mc.player && !everyone.getValBoolean()) continue;
			ArrayList<double[]> t = trails.get(p.getEntityId());
			if (t == null) trails.put(p.getEntityId(), t = new ArrayList<double[]>());
			double[] last = t.isEmpty() ? null : t.get(t.size() - 1);
			if (last == null || Math.abs(last[0] - p.posX) + Math.abs(last[1] - p.posY) + Math.abs(last[2] - p.posZ) > 0.01) {
				t.add(new double[] { p.posX, p.posY, p.posZ });
			}
			while (t.size() > max) t.remove(0);
		}
		Iterator<Map.Entry<Integer, ArrayList<double[]>>> it = trails.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, ArrayList<double[]>> e = it.next();
			if (mc.world.getEntityByID(e.getKey()) == null) it.remove();
		}
	}

	@Override
	public void onRender3D(float pt) {
		if (trails.isEmpty()) return;
		RenderUtil.begin3D((float) width.getValDouble(), pt);
		for (Map.Entry<Integer, ArrayList<double[]>> e : trails.entrySet()) {
			ArrayList<double[]> t = e.getValue();
			boolean self = mc.player != null && e.getKey() == mc.player.getEntityId();
			if (self && mc.gameSettings.thirdPersonView == 0 && !firstPerson.getValBoolean()) continue;
			int n = t.size();
			double[] prev = null;
			if (look.getValString().equals("Ribbon")) {
				// a see-through ribbon of light: bright at the bottom, fading up, and fading out towards the tail
				double hh = ribbonHeight.getValDouble();
				for (int i = 1; i < n; i++) {
					double[] a = t.get(i - 1), b = t.get(i);
					float fa = (float) (i - 1) / n, fb = (float) i / n;
					int ca = colourAt(i - 1), cb = colourAt(i);
					double mid = hh * 0.4;
					// solid-ish lower part, then a soft fade to nothing at the top
					RenderUtil.quad(a[0], a[1] + 0.02, a[2], alpha(ca, 0.95F * fa), b[0], b[1] + 0.02, b[2], alpha(cb, 0.95F * fb),
							b[0], b[1] + mid, b[2], alpha(cb, 0.7F * fb), a[0], a[1] + mid, a[2], alpha(ca, 0.7F * fa));
					RenderUtil.quad(a[0], a[1] + mid, a[2], alpha(ca, 0.7F * fa), b[0], b[1] + mid, b[2], alpha(cb, 0.7F * fb),
							b[0], b[1] + hh, b[2], cb & 0xFFFFFF, a[0], a[1] + hh, a[2], ca & 0xFFFFFF);
				}
				continue;
			}
			for (int i = 0; i < n; i++) {
				double[] c = t.get(i);
				if (prev != null) {
					int alpha = (int) (255.0 * i / n);
					int rgb = colour.getValString().equals("Custom") ? customColour.color(i * 60L) : colour.getValString().equals("Rainbow") ? RenderUtil.rainbow(i * 60L) : colour.getValString().equals("White") ? 0xFFFFFF : Theme.accent();
					RenderUtil.line(prev[0], prev[1] + 0.05, prev[2], c[0], c[1] + 0.05, c[2], (Math.max(alpha, 1) << 24) | (rgb & 0xFFFFFF));
				}
				prev = c;
			}
		}
		RenderUtil.end3D();
	}

	private int colourAt(int i) {
		String c = colour.getValString();
		return c.equals("Custom") ? customColour.color(i * 60L) : c.equals("Rainbow") ? RenderUtil.rainbow(i * 60L) : c.equals("White") ? 0xFFFFFF : Theme.accent();
	}

	private static int alpha(int rgb, float a) {
		return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF);
	}

	@Override
	public void onWorldChange() {
		trails.clear();
	}
}
