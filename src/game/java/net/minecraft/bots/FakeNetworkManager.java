package net.minecraft.bots;

import net.lax1dude.eaglercraft.internal.EnumEaglerConnectionState;
import net.lax1dude.eaglercraft.sp.server.socket.IntegratedServerPlayerNetworkManager;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.util.text.ITextComponent;

/** A connection that goes nowhere, for bot players: packets to the bot are dropped. */
public class FakeNetworkManager extends IntegratedServerPlayerNetworkManager {

	EntityPlayerMPFake bot;

	public FakeNetworkManager(String name) {
		super("bot:" + name);
	}

	public void connect() {
	}

	public EnumEaglerConnectionState getConnectStatus() {
		return EnumEaglerConnectionState.CONNECTED;
	}

	public void closeChannel(ITextComponent reason) {
		if (bot != null) bot.logout();
	}

	public void setConnectionState(EnumConnectionState state) {
	}

	public void addRecievedPacket(byte[] next) {
	}

	public void processReceivedPackets() {
	}

	public void sendPacket(Packet pkt) {
	}

	public void setNetHandler(INetHandler nethandler) {
	}

	public boolean isLocalChannel() {
		return true;
	}

	public boolean isChannelOpen() {
		return true;
	}

	public void tick() {
	}
}
