package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.world.World;

/** Changes the time of day and the weather on your screen only (the server doesn't change). */
public class Ambience extends Module {

	public static Ambience INSTANCE;

	private final Setting time = addMode("Time", "Day", "Server", "Sunrise", "Day", "Sunset", "Night", "Midnight", "Custom", "Cycle");
	private final Setting custom = addSlider("Custom hour", 12, 0, 24, false);
	private final Setting cycleSpeed = addSlider("Cycle speed", 10, 1, 100, true);
	private final Setting weather = addMode("Weather", "Clear", "Server", "Clear", "Rain", "Thunder");

	public Ambience() {
		super("Ambience", "Change the time and weather you see", Category.RENDER);
		INSTANCE = this;
	}

	private static boolean active(World w) {
		return INSTANCE != null && INSTANCE.isToggled() && w != null && w.isRemote;
	}

	/** World time to draw the sky with. */
	public static long worldTime(World w, long server) {
		if (!active(w)) return server;
		String t = INSTANCE.time.getValString();
		if (t.equals("Server")) return server;
		if (t.equals("Sunrise")) return 23200;
		if (t.equals("Day")) return 6000;
		if (t.equals("Sunset")) return 12500;
		if (t.equals("Night")) return 15000;
		if (t.equals("Midnight")) return 18000;
		if (t.equals("Cycle")) return (long) (System.currentTimeMillis() / 50.0 * INSTANCE.cycleSpeed.getValDouble()) % 24000;
		// hour 0 = midnight, 6 = sunrise, 12 = noon
		return ((long) (INSTANCE.custom.getValDouble() * 1000) + 18000) % 24000;
	}

	public static float rain(World w, float server) {
		if (!active(w)) return server;
		String m = INSTANCE.weather.getValString();
		if (m.equals("Server")) return server;
		return m.equals("Clear") ? 0 : 1;
	}

	public static float thunder(World w, float server) {
		if (!active(w)) return server;
		String m = INSTANCE.weather.getValString();
		if (m.equals("Server")) return server;
		return m.equals("Thunder") ? 1 : 0;
	}
}
