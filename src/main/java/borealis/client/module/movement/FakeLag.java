package borealis.client.module.movement;

import java.util.ArrayList;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Holds back your movement updates and sends them in bursts, so to other
 * players you seem to lag and jump around. Pulse sends every few hundred
 * ms; Blink holds everything until you turn it off. Hitting or using
 * anything sends what was held first, so nothing gets out of order.
 */
public class FakeLag extends Module {

	private final Setting mode = addMode("Mode", "Pulse", "Pulse", "Blink");
	private final Setting ms = addSlider("Lag ms", 300, 50, 1000, true);
	private final Setting nearEnemy = addCheck("Only with an enemy near", false);
	private final Setting range = addSlider("Enemy range", 8, 3, 20, true);
	private final Setting show = addCheck("Show where others see you", true);

	private final ArrayList<Packet<?>> held = new ArrayList<Packet<?>>();
	private long since;
	private double sx, sy, sz;
	private boolean hasServerPos;

	public FakeLag() {
		super("FakeLag", "Makes you look laggy to other players", Category.MOVEMENT);
	}

	private boolean active() {
		if (mc.player == null || mc.isSingleplayer()) return false;
		return !nearEnemy.getValBoolean() || CombatUtil.target(range.getValDouble(), 360, true, true) != null;
	}

	@Override
	public boolean onSendPacket(Packet<?> packet) {
		if (packet instanceof CPacketPlayer && active()) {
			if (held.isEmpty()) since = System.currentTimeMillis();
			held.add(packet);
			return true;
		}
		flush(); // anything else: send what we held first
		return false;
	}

	private void flush() {
		if (held.isEmpty()) return;
		ArrayList<Packet<?>> out = new ArrayList<Packet<?>>(held);
		held.clear();
		for (Packet<?> p : out) {
			if (p instanceof CPacketPlayer) {
				CPacketPlayer c = (CPacketPlayer) p;
				sx = c.getX(sx);
				sy = c.getY(sy);
				sz = c.getZ(sz);
				hasServerPos = true;
			}
			Borealis.sendDirect(p);
		}
	}

	@Override
	public void onEnable() {
		hasServerPos = false;
		if (mc.player != null) {
			sx = mc.player.posX;
			sy = mc.player.posY;
			sz = mc.player.posZ;
			hasServerPos = true;
		}
	}

	@Override
	public void onUpdate() {
		if (held.isEmpty()) return;
		if (!active() || (mode.getValString().equals("Pulse") && System.currentTimeMillis() - since >= ms.getValDouble())) flush();
		if (held.size() > 400) flush(); // never hold too much
	}

	@Override
	public void onRender3D(float pt) {
		if (!show.getValBoolean() || !hasServerPos || held.isEmpty()) return;
		RenderUtil.begin3D(1.5F, pt);
		RenderUtil.box(new AxisAlignedBB(sx - 0.3, sy, sz - 0.3, sx + 0.3, sy + 1.8, sz + 0.3), 0x80FF5555, true);
		RenderUtil.end3D();
	}

	@Override
	public void onDisable() {
		flush();
	}

	@Override
	public void onWorldChange() {
		held.clear();
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}
}
