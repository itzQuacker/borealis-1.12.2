package borealis.client.util;

/**
 * Server-side ("silent") rotations. Modules call {@link #set} during their
 * tick; the movement packet sent later that tick uses these angles while the
 * camera stays where you are looking. Cleared at the start of every tick.
 */
public final class RotationManager {

	private static float[] rotation;
	private static int priority;

	private RotationManager() {
	}

	/** Higher priority wins when several modules want to aim in the same tick. */
	public static void set(float yaw, float pitch, int prio) {
		if (rotation == null || prio >= priority) {
			rotation = new float[] { yaw, pitch };
			priority = prio;
		}
	}

	public static float[] get() {
		return rotation;
	}

	public static void clear() {
		rotation = null;
		priority = Integer.MIN_VALUE;
	}
}
