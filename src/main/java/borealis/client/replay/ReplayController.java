package borealis.client.replay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import borealis.client.module.misc.Replays;
import borealis.client.ui.UiSound;
import net.lax1dude.eaglercraft.HString;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.socket.protocol.GamePluginMessageConstants;
import net.lax1dude.eaglercraft.socket.protocol.GamePluginMessageProtocol;
import net.lax1dude.eaglercraft.socket.protocol.client.GameProtocolMessageController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Plays a replay, like the Java Replay Mod: the clock (speed, pause, jumping), the free camera
 * (classic or vanilla-ish, roll, speed on the mouse wheel), watching other entities, event
 * markers, ambient lighting, hidden players and the camera path (position, time and spectator
 * keyframes on a timeline of its own) that can be played or rendered frame by frame.
 */
public final class ReplayController {

	/** Speed steps for Up / Down; the slider goes anywhere from 0.1x to 8x. */
	public static final float[] SPEEDS = { 0.25F, 0.5F, 1F, 2F, 4F, 8F };
	public static final float MIN_SPEED = 0.1F, MAX_SPEED = 8F;

	private static ReplayNetworkManager nm;
	private static NetHandlerPlayClient handler;
	private static byte[] data;
	private static JSONObject meta;
	private static double clock;
	private static long lastReal;
	private static float speed = 1F;
	private static boolean paused;
	private static int durationMs;
	private static GuiScreen exitTo;
	private static boolean loopPending;

	// jumping (a backward jump re-plays the replay from the start, a slice every frame)
	/** True while jumping: the overlay shows "Jumping..." with progress. */
	public static boolean jumping;
	private static double jumpTo, jumpFrom;
	private static Runnable afterJump;
	private static boolean jumpWasPaused;
	private static GuiScreen jumpScreen;
	private static double[] jumpCam;

	/** The camera path and where the keyframe timeline's cursor is (ms of real time). */
	public static final PathModel path = new PathModel();
	public static double cursor;
	public static final List<Marker> markers = new ArrayList<Marker>();
	public static Marker selectedMarker;
	/** Camera roll in degrees (J / L, K resets). */
	public static float roll;
	public static boolean light, preview = true;
	/** Players hidden in the Player Overview (by UUID). */
	public static final Set<String> hidden = new HashSet<String>();
	/** The classic camera's speed in blocks per second (mouse wheel). */
	public static float camSpeed = 10F;
	private static String toast;
	private static long toastUntil;

	private static int pathMode; // 0 off, 1 playing, 2 rendering
	private static double pathCursor0;
	private static long pathReal0;
	private static boolean metaDirty;
	private static long metaDirtyAt;
	private static int thumbFrames;
	private static boolean thumbHudWas;
	private static long lastFrame;

	private ReplayController() {
	}

	public static boolean active() {
		return nm != null;
	}

	static ReplayNetworkManager manager() {
		return nm;
	}

	public static JSONObject meta() {
		return meta;
	}

	public static int durationMs() {
		return durationMs;
	}

	public static boolean paused() {
		return paused;
	}

	public static float speed() {
		return speed;
	}

	public static int pathMode() {
		return pathMode;
	}

	/** Paused, so the world stands still (the camera still flies). */
	public static boolean frozen() {
		return nm != null && paused && !jumping;
	}

	/** The replay clock as it stands (doesn't move it). */
	public static double clockNow() {
		return clock;
	}

	/** The camera path sets the clock (playing with time keyframes, or rendering). */
	private static boolean clockLocked() {
		return pathMode == 2 || pathMode == 1 && path.drivesTime();
	}

	/** The replay clock in ms (moves with real time x speed unless paused). */
	public static double clockMs() {
		long now = System.currentTimeMillis();
		if (lastReal == 0) lastReal = now;
		long d = Math.min(250L, now - lastReal); // a long stall (loading) doesn't skip ahead
		lastReal = now;
		if (nm != null && !paused && !jumping && !clockLocked()) {
			clock += d * (double) speed;
			if (clock >= durationMs) {
				clock = durationMs;
				paused = true;
				if (pathMode != 0) endPath();
				else if (Replays.loops()) loopPending = true; // played from the start in tick()
			}
		}
		return clock;
	}

	/** Moves the clock forward to {@code ms} (camera paths and rendering; never backwards). */
	static void setClock(double ms) {
		ms = Math.max(0, Math.min(durationMs, ms));
		if (ms > clock) clock = ms;
	}

