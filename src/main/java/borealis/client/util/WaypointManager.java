package borealis.client.util;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;

/**
 * Waypoints, kept per world: each waypoint remembers the server address (or
 * singleplayer world name) it was made in, so every server has its own list.
 */
public class WaypointManager {

	/** Colour presets offered in the waypoint editor. */
	public static final int[] COLORS = { 0xFF3B82F6, 0xFF22C55E, 0xFFEF4444, 0xFFF59E0B, 0xFFA855F7, 0xFFEC4899,
			0xFF06B6D4, 0xFFFFFFFF, 0xFF84CC16, 0xFFF97316, 0xFF6366F1, 0xFF94A3B8 };

	public static class Waypoint {
		public String name;
		public int x, y, z, dimension;
		public int color = COLORS[0];
		public boolean visible = true, beam = true;
		public String type = "normal"; // "normal" or "death"
		public String world = "";

		public Waypoint(String name, int x, int y, int z, int dimension) {
			this.name = name;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dimension = dimension;
		}

		public boolean isDeath() {
			return "death".equals(type);
		}

		public double distanceTo(double px, double py, double pz) {
			double dx = x + 0.5 - px, dy = y - py, dz = z + 0.5 - pz;
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
	}

	private final List<Waypoint> waypoints = new ArrayList<Waypoint>();

	/** "mp:<address>" on servers, "sp:<world name>" in singleplayer. */
	public static String currentWorldKey() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.getCurrentServerData() != null) return "mp:" + mc.getCurrentServerData().serverIP;
		String folder = net.lax1dude.eaglercraft.sp.SingleplayerServerController.bcWorldFolder;
		if (mc.world != null && folder != null && !folder.isEmpty()) return "sp:" + folder;
		if (mc.world != null && mc.world.getWorldInfo() != null) return "sp:" + mc.world.getWorldInfo().getWorldName();
		return "";
	}

	/** Adds a waypoint to the current world (replacing one with the same name there). */
	public void add(Waypoint w) {
		if (w.world == null || w.world.isEmpty()) w.world = currentWorldKey();
		remove(w.name);
		waypoints.add(w);
	}

	/** Adds a waypoint exactly as given (used when loading the config). */
	public void load(Waypoint w) {
		waypoints.add(w);
	}

	/** Removes the waypoint with this name from the current world. */
	public boolean remove(String name) {
		String key = currentWorldKey();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint w = waypoints.get(i);
			if (w.name.equalsIgnoreCase(name) && (w.world.isEmpty() || w.world.equals(key))) {
				waypoints.remove(i);
				return true;
			}
		}
		return false;
	}

	public void remove(Waypoint w) {
		waypoints.remove(w);
	}

	/** Clears the current world's waypoints. */
	public void clear() {
		String key = currentWorldKey();
		for (int i = waypoints.size() - 1; i >= 0; i--) {
			Waypoint w = waypoints.get(i);
			if (w.world.isEmpty() || w.world.equals(key)) waypoints.remove(i);
		}
	}

	/** Every waypoint in every world (for saving). */
	public List<Waypoint> everything() {
		return waypoints;
	}

	/** Waypoints belonging to the current world (old ones with no world show everywhere). */
	public List<Waypoint> all() {
		String key = currentWorldKey();
		List<Waypoint> out = new ArrayList<Waypoint>();
		for (Waypoint w : waypoints) {
			// older builds filed every singleplayer world under "sp:MpServer"; adopt those here
			if (w.world.equals("sp:MpServer") && key.startsWith("sp:") && !key.equals("sp:MpServer")) w.world = key;
			if (w.world.isEmpty() || w.world.equals(key)) out.add(w);
		}
		return out;
	}

	/** Keeps at most {@code max} death waypoints in the current world, newest kept. */
	public void trimDeaths(int max) {
		List<Waypoint> deaths = new ArrayList<Waypoint>();
		for (Waypoint w : all()) if (w.isDeath()) deaths.add(w);
		for (int i = 0; i < deaths.size() - max; i++) waypoints.remove(deaths.get(i));
	}

	/** A name that isn't used yet in this world, like "Waypoint 3". */
	public String freeName(String base) {
		for (int n = 1;; n++) {
			String candidate = base + " " + n;
			boolean used = false;
			for (Waypoint w : all()) if (w.name.equalsIgnoreCase(candidate)) used = true;
			if (!used) return candidate;
		}
	}
}
