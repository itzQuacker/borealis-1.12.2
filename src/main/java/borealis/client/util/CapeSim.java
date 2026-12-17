package borealis.client.util;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.entity.Entity;

/**
 * Borealis wavy capes: each cape is a chain of 16 one-pixel rows on springs. The top
 * row follows the vanilla cape angle (how fast you move, jump, sneak); every row below
 * chases the one above it a little late, so starting, stopping, turning and falling send
 * real waves down the cape, and a flutter grows with your speed. Angles are in degrees,
 * measured back from hanging straight down.
 */
public final class CapeSim {

	public static final int ROWS = 16;

	private static final Map<Integer, CapeSim> SIMS = new HashMap<Integer, CapeSim>();
	private static long lastSweep;

	/** Absolute angle of each row (row 0 at the shoulders). */
	public final float[] angle = new float[ROWS];
	private final float[] vel = new float[ROWS];
	private long lastNanos;
	private float phase;
	private boolean started;
	private long seen;

	private CapeSim() {
	}

	public static CapeSim of(Entity e) {
		long now = System.currentTimeMillis();
		if (now - lastSweep > 10000L) { // forget players we haven't drawn for a while
			lastSweep = now;
			for (Iterator<CapeSim> it = SIMS.values().iterator(); it.hasNext();) {
				if (now - it.next().seen > 30000L) it.remove();
			}
		}
		CapeSim s = SIMS.get(e.getEntityId());
		if (s == null) {
			s = new CapeSim();
			SIMS.put(e.getEntityId(), s);
		}
		s.seen = now;
		return s;
	}

	/**
	 * Steps the springs to now. {@code target} is the vanilla cape angle, {@code speed}
	 * roughly blocks per tick of horizontal movement, {@code strength} the wave strength
	 * setting (0.2 - 2). Calling it again in the same frame (shadow passes, mirrors) is free.
	 */
	public void update(float target, float speed, float strength) {
		long now = System.nanoTime();
		if (!this.started) {
			this.started = true;
			this.lastNanos = now;
			for (int i = 0; i < ROWS; i++) this.angle[i] = target;
			return;
		}
		float dt = (now - this.lastNanos) / 1.0E9F;
		if (dt < 0.002F) return;
		this.lastNanos = now;
		if (dt > 0.1F) dt = 0.1F; // after a pause, don't explode
		float move = Math.min(1.0F, speed * 4.0F);
		this.phase += dt * (3.0F + 9.0F * move);
		int steps = Math.max(1, (int) Math.ceil(dt / (1.0F / 240.0F)));
		float h = dt / steps;
		for (int s = 0; s < steps; s++) {
			for (int i = 0; i < ROWS; i++) {
				float k = (float) i / (ROWS - 1);
				// where this row wants to be: in line with the row above, plus a flutter that
				// travels down the cape (stronger lower down and the faster you go)
				float want = i == 0 ? target : this.angle[i - 1] + strength * move * 2.2F; // the wind curls it back lower down
				float flutter = strength * (0.25F + 2.6F * move) * k * (float) Math.sin(this.phase - i * 0.55F); // bends add up row by row
				float idle = strength * 0.35F * k * (float) Math.sin(this.phase * 0.35F + i * 0.3F);
				float stiff = i == 0 ? 90.0F : 260.0F - 120.0F * k; // the bottom is looser
				float damp = i == 0 ? 16.0F : 14.0F;
				float acc = stiff * (want + flutter + idle - this.angle[i]) - damp * this.vel[i];
				this.vel[i] += acc * h;
				this.angle[i] += this.vel[i] * h;
				// can't swing in through the body
				if (this.angle[i] < -2.0F) {
					this.angle[i] = -2.0F;
					if (this.vel[i] < 0.0F) this.vel[i] *= -0.3F;
				}
				if (this.angle[i] > 120.0F) {
					this.angle[i] = 120.0F;
					this.vel[i] = 0.0F;
				}
			}
		}
	}
}
