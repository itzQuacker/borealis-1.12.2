package borealis.client.module.misc;

import org.json.JSONObject;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import borealis.client.ui.UiSound;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Recording & Clips: one recorder for the whole client. The record key (F8), Options >
 * Recording & Clips and .clip all start the same recording with the same settings. Videos go
 * into the gallery's Clips tab (and download when "Download when saved" is on). Instant replay
 * keeps the last few seconds ready to save with F9.
 */
public class Clips extends Module {

	public static Clips INSTANCE;

	// video
	public final Setting quality = addMode("Video quality", "High", "Low", "Normal", "High", "Ultra", "Custom");
	public final Setting bitrate = addSlider("Custom bitrate (Mbps)", 12, 1, 50, true);
	public final Setting fps = addMode("Frame rate", "60 fps", "24 fps", "30 fps", "60 fps");
	public final Setting resolution = addMode("Resolution", "Full", "Full", "1080p", "720p", "480p");
	public final Setting format = addMode("File type", "MP4", "MP4", "WebM");
	public final Setting codec = addMode("Video codec", "Auto", "Auto", "H.264", "VP9", "VP8", "AV1");
	// audio
	public final Setting sound = addCheck("Game sound", true);
	public final Setting gameVol = addSlider("Game volume (%)", 100, 0, 200, true);
	public final Setting mic = addCheck("Microphone", false);
	public final Setting micVol = addSlider("Mic volume (%)", 100, 0, 200, true);
	public final Setting audioKbps = addMode("Audio quality", "192 kbps", "96 kbps", "128 kbps", "192 kbps", "256 kbps");
	// controls
	public final Setting key = addBind("Record key", KeyboardConstants.KEY_F8);
	public final Setting pauseKey = addBind("Pause key", KeyboardConstants.KEY_F7);
	public final Setting noLimit = addCheck("No length limit", true);
	public final Setting maxLen = addSlider("Max length (sec)", 120, 10, 600, true);
	public final Setting countdown = addMode("Countdown", "Off", "Off", "3 sec", "5 sec");
	public final Setting autoRecord = addCheck("Auto-record on join", false);
	public final Setting leaveStop = addCheck("Stop when leaving world", true);
	// while recording
	public final Setting badge = addCheck("Recording badge", true);
	public final Setting hideHud = addCheck("Hide HUD while recording", false);
	public final Setting hideChat = addCheck("Hide chat while recording", false);
	public final Setting sounds = addCheck("Start/stop sound", true);
	public final Setting popups = addCheck("Popups", true);
	// saving
	public final Setting download = addCheck("Download when saved", true);
	public final Setting fileName = addMode("File name", "Date", "Date", "World + date");
	public final Setting keep = addMode("Keep clips", "Unlimited", "Unlimited", "10", "25", "50", "100", "200");
	// instant replay
	public final Setting replay = addCheck("Instant replay", false);
	public final Setting replayKey = addBind("Save replay key", KeyboardConstants.KEY_F9);
	public final Setting replayLen = addSlider("Replay length (sec)", 30, 10, 120, true);
	public final Setting replayQuality = addMode("Replay quality", "Same as clips", "Same as clips", "Low", "Normal");
	public final Setting open = addCheck("Open clips", false);

	private boolean keyWasDown, pauseWasDown, replayKeyWasDown, replayFailed;
	private String lastBadge, replaySig;
	/** When the countdown ends (0 = no countdown running). */
	private long countdownEnd;
	private boolean hudWasHidden, hidHud, hidChat;
	private EntityPlayer.EnumChatVisibility chatWas;
	private boolean hadWorld;
	private long autoAt;

	public Clips() {
		super("Clips", "Recording & Clips: record the game (F8 or Options > Recording & Clips), Instant replay (F9)", Category.MISC);
		INSTANCE = this;
		this.visible = false;
		setToggled(true);
	}

	public static boolean recording() {
		return PlatformRuntime.bcClipState() == 1;
	}

	/** Recording, saving, or counting down to start. */
	public boolean busy() {
		return countdownEnd != 0 || PlatformRuntime.bcClipState() != 0;
	}

	public boolean countingDown() {
		return countdownEnd != 0;
	}

	private int level() {
		String q = quality.getValString();
		return q.equals("Low") ? 0 : q.equals("Normal") ? 1 : q.equals("Ultra") ? 3 : q.equals("Custom") ? 4 : 2;
	}

