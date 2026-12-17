package borealis.client.replay;

import org.json.JSONObject;

import borealis.client.module.misc.Replays;
import io.netty.buffer.Unpooled;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketAnimation;
import net.minecraft.network.play.server.SPacketDestroyEntities;
import net.minecraft.network.play.server.SPacketEntityEquipment;
import net.minecraft.network.play.server.SPacketEntityHeadLook;
import net.minecraft.network.play.server.SPacketEntityMetadata;
import net.minecraft.network.play.server.SPacketEntityTeleport;
import net.minecraft.network.play.server.SPacketJoinGame;
import net.minecraft.network.play.server.SPacketPlayerPosLook;
import net.minecraft.network.play.server.SPacketRespawn;
import net.minecraft.network.play.server.SPacketSpawnPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Records a game for the replay viewer: every packet the server sends (copied as it arrives)
 * plus the player's own movement, swings, held items and skins, which the server never sends
 * to you. A recording starts when you join a world (that's when the whole world is sent) and
 * ends when you leave it. Pieces go to the browser every few seconds (gzipped in IndexedDB).
 *
 * Stream: records of [type byte][int ms since start][varint length][bytes].
 * Type 0 a game packet, 1 a preset skin (uuid, preset), 2 a custom skin (uuid, model, pixels).
 */
public final class ReplayRecorder {

	public static final int T_PACKET = 0, T_SKIN_PRESET = 1, T_SKIN_CUSTOM = 2;

	private static boolean recording;
	private static double id;
	private static int seq;
	private static long startMs, lastFlush, totalBytes;
	private static byte[] buf = new byte[1 << 16];
	private static int len;
	private static JSONObject meta;
	private static int joinGameId = -1, posLookId = -1, respawnId = -1;
	/** The server has placed you (so "you" are spawned where you really are, not at 8, 65, 8). */
	private static boolean placed;
	private static boolean thumbTaken;
	private static int thumbFrames;
	private static boolean thumbHudWas;
	/** A replay just saved, waiting for the rename dialog (or null). */
	public static JSONObject justSaved;

	// the player's own state, to send only what changed
	private static EntityPlayerSP spawnedAs;
	private static World spawnedIn;
	private static double lx, ly, lz;
	private static float lyaw, lpitch, lhead;
	private static boolean lsneak, lsprint, lhand, lfly, wasSwinging;
	private static int lswing;
	private static final ItemStack[] lgear = new ItemStack[EntityEquipmentSlot.values().length];

	private ReplayRecorder() {
	}

	public static boolean isRecording() {
		return recording;
	}

	/** Seconds recorded so far. */
	/** The id of the replay being recorded. */
	public static long recordingId() {
		return recording ? (long) id : -1;
	}

	/** Renamed in the list while it's still recording (so the next save keeps the name). */
	public static void rename(String name) {
		if (recording && meta != null) meta.put("name", name);
	}

	public static double seconds() {
		return recording ? (System.currentTimeMillis() - startMs) / 1000.0 : 0;
	}

	private static int joinId() {
		if (joinGameId < 0) {
			try {
				joinGameId = EnumConnectionState.PLAY.getPacketId(EnumPacketDirection.CLIENTBOUND, new SPacketJoinGame()).intValue();
			} catch (Exception e) {
				joinGameId = 0x23;
			}
		}
		return joinGameId;
	}

	/**
	 * Every packet the game gets while playing (from WebSocketNetworkManager and
	 * SingleplayerNetworkManager), before it's read. {@code pktId} is its type.
	 */
	public static void onPacket(byte[] data, int pktId, boolean singleplayer) {
		try {
			if (!recording) {
				if (pktId != joinId() || !Replays.wantsRecording(singleplayer)) return;
				begin(singleplayer);
			}
			record(T_PACKET, data, 0, data.length);
			if (posLookId < 0) {
				posLookId = EnumConnectionState.PLAY.getPacketId(EnumPacketDirection.CLIENTBOUND, new SPacketPlayerPosLook()).intValue();
				respawnId = EnumConnectionState.PLAY.getPacketId(EnumPacketDirection.CLIENTBOUND, new SPacketRespawn()).intValue();
			}
			if (pktId == posLookId) placed = true;
			else if (pktId == respawnId || pktId == joinId()) placed = false;
		} catch (Throwable t) {
			System.err.println("[Borealis] replay recording failed: " + t);
		}
	}

	private static void begin(boolean singleplayer) {
		Minecraft mc = Minecraft.getMinecraft();
		recording = true;
		startMs = System.currentTimeMillis();
		lastFlush = startMs;
		id = startMs;
		seq = 0;
		len = 0;
		totalBytes = 0;
		spawnedAs = null;
		spawnedIn = null;
		for (int i = 0; i < lgear.length; i++) lgear[i] = null;
		String where;
		if (singleplayer) {
			String f = net.lax1dude.eaglercraft.sp.SingleplayerServerController.bcWorldFolder;
			where = f == null || f.isEmpty() ? "Singleplayer" : f;
		} else {
			ServerData sd = mc.getCurrentServerData();
			where = sd == null ? "Server" : sd.serverName != null && !sd.serverName.isEmpty() ? sd.serverName : sd.serverIP;
		}
		meta = new JSONObject();
		meta.put("id", id);
		meta.put("name", where);
		meta.put("where", where);
		meta.put("sp", singleplayer);
		meta.put("player", mc.getSession() != null ? mc.getSession().getUsername() : "");
		meta.put("dur", 0);
		meta.put("size", 0);
		meta.put("v", 1);
		meta.put("markers", new org.json.JSONArray());
		PlatformRuntime.bcRmMeta(meta.toString());
		thumbTaken = false;
		thumbFrames = 0;
		Replays.recordingStarted();
		startMs = System.currentTimeMillis(); // the join packet is at 0
		lastFlush = startMs;
		System.out.println("[Borealis] Replay: recording " + where);
	}

	/** Ends the recording (leaving the world, the module turned off, .replays stop). */
	public static void finish() {
		if (!recording) return;
		recording = false;
		flush();
		meta.put("dur", System.currentTimeMillis() - startMs);
		meta.put("size", totalBytes);
		PlatformRuntime.bcRmMeta(meta.toString());
		PlatformRuntime.bcRmPrune(Replays.keep(), -1);
		Replays.recordingSaved(System.currentTimeMillis() - startMs);
		if (thumbFrames > 0) {
			thumbFrames = 0;
			Minecraft.getMinecraft().gameSettings.hideGUI = thumbHudWas;
		}
		if (Replays.renameAfter()) justSaved = new JSONObject(meta.toString());
		System.out.println("[Borealis] Replay: saved " + (System.currentTimeMillis() - startMs) / 1000 + "s, " + totalBytes + " bytes");
	}

	private static void flush() {
		if (len == 0) return;
		byte[] out = new byte[len];
		System.arraycopy(buf, 0, out, 0, len);
		PlatformRuntime.bcRmAppend(id, seq++, out);
		totalBytes += len;
		len = 0;
		lastFlush = System.currentTimeMillis();
		meta.put("dur", lastFlush - startMs);
		meta.put("size", totalBytes);
		PlatformRuntime.bcRmMeta(meta.toString()); // a replay cut short (tab closed) still plays
	}

	private static void ensure(int more) {
		if (len + more <= buf.length) return;
		int n = buf.length;
		while (n < len + more) n *= 2;
		byte[] b = new byte[n];
		System.arraycopy(buf, 0, b, 0, len);
		buf = b;
	}

	private static void record(int type, byte[] data, int off, int n) {
		ensure(n + 10);
		int t = (int) (System.currentTimeMillis() - startMs);
		buf[len++] = (byte) type;
		buf[len++] = (byte) (t >>> 24);
		buf[len++] = (byte) (t >>> 16);
		buf[len++] = (byte) (t >>> 8);
		buf[len++] = (byte) t;
		int v = n;
		while ((v & ~0x7F) != 0) {
			buf[len++] = (byte) ((v & 0x7F) | 0x80);
			v >>>= 7;
		}
		buf[len++] = (byte) v;
		System.arraycopy(data, off, buf, len, n);
		len += n;
	}

	/** A packet the game made up (the player's own movement), as the server would have sent it. */
	private static void recordPacket(Packet<?> p) {
		try {
			PacketBuffer pb = new PacketBuffer(Unpooled.buffer(64));
			pb.writeVarIntToBuffer(EnumConnectionState.PLAY.getPacketId(EnumPacketDirection.CLIENTBOUND, p).intValue());
			p.writePacketData(pb);
			int n = pb.writerIndex();
			byte[] b = new byte[n];
			pb.getBytes(0, b);
			record(T_PACKET, b, 0, n);
		} catch (Throwable t) {
			System.err.println("[Borealis] replay: couldn't record " + p.getClass().getSimpleName() + ": " + t);
		}
	}

	/** ServerSkinCache got a preset skin for a player. */
	public static void skinPreset(EaglercraftUUID u, int preset) {
		if (!recording || u == null) return;
		byte[] b = new byte[20];
		putLong(b, 0, u.msb);
		putLong(b, 8, u.lsb);
		putInt(b, 16, preset);
		record(T_SKIN_PRESET, b, 0, b.length);
	}

	/** ServerSkinCache got a custom skin for a player. */
	public static void skinCustom(EaglercraftUUID u, byte[] pixels, SkinModel model) {
		if (!recording || u == null || pixels == null) return;
		byte[] b = new byte[17 + pixels.length];
		putLong(b, 0, u.msb);
		putLong(b, 8, u.lsb);
		b[16] = (byte) (model == null ? -1 : model.id);
		System.arraycopy(pixels, 0, b, 17, pixels.length);
		record(T_SKIN_CUSTOM, b, 0, b.length);
	}

	private static void putLong(byte[] b, int at, long v) {
		for (int i = 7; i >= 0; i--) {
			b[at + i] = (byte) v;
			v >>>= 8;
		}
	}

	private static void putInt(byte[] b, int at, int v) {
		b[at] = (byte) (v >>> 24);
		b[at + 1] = (byte) (v >>> 16);
		b[at + 2] = (byte) (v >>> 8);
		b[at + 3] = (byte) v;
	}

	/** M while recording: an event marker at this moment. */
	public static void addMarker() {
		if (!recording || meta == null) return;
		org.json.JSONArray a = meta.optJSONArray("markers");
		if (a == null) meta.put("markers", a = new org.json.JSONArray());
		JSONObject m = new JSONObject();
		m.put("ms", System.currentTimeMillis() - startMs);
		m.put("name", "");
		a.put(m);
		PlatformRuntime.bcRmMeta(meta.toString());
		borealis.client.ui.Notifications.push("Replays", "Event marker added at " + ReplayController.time(System.currentTimeMillis() - startMs), true);
	}

	/** After each frame: the automatic thumbnail (10 s in, without the HUD). */
	public static void afterRender() {
		if (!recording || thumbFrames == 0) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (--thumbFrames > 0) return;
		net.lax1dude.eaglercraft.internal.PlatformApplication.bcReplayThumb(id);
		mc.gameSettings.hideGUI = thumbHudWas;
		meta.put("th", System.currentTimeMillis());
		PlatformRuntime.bcRmMeta(meta.toString());
	}

	/** Every client tick: writes in the player's own movement and saves a piece now and then. */
	public static void tick() {
		if (!recording) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.getConnection() == null) {
			finish();
			return;
		}
		try {
			recordSelf(mc);
		} catch (Throwable t) {
			System.err.println("[Borealis] replay: " + t);
		}
		long now = System.currentTimeMillis();
		if (len > 262144 || now - lastFlush > 5000L) flush();
		if (!thumbTaken && thumbFrames == 0 && now - startMs > 10000L && Replays.autoThumbnail() && mc.currentScreen == null
				&& !mc.gameSettings.hideGUI && placed) {
			thumbTaken = true;
			thumbHudWas = false;
			mc.gameSettings.hideGUI = true;
			thumbFrames = 2;
		}
	}

	private static void recordSelf(Minecraft mc) {
		EntityPlayerSP p = mc.player;
		if (p == null) return;
		if (p != spawnedAs || mc.world != spawnedIn) {
			// the replay needs a "you" to show: spawned once the tab list knows you (it gives the skin and name)
			if (!placed || mc.getConnection().getPlayerInfo(p.getUniqueID()) == null) return;
			if (spawnedAs != null && spawnedIn == mc.world) recordPacket(new SPacketDestroyEntities(spawnedAs.getEntityId()));
			recordPacket(new SPacketSpawnPlayer(p));
			spawnedAs = p;
			spawnedIn = mc.world;
			for (int i = 0; i < lgear.length; i++) lgear[i] = null;
			lx = Double.NaN;
			lsneak = !p.isSneaking(); // send the flags once
		}
		if (p.posX != lx || p.posY != ly || p.posZ != lz || p.rotationYaw != lyaw || p.rotationPitch != lpitch) {
			recordPacket(new SPacketEntityTeleport(p));
			lx = p.posX;
			ly = p.posY;
			lz = p.posZ;
			lyaw = p.rotationYaw;
			lpitch = p.rotationPitch;
		}
		if (p.rotationYawHead != lhead) {
			recordPacket(new SPacketEntityHeadLook(p, (byte) MathHelper.floor(p.rotationYawHead * 256.0F / 360.0F)));
			lhead = p.rotationYawHead;
		}
		boolean swinging = p.isSwingInProgress;
		if (swinging && (!wasSwinging || p.swingProgressInt < lswing)) {
			recordPacket(new SPacketAnimation(p, p.swingingHand == EnumHand.OFF_HAND ? 3 : 0));
		}
		wasSwinging = swinging;
		lswing = p.swingProgressInt;
		for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
			ItemStack cur = p.getItemStackFromSlot(slot);
			ItemStack last = lgear[slot.ordinal()];
			if (last == null || !ItemStack.areItemStacksEqual(cur, last)) {
				recordPacket(new SPacketEntityEquipment(p.getEntityId(), slot, cur.copy()));
				lgear[slot.ordinal()] = cur.copy();
			}
		}
		boolean sneak = p.isSneaking(), sprint = p.isSprinting(), hand = p.isHandActive(), fly = p.isElytraFlying();
		if (sneak != lsneak || sprint != lsprint || hand != lhand || fly != lfly) {
			recordPacket(new SPacketEntityMetadata(p.getEntityId(), p.getDataManager(), true));
			lsneak = sneak;
			lsprint = sprint;
			lhand = hand;
			lfly = fly;
		}
	}
}
