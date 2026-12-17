package borealis.client.module.misc;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.replay.GuiReplays;
import borealis.client.replay.ReplayController;
import borealis.client.replay.ReplayRecorder;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import borealis.client.ui.Render2D;

/**
 * Replays: while on, every world you join is recorded (everything the server sends you, plus
 * yourself). Watch it again later from the Replays list with a free camera, a timeline,
 * speeds, other players' eyes and smooth camera paths you can render into a clip.
 */
public class Replays extends Module {

	public static Replays INSTANCE;

	public final Setting servers = addCheck("Record servers", true);
	public final Setting single = addCheck("Record singleplayer", true);
	public final Setting keepN = addSlider("Keep replays", 10, 1, 50, true);
	public final Setting dot = addCheck("Recording dot", true);
	// watching
	public final Setting skipLen = addMode("Skip length", "5 sec", "5 sec", "10 sec", "15 sec", "30 sec");
	public final Setting startSpeed = addMode("Start speed", "1x", "0.25x", "0.5x", "1x", "2x", "4x", "8x");
	public final Setting cameraStart = addMode("Camera start", "Behind you", "Behind you", "Your eyes", "Above");
	public final Setting hideModHud = addCheck("Hide mod HUD while watching", true);
	public final Setting showTimeline = addCheck("Show timeline", true);
	public final Setting showHints = addCheck("Show key hints", true);
	public final Setting atEnd = addMode("At the end", "Pause", "Pause", "Loop");
	public final Setting camera = addMode("Camera", "Classic", "Classic", "Vanilla-ish");
	public final Setting interp = addMode("Default interpolator", "Catmull-Rom", "Catmull-Rom", "Cubic", "Linear");
	public final Setting pathPreview = addCheck("Show path preview", true);
	public final Setting timelineLen = addMode("Keyframe timeline length", "30 min", "10 min", "30 min", "60 min");
	public final Setting rememberHidden = addCheck("Remember hidden players", true);
	public final Setting showChat = addCheck("Show chat while watching", true);
	// recording
	public final Setting markerKey = addBind("Marker key", net.lax1dude.eaglercraft.KeyboardConstants.KEY_M);
	public final Setting autoThumb = addCheck("Auto thumbnail", true);
	public final Setting renameDialog = addCheck("Rename dialog", true);
	// rendering (remembered from the render screen)
	public final Setting renderPreset = addMode("Render preset", "MP4 Default", "MP4 Default", "MP4 High Quality", "MP4 Potato",
			"MP4 Custom Bitrate", "WebM Custom Bitrate");
	public final Setting renderW = addSlider("Render width", 1920, 64, 7680, true);
	public final Setting renderH = addSlider("Render height", 1080, 64, 4320, true);
	public final Setting renderFps = addSlider("Render frame rate", 60, 10, 240, true);
	public final Setting renderMbps = addSlider("Render bitrate (Mbps)", 12, 1, 100, true);
	public final Setting renderNametags = addCheck("Render name tags", true);
	public final Setting renderChroma = addMode("Chroma key", "Off", "Off", "Green", "Blue", "Magenta");
	public final Setting renderDownload = addCheck("Download renders", true);
	public final Setting open = addCheck("Open replays", false);

	public Replays() {
		super("Replays", "Record your games and watch them again with a free camera (.replays)", Category.MISC);
		INSTANCE = this;
	}

	/** Should a world that's just been joined be recorded? */
	public static boolean wantsRecording(boolean singleplayer) {
		Replays r = INSTANCE;
		if (r == null || !r.isToggled() || ReplayController.active()) return false;
		return singleplayer ? r.single.getValBoolean() : r.servers.getValBoolean();
	}

	/** Seconds Left / Right (and the Esc menu's buttons) skip. */
	public static int skipSeconds() {
		if (INSTANCE == null) return 5;
		try {
			return Integer.parseInt(INSTANCE.skipLen.getValString().split(" ")[0]);
		} catch (RuntimeException e) {
			return 5;
		}
	}

	/** Index into ReplayController.SPEEDS a replay starts at. */
	public static int startSpeedIndex() {
		if (INSTANCE == null) return 2;
		java.util.List<String> o = INSTANCE.startSpeed.getOptions();
		int i = o.indexOf(INSTANCE.startSpeed.getValString());
		return i < 0 ? 2 : i;
	}

	/** 0 behind you, 1 your eyes, 2 above. */
	public static int cameraStartMode() {
		if (INSTANCE == null) return 0;
		String c = INSTANCE.cameraStart.getValString();
		return c.startsWith("Your") ? 1 : c.equals("Above") ? 2 : 0;
	}

	public static boolean hideModHudWatching() {
		return INSTANCE != null && INSTANCE.hideModHud.getValBoolean();
	}

	public static boolean timelineShown() {
		return INSTANCE == null || INSTANCE.showTimeline.getValBoolean();
	}

	public static boolean hintsShown() {
		return INSTANCE == null || INSTANCE.showHints.getValBoolean();
	}