	private int fpsValue() {
		String f = fps.getValString();
		return f.startsWith("24") ? 24 : f.startsWith("30") ? 30 : 60;
	}

	private int fileType() {
		return format.getValString().equals("WebM") ? 1 : 0;
	}

	private int codecIndex() {
		String c = codec.getValString();
		return c.equals("H.264") ? 1 : c.equals("VP9") ? 2 : c.equals("VP8") ? 3 : c.equals("AV1") ? 4 : 0;
	}

	private int resIndex() {
		String r = resolution.getValString();
		return r.equals("1080p") ? 1 : r.equals("720p") ? 2 : r.equals("480p") ? 3 : 0;
	}

	private int kbps() {
		try {
			return Integer.parseInt(audioKbps.getValString().split(" ")[0]);
		} catch (RuntimeException e) {
			return 192;
		}
	}

	private int keepCount() {
		try {
			return Integer.parseInt(keep.getValString());
		} catch (RuntimeException e) {
			return -1; // Unlimited
		}
	}

	/** The recorder settings as JSON for the browser. */
	private String opts(int lv, boolean withMic) {
		JSONObject o = new JSONObject();
		o.put("fps", fpsValue());
		o.put("lv", lv);
		o.put("mbps", (int) bitrate.getValDouble());
		o.put("res", resIndex());
		o.put("fmt", fileType());
		o.put("codec", codecIndex());
		o.put("akbps", kbps());
		o.put("mic", withMic);
		o.put("micVol", micVol.getValDouble() / 100.0);
		return o.toString();
	}

	private String replayOpts() {
		String q = replayQuality.getValString();
		return opts(q.equals("Low") ? 0 : q.equals("Normal") ? 1 : level(), false);
	}

	/** The name a downloaded video gets (without the date and extension). */
	private String downloadName() {
		if (!download.getValBoolean()) return null;
		if (!fileName.getValString().startsWith("World")) return "borealis-recording";
		String w = null;
		if (mc.world != null) {
			if (mc.isSingleplayer()) w = net.lax1dude.eaglercraft.sp.SingleplayerServerController.bcWorldFolder;
			else if (mc.getCurrentServerData() != null) w = mc.getCurrentServerData().serverName;
		}
		if (w == null || w.trim().isEmpty()) return "borealis-recording";
		String n = w.trim().replaceAll("[^A-Za-z0-9_\\-]+", "_");
		return n.length() > 40 ? n.substring(0, 40) : n;
	}

	// ------------------------------------------------------------------ start / stop / pause

	/** Starts or stops recording (the record key, .clip, Options). */
	public void toggleRecording() {
		if (countdownEnd != 0) { // pressed again during the countdown: cancel it
			countdownEnd = 0;
			PlatformRuntime.bcClipBadge(null);
			lastBadge = null;
			if (popups.getValBoolean()) Notifications.push("Recording", "Cancelled", false);
			return;
		}
		int st = PlatformRuntime.bcClipState();
		if (st == 1) stopRecording();
		else if (st == 0) startRecording();
	}

	/** Starts recording (after the countdown, if there is one). */
	public void startRecording() {
		if (busy()) return;
		String c = countdown.getValString();
		int secs = c.startsWith("3") ? 3 : c.startsWith("5") ? 5 : 0;
		if (secs > 0) {
			countdownEnd = System.currentTimeMillis() + secs * 1000L;
			return;
		}
		beginNow();
	}

	private void beginNow() {
		countdownEnd = 0;
		updateOpts();
		// no popup when it starts: it would end up in the video (the REC badge shows instead)
		if (!PlatformRuntime.bcClipStart(PlatformRuntime.clipOpts, sound.getValBoolean(), downloadName())) {
			Notifications.push("Recording", "This browser can't record the game", false);
			return;
		}
		if (sounds.getValBoolean()) UiSound.click();
		if (hideHud.getValBoolean() && !hidHud) {
			hudWasHidden = mc.gameSettings.hideGUI;
			mc.gameSettings.hideGUI = true;
			hidHud = true;
		}
		if (hideChat.getValBoolean() && !hidChat) {
			chatWas = mc.gameSettings.chatVisibility;
			mc.gameSettings.chatVisibility = EntityPlayer.EnumChatVisibility.HIDDEN;
			hidChat = true;
		}
	}

	/** Stops and saves. */
	public void stopRecording() {
		if (PlatformRuntime.bcClipState() != 1) return;
		PlatformRuntime.bcClipStop();
		PlatformRuntime.bcClipBadge(null);
		lastBadge = null;
		if (sounds.getValBoolean()) UiSound.click();
		restoreView();
	}

