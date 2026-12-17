package net.minecraft.backport.core;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockWall;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A 1.16-style wall: up + north/east/south/west = none|low|tall, so modern wall
 * blockstates work unchanged. Connects to vanilla walls and they connect to it.
 */
public class BlockBPWall extends Block {

	public enum Side implements IStringSerializable {
		NONE, LOW, TALL;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	public static final PropertyBool UP = PropertyBool.create("up");
	public static final PropertyEnum<Side> NORTH = PropertyEnum.<Side>create("north", Side.class);
	public static final PropertyEnum<Side> EAST = PropertyEnum.<Side>create("east", Side.class);
	public static final PropertyEnum<Side> SOUTH = PropertyEnum.<Side>create("south", Side.class);
	public static final PropertyEnum<Side> WEST = PropertyEnum.<Side>create("west", Side.class);

	public BlockBPWall(Block base) {
		super(base.getDefaultState().getMaterial(), base.getDefaultState().getMapColor(null, null));
		this.setHardness(base.getDefaultState().getBlockHardness(null, null));
		this.setResistance(base.getExplosionResistance(null) * 5.0F / 3.0F);
		this.setSoundType(base.getSoundType());
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(UP, Boolean.TRUE).withProperty(NORTH, Side.NONE).withProperty(EAST, Side.NONE)
				.withProperty(SOUTH, Side.NONE).withProperty(WEST, Side.NONE));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { UP, NORTH, EAST, SOUTH, WEST });
	}

	public int getMetaFromState(IBlockState s) {
		return 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState();
	}

	private boolean connects(IBlockAccess world, BlockPos pos, EnumFacing towards) {
		BlockPos p = pos.offset(towards);
		IBlockState s = world.getBlockState(p);
		Block b = s.getBlock();
		if (b instanceof BlockBPWall || b instanceof BlockWall) return true;
		BlockFaceShape shape = s.func_193401_d(world, p, towards.getOpposite());
		if (shape == BlockFaceShape.MIDDLE_POLE_THICK || (shape == BlockFaceShape.MIDDLE_POLE && b instanceof BlockFenceGate)) return true;
		return shape == BlockFaceShape.SOLID && !(b instanceof net.minecraft.block.BlockShulkerBox) && b != net.minecraft.init.Blocks.BARRIER
				&& !(b instanceof net.minecraft.block.BlockPumpkin) && b != net.minecraft.init.Blocks.MELON_BLOCK;
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
		boolean n = this.connects(world, pos, EnumFacing.NORTH), e = this.connects(world, pos, EnumFacing.EAST);
		boolean s = this.connects(world, pos, EnumFacing.SOUTH), w = this.connects(world, pos, EnumFacing.WEST);
		IBlockState above = world.getBlockState(pos.up());
		boolean tall = above.func_193401_d(world, pos.up(), EnumFacing.DOWN) != BlockFaceShape.UNDEFINED || above.getBlock() instanceof BlockBPWall;
		boolean straight = (n && s && !e && !w) || (e && w && !n && !s);
		boolean up = !straight || above.getBlock() instanceof BlockBPWall && ((Boolean) this.getActualUp(world, pos.up())).booleanValue();
		Side c = tall ? Side.TALL : Side.LOW;
		return state.withProperty(UP, Boolean.valueOf(up)).withProperty(NORTH, n ? c : Side.NONE).withProperty(EAST, e ? c : Side.NONE)
				.withProperty(SOUTH, s ? c : Side.NONE).withProperty(WEST, w ? c : Side.NONE);
	}

	private Boolean getActualUp(IBlockAccess world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);
		if (!(s.getBlock() instanceof BlockBPWall)) return Boolean.FALSE;
		boolean n = this.connects(world, pos, EnumFacing.NORTH), e = this.connects(world, pos, EnumFacing.EAST);
		boolean so = this.connects(world, pos, EnumFacing.SOUTH), w = this.connects(world, pos, EnumFacing.WEST);
		return Boolean.valueOf(!((n && so && !e && !w) || (e && w && !n && !so)));
	}

	private static AxisAlignedBB box(IBlockState s, double height) {
		double minX = 0.25D, maxX = 0.75D, minZ = 0.25D, maxZ = 0.75D;
		if (s.getValue(NORTH) != Side.NONE) minZ = 0.0D;
		if (s.getValue(SOUTH) != Side.NONE) maxZ = 1.0D;
		if (s.getValue(WEST) != Side.NONE) minX = 0.0D;
		if (s.getValue(EAST) != Side.NONE) maxX = 1.0D;
		return new AxisAlignedBB(minX, 0.0D, minZ, maxX, height, maxZ);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return box(this.getActualState(state, world, pos), 1.0D);
	}

	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return box(this.getActualState(state, world, pos), 1.5D);
	}

	public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> list, Entity entity,
			boolean actual) {
		addCollisionBoxToList(pos, entityBox, list, box(this.getActualState(state, world, pos), 1.5D));
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isPassable(IBlockAccess world, BlockPos pos) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return face != EnumFacing.UP && face != EnumFacing.DOWN ? BlockFaceShape.MIDDLE_POLE_THICK : BlockFaceShape.CENTER_BIG;
	}

	public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
		return side == EnumFacing.DOWN ? super.shouldSideBeRendered(state, world, pos, side) : true;
	}
}