	// ------------------------------------------------------------------ start / stop

	/** Starts watching a replay (its packets from the browser and its info). */
	public static boolean start(byte[] replay, JSONObject info, GuiScreen after) {
		Minecraft mc = Minecraft.getMinecraft();
		data = replay;
		meta = info;
		exitTo = after;
		pathMode = 0;
		speed = SPEEDS[Math.max(0, Math.min(SPEEDS.length - 1, Replays.startSpeedIndex()))];
		paused = false;
		loopPending = false;
		jumping = false;
		roll = 0;
		light = false;
		preview = Replays.previewDefault();
		cursor = 0;
		path.clear();
		path.clearHistory();
		path.load(info.optJSONObject("path"));
		markers.clear();
		markers.addAll(Marker.read(info));
		selectedMarker = null;
		hidden.clear();
		JSONArray h = info.optJSONArray("hidden");
		if (h != null && Replays.rememberHidden()) for (int i = 0; i < h.length(); i++) hidden.add(h.optString(i));
		metaDirty = false;
		if (!open(0)) return false;
		System.out.println("[Borealis] Replay: playing " + nm.packetCount() + " records, " + durationMs / 1000 + "s");
		return mc.world != null;
	}

	/** (Re)builds the replay's connection and plays it up to {@code toMs}. */
	private static boolean open(double toMs) {
		Minecraft mc = Minecraft.getMinecraft();
		ReplayNetworkManager m = new ReplayNetworkManager(data);
		if (m.packetCount() == 0) return false;
		final NetHandlerPlayClient h = new NetHandlerPlayClient(mc, exitTo, m, mc.getSession().getProfile());
		h.setEaglerMessageController(new GameProtocolMessageController(GamePluginMessageProtocol.V4,
				GamePluginMessageConstants.CLIENT_TO_SERVER, GameProtocolMessageController.createClientHandler(4, h),
				(ch, msg) -> {
				}));
		m.setNetHandler(h);
		nm = m;
		handler = h;
		durationMs = m.durationMs();
		clock = 0;
		lastReal = 0;
		m.fast = true;
		double to = Math.max(toMs, m.firstTime()); // at least the world being joined
		m.feedUntil(to);
		m.fast = false;
		clock = to;
		lastReal = System.currentTimeMillis();
		return true;
	}

	private static void dropWorld() {
		Minecraft mc = Minecraft.getMinecraft();
		ReplayNetworkManager old = nm;
		NetHandlerPlayClient oldH = handler;
		nm = null;
		handler = null;
		if (old != null) old.closeChannel(null);
		if (mc.world != null) {
			mc.loadWorld((WorldClient) null); // also cleans up the connection
		} else if (oldH != null) {
			try {
				oldH.cleanup();
			} catch (Throwable t) {
			}
		}
	}

	/** Leaves the replay (back to the replay list). */
	public static void exit() {
		Minecraft mc = Minecraft.getMinecraft();
		if (pathMode == 2) ReplayRender.cancel();
		if (pathMode != 0) endPath();
		if (metaDirty) saveMeta();
		pathMode = 0;
		jumping = false;
		dropWorld();
		data = null;
		paused = false;
		roll = 0;
		light = false;
		mc.displayGuiScreen(new GuiReplays(exitTo instanceof GuiReplays ? ((GuiReplays) exitTo).parent() : new GuiMainMenu()));
	}

	// ------------------------------------------------------------------ controls

	public static void setPaused(boolean p) {
		if (nm == null) return;
		if (!p && clock >= durationMs) seek(0); // at the end: play from the start
		clockMs();
		paused = p;
	}

	public static void togglePause() {
		setPaused(!paused);
	}

	public static void setSpeed(float s) {
		clockMs();
		speed = Math.max(MIN_SPEED, Math.min(MAX_SPEED, s));
	}

	/** The next speed step up (1) or down (-1). */
	public static void faster(int dir) {
		float s = speed;
		if (dir > 0) {
			for (float v : SPEEDS) if (v > s + 0.001F) {
				setSpeed(v);
				break;
			}
		} else {
			for (int i = SPEEDS.length - 1; i >= 0; i--) if (SPEEDS[i] < s - 0.001F) {
				setSpeed(SPEEDS[i]);
				break;
			}
		}
		toast("Speed " + speedText(speed));
	}