	private void restoreView() {
		if (hidHud) {
			mc.gameSettings.hideGUI = hudWasHidden;
			hidHud = false;
		}
		if (hidChat) {
			if (chatWas != null) mc.gameSettings.chatVisibility = chatWas;
			hidChat = false;
		}
	}

	/** A key pressed in game (from Borealis.onKey), so quick taps between ticks still count; true if it was used. */
	public boolean onKeyPress(int k) {
		if (!isToggled() || k <= 0) return false;
		if (k == key.getKey()) {
			if (!keyWasDown) { keyWasDown = true; toggleRecording(); }
			return true;
		}
		if (k == pauseKey.getKey()) {
			if (!pauseWasDown) { pauseWasDown = true; togglePause(); }
			return true;
		}
		if (k == replayKey.getKey()) {
			if (!replayKeyWasDown) { replayKeyWasDown = true; saveReplay(); }
			return true;
		}
		return false;
	}

	/** Pauses or resumes the recording (the pause key). */
	public void togglePause() {
		if (PlatformRuntime.bcClipState() != 1) return;
		PlatformRuntime.bcClipPause(!PlatformRuntime.bcClipPaused());
		if (sounds.getValBoolean()) UiSound.click();
	}

	/** Saves the last few seconds (Instant replay). */
	public void saveReplay() {
		if (PlatformRuntime.bcReplayBuffered() < 0) {
			Notifications.push("Instant replay", replay.getValBoolean() ? "Join a world first" : "Turn on Instant replay in Options > Recording & Clips", false);
		} else if (!PlatformRuntime.bcReplaySave()) {
			Notifications.push("Instant replay", "Nothing to save yet", false);
		}
	}

	/** .replay saves one; .replay on / off turns Instant replay on or off. */
	public void replayCommand(String[] args) {
		if (args.length > 1 && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
			boolean on = args[1].equalsIgnoreCase("on");
			replay.setValBoolean(on);
			replayFailed = false;
			Notifications.push("Instant replay", on ? "On: press " + Setting.keyName(replayKey.getKey()) + " (or .replay) to save what just happened" : "Off", true);
		} else {
			saveReplay();
		}
	}

	public String keyName() {
		int k = key.getKey();
		return k == 0 ? "the record key" : Setting.keyName(k);
	}

