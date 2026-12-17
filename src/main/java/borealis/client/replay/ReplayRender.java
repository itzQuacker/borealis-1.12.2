package borealis.client.replay;

import org.json.JSONObject;

import borealis.client.ui.Notifications;
import net.lax1dude.eaglercraft.internal.PlatformInput;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.Timer;

/**
 * Renders the camera path frame by frame, like the Java Replay Mod: the game is drawn at the
 * video's size, and for every frame the path's cursor moves on by exactly 1/fps of a second,
 * the replay's clock and the game's ticks follow it (time keyframes included), the frame is
 * drawn without the HUD and handed to the browser's video encoder. If the encoder falls
 * behind, the next frame waits, so the video never skips or stutters, however slow it draws.
 * There is no sound in a render. Esc or the Cancel button stops it.
 */
public final class ReplayRender {

	/** What to render. */
	public static final class Job {
		public int w = 1920, h = 1080, fps = 60;
		public double mbps = 12;
		/** "avc" (MP4, H.264) or "vp9" (WebM). */
		public String codec = "avc";
		public boolean nametags = true, download = true;
		/** Sky colour for chroma keying (0xRRGGBB), or 0 for none. */
		public int chroma;
		public String presetName = "MP4 Default";
	}

	private static final int OFF = 0, SEEKING = 1, WARMUP = 2, RUN = 3, FINISHING = 4;
	private static int stage = OFF;
	private static Job job;
	private static int frame, total, warm;
	private static boolean pending; // a frame is set up but not drawn yet
	private static long lastWhole;
	private static double startMs;
	private static long t0, lastUi;
	private static boolean hudWas;
	private static float volWas;
	private static String failure;

	private ReplayRender() {
	}

	public static boolean active() {
		return stage != OFF;
	}

	/** Name tags are hidden in this render. */
	public static boolean hideNames() {
		return stage != OFF && job != null && !job.nametags;
	}

	/** The chroma key sky colour while rendering, or 0. */
	public static int chroma() {
		return stage >= WARMUP && job != null ? job.chroma : 0;
	}

	/** Why the last render couldn't start or failed, or null. */
	public static String failure() {
		return failure;
	}

	/** Starts rendering the camera path. */
	public static void start(Job j) {
		Minecraft mc = Minecraft.getMinecraft();
		if (stage != OFF || !ReplayController.active()) return;
		failure = null;
		PathModel path = ReplayController.path;
		String why = path.problem();
		if (why == null && path.pos.size() < 2 && !path.drivesTime()) why = "Add at least 2 keyframes first";
		if (why == null && path.length() < 100) why = "The camera path is too short";
		if (why == null && !PlatformRuntime.bcRenderSupported()) why = "This browser can't encode video (WebCodecs is missing)";
		if (why != null) {
			Notifications.push("Render", why, false);
			ReplayController.toast(why);
			return;
		}
		job = j;
		j.w = Math.max(16, Math.min(7680, j.w & ~1));
		j.h = Math.max(16, Math.min(4320, j.h & ~1));
		j.fps = Math.max(1, Math.min(240, j.fps));
		total = (int) Math.ceil(path.length() * j.fps / 1000.0) + 1;
		startMs = path.drivesTime() ? path.timeAt(0) : ReplayController.clockNow();
		stage = SEEKING;
		ReplayController.endPath();
		mc.setRenderViewEntity(mc.player);
		mc.displayGuiScreen(new GuiRenderProgress());
		ReplayController.seek(startMs, ReplayRender::seeked);
	}

