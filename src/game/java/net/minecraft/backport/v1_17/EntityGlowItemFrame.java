package net.minecraft.backport.v1_17;

import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.17 glow item frame: the frame and the item in it are drawn at full brightness. */
public class EntityGlowItemFrame extends EntityItemFrame {

	public EntityGlowItemFrame(World world) {
		super(world);
	}

	public EntityGlowItemFrame(World world, BlockPos pos, EnumFacing facing) {
		super(world, pos, facing);
	}

	protected Item bpFrameItem() {
		return Backport117.GLOW_ITEM_FRAME;
	}
}
