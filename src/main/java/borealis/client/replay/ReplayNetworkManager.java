package borealis.client.replay;

import java.io.IOException;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.lax1dude.eaglercraft.internal.EnumEaglerConnectionState;
import net.lax1dude.eaglercraft.profile.ServerSkinCache;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.*;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.GameType;

/**
 * The "server" of a replay: hands the recorded packets to the game as the replay clock
 * reaches them. The player becomes a spectator camera (with its own entity id, so the
 * recorded "you" shows as a normal player), and packets that only make sense for the real
 * player (health, inventory, being teleported) are left out. Anything the game sends is dropped.
 */
public class ReplayNetworkManager extends NetworkManager {

	/** The camera's entity id: no server hands out ids like this. */
	public static final int CAMERA_ID = -31337;

	private final byte[] data;
	private int[] at, len, time;
	private byte[] type;
	private int count, next;
	private boolean placeCamera = true;
	/** Fast-forwarding (skipping): sounds and particles are left out. */
	boolean fast;

	public ReplayNetworkManager(byte[] data) {
		super("replay");
		this.data = data;
		index();
		this.packetState = EnumConnectionState.PLAY;
	}

	private void index() {
		int cap = 1024;
		at = new int[cap];
		len = new int[cap];
		time = new int[cap];
		type = new byte[cap];
		int p = 0, n = 0;
		while (p + 6 <= data.length) {
			byte ty = data[p];
			int t = ((data[p + 1] & 0xFF) << 24) | ((data[p + 2] & 0xFF) << 16) | ((data[p + 3] & 0xFF) << 8) | (data[p + 4] & 0xFF);
			p += 5;
			int l = 0, shift = 0;
			while (p < data.length) {
				int b = data[p++] & 0xFF;
				l |= (b & 0x7F) << shift;
				shift += 7;
				if ((b & 0x80) == 0) break;
			}
			if (l < 0 || p + l > data.length) break; // cut short (the tab closed while recording)
			if (n == at.length) {
				cap *= 2;
				at = grow(at, cap);
				len = grow(len, cap);
				time = grow(time, cap);
				byte[] nt = new byte[cap];
				System.arraycopy(type, 0, nt, 0, n);
				type = nt;
			}
			at[n] = p;
			len[n] = l;
			time[n] = t;
			type[n] = ty;
			n++;
			p += l;
		}
		count = n;
	}

	private static int[] grow(int[] a, int cap) {
		int[] b = new int[cap];
		System.arraycopy(a, 0, b, 0, a.length);
		return b;
	}

	public int packetCount() {
		return count;
	}

	/** Length of the replay in ms (time of the last record). */
	public int durationMs() {
		return count == 0 ? 0 : time[count - 1];
	}

	/** Time of the first record (the world being joined). */
	public int firstTime() {
		return count == 0 ? 0 : time[0];
	}

	/** Time of the next record not played yet. */
	public int nextTime() {
		return next < count ? time[next] : Integer.MAX_VALUE;
	}

	public boolean finished() {
		return next >= count;
	}

	@Override
	public void connect() {
	}

	@Override
	public EnumEaglerConnectionState getConnectStatus() {
		return EnumEaglerConnectionState.CONNECTED;
	}

	@Override
	public void closeChannel(ITextComponent reason) {
		clientDisconnected = true;
	}

	@Override
	public void setConnectionState(EnumConnectionState state) {
		this.packetState = EnumConnectionState.PLAY;
	}

	@Override
	public void processReceivedPackets() throws IOException {
		if (nethandler == null || ReplayController.manager() != this) return;
		feedUntil(ReplayController.clockMs());
	}

	/** Plays every record up to (and at) {@code t} ms. */
	public void feedUntil(double t) {
		while (next < count && time[next] <= t && ReplayController.manager() == this) {
			int i = next++;
			try {
				play(i);
			} catch (Throwable e) {
				logger.error("Replay: skipped a broken record ({})", e.toString());
			}
		}
	}

	private void play(int i) throws Exception {
		int ty = type[i];
		if (ty == ReplayRecorder.T_SKIN_PRESET || ty == ReplayRecorder.T_SKIN_CUSTOM) {
			skin(i, ty);
			return;
		}
		if (ty != ReplayRecorder.T_PACKET) return;
		ByteBuf bb = Unpooled.buffer(len[i]);
		bb.writeBytes(data, at[i], len[i]);
		PacketBuffer in = new PacketBuffer(bb);
		int id = in.readVarIntFromBuffer();
		Packet pkt = EnumConnectionState.PLAY.getPacket(EnumPacketDirection.CLIENTBOUND, id);
		if (pkt == null) return;
		pkt.readPacketData(in);
		pkt = filter(pkt);
		if (pkt == null) return;
		pkt.processPacket(nethandler);
		if (pkt instanceof SPacketPlayerPosLook) ReplayController.backOff(); // see "you" from behind, not from inside
	}

