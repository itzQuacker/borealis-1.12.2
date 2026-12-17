package borealis.client.module.misc;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import borealis.client.util.WaypointManager.Waypoint;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Draws your waypoints in the world: a coloured beacon beam, a marker box and
 * a label with the distance that stays readable however far away it is.
 * Also drops a "Death" waypoint where you die. Manage them with B / ".wp".
 */
public class Waypoints extends Module {

	private final Setting beams = addCheck("Beams", true);
	private final Setting labels = addCheck("Labels", true);
	private final Setting showDistance = addCheck("Show distance", true);
	private final Setting maxDistance = addSlider("Max distance", 0, 0, 5000, true);
	private final Setting labelScale = addSlider("Label size", 1.0, 0.5, 2.0, false);
	private final Setting tracers = addCheck("Tracers", false);
	private final Setting deathPoints = addCheck("Death waypoints", true);
	private final Setting maxDeaths = addSlider("Death waypoints kept", 3, 1, 10, true);
	private final Setting deathColour = addColor("Death waypoint colour", 0xEF4444);
	private final Setting openMenu = addCheck("Open menu (or press B)", false);

	private boolean wasDead;

	public Waypoints() {
		super("Waypoints", "Waypoint beams, labels and death points (B opens the menu)", Category.MISC);
		setToggled(true);
	}

	@Override
	public void onUpdate() {
		if (openMenu.getValBoolean() && mc.player == null) openMenu.setValBoolean(false); // needs a world
		if (openMenu.getValBoolean()) { // works as a button in the ClickGUI
			openMenu.setValBoolean(false);
			mc.displayGuiScreen(null);
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiWaypoints();
		}
		if (mc.player == null) return;
		boolean dead = mc.currentScreen instanceof GuiGameOver || mc.player.getHealth() <= 0;
		if (dead && !wasDead && deathPoints.getValBoolean()) {
			Waypoint w = new Waypoint("Death", (int) Math.floor(mc.player.posX), (int) Math.floor(mc.player.posY),
					(int) Math.floor(mc.player.posZ), mc.player.dimension);
			w.type = "death";
			w.color = 0xFF000000 | deathColour.color();
			w.name = Borealis.instance.waypoints.freeName("Death");
			Borealis.instance.waypoints.add(w);
			Borealis.instance.waypoints.trimDeaths((int) maxDeaths.getValDouble());
			PlayerUtil.chat("§cDeath waypoint saved at §f" + w.x + " " + w.y + " " + w.z);
		}
		wasDead = dead;
	}

	@Override
	public void onRender3D(float pt) {
		if (!PlayerUtil.inGame()) return;
		int dim = mc.player.dimension;
		double max = maxDistance.getValDouble();
		RenderUtil.begin3D(2.0F, pt);
		double cx = RenderUtil.camX(), cy = RenderUtil.camY() + mc.getRenderViewEntity().getEyeHeight(), cz = RenderUtil.camZ();
		for (Waypoint w : Borealis.instance.waypoints.all()) {
			if (!w.visible || w.dimension != dim) continue;
			double dist = w.distanceTo(mc.player.posX, mc.player.posY, mc.player.posZ);
			if (max > 0 && dist > max) continue;
			float fade = dist < 4 ? (float) Math.max(0.15, dist / 4) : 1; // fade out when you stand on it

			if (w.beam && beams.getValBoolean()) RenderUtil.beam(w.x, w.y, w.z, w.color, 0.35F * fade);
			RenderUtil.box(new AxisAlignedBB(w.x, w.y, w.z, w.x + 1, w.y + 1, w.z + 1), w.color, true);
			if (tracers.getValBoolean()) RenderUtil.tracer(w.x + 0.5, w.y + 0.5, w.z + 0.5, w.color);

			if (labels.getValBoolean()) {
				// labels further than 12 blocks are drawn 12 blocks away along the same line,
				// so they keep the same on-screen size instead of shrinking to nothing
				double tx = w.x + 0.5, ty = w.y + 1.6, tz = w.z + 0.5;
				double dx = tx - cx, dy = ty - cy, dz = tz - cz;
				double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
				// bigger "Label size" = a closer anchor = a larger label
				double anchor = 12 / labelScale.getValDouble();
				double k = d > anchor ? anchor / d : 1;
				String text = w.name + (showDistance.getValBoolean() ? " §7" + (int) dist + "m" : "");
				RenderUtil.label(text, cx + dx * k, cy + dy * k, cz + dz * k);
			}
		}
		RenderUtil.end3D();
	}

	@Override
	public String getInfo() {
		return String.valueOf(Borealis.instance.waypoints.all().size());
	}
}
