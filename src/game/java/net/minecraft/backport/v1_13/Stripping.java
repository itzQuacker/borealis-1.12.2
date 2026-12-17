package net.minecraft.backport.v1_13;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.13: right-click a log or wood with an axe to strip its bark. Called from ItemAxe.onItemUse. */
public final class Stripping {

	private Stripping() {
	}

	public static EnumActionResult onAxeUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing) {
		ItemStack axe = player.getHeldItem(hand);
		if (!player.canPlayerEdit(pos.offset(facing), facing, axe)) return EnumActionResult.PASS;
		IBlockState state = world.getBlockState(pos);
		IBlockState stripped = strippedFor(state);
		if (stripped == null) { // Backport (1.17): an axe also scrapes wax and rust off copper
			if (net.minecraft.backport.v1_17.Copper.scrape(world, pos, player)) {
				if (!world.isRemote) axe.damageItem(1, player);
				return EnumActionResult.SUCCESS;
			}
			return EnumActionResult.PASS;
		}
		world.playSound(player, pos, SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, SoundCategory.BLOCKS, 0.4F, 1.6F);
		if (!world.isRemote) {
			world.setBlockState(pos, stripped, 11);
			axe.damageItem(1, player);
		}
		return EnumActionResult.SUCCESS;
	}

	/** Other strippable pillars (nether stems and hyphae, newer woods): block -> stripped block. */
	public static final java.util.Map<Block, Block> EXTRA = new java.util.HashMap<Block, Block>();

	/** What a block turns into when stripped, keeping its axis; null if it can't be stripped. */
	public static IBlockState strippedFor(IBlockState state) {
		Block b = state.getBlock();
		int variant;
		if (b == Blocks.LOG) {
			variant = ((BlockPlanks.EnumType) state.getValue(BlockOldLog.VARIANT)).getMetadata();
		} else if (b == Blocks.LOG2) {
			variant = ((BlockPlanks.EnumType) state.getValue(BlockNewLog.VARIANT)).getMetadata();
		} else if (b instanceof BlockBPWood && Backport113.WOOD != null) {
			int i = indexOf(Backport113.WOOD, b);
			if (i < 0) return null;
			return withAxis(Backport113.STRIPPED_WOOD[i], axisOf(state));
		} else if (EXTRA.containsKey(b)) {
			return withAxis(EXTRA.get(b), axisOf(state));
		} else {
			return null;
		}
		BlockLog.EnumAxis ax = (BlockLog.EnumAxis) state.getValue(BlockLog.LOG_AXIS);
		// 1.12 logs with bark on every side (axis NONE) become stripped wood
		Block target = ax == BlockLog.EnumAxis.NONE ? Backport113.STRIPPED_WOOD[variant] : Backport113.STRIPPED_LOGS[variant];
		EnumFacing.Axis axis = ax == BlockLog.EnumAxis.X ? EnumFacing.Axis.X : ax == BlockLog.EnumAxis.Z ? EnumFacing.Axis.Z : EnumFacing.Axis.Y;
		return withAxis(target, axis);
	}

	private static EnumFacing.Axis axisOf(IBlockState state) {
		return (EnumFacing.Axis) state.getValue(BlockRotatedPillar.AXIS);
	}

	private static IBlockState withAxis(Block b, EnumFacing.Axis axis) {
		return b.getDefaultState().withProperty(BlockRotatedPillar.AXIS, axis);
	}

	private static int indexOf(Block[] arr, Block b) {
		for (int i = 0; i < arr.length; i++) if (arr[i] == b) return i;
		return -1;
	}
}