	/** What to do with a recorded packet: play it, change it, or leave it out (null). */
	private Packet filter(Packet p) {
		if (p instanceof SPacketJoinGame) {
			SPacketJoinGame j = (SPacketJoinGame) p;
			placeCamera = true;
			return new SPacketJoinGame(CAMERA_ID, GameType.SPECTATOR, false, j.getDimension(), j.getDifficulty(), j.getMaxPlayers(),
					j.getWorldType(), false);
		}
		if (p instanceof SPacketRespawn) {
			SPacketRespawn r = (SPacketRespawn) p;
			placeCamera = true;
			return new SPacketRespawn(r.getDimensionID(), r.getDifficulty(), r.getWorldType(), GameType.SPECTATOR);
		}
		if (p instanceof SPacketPlayerPosLook) {
			if (!placeCamera) return null; // only to put the camera where the recording started
			placeCamera = false;
			return p;
		}
		if (p instanceof SPacketChangeGameState && ((SPacketChangeGameState) p).getGameState() == 3) return null; // game mode
		if (p instanceof SPacketUpdateHealth || p instanceof SPacketSetExperience || p instanceof SPacketPlayerAbilities
				|| p instanceof SPacketCamera || p instanceof SPacketHeldItemChange || p instanceof SPacketSetSlot
				|| p instanceof SPacketWindowItems || p instanceof SPacketOpenWindow || p instanceof SPacketCloseWindow
				|| p instanceof SPacketWindowProperty || p instanceof SPacketConfirmTransaction || p instanceof SPacketCooldown
				|| p instanceof SPacketAdvancementInfo || p instanceof SPacketRecipeBook || p instanceof SPacketSelectAdvancementsTab
				|| p instanceof SPacketResourcePackSend || p instanceof SPacketMoveVehicle || p instanceof SPacketCombatEvent
				|| p instanceof SPacketDisconnect || p instanceof SPacketKeepAlive || p instanceof SPacketPlaceGhostRecipe
				|| p instanceof SPacketSignEditorOpen || p instanceof SPacketTabComplete || p instanceof SPacketCustomPayload) {
			return null;
		}
		if (fast && (p instanceof SPacketSoundEffect || p instanceof SPacketCustomSound || p instanceof SPacketParticles
				|| p instanceof SPacketEffect)) {
			return null;
		}
		return p;
	}

	private void skin(int i, int ty) {
		if (!(nethandler instanceof NetHandlerPlayClient)) return;
		ServerSkinCache cache = ((NetHandlerPlayClient) nethandler).getSkinCache();
		int p = at[i];
		EaglercraftUUID u = new EaglercraftUUID(readLong(p), readLong(p + 8));
		cache.getSkin(u); // asks for it (nobody answers in a replay), so the recorded answer is taken
		if (ty == ReplayRecorder.T_SKIN_PRESET) {
			int preset = ((data[p + 16] & 0xFF) << 24) | ((data[p + 17] & 0xFF) << 16) | ((data[p + 18] & 0xFF) << 8) | (data[p + 19] & 0xFF);
			cache.cacheSkinPreset(u, preset);
		} else {
			int m = data[p + 16];
			byte[] px = new byte[len[i] - 17];
			System.arraycopy(data, p + 17, px, 0, px.length);
			cache.cacheSkinCustom(u, px, m < 0 ? null : SkinModel.getModelFromId(m));
		}
	}

	private long readLong(int p) {
		long v = 0;
		for (int k = 0; k < 8; k++) v = (v << 8) | (data[p + k] & 0xFF);
		return v;
	}

	@Override
	public void sendPacket(Packet pkt) {
		// a replay has no server: whatever the game says is dropped
	}

	@Override
	public void setNetHandler(net.minecraft.network.INetHandler nethandler) {
		this.nethandler = nethandler;
	}

	@Override
	public boolean isLocalChannel() {
		return true;
	}

	@Override
	public boolean isChannelOpen() {
		return !clientDisconnected;
	}

	@Override
	public boolean checkDisconnected() {
		return false;
	}
}
