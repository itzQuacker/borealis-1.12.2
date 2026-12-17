package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.ModernItems;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;

/**
 * Pearl hang: press the module's key and it throws an ender pearl up, then a wind charge at your
 * feet so the burst launches you up after it. Straight up throws the pearl straight up and the
 * charge straight down; Diagonal ({@link DiagonalPearlHang}) throws the pearl up at an angle the way
 * you're looking and the charge just behind you, so the burst sends you up and forwards.
 *
 * Both are one-shot: the key does it once and the module turns itself back off. The pearl and
 * the wind charge are thrown from your hotbar (or offhand) and you're switched straight back;
 * with Silent aim the throws are aimed server-side only, so your camera doesn't move.
 */
public class PearlHang extends Module {

	private final boolean diagonal;
	private final Setting angle;
	private final Setting delay = addSlider("Wind charge delay (ticks)", 1, 0, 10, true);
	private final Setting waitGround = addCheck("Wind charge: wait until on the ground", true);
	private final Setting chargeAngle;
	private final Setting silent = addCheck("Silent aim (camera stays still)", true);
	private final Setting say = addCheck("Say what's missing in chat", true);

	/** -1 idle; else ticks until the wind charge. */
	private int wait = -1;
	private int groundWait;
	private float pearlYaw;

	public PearlHang() {
		this("PearlHang", "Throws a pearl straight up, then a wind charge at your feet to launch up after it (press its key)", false);
	}

	protected PearlHang(String name, String desc, boolean diagonal) {
		super(name, desc, Category.MOVEMENT);
		this.diagonal = diagonal;
		angle = diagonal ? addSlider("Pearl angle up (degrees)", 45, 15, 80, true) : null;
		chargeAngle = diagonal ? addSlider("Wind charge angle down (degrees)", 70, 45, 90, true) : null;
	}

	@Override
	public void onEnable() {
		resetToggleSilently(); // one-shot: the key does it once
		if (!PlayerUtil.inGame() || wait >= 0) return;
		start();
	}

	private void start() {
		Use pearl = find(true), charge = find(false);
		if (pearl == null) {
			missing("an ender pearl");
			return;
		}
		if (charge == null) {
			missing("a wind charge");
			return;
		}
		if (mc.player.getCooldownTracker().hasCooldown(Items.ENDER_PEARL)) return;
		pearlYaw = mc.player.rotationYaw;
		float pitch = diagonal ? -(float) angle.getValDouble() : -90F;
		throwWith(pearl, pearlYaw, pitch);
		wait = (int) delay.getValDouble();
		groundWait = 10;
		if (wait == 0) tick();
	}

	@Override
	public void onTickAlways() {
		if (wait < 0) return;
		if (!PlayerUtil.inGame()) {
			wait = -1;
			return;
		}
		if (wait > 0) {
			wait--;
			return;
		}
		tick();
	}

	private void tick() {
		// the burst has to go off right by you, so wait (a little) to be on the ground
		if (waitGround.getValBoolean() && !mc.player.onGround && groundWait-- > 0) return;
		wait = -1;
		Use charge = find(false);
		if (charge == null) return;
		if (charge.stack.getItem() != null && mc.player.getCooldownTracker().hasCooldown(charge.stack.getItem())) return;
		if (diagonal) throwWith(charge, pearlYaw + 180F, (float) chargeAngle.getValDouble()); // just behind you
		else throwWith(charge, mc.player.rotationYaw, 90F); // straight down
	}

	/** Throws from that hand / hotbar slot facing (yaw, pitch), then switches back. */
	private void throwWith(Use u, float yaw, float pitch) {
		float oldYaw = mc.player.rotationYaw, oldPitch = mc.player.rotationPitch;
		// the server throws it the way it last heard we're facing
		PlayerUtil.sendRotation(yaw, pitch);
		mc.player.rotationYaw = yaw;
		mc.player.rotationPitch = pitch; // the client-side use reads these too
		if (u.offhand) {
			mc.playerController.processRightClick(mc.player, mc.world, EnumHand.OFF_HAND);
		} else {
			int old = mc.player.inventory.currentItem;
			mc.player.inventory.currentItem = u.slot;
			mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
			mc.player.inventory.currentItem = old;
		}
		if (silent.getValBoolean()) {
			mc.player.rotationYaw = oldYaw;
			mc.player.rotationPitch = oldPitch;
			PlayerUtil.sendRotation(oldYaw, oldPitch);
		}
	}

	private static final class Use {
		boolean offhand;
		int slot;
		ItemStack stack;
	}

	private Use find(boolean pearl) {
		Use u = new Use();
		ItemStack off = mc.player.getHeldItemOffhand();
		if (is(off, pearl)) {
			u.offhand = true;
			u.stack = off;
			return u;
		}
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (is(s, pearl)) {
				u.slot = i;
				u.stack = s;
				return u;
			}
		}
		return null;
	}

	private static boolean is(ItemStack s, boolean pearl) {
		if (s == null || s.func_190926_b()) return false;
		if (pearl) return s.getItem() == Items.ENDER_PEARL;
		if (s.getItem() == net.minecraft.backport.v1_21.Backport121.WIND_CHARGE) return true; // singleplayer / LAN
		return "wind_charge".equals(ModernItems.idOf(s)); // a server's stand-in
	}

	private void missing(String what) {
		if (say.getValBoolean()) PlayerUtil.chat("§b" + getName() + "§7: no " + what + " in your hotbar or offhand");
	}
}