	private static void seeked() {
		Minecraft mc = Minecraft.getMinecraft();
		if (stage != SEEKING) return;
		hudWas = mc.gameSettings.hideGUI;
		mc.gameSettings.hideGUI = true;
		volWas = mc.gameSettings.getSoundLevel(SoundCategory.MASTER);
		mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0F);
		PlatformInput.bcForceSize(job.w, job.h);
		JSONObject o = new JSONObject();
		o.put("w", job.w);
		o.put("h", job.h);
		o.put("fps", job.fps);
		o.put("bps", Math.round(job.mbps * 1000000.0));
		o.put("codec", job.codec);
		PlatformRuntime.bcRenderStart(o.toString());
		ReplayController.beginRender();
		ReplayController.cursor = 0;
		frame = 0;
		warm = 0;
		pending = false;
		lastWhole = (long) Math.floor(startMs / 50.0);
		t0 = System.currentTimeMillis();
		stage = WARMUP;
		if (!(mc.currentScreen instanceof GuiRenderProgress)) mc.displayGuiScreen(new GuiRenderProgress());
		ui("Getting ready...", 0);
	}

	/** Every frame, right after the game's timer: sets up the frame to draw (Minecraft.runGameLoop). */
	public static void beforeFrame(Timer timer) {
		if (stage == OFF) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (stage >= WARMUP && PlatformRuntime.bcRenderCancelAsked()) {
			cancel();
			return;
		}
		if (stage == SEEKING) return;
		int st = PlatformRuntime.bcRenderState();
		if (st < 0) {
			fail(PlatformRuntime.bcRenderError());
			return;
		}
		if (stage == FINISHING) {
			hold(timer);
			if (st == 4) done();
			return;
		}
		if (stage == WARMUP) {
			hold(timer);
			if (st == 2 && mc.displayWidth == job.w && mc.displayHeight == job.h && ++warm > 3) {
				stage = RUN;
			} else {
				ReplayController.cursor = 0;
				ReplayController.applyPath();
				return;
			}
		}
		// RUN: the next frame, unless the last one wasn't drawn or the encoder is behind
		if (pending || PlatformRuntime.bcRenderBusy() > 6) {
			hold(timer);
			return;
		}
		PathModel path = ReplayController.path;
		double cursor = frame * 1000.0 / job.fps;
		double ms = path.drivesTime() ? path.timeAt(cursor) : startMs + cursor;
		ms = Math.min(ms, ReplayController.durationMs());
		double tickPos = ms / 50.0;
		long whole = (long) Math.floor(tickPos);
		timer.elapsedTicks = (int) Math.max(0, Math.min(200, whole - lastWhole));
		timer.field_194147_b = (float) (tickPos - whole);
		lastWhole = Math.max(lastWhole, whole);
		ReplayController.cursor = cursor;
		ReplayController.setClock(ms);
		pending = true;
	}

	/** Nothing moves while waiting. */
	private static void hold(Timer timer) {
		timer.elapsedTicks = 0;
	}

	/** After the frame is drawn (before it is shown): it becomes frame number {@code frame}. */
	public static void afterFrame() {
		if (stage != RUN || !pending) return;
		pending = false;
		PlatformRuntime.bcRenderMark(frame);
		frame++;
		long now = System.currentTimeMillis();
		if (now - lastUi > 250 || frame >= total) {
			lastUi = now;
			double per = (now - t0) / (double) Math.max(1, frame);
			int left = (int) Math.round(per * (total - frame) / 1000.0);
			ui("Frame " + frame + " of " + total + "  -  " + (left / 60) + ":" + (left % 60 < 10 ? "0" : "") + (left % 60) + " left", frame / (double) total);
		}
		if (frame >= total) {
			stage = FINISHING;
			ui("Saving the video...", 1);
			PlatformRuntime.bcRenderFinish(job.download ? "borealis-render" : null);
		}
	}

	private static void ui(String line, double f) {
		String what = job.w + "x" + job.h + "  " + job.fps + " fps  " + job.presetName;
		PlatformRuntime.bcRenderUi("Rendering the camera path  (" + what + ")", line, f);
	}

	private static void restore() {
		Minecraft mc = Minecraft.getMinecraft();
		boolean wasOn = stage >= WARMUP;
		stage = OFF;
		pending = false;
		PlatformInput.bcForceSize(0, 0);
		PlatformRuntime.bcRenderUiClose();
		if (wasOn) {
			mc.gameSettings.hideGUI = hudWas;
			mc.gameSettings.setSoundLevel(SoundCategory.MASTER, volWas);
		}
		ReplayController.endPath();
		if (mc.currentScreen instanceof GuiRenderProgress) mc.displayGuiScreen(null);
	}

	private static void done() {
		String res = PlatformRuntime.bcRenderResult();
		restore();
		String info = "";
		try {
			JSONObject o = new JSONObject(res);
			info = " (" + ("mp4".equals(o.optString("fmt")) ? "MP4" : "WebM") + ", " + o.optInt("frames") + " frames, "
					+ Math.max(1, Math.round(o.optDouble("size") / 1048576.0)) + " MB)";
		} catch (RuntimeException e) {
		}
		double sec = total / (double) job.fps;
		Notifications.push("Render", "Rendered " + ReplayController.time(sec * 1000) + info + (job.download ? ", downloaded" : "") + " - in .clips", true);
		System.out.println("[Borealis] Replay render done: " + res);
	}

	private static void fail(String why) {
		failure = why == null ? "Rendering failed" : why;
		PlatformRuntime.bcRenderCancel();
		restore();
		Notifications.push("Render", failure, false);
		System.out.println("[Borealis] Replay render failed: " + failure);
	}

	/** Stops a render (Esc, P, the Cancel button or leaving the replay). */
	public static void cancel() {
		if (stage == OFF) return;
		PlatformRuntime.bcRenderCancel();
		restore();
		Notifications.push("Render", "Render cancelled", false);
	}

	/** How far it is (0..1), for tests and the overlay. */
	public static double progress() {
		return total <= 0 ? 0 : frame / (double) total;
	}
}