	public static String time(double seconds) {
		int s = (int) Math.max(0, seconds);
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	public static void openClips() {
		Borealis.instance.pendingScreen = new borealis.client.ui.GuiScreenshots(mc.currentScreen).clips();
	}

	/** What the Start/Stop button in Options says. */
	public String buttonLabel() {
		if (countdownEnd != 0) return "Starting in " + Math.max(1, (int) Math.ceil((countdownEnd - System.currentTimeMillis()) / 1000.0)) + "... (cancel)";
		int st = PlatformRuntime.bcClipState();
		if (st == 2) return "Saving...";
		if (st == 1) return (PlatformRuntime.bcClipPaused() ? "Paused " : "Stop & Save (") + time(Math.floor(PlatformRuntime.bcClipElapsed()))
				+ (PlatformRuntime.bcClipPaused() ? " (stop & save)" : ")");
		return "Start Recording";
	}

	private void updateOpts() {
		PlatformRuntime.clipFps = fpsValue();
		PlatformRuntime.clipLevel = Math.min(3, level());
		PlatformRuntime.clipFormat = fileType();
		PlatformRuntime.clipSound = sound.getValBoolean();
		PlatformRuntime.clipGameVol = (float) (gameVol.getValDouble() / 100.0);
		PlatformRuntime.clipOpts = opts(level(), mic.getValBoolean());
		PlatformRuntime.replayOpts = replayOpts();
	}

	@Override
	public void onTickAlways() {
		if (open.getValBoolean()) { // button in the ClickGUI
			open.setValBoolean(false);
			mc.displayGuiScreen(null);
			openClips();
		}
		updateOpts();

		boolean typing = mc.currentScreen instanceof net.minecraft.client.gui.GuiChat;
		long now = System.currentTimeMillis();

		// the countdown, then start
		if (countdownEnd != 0) {
			if (now >= countdownEnd) {
				PlatformRuntime.bcClipBadge(null);
				lastBadge = null;
				beginNow();
			} else {
				String b = "Recording in " + (int) Math.ceil((countdownEnd - now) / 1000.0);
				if (!b.equals(lastBadge)) {
					if (sounds.getValBoolean()) UiSound.click();
					lastBadge = b;
				}
				PlatformRuntime.bcClipBadge(b);
			}
		}

		int k = key.getKey();
		boolean down = isToggled() && k != 0 && !typing && Setting.isDown(k);
		if (down && !keyWasDown) toggleRecording();
		keyWasDown = down;

		int pk = pauseKey.getKey();
		boolean pdown = isToggled() && pk != 0 && !typing && Setting.isDown(pk);
		if (pdown && !pauseWasDown) togglePause();
		pauseWasDown = pdown;

		int rk = replayKey.getKey();
		boolean rdown = isToggled() && rk != 0 && !typing && Setting.isDown(rk);
		if (rdown && !replayKeyWasDown) saveReplay();
		replayKeyWasDown = rdown;

		// joining / leaving a world
		boolean inWorld = mc.world != null && !borealis.client.replay.ReplayController.active();
		if (inWorld && !hadWorld && autoRecord.getValBoolean() && !busy()) autoAt = now + 1500; // once the world shows
		if (!inWorld && hadWorld) {
			autoAt = 0;
			if (leaveStop.getValBoolean() && recording()) stopRecording();
		}
		hadWorld = inWorld;
		if (autoAt != 0 && now >= autoAt) {
			autoAt = 0;
			if (inWorld && !busy()) startRecording();
		}

		// Instant replay runs while you're in a world; changing its settings starts it again
		boolean want = isToggled() && replay.getValBoolean() && mc.world != null;
		String sig = PlatformRuntime.replayOpts + "/" + sound.getValBoolean() + "/" + (int) replayLen.getValDouble() + "/" + PlatformRuntime.clipGameVol;
		boolean on = PlatformRuntime.bcReplayBuffered() >= 0;
		if (on && (!want || !sig.equals(replaySig))) {
			PlatformRuntime.bcReplayStop();
			on = false;
		}
		if (!replay.getValBoolean()) replayFailed = false;
		if (want && !on && !replayFailed) {
			if (PlatformRuntime.bcReplayStart(PlatformRuntime.replayOpts, sound.getValBoolean(), (int) replayLen.getValDouble())) {
				replaySig = sig;
			} else {
				replayFailed = true;
				Notifications.push("Instant replay", "This browser can't record the game", false);
			}
		}

		int st = PlatformRuntime.bcClipState();
		if (st == 1) {
			double secs = PlatformRuntime.bcClipElapsed();
			if (!noLimit.getValBoolean() && secs >= maxLen.getValDouble()) {
				stopRecording();
			} else if (badge.getValBoolean()) {
				lastBadge = (PlatformRuntime.bcClipPaused() ? "PAUSED " : "REC ") + time(Math.floor(secs));
				PlatformRuntime.bcClipBadge(lastBadge); // also blinks the dot
			} else if (lastBadge != null) {
				PlatformRuntime.bcClipBadge(null);
				lastBadge = null;
			}
		} else if (lastBadge != null && countdownEnd == 0) {
			PlatformRuntime.bcClipBadge(null);
			lastBadge = null;
		}
		if (st == 0 && (hidHud || hidChat)) restoreView(); // stopped some other way

		String done = PlatformRuntime.bcClipPollDone();
		if (done != null) {
			JSONObject o = new JSONObject(done);
			String kind = o.optString("kind");
			if (kind.equals("mic")) {
				Notifications.push("Recording", o.optInt("err") == 2 ? "This browser can't record a microphone" : "No microphone (not allowed or not found)", false);
				return;
			}
			if (kind.equals("render")) { // replay renders say so themselves
				if (!o.has("err") && keepCount() > 0) PlatformRuntime.bcClipPrune(keepCount());
				return;
			}
			boolean rp = "replay".equals(kind);
			int kc = keepCount();
			if (!o.has("err") && kc > 0) PlatformRuntime.bcClipPrune(kc);
			if (o.has("err")) Notifications.push(rp ? "Instant replay" : "Recording", "Couldn't save the video", false);
			else if (!popups.getValBoolean()) return;
			else if (rp) Notifications.push("Instant replay", "Saved the last " + time(o.optDouble("dur")) + " (.clips to watch or post it)", true);
			else Notifications.push("Recording", "Saved " + time(o.optDouble("dur")) + (download.getValBoolean() ? " and downloaded it" : "") + " (.clips to watch it)", true);
		}
	}
}