	public static void seek(double ms) {
		seek(ms, null);
	}

	/**
	 * Jumps to {@code ms}, then runs {@code after}. A short jump forward happens at once; a long
	 * one, or any jump back (the replay starts again), happens a slice every frame with
	 * "Jumping..." showing. The camera stays where it is.
	 */
	public static void seek(double ms, Runnable after) {
		if (nm == null) return;
		Minecraft mc = Minecraft.getMinecraft();
		ms = Math.max(0, Math.min(durationMs, ms));
		clockMs();
		if (jumping) { // already jumping: aim somewhere else
			if (ms >= jumpFrom) {
				jumpTo = ms;
				if (after != null) afterJump = after;
				if (clock <= ms) return;
			}
		}
		if (!jumping && ms >= clock && ms - clock <= 20000) {
			nm.fast = true;
			nm.feedUntil(ms);
			nm.fast = false;
			clock = ms;
			if (after != null) after.run();
			return;
		}
		EntityPlayerSP p = mc.player;
		if (!jumping) {
			jumpCam = p == null ? null : new double[] { p.posX, p.posY, p.posZ, p.rotationYaw, p.rotationPitch };
			jumpWasPaused = paused;
			jumpScreen = mc.currentScreen instanceof GuiReplayMenu || mc.currentScreen instanceof GuiReplayOverlay ? mc.currentScreen : null;
		}
		afterJump = after;
		jumpTo = ms;
		jumping = true;
		if (ms < clock) {
			dropWorld();
			open(0);
		}
		jumpFrom = clock;
		paused = false;
	}

	/** A slice of a jump (every frame, about 40 ms of work). */
	private static void continueJump() {
		Minecraft mc = Minecraft.getMinecraft();
		long t0 = System.currentTimeMillis();
		nm.fast = true;
		try {
			while (clock < jumpTo && System.currentTimeMillis() - t0 < 40) {
				double next = Math.min(jumpTo, clock + 3000);
				nm.feedUntil(next);
				clock = next;
			}
		} finally {
			nm.fast = false;
		}
		if (clock < jumpTo) return;
		jumping = false;
		paused = jumpWasPaused;
		lastReal = System.currentTimeMillis();
		if (jumpScreen != null && mc.currentScreen != jumpScreen) mc.displayGuiScreen(jumpScreen); // the world closes menus when it loads
		jumpScreen = null;
		if (jumpCam != null && mc.player != null && pathMode == 0) place(mc.player, jumpCam[0], jumpCam[1], jumpCam[2], (float) jumpCam[3], (float) jumpCam[4]);
		Runnable r = afterJump;
		afterJump = null;
		if (r != null) r.run();
	}

	/** How far the jump has got (0..1). */
	public static float jumpProgress() {
		double span = jumpTo - jumpFrom;
		return span <= 0 ? 1F : (float) Math.max(0, Math.min(1, (clock - jumpFrom) / span));
	}

	public static void skip(double seconds) {
		seek(clockMs() + seconds * 1000.0);
	}

	/** Places the camera where the recording started (by default 3 blocks back and a bit up, to see "you"). */
	static void backOff() {
		EntityPlayerSP p = Minecraft.getMinecraft().player;
		if (p == null || jumping) return;
		int mode = Replays.cameraStartMode();
		if (mode == 1) return; // where your eyes were
		if (mode == 2) { // looking down from above
			place(p, p.posX, p.posY + 8.0, p.posZ, p.rotationYaw, 60.0F);
			return;
		}
		float yaw = p.rotationYaw * 0.017453292F;
		double dx = -Math.sin(yaw), dz = Math.cos(yaw);
		double x = p.posX - dx * 3.0, y = p.posY + 1.2, z = p.posZ - dz * 3.0;
		if (p.world != null && (solid(p.world, x, y + p.getEyeHeight(), z) || solid(p.world, (x + p.posX) / 2, y + p.getEyeHeight(), (z + p.posZ) / 2)))
			return; // a wall or a hill behind: stay where the eyes were rather than look out of a block
		place(p, x, y, z, p.rotationYaw, 15.0F);
	}

	private static boolean solid(net.minecraft.world.World w, double x, double y, double z) {
		net.minecraft.util.math.BlockPos b = new net.minecraft.util.math.BlockPos(x, y, z);
		return w.isBlockLoaded(b) && w.getBlockState(b).isOpaqueCube();
	}

