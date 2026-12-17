package borealis.client.module.misc;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.BlockUtil;
import borealis.client.util.GuiUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Empties junk loot (bones, arrows) out of spawner storage menus on servers
 * where right-clicking a spawner opens its loot GUI. With "Open spawners" on
 * it also right-clicks nearby spawners on a timer, so storage never fills.
 */
public class BoneDropper extends Module {

	private final Setting bones = addCheck("Bones", true);
	private final Setting arrows = addCheck("Arrows", true);
	private final Setting autoOpen = addCheck("Open spawners", false);
	private final Setting interval = addSlider("Open every seconds", 30, 5, 300, true);
	private final Setting close = addCheck("Close when empty", true);

	private long lastOpen;
	private int dropped;

	public BoneDropper() {
		super("BoneDropper", "Drops bones/arrows out of spawner storage menus", Category.BAGEL);
	}

	private boolean junk(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		Item i = s.getItem();
		return (bones.getValBoolean() && i == Items.BONE) || (arrows.getValBoolean() && i == Items.ARROW);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		ContainerChest chest = GuiUtil.openChest();
		if (chest != null && GuiUtil.chestTitle().contains("spawner")) {
			for (int slot = 0; slot < GuiUtil.chestSize(); slot++) {
				if (junk(chest.getSlot(slot).getStack())) {
					GuiUtil.click(slot, 1, ClickType.THROW); // drop the whole stack
					dropped++;
					return;
				}
			}
			if (close.getValBoolean()) mc.player.closeScreen();
			return;
		}
		if (autoOpen.getValBoolean() && mc.currentScreen == null
				&& System.currentTimeMillis() - lastOpen > interval.getValDouble() * 1000) {
			BlockPos spawner = nearestSpawner();
			if (spawner != null) {
				lastOpen = System.currentTimeMillis();
				EnumFacing face = BlockUtil.faceToward(spawner);
				Vec3d hit = new Vec3d(spawner.getX() + 0.5 + face.getFrontOffsetX() * 0.5, spawner.getY() + 0.5
						+ face.getFrontOffsetY() * 0.5, spawner.getZ() + 0.5 + face.getFrontOffsetZ() * 0.5);
				float[] rot = PlayerUtil.rotationsTo(hit);
				PlayerUtil.sendRotation(rot[0], rot[1]);
				mc.playerController.processRightClickBlock(mc.player, mc.world, spawner, face, hit, EnumHand.MAIN_HAND);
			}
		}
	}

	private BlockPos nearestSpawner() {
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (TileEntity te : mc.world.loadedTileEntityList) {
			if (!(te instanceof TileEntityMobSpawner) || !BlockUtil.inReach(te.getPos())) continue;
			double d = BlockUtil.distSqToCenter(te.getPos());
			if (d < bestD) {
				bestD = d;
				best = te.getPos();
			}
		}
		return best;
	}

	@Override
	public String getInfo() {
		return dropped + " dropped";
	}
}
