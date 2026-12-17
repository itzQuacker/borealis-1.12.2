package net.minecraft.util;

import net.minecraft.client.Minecraft;

public class Timer {
	/**
	 * How many full ticks have turned over since the last call to updateTimer(),
	 * capped at 10.
	 */
	public int elapsedTicks;
	public float field_194147_b;
	public float field_194148_c;

	/**
	 * The time reported by the system clock at the last sync, in milliseconds
	 */
	private long lastSyncSysClock;
	private float field_194149_e;

	/**
	 * Borealis: the last sync in nanoseconds. The vanilla clock counted whole
	 * milliseconds, so at high FPS (a frame every 4-7 ms) the partial tick jumped
	 * unevenly from frame to frame and movement looked jittery.
	 */
	private long lastSyncNanos;

	public Timer(float tps) {
		this.field_194149_e = 1000.0F / tps;
		this.lastSyncSysClock = Minecraft.getSystemTime();
		this.lastSyncNanos = net.lax1dude.eaglercraft.EagRuntime.nanoTime();
	}

	/**
	 * Updates all fields of the Timer using the current time
	 */
	public void updateTimer() {
		long n = net.lax1dude.eaglercraft.EagRuntime.nanoTime();
		double ms = (n - this.lastSyncNanos) / 1000000.0;
		if (ms < 0) ms = 0; // clock went backwards (rare): skip
		this.field_194148_c = (float) (ms / this.field_194149_e);
		this.lastSyncNanos = n;
		this.lastSyncSysClock = Minecraft.getSystemTime();
		this.field_194147_b += this.field_194148_c;
		this.elapsedTicks = (int) this.field_194147_b;
		this.field_194147_b -= (float) this.elapsedTicks;
	}
}
