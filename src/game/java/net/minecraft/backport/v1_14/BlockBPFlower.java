package net.minecraft.backport.v1_14;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.14 flowers: cornflower, lily of the valley, and the wither rose (withers whoever touches it). */
public class BlockBPFlower extends BlockBush {

	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 0.625D, 0.6875D);
	private final boolean wither;

	public BlockBPFlower(boolean wither) {
		super();
		this.wither = wither;
		this.setSoundType(SoundType.PLANT);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	protected boolean canSustainBush(IBlockState state) {
		Block b = state.getBlock();
		return super.canSustainBush(state) || (wither && (b == Blocks.NETHERRACK || b == Blocks.SOUL_SAND));
	}

	public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
		if (wither && !world.isRemote && entity instanceof EntityLivingBase && !(entity instanceof net.minecraft.entity.boss.EntityWither)) {
			((EntityLivingBase) entity).addPotionEffect(new PotionEffect(MobEffects.WITHER, 40));
		}
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		net.minecraft.util.math.Vec3d v = state.func_191059_e(source, pos);
		return SHAPE.offset(v.xCoord, v.yCoord, v.zCoord);
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}
}