	/** Watches an entity (right or left click on it; sneak to fly again). */
	public static void spectate(Entity e) {
		if (e != null && e != Minecraft.getMinecraft().player) Minecraft.getMinecraft().setRenderViewEntity(e);
	}

	public static void place(Entity p, double x, double y, double z, float yaw, float pitch) {
		p.setPosition(x, y, z);
		p.prevPosX = p.lastTickPosX = x;
		p.prevPosY = p.lastTickPosY = y;
		p.prevPosZ = p.lastTickPosZ = z;
		p.rotationYaw = p.prevRotationYaw = yaw;
		p.rotationPitch = p.prevRotationPitch = pitch;
		p.motionX = p.motionY = p.motionZ = 0;
		if (p instanceof EntityLivingBase) {
			EntityLivingBase l = (EntityLivingBase) p;
			l.rotationYawHead = l.prevRotationYawHead = yaw;
		}
	}

	// ------------------------------------------------------------------ hooks

	/** The classic camera moves by itself (no drifting), so the game's own flying is switched off. */
	public static boolean classicCamera() {
		return nm != null && Replays.classicCamera() && pathMode == 0;
	}

	/** Camera roll for EntityRenderer. */
	public static float cameraRoll() {
		return nm != null ? roll : 0F;
	}

	/** Brightness for the lightmap (ambient lighting makes everything bright). */
	public static float gamma(float g) {
		return nm != null && light ? 16F : g;
	}

	/** Players hidden in the Player Overview aren't drawn. */
	public static boolean isHidden(Entity e) {
		return nm != null && !hidden.isEmpty() && e instanceof EntityPlayer && hidden.contains(e.getUniqueID().toString());
	}

	/** The mouse wheel: camera speed. True if it was used. */
	public static boolean onScroll(int k) {
		if (nm == null || pathMode != 0) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if (Replays.classicCamera()) {
			camSpeed = Math.max(0.5F, Math.min(200F, camSpeed * (k > 0 ? 1.2F : 1F / 1.2F)));
			toast("Camera speed " + HString.format("%.1f", camSpeed) + " blocks/s");
		} else if (mc.player != null) {
			float f = Math.max(0.005F, Math.min(0.5F, mc.player.capabilities.getFlySpeed() + (k > 0 ? 0.01F : -0.01F)));
			mc.player.capabilities.setFlySpeed(f);
			toast("Camera speed " + Math.round(f * 1000) / 10.0 + "");
		}
		return true;
	}