	public static boolean loops() {
		return INSTANCE != null && INSTANCE.atEnd.getValString().equals("Loop");
	}

	public static boolean classicCamera() {
		return INSTANCE == null || INSTANCE.camera.getValString().equals("Classic");
	}

	public static int defaultInterpolator() {
		return INSTANCE == null ? 0 : borealis.client.replay.Interpolators.parse(INSTANCE.interp.getValString());
	}

	public static boolean previewDefault() {
		return INSTANCE == null || INSTANCE.pathPreview.getValBoolean();
	}

	/** The keyframe timeline's length in ms. */
	public static double timelineLengthMs() {
		if (INSTANCE == null) return 1800000;
		try {
			return Integer.parseInt(INSTANCE.timelineLen.getValString().split(" ")[0]) * 60000.0;
		} catch (RuntimeException e) {
			return 1800000;
		}
	}

	public static boolean rememberHidden() {
		return INSTANCE == null || INSTANCE.rememberHidden.getValBoolean();
	}

	public static boolean chatShown() {
		return INSTANCE == null || INSTANCE.showChat.getValBoolean();
	}

	public static boolean autoThumbnail() {
		return INSTANCE == null || INSTANCE.autoThumb.getValBoolean();
	}

	public static boolean renameAfter() {
		return INSTANCE == null || INSTANCE.renameDialog.getValBoolean();
	}

	public static int markerKeyCode() {
		return INSTANCE == null ? net.lax1dude.eaglercraft.KeyboardConstants.KEY_M : INSTANCE.markerKey.getKey();
	}

	public static int keep() {
		return INSTANCE == null ? 10 : (int) INSTANCE.keepN.getValDouble();
	}

	public static void recordingStarted() {
		Notifications.push("Replays", "Recording this world (.replays stop to end it)", true);
	}

	public static void recordingSaved(long ms) {
		Notifications.push("Replays", "Saved a " + ReplayController.time(ms) + " replay (.replays to watch it)", true);
	}

	/** .replays opens the list; .replays stop ends the recording; .replays on / off. */
	public static void command(String[] args) {
		String a = args.length > 1 ? args[1].toLowerCase() : "";
		if (a.equals("stop")) {
			if (ReplayRecorder.isRecording()) ReplayRecorder.finish();
			else Notifications.push("Replays", "Not recording right now", false);
		} else if ((a.equals("on") || a.equals("off")) && INSTANCE != null) {
			if (INSTANCE.isToggled() != a.equals("on")) INSTANCE.toggle();
			if (a.equals("off")) Notifications.push("Replays", "Off: new worlds aren't recorded", true);
		} else {
			openList();
		}
	}

	public static void openList() {
		Borealis.instance.pendingScreen = new GuiReplays(mc.currentScreen);
	}

	@Override
	public void onEnable() {
		if (mc.world != null && !ReplayController.active() && !ReplayRecorder.isRecording()) {
			Notifications.push("Replays", "On: recording starts the next time you join a world", true);
		}
	}

	@Override
	public void onDisable() {
		if (ReplayRecorder.isRecording()) ReplayRecorder.finish();
	}

	@Override
	public void onTickAlways() {
		if (open.getValBoolean()) { // button in the ClickGUI
			open.setValBoolean(false);
			mc.displayGuiScreen(null);
			openList();
		}
		ReplayRecorder.tick();
		ReplayController.tick();
		// "Replay name" after leaving a recorded world (like the Java Replay Mod's rename dialog)
		final org.json.JSONObject js = ReplayRecorder.justSaved;
		if (js != null && mc.world == null && !ReplayRecorder.isRecording() && !(mc.currentScreen instanceof borealis.client.replay.GuiTextPrompt)
				&& !(mc.currentScreen instanceof net.minecraft.client.multiplayer.GuiConnecting)) {
			ReplayRecorder.justSaved = null;
			mc.displayGuiScreen(new borealis.client.replay.GuiTextPrompt(mc.currentScreen, "Replay name", js.optString("name", "Replay"), n -> {
				n = n.trim();
				if (n.isEmpty()) return;
				js.put("name", n);
				net.lax1dude.eaglercraft.internal.PlatformRuntime.bcRmMeta(js.toString());
			}).note("Saved a " + ReplayController.time(js.optDouble("dur")) + " replay. Give it a name to find it later."));
		}
	}

	/** The blinking dot while a world is being recorded. */
	public static void renderDot() {
		if (INSTANCE == null || !INSTANCE.dot.getValBoolean() || !ReplayRecorder.isRecording() || mc.gameSettings.hideGUI) return;
		net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
		boolean on = (System.currentTimeMillis() / 600) % 2 == 0;
		float x = sr.getScaledWidth() / 2F - 24, y = 22; // under the compass, clear of the module list
		Render2D.roundedRect(x, y, 48, 13, 6, 0xA0101218);
		Render2D.circle(x + 8, y + 6.5F, 3, on ? 0xFFE5484D : 0xFF6B2326);
		Render2D.textScaled("REPLAY", x + 14, y + 3.5F, 0.7F, 0xFFECEDF2);
	}


}
