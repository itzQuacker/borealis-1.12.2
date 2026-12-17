package borealis.client.util;

/**
 * A precise clock for animations. System.currentTimeMillis only counts whole
 * milliseconds, which is a quarter of a frame at 240 FPS, so smoothing based
 * on it stepped unevenly. This one has sub-millisecond precision.
 */
public final class Clock {

	private Clock() {
	}

	/** Milliseconds (with fractions) since some fixed point; only differences mean anything. */
	public static double ms() {
		return net.lax1dude.eaglercraft.EagRuntime.nanoTime() / 1000000.0;
	}
}