	/** The chat key while watching: the mouse is freed to use the timelines. */
	public static boolean openMouseMode() {
		if (nm == null) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.currentScreen == null) mc.displayGuiScreen(new GuiReplayOverlay());
		return true;
	}

	public static void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 1800;
	}

	public static String toast() {
		return toastUntil > System.currentTimeMillis() ? toast : null;
	}

	// ------------------------------------------------------------------ every tick / frame

	/** Every client tick (from the Replays module). */
	public static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (nm == null) return;
		if (mc.world == null && !jumping) { // left some other way (disconnect screen etc.)
			if (metaDirty) saveMeta();
			if (pathMode == 2) ReplayRender.cancel();
			nm = null;
			handler = null;
			pathMode = 0;
			return;
		}
		if (loopPending) {
			loopPending = false;
			if (pathMode == 0) seek(0, () -> paused = false);
		}
		if (metaDirty && System.currentTimeMillis() - metaDirtyAt > 1500) saveMeta();
		Entity view = mc.getRenderViewEntity();
		if (view != null && view != mc.player) {
			if (view.isDead || view.world != mc.world || (pathMode == 0 && mc.currentScreen == null && mc.gameSettings.keyBindSneak.isKeyDown())) {
				mc.setRenderViewEntity(mc.player);
			} else if (mc.player != null) mc.player.setPosition(view.posX, view.posY, view.posZ); // the world loads around them
		}
	}

	private static boolean ctrl() {
		return borealis.client.ui.TextField.ctrlHeld() || Keyboard.isKeyDown(KeyboardConstants.KEY_LCONTROL) || Keyboard.isKeyDown(KeyboardConstants.KEY_RCONTROL)
				|| Keyboard.isKeyDown(KeyboardConstants.KEY_LMETA) || Keyboard.isKeyDown(KeyboardConstants.KEY_RMETA);
	}

	/**
	 * Opens a screen from a key. In game it waits for the next tick: opened at once, the same
	 * key press would reach the new screen too and close it again (B and X toggle).
	 */
	private static void open(net.minecraft.client.gui.GuiScreen screen) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.currentScreen == null && borealis.client.Borealis.instance != null) borealis.client.Borealis.instance.pendingScreen = screen;
		else mc.displayGuiScreen(screen);
	}

	private static boolean shift() {
		return Keyboard.isKeyDown(KeyboardConstants.KEY_LSHIFT) || Keyboard.isKeyDown(KeyboardConstants.KEY_RSHIFT);
	}

	/** True for the replay's own keys while watching, so the game's key bindings on them (L for advancements, ...) don't fire too. */
	public static boolean usesKey(int key) {
		if (nm == null) return false;
		switch (key) {
		case KeyboardConstants.KEY_P: case KeyboardConstants.KEY_I: case KeyboardConstants.KEY_O: case KeyboardConstants.KEY_M:
		case KeyboardConstants.KEY_N: case KeyboardConstants.KEY_B: case KeyboardConstants.KEY_Z: case KeyboardConstants.KEY_H:
		case KeyboardConstants.KEY_K: case KeyboardConstants.KEY_L: case KeyboardConstants.KEY_J: case KeyboardConstants.KEY_X:
		case KeyboardConstants.KEY_C: case KeyboardConstants.KEY_V: case KeyboardConstants.KEY_Y: case KeyboardConstants.KEY_DELETE:
		case KeyboardConstants.KEY_LEFT: case KeyboardConstants.KEY_RIGHT: case KeyboardConstants.KEY_UP: case KeyboardConstants.KEY_DOWN:
			return true;
		default:
			return false;
		}
	}

	/**
	 * A key pressed while watching (from Borealis.onKey in game, or the mouse-mode overlay);
	 * true if it was used. The keys are the Java Replay Mod's, plus arrows to skip and change speed.
	 */
	public static boolean onKey(int key) {
		if (nm == null) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if (pathMode != 0) { // only stopping while a path plays
			if (key == KeyboardConstants.KEY_P) {
				if (pathMode == 2) ReplayRender.cancel();
				else endPath();
				return true;
			}
			return pathMode == 2;
		}
		if (jumping) return false;
		boolean ctrl = ctrl(), shift = shift();
		if (ctrl && key == KeyboardConstants.KEY_Z) {
			if (shift ? path.redo() : path.undo()) {
				markDirty();
				toast(shift ? "Redo" : "Undo");
			}
			return true;
		}
		if (ctrl && key == KeyboardConstants.KEY_Y) {
			if (path.redo()) {
				markDirty();
				toast("Redo");
			}
			return true;
		}
		switch (key) {
		case KeyboardConstants.KEY_P: togglePause(); return true;
		case KeyboardConstants.KEY_I: addPosKeyframe(); return true;
		case KeyboardConstants.KEY_O: addTimeKeyframe(); return true;
		case KeyboardConstants.KEY_M: addMarker(); return true;
		case KeyboardConstants.KEY_N: takeThumbnail(); return true;
		case KeyboardConstants.KEY_B: open(new GuiPlayerOverview(mc.currentScreen)); return true;
		case KeyboardConstants.KEY_Z:
			light = !light;
			toast(light ? "Ambient lighting on" : "Ambient lighting off");
			return true;
		case KeyboardConstants.KEY_H:
			preview = !preview;
			toast(preview ? "Path preview on" : "Path preview off");
			return true;
		case KeyboardConstants.KEY_K: roll = 0; return true;
		case KeyboardConstants.KEY_X: open(new GuiKeyframePresets(mc.currentScreen)); return true;
		case KeyboardConstants.KEY_C: clearKeyframes(); return true;
		case KeyboardConstants.KEY_V: sync(shift); return true;
		case KeyboardConstants.KEY_DELETE: deleteSelected(); return true;
		case KeyboardConstants.KEY_LEFT: skip(-Replays.skipSeconds()); return true;
		case KeyboardConstants.KEY_RIGHT: skip(Replays.skipSeconds()); return true;
		case KeyboardConstants.KEY_UP: faster(1); return true;
		case KeyboardConstants.KEY_DOWN: faster(-1); return true;
		default: return false;
		}
	}

	/** While paused: only the camera moves; everything else stands still (no jitter). */
	public static void tickFrozen(WorldClient world, EntityPlayerSP player) {
		for (Entity e : world.loadedEntityList) {
			if (e == player) continue;
			e.prevPosX = e.lastTickPosX = e.posX;
			e.prevPosY = e.lastTickPosY = e.posY;
			e.prevPosZ = e.lastTickPosZ = e.posZ;
			e.prevRotationYaw = e.rotationYaw;
			e.prevRotationPitch = e.rotationPitch;
			if (e instanceof EntityLivingBase) {
				EntityLivingBase l = (EntityLivingBase) e;
				l.prevRotationYawHead = l.rotationYawHead;
				l.prevRenderYawOffset = l.renderYawOffset;
				l.prevLimbSwingAmount = l.limbSwingAmount;
				l.prevSwingProgress = l.swingProgress;
			}
		}
		if (player != null) world.updateEntity(player);
	}

	/** Every frame before the world is drawn: jumps, the classic camera, roll keys and the camera path. */
	public static void onFrame() {
		if (nm == null) return;
		Minecraft mc = Minecraft.getMinecraft();
		long now = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 0 : Math.min(0.25F, (now - lastFrame) / 1000F);
		lastFrame = now;
		if (jumping) {
			continueJump();
			return;
		}
		if (mc.player == null) return;
		if (pathMode == 0) {
			if (mc.currentScreen == null) {
				float rs = ctrl() ? 8F : 40F;
				if (Keyboard.isKeyDown(KeyboardConstants.KEY_L)) roll += rs * dt;
				if (Keyboard.isKeyDown(KeyboardConstants.KEY_J)) roll -= rs * dt;
			}
			classicMove(mc, dt);
			return;
		}
		if (pathMode == 2) { // ReplayRender has set the cursor for this frame
			applyPath();
			return;
		}
		if (pathMode == 1) {
			cursor = pathCursor0 + (now - pathReal0);
			applyPath();
			if (cursor >= path.length()) endPath();
		}
	}

	/** Every frame after the world (and HUD) is drawn: thumbnails and render frames. */
	public static void afterRender() {
		if (nm == null) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (thumbFrames > 0 && --thumbFrames == 0) {
			net.lax1dude.eaglercraft.internal.PlatformApplication.bcReplayThumb(meta.optDouble("id"));
			mc.gameSettings.hideGUI = thumbHudWas;
			meta.put("th", System.currentTimeMillis());
			saveMeta();
			toast("Thumbnail saved");
		}
		if (pathMode == 2) ReplayRender.afterFrame();
	}

	private static void classicMove(Minecraft mc, float dt) {
		if (!Replays.classicCamera() || mc.currentScreen != null || mc.getRenderViewEntity() != mc.player || dt <= 0) return;
		GameSettings g = mc.gameSettings;
		float f = (g.keyBindForward.isKeyDown() ? 1 : 0) - (g.keyBindBack.isKeyDown() ? 1 : 0);
		float s = (g.keyBindLeft.isKeyDown() ? 1 : 0) - (g.keyBindRight.isKeyDown() ? 1 : 0);
		float u = (g.keyBindJump.isKeyDown() ? 1 : 0) - (g.keyBindSneak.isKeyDown() ? 1 : 0);
		if (f == 0 && s == 0 && u == 0) return;
		EntityPlayerSP p = mc.player;
		double yaw = Math.toRadians(p.rotationYaw), pitch = Math.toRadians(p.rotationPitch);
		double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
		double lx = Math.cos(yaw), lz = Math.sin(yaw);
		double len = Math.sqrt(f * f + s * s + u * u);
		double v = camSpeed * dt / len;
		place(p, p.posX + (fx * f + lx * s) * v, p.posY + (fy * f + u) * v, p.posZ + (fz * f + lz * s) * v, p.rotationYaw, p.rotationPitch);
	}

	/** Puts the camera (and the clock) where the path says at the cursor. */
	static void applyPath() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null || mc.world == null) return;
		if (path.drivesTime()) setClock(path.timeAt(cursor));
		int ent = path.spectatorAt(cursor);
		Entity e = ent >= 0 ? mc.world.getEntityByID(ent) : null;
		double[] c = path.camAt(cursor, Replays.defaultInterpolator());
		if (e != null) {
			float pt = mc.getRenderPartialTicks();
			double x = e.prevPosX + (e.posX - e.prevPosX) * pt, y = e.prevPosY + (e.posY - e.prevPosY) * pt, z = e.prevPosZ + (e.posZ - e.prevPosZ) * pt;
			float yaw = e instanceof EntityLivingBase ? ((EntityLivingBase) e).prevRotationYawHead
					+ (((EntityLivingBase) e).rotationYawHead - ((EntityLivingBase) e).prevRotationYawHead) * pt : e.rotationYaw;
			float pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt;
			place(mc.player, x, y + e.getEyeHeight() - mc.player.getEyeHeight(), z, yaw, pitch);
			roll = c != null ? (float) c[5] : 0;
		} else if (c != null) {
			place(mc.player, c[0], c[1], c[2], (float) c[3], (float) c[4]);
			roll = (float) c[5];
		}
	}

	// ------------------------------------------------------------------ camera path

	/** I: a position keyframe at the cursor (a spectator keyframe while watching someone); again on a selected one removes it. */
	public static void addPosKeyframe() {
		Minecraft mc = Minecraft.getMinecraft();
		if (nm == null || mc.player == null) return;
		if (path.selected instanceof PathModel.Pos && Math.abs(((PathModel.Pos) path.selected).t - cursor) < 1) {
			path.snapshot();
			path.remove(path.selected);
			markDirty();
			toast("Keyframe removed");
			return;
		}
		path.snapshot();
		Entity view = mc.getRenderViewEntity();
		if (view != null && view != mc.player) {
			path.putPos(cursor, view.posX, view.posY + view.getEyeHeight() - mc.player.getEyeHeight(), view.posZ,
					view instanceof EntityLivingBase ? ((EntityLivingBase) view).rotationYawHead : view.rotationYaw, view.rotationPitch, roll,
					view.getEntityId());
			toast("Spectator keyframe at " + time(cursor));
		} else {
			EntityPlayerSP p = mc.player;
			path.putPos(cursor, p.posX, p.posY, p.posZ, p.rotationYaw, p.rotationPitch, roll, -1);
			toast("Position keyframe at " + time(cursor));
		}
		markDirty();
	}

	/** O: a time keyframe at the cursor (this moment of the replay). */
	public static void addTimeKeyframe() {
		if (nm == null) return;
		if (path.selected instanceof PathModel.Time && Math.abs(((PathModel.Time) path.selected).t - cursor) < 1) {
			path.snapshot();
			path.remove(path.selected);
			markDirty();
			toast("Keyframe removed");
			return;
		}
		path.snapshot();
		path.putTime(cursor, clockNow());
		markDirty();
		String p = path.problem();
		toast(p != null ? p : "Time keyframe at " + time(cursor) + " (replay " + time(clockNow()) + ")");
	}

	/** V: the cursor goes where a time keyframe would match the replay now, at the current speed (Shift: 1x). */
	public static void sync(boolean oneX) {
		if (path.time.isEmpty()) {
			toast("Add a time keyframe first (O)");
			return;
		}
		PathModel.Time last = path.time.get(path.time.size() - 1);
		float sp = oneX ? 1F : speed;
		cursor = Math.max(0, last.t + (clockNow() - last.ms) / sp);
		toast("Timeline synced");
	}

	public static void clearKeyframes() {
		if (path.isEmpty()) return;
		path.snapshot();
		path.clear();
		markDirty();
		toast("Keyframes cleared (Ctrl+Z to undo)");
	}

	public static void deleteSelected() {
		if (path.selected != null) {
			path.snapshot();
			path.remove(path.selected);
			markDirty();
			toast("Keyframe removed");
		} else if (selectedMarker != null) {
			markers.remove(selectedMarker);
			selectedMarker = null;
			markDirty();
			toast("Marker removed");
		}
	}

	/** Right click on a keyframe: the camera goes to it (or the replay to its time). */
	public static void goTo(Object k) {
		Minecraft mc = Minecraft.getMinecraft();
		if (k instanceof PathModel.Pos) {
			PathModel.Pos p = (PathModel.Pos) k;
			cursor = p.t;
			mc.setRenderViewEntity(mc.player);
			if (mc.player != null) place(mc.player, p.x, p.y, p.z, (float) p.yaw, (float) p.pitch);
			roll = (float) p.roll;
		} else if (k instanceof PathModel.Time) {
			cursor = ((PathModel.Time) k).t;
			seek(((PathModel.Time) k).ms);
		}
	}

	/** Plays the path from the cursor (or from the start). */
	public static void playPath(boolean fromStart) {
		Minecraft mc = Minecraft.getMinecraft();
		if (nm == null) return;
		String why = path.problem();
		if (path.pos.size() < 2 && !path.drivesTime()) why = "Add at least 2 keyframes first (I)";
		if (why != null) {
			toast(why);
			return;
		}
		final double from = fromStart || cursor >= path.length() ? 0 : cursor;
		mc.setRenderViewEntity(mc.player);
		mc.displayGuiScreen(null);
		Runnable go = () -> {
			paused = false;
			pathCursor0 = from;
			cursor = from;
			pathReal0 = System.currentTimeMillis();
			pathMode = 1;
			applyPath();
		};
		if (path.drivesTime()) seek(path.timeAt(from), go);
		else go.run();
	}

	/** Rendering starts (ReplayRender drives the cursor and the clock). */
	static void beginRender() {
		pathMode = 2;
		paused = false;
	}

	public static void endPath() {
		if (pathMode != 0) paused = true;
		pathMode = 0;
		roll = 0;
		lastReal = System.currentTimeMillis();
	}

	// ------------------------------------------------------------------ markers, thumbnails, saving

	public static void addMarker() {
		if (nm == null) return;
		Marker m = new Marker(clockNow(), "");
		markers.add(m);
		Collections.sort(markers, (a, b) -> Double.compare(a.ms, b.ms));
		selectedMarker = m;
		markDirty();
		toast("Event marker added");
	}

	/** N: a screenshot (without the HUD) becomes the replay's picture in the list. */
	public static void takeThumbnail() {
		Minecraft mc = Minecraft.getMinecraft();
		if (nm == null || thumbFrames > 0) return;
		thumbHudWas = mc.gameSettings.hideGUI;
		mc.gameSettings.hideGUI = true;
		if (mc.currentScreen instanceof GuiReplayOverlay) mc.displayGuiScreen(null);
		thumbFrames = 2;
		UiSound.click();
	}

	public static void markDirty() {
		metaDirty = true;
		metaDirtyAt = System.currentTimeMillis();
	}

	/** Saves markers, the path, presets and hidden players into the replay's info. */
	public static void saveMeta() {
		metaDirty = false;
		if (meta == null) return;
		meta.put("markers", Marker.write(markers));
		meta.put("path", path.toJson());
		if (Replays.rememberHidden()) meta.put("hidden", new JSONArray(hidden));
		else meta.remove("hidden");
		PlatformRuntime.bcRmMeta(meta.toString());
	}

	// ------------------------------------------------------------------ keyframe presets (per replay)

	public static List<String> presetNames() {
		List<String> out = new ArrayList<String>();
		JSONObject p = meta == null ? null : meta.optJSONObject("paths");
		if (p != null) out.addAll(p.keySet());
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	public static boolean hasPreset(String name) {
		JSONObject p = meta == null ? null : meta.optJSONObject("paths");
		return p != null && p.has(name);
	}

	public static void savePreset(String name) {
		if (meta == null) return;
		JSONObject p = meta.optJSONObject("paths");
		if (p == null) meta.put("paths", p = new JSONObject());
		p.put(name, path.toJson());
		saveMeta();
	}

	public static void loadPreset(String name) {
		JSONObject p = meta == null ? null : meta.optJSONObject("paths");
		if (p == null || !p.has(name)) return;
		path.snapshot();
		path.load(p.optJSONObject(name));
		markDirty();
	}

	public static void renamePreset(String from, String to) {
		JSONObject p = meta == null ? null : meta.optJSONObject("paths");
		if (p == null || !p.has(from)) return;
		Object v = p.get(from);
		p.remove(from);
		p.put(to, v);
		saveMeta();
	}

	public static void removePreset(String name) {
		JSONObject p = meta == null ? null : meta.optJSONObject("paths");
		if (p == null) return;
		p.remove(name);
		saveMeta();
	}

	// ------------------------------------------------------------------ text

	public static String time(double ms) {
		int s = (int) Math.max(0, ms / 1000.0);
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	/** m:ss.t (keyframe timeline). */
	public static String timeTenths(double ms) {
		int t = (int) Math.max(0, Math.round(ms / 100.0));
		int s = t / 10;
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60) + "." + (t % 10);
	}

	public static String speedText(float s) {
		if (Math.abs(s - Math.round(s)) < 0.001F) return Math.round(s) + "x";
		return HString.format("%.2f", s).replaceAll("0+$", "") + "x";
	}
}
