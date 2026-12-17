package borealis.client.util;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Mining and placing helpers shared by the automation modules. */
public final class BlockUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();
	public static final double REACH = 4.5D;

	private static BlockPos breaking;

	private BlockUtil() {
	}

	public static Vec3d eyes() {
		return new Vec3d(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ);
	}

	public static double distSqToCenter(BlockPos p) {
		Vec3d e = eyes();
		double dx = p.getX() + 0.5 - e.xCoord, dy = p.getY() + 0.5 - e.yCoord, dz = p.getZ() + 0.5 - e.zCoord;
		return dx * dx + dy * dy + dz * dz;
	}

	public static boolean inReach(BlockPos p) {
		return distSqToCenter(p) <= REACH * REACH;
	}

	public static boolean isAir(BlockPos p) {
		return mc.world.isAirBlock(p);
	}

	public static boolean isReplaceable(BlockPos p) {
		return mc.world.getBlockState(p).getMaterial().isReplaceable();
	}

	/** Bedrock, barriers and the like. */
	public static boolean isUnbreakable(BlockPos p) {
		IBlockState s = mc.world.getBlockState(p);
		return s.getBlock().getBlockHardness(s, mc.world, p) < 0;
	}

	/** Switches to the hotbar tool that mines this block fastest. */
	public static void selectBestTool(BlockPos p) {
		IBlockState s = mc.world.getBlockState(p);
		int best = mc.player.inventory.currentItem;
		float bestSpeed = 1.0F;
		for (int i = 0; i < 9; i++) {
			ItemStack st = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(st)) continue;
			float speed = st.getStrVsBlock(s);
			if (speed > bestSpeed) {
				bestSpeed = speed;
				best = i;
			}
		}
		mc.player.inventory.currentItem = best;
	}

	/** How good a stack is at breaking this block (higher is better, 0 = don't use it). */
	public static float toolScore(ItemStack st, IBlockState s) {
		if (InvUtil.isEmpty(st)) return 1.0F;
		if (st.isItemStackDamageable() && st.getMaxDamage() - st.getItemDamage() <= 5) return 0; // about to break
		float speed = st.getStrVsBlock(s);
		if (speed > 1.0F) {
			int eff = net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.EFFICIENCY, st);
			if (eff > 0) speed += eff * eff + 1;
		}
		// a tool that actually drops the block beats one that only breaks it
		if (!s.getMaterial().isToolNotRequired() && st.canHarvestBlock(s)) speed += 1000;
		return speed;
	}

	/**
	 * Holds the best tool in your whole inventory for this block. If it's not
	 * in the hotbar it's swapped into an empty hotbar slot (or the one you hold).
	 */
	public static void equipBestTool(BlockPos p) {
		IBlockState s = mc.world.getBlockState(p);
		int cur = mc.player.inventory.currentItem;
		int best = cur;
		float bestScore = toolScore(mc.player.inventory.getStackInSlot(cur), s);
		for (int i = 0; i < 36; i++) {
			float sc = toolScore(mc.player.inventory.getStackInSlot(i), s);
			if (sc > bestScore + 0.01F) {
				bestScore = sc;
				best = i;
			}
		}
		if (best < 9) {
			mc.player.inventory.currentItem = best;
			return;
		}
		int target = -1;
		for (int i = 0; i < 9; i++) {
			if (InvUtil.isEmpty(mc.player.inventory.getStackInSlot(i))) {
				target = i;
				break;
			}
		}
		if (target < 0) target = cur;
		mc.playerController.windowClick(mc.player.inventoryContainer.windowId, best, target,
				net.minecraft.inventory.ClickType.SWAP, mc.player);
		mc.player.inventory.currentItem = target;
	}

	/** Call every tick while mining {@code p}; returns true once it is gone. */
	public static boolean mine(BlockPos p) {
		if (isAir(p) || mc.world.getBlockState(p).getMaterial().isLiquid()) {
			breaking = null;
			return true;
		}
		selectBestTool(p);
		float[] rot = PlayerUtil.rotationsTo(new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
		PlayerUtil.sendRotation(rot[0], rot[1]);
		EnumFacing face = faceToward(p);
		if (!p.equals(breaking)) {
			mc.playerController.clickBlock(p, face);
			breaking = p;
		} else {
			mc.playerController.onPlayerDamageBlock(p, face);
		}
		mc.player.swingArm(EnumHand.MAIN_HAND);
		return false;
	}

	public static void stopMining() {
		if (breaking != null) {
			mc.playerController.resetBlockRemoving();
			breaking = null;
		}
	}

	/** The side of the block that faces the player. */
	public static EnumFacing faceToward(BlockPos p) {
		Vec3d e = eyes();
		double dx = e.xCoord - (p.getX() + 0.5), dy = e.yCoord - (p.getY() + 0.5), dz = e.zCoord - (p.getZ() + 0.5);
		double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
		if (ay >= ax && ay >= az) return dy > 0 ? EnumFacing.UP : EnumFacing.DOWN;
		if (ax >= az) return dx > 0 ? EnumFacing.EAST : EnumFacing.WEST;
		return dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH;
	}

	/** Blocks that open a GUI or toggle when right-clicked; never place against them. */
	public static boolean isInteractive(Block b) {
		return b instanceof BlockContainer || b instanceof BlockWorkbench || b instanceof BlockDoor
				|| b instanceof BlockTrapDoor || b instanceof BlockFenceGate;
	}

	/**
	 * Places the held block into {@code target} by clicking a solid neighbour.
	 * @return true if a placement was attempted
	 */
	public static boolean place(BlockPos target, boolean rotate) {
		if (!isReplaceable(target)) return false;
		// never place inside ourselves
		if (mc.player.getEntityBoundingBox().intersectsWith(new net.minecraft.util.math.AxisAlignedBB(target))) return false;
		for (EnumFacing face : EnumFacing._VALUES) {
			BlockPos neighbor = target.offset(face);
			IBlockState ns = mc.world.getBlockState(neighbor);
			if (ns.getMaterial().isReplaceable() || isInteractive(ns.getBlock())) continue;
			EnumFacing side = face.getOpposite();
			Vec3d hit = new Vec3d(neighbor.getX() + 0.5 + side.getFrontOffsetX() * 0.5,
					neighbor.getY() + 0.5 + side.getFrontOffsetY() * 0.5, neighbor.getZ() + 0.5 + side.getFrontOffsetZ() * 0.5);
			if (eyes().squareDistanceTo(hit) > REACH * REACH) continue;
			if (rotate) {
				float[] rot = PlayerUtil.rotationsTo(hit);
				PlayerUtil.sendRotation(rot[0], rot[1]);
			}
			mc.playerController.processRightClickBlock(mc.player, mc.world, neighbor, side, hit, EnumHand.MAIN_HAND);
			mc.player.swingArm(EnumHand.MAIN_HAND);
			return true;
		}
		return false;
	}
}
