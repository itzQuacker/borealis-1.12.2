package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.BlockUtil;
import borealis.client.util.CombatUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;

/**
 * Drops a cobweb on an enemy's feet (on a key, or by itself when they come close). Aims where a
 * moving player is about to be, and refills the hotbar from your inventory when you run out.
 */
public class CobwebPlacer extends Module {

	private final Setting mode = addMode("Trigger", "Hotkey", "Hotkey", "Auto");
	private final Setting key = addBind("Hotkey", net.lax1dude.eaglercraft.KeyboardConstants.KEY_G);
	private final Setting range = addSlider("Range", 4, 2, 5, false);
	private final Setting delay = addSlider("Delay ticks", 10, 0, 40, true);
	private final Setting rotate = addCheck("Look at the spot", true);
	private final Setting back = addCheck("Switch back", true);
	private final Setting predict = addCheck("Aim where they're going", true);
	private final Setting refill = addCheck("Refill from inventory", true);

	private int wait;
	private boolean wasDown;

	public CobwebPlacer() {
		super("CobwebPlacer", "Places cobwebs on your enemy's feet", Category.COMBAT);
	}

	/** Moves a stack of cobwebs from the inventory into an empty hotbar slot. */
	private void refillWeb() {
		int free = -1;
		for (int i = 0; i < 9 && free < 0; i++) if (InvUtil.isEmpty(mc.player.inventory.getStackInSlot(i))) free = i;
		if (free < 0) return;
		for (int i = 9; i < 36; i++) {
			if (mc.player.inventory.getStackInSlot(i).getItem() == Item.getItemFromBlock(Blocks.WEB)) {
				InvUtil.swapSlots(i, 36 + free);
				wait = 3;
				return;
			}
		}
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (wait > 0) wait--;
		boolean down = Setting.isDown(key.getKey());
		boolean go = mode.getValString().equals("Auto") ? wait == 0 : down && !wasDown;
		wasDown = down;
		if (!go) return;
		int slot = InvUtil.findHotbar(Item.getItemFromBlock(Blocks.WEB));
		if (slot < 0) {
			if (refill.getValBoolean()) refillWeb();
			return;
		}
		EntityLivingBase t = CombatUtil.target(range.getValDouble(), 360, true, false);
		if (t == null) return;
		BlockPos feet = new BlockPos(t.posX, t.posY + 0.2, t.posZ);
		if (mc.world.getBlockState(feet).getBlock() == Blocks.WEB) return;
		if (predict.getValBoolean()) {
			// where they'll be in about two ticks (their last move, carried on)
			double vx = t.posX - t.prevPosX, vz = t.posZ - t.prevPosZ;
			BlockPos ahead = new BlockPos(t.posX + vx * 2, t.posY + 0.2, t.posZ + vz * 2);
			if (!ahead.equals(feet) && mc.world.getBlockState(ahead).getMaterial().isReplaceable()
					&& mc.world.getBlockState(ahead.down()).getMaterial().blocksMovement()) {
				feet = ahead;
			}
		}
		int old = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = slot;
		boolean placed = BlockUtil.place(feet, rotate.getValBoolean());
		if (back.getValBoolean()) mc.player.inventory.currentItem = old;
		if (placed) wait = (int) delay.getValDouble();
	}
}
