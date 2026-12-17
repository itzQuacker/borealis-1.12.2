package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.BlockUtil;
import borealis.client.util.CombatUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;

/**
 * Auto cobweb: webs the nearest enemy by itself, no key. Silent aim turns you toward the spot on the
 * server's side only (your camera doesn't move), and the swap to the cobweb and back happens in the
 * same tick, so your hand never visibly changes. Aims where a moving player is about to be, skips
 * someone already in a web, and refills cobwebs from your inventory.
 */
public class AutoCobweb extends Module {

	private final Setting range = addSlider("Range", 4.0, 2.0, 4.5, false);
	private final Setting delay = addSlider("Delay ticks", 8, 0, 40, true);
	private final Setting silentAim = addCheck("Silent aim (camera stays still)", true);
	private final Setting predict = addCheck("Aim where they're going", true);
	private final Setting players = addCheck("Players only", true);
	private final Setting onlyGround = addCheck("Only when they're on the ground", false);
	private final Setting refill = addCheck("Refill from inventory", true);

	private int wait;

	public AutoCobweb() {
		super("AutoCobweb", "Webs the nearest enemy by itself, with silent aim", Category.COMBAT);
	}

	private static Item web() {
		return Item.getItemFromBlock(Blocks.WEB);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (wait > 0) {
			wait--;
			return;
		}
		int slot = InvUtil.findHotbar(web());
		if (slot < 0) {
			if (refill.getValBoolean()) refillWeb();
			return;
		}
		Entity t = target();
		if (t == null) return;
		BlockPos spot = spotFor(t);
		if (spot == null) return;
		int old = mc.player.inventory.currentItem;
		float yaw = mc.player.rotationYaw, pitch = mc.player.rotationPitch;
		mc.player.inventory.currentItem = slot;
		boolean placed;
		if (silentAim.getValBoolean()) {
			placed = BlockUtil.place(spot, true); // sends the turn to the server only
			PlayerUtil.sendRotation(yaw, pitch); // and straight back to where you're really looking
		} else {
			float[] rot = PlayerUtil.rotationsTo(new net.minecraft.util.math.Vec3d(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5));
			mc.player.rotationYaw = rot[0];
			mc.player.rotationPitch = rot[1];
			placed = BlockUtil.place(spot, true);
		}
		mc.player.inventory.currentItem = old; // switched back in the same tick
		if (placed) wait = (int) delay.getValDouble();
	}

	/** The nearest enemy in range that isn't webbed already. */
	private Entity target() {
		Entity best = null;
		double bd = Double.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!CombatUtil.validTarget(e, players.getValBoolean(), false)) continue;
			if (players.getValBoolean() && !(e instanceof EntityPlayer)) continue;
			double d = mc.player.getDistanceToEntity(e);
			if (d > range.getValDouble() || !mc.player.canEntityBeSeen(e)) continue;
			if (onlyGround.getValBoolean() && !e.onGround) continue;
			if (mc.world.getBlockState(new BlockPos(e.posX, e.posY + 0.2, e.posZ)).getBlock() == Blocks.WEB) continue;
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** Their feet, or where they'll be in a couple of ticks if they're moving. */
	private BlockPos spotFor(Entity t) {
		BlockPos feet = new BlockPos(t.posX, t.posY + 0.2, t.posZ);
		if (predict.getValBoolean()) {
			double vx = t.posX - t.prevPosX, vz = t.posZ - t.prevPosZ;
			BlockPos ahead = new BlockPos(t.posX + vx * 2, t.posY + 0.2, t.posZ + vz * 2);
			if (!ahead.equals(feet) && mc.world.getBlockState(ahead).getMaterial().isReplaceable()
					&& mc.world.getBlockState(ahead.down()).getMaterial().blocksMovement()) return ahead;
		}
		return mc.world.getBlockState(feet).getMaterial().isReplaceable() ? feet : null;
	}

	/** Moves a stack of cobwebs from the inventory into an empty hotbar slot. */
	private void refillWeb() {
		int free = -1;
		for (int i = 0; i < 9 && free < 0; i++) if (InvUtil.isEmpty(mc.player.inventory.getStackInSlot(i))) free = i;
		if (free < 0) return;
		for (int i = 9; i < 36; i++) {
			if (mc.player.inventory.getStackInSlot(i).getItem() == web()) {
				InvUtil.swapSlots(i, 36 + free);
				wait = 3;
				return;
			}
		}
	}

	@Override
	public String getInfo() {
		return silentAim.getValBoolean() ? "Silent" : null;
	}
}
