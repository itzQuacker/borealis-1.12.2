package borealis.client.ui;

/**
 * Frame-rate independent value that eases toward a target. Used for the
 * menu open animation, toggle switches, hover glows and toasts.
 */
public final class Anim {

	private float value;
	private double last = borealis.client.util.Clock.ms();
	private final float speed;

	/** @param speed roughly "fraction of the remaining distance per 1/60 s". */
	public Anim(float start, float speed) {
		this.value = start;
		this.speed = speed;
	}

	public float update(float target) {
		double now = borealis.client.util.Clock.ms();
		float dt = (float) Math.max(0, Math.min(100.0, now - last)) / 16.666F;
		last = now;
		float k = 1.0F - (float) Math.pow(1.0F - speed, dt);
		value += (target - value) * k;
		if (Math.abs(target - value) < 0.002F) value = target;
		return value;
	}

	public float get() {
		return value;
	}

	public void set(float v) {
		value = v;
		last = borealis.client.util.Clock.ms();
	}

	/** Ease-out cubic, for one-shot 0..1 progress values. */
	public static float easeOut(float t) {
		t = Render2D.clamp01(t);
		float inv = 1.0F - t;
		return 1.0F - inv * inv * inv;
	}
}
