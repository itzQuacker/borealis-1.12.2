package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Right-click the ground with an end crystal and it puts obsidian down
 * first if there isn't any, then the crystal goes on top as normal.
 */
public class ObbyCrystal extends Module {

	private final Setting delay = addSlider("Delay ticks", 2, 0, 10, true);

	private int wait;

	public ObbyCrystal() {
		super("ObbyCrystal", "Places obsidian first when you crystal a normal block", Category.COMBAT);
	}

	private static boolean crystalBase(Block b) {
		return b == Blocks.OBSIDIAN || b == Blocks.BEDROCK;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		if (wait > 0) {
			wait--;
			return;
		}
		if (!mc.gameSettings.keyBindUseItem.isKeyDown() || mc.player.getHeldItemMainhand().getItem() != Items.END_CRYSTAL) return;
		RayTraceResult r = mc.objectMouseOver;
		if (r == null || r.typeOfHit != RayTraceResult.Type.BLOCK) return;
		BlockPos hit = r.getBlockPos();
		if (crystalBase(mc.world.getBlockState(hit).getBlock())) return;
		BlockPos spot = hit.offset(r.sideHit);
		if (!mc.world.getBlockState(spot).getMaterial().isReplaceable() || !mc.world.isAirBlock(spot.up())) return;
		if (mc.player.getEntityBoundingBox().intersectsWith(new net.minecraft.util.math.AxisAlignedBB(spot))) return;
		if (!mc.world.getEntitiesWithinAABBExcludingEntity(null, new net.minecraft.util.math.AxisAlignedBB(spot)).isEmpty()) return;
		int obby = InvUtil.findHotbar(Item.getItemFromBlock(Blocks.OBSIDIAN));
		if (obby < 0) return;
		int crystal = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = obby;
		mc.playerController.processRightClickBlock(mc.player, mc.world, hit, r.sideHit, r.hitVec, EnumHand.MAIN_HAND);
		mc.player.swingArm(EnumHand.MAIN_HAND);
		mc.player.inventory.currentItem = crystal;
		// and the crystal on top
		Vec3d top = new Vec3d(spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5);
		mc.playerController.processRightClickBlock(mc.player, mc.world, spot, EnumFacing.UP, top, EnumHand.MAIN_HAND);
		wait = (int) delay.getValDouble();
	}
}
