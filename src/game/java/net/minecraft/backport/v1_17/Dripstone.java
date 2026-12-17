package net.minecraft.backport.v1_17;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.17 pointed dripstone: stalactites (pointing down) and stalagmites (pointing up)
 * that shape themselves (tip, frustum, middle, base) as they stack. Stalactites fall
 * when their support goes; landing on a stalagmite tip hurts twice as much.
 */
public class Dripstone extends Block {

	public enum Thickness implements IStringSerializable {
		TIP_MERGE, TIP, FRUSTUM, MIDDLE, BASE;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	public enum Dir implements IStringSerializable {
		UP, DOWN;

		public String getName() {
			return this.name().toLowerCase();
		}

		EnumFacing facing() {
			return this == UP ? EnumFacing.UP : EnumFacing.DOWN;
		}
	}

	public static final PropertyEnum<Thickness> THICKNESS = PropertyEnum.<Thickness>create("thickness", Thickness.class);
	public static final PropertyEnum<Dir> VERTICAL = PropertyEnum.<Dir>create("vertical_direction", Dir.class);

	public Dripstone() {
		super(Material.ROCK, MapColor.BROWN);
		this.setHardness(1.5F);
		this.setResistance(3.0F);
		this.setSoundType(SoundType.STONE);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(THICKNESS, Thickness.TIP).withProperty(VERTICAL, Dir.UP));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { THICKNESS, VERTICAL });
	}

	public int getMetaFromState(IBlockState s) {
		return ((Thickness) s.getValue(THICKNESS)).ordinal() + (s.getValue(VERTICAL) == Dir.DOWN ? 5 : 0);
	}

	public IBlockState getStateFromMeta(int m) {
		m = Math.min(9, m);
		return this.getDefaultState().withProperty(THICKNESS, Thickness.values()[m % 5]).withProperty(VERTICAL, m >= 5 ? Dir.DOWN : Dir.UP);
	}

	boolean isDrip(IBlockState s, Dir d) {
		return s.getBlock() == this && s.getValue(VERTICAL) == d;
	}

	Thickness thickness(IBlockAccess world, BlockPos pos, Dir d) {
		Dir opp = d == Dir.UP ? Dir.DOWN : Dir.UP;
		IBlockState next = world.getBlockState(pos.offset(d.facing()));
		if (this.isDrip(next, opp)) return Thickness.TIP_MERGE;
		if (!this.isDrip(next, d)) return Thickness.TIP;
		Thickness nt = (Thickness) next.getValue(THICKNESS);
		if (nt == Thickness.TIP || nt == Thickness.TIP_MERGE) return Thickness.FRUSTUM;
		return this.isDrip(world.getBlockState(pos.offset(opp.facing())), d) ? Thickness.MIDDLE : Thickness.BASE;
	}

	boolean supported(World world, BlockPos pos, Dir d) {
		BlockPos behind = pos.offset(d.facing().getOpposite());
		IBlockState s = world.getBlockState(behind);
		return this.isDrip(s, d) || s.func_193401_d(world, behind, d.facing()) == BlockFaceShape.SOLID;
	}

	public boolean canPlaceBlockAt(World world, BlockPos pos) {
		return super.canPlaceBlockAt(world, pos) && (this.supported(world, pos, Dir.UP) || this.supported(world, pos, Dir.DOWN));
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float x, float y, float z, int meta, EntityLivingBase placer) {
		Dir d = facing == EnumFacing.DOWN ? Dir.DOWN : Dir.UP;
		if (!this.supported(world, pos, d)) d = d == Dir.UP ? Dir.DOWN : Dir.UP;
		return this.getDefaultState().withProperty(VERTICAL, d).withProperty(THICKNESS, this.thickness(world, pos, d));
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
		Dir d = (Dir) state.getValue(VERTICAL);
		if (!this.supported(world, pos, d)) {
			world.scheduleUpdate(pos, this, 2);
			return;
		}
		Thickness t = this.thickness(world, pos, d);
		if (t != state.getValue(THICKNESS)) world.setBlockState(pos, state.withProperty(THICKNESS, t), 3);
	}

	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		Dir d = (Dir) state.getValue(VERTICAL);
		if (this.supported(world, pos, d)) return;
		if (d == Dir.DOWN) { // a stalactite drops (and the ones under it with it)
			world.setBlockToAir(pos);
			EntityFallingBlock f = new EntityFallingBlock(world, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, state);
			f.setHurtEntities(true);
			world.spawnEntityInWorld(f);
		} else {
			world.destroyBlock(pos, true);
		}
	}

	public void onFallenUpon(World world, BlockPos pos, Entity entity, float fallDistance) {
		IBlockState s = world.getBlockState(pos);
		if (s.getValue(VERTICAL) == Dir.UP && s.getValue(THICKNESS) == Thickness.TIP) entity.fall(fallDistance + 2.0F, 2.0F);
		else super.onFallenUpon(world, pos, entity, fallDistance);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		Thickness t = (Thickness) state.getValue(THICKNESS);
		double r = t == Thickness.BASE ? 6 : t == Thickness.MIDDLE ? 5 : t == Thickness.FRUSTUM ? 4 : 3;
		double h = t == Thickness.TIP_MERGE || t.ordinal() >= 2 ? 1.0D : 11 / 16.0D;
		boolean down = state.getValue(VERTICAL) == Dir.DOWN;
		return new AxisAlignedBB(0.5D - r / 16, down ? 1.0D - h : 0.0D, 0.5D - r / 16, 0.5D + r / 16, down ? 1.0D : h, 0.5D + r / 16);
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	/** Water (or lava) above the block holding a stalactite drips from its tip. */
	public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
		if (state.getValue(VERTICAL) != Dir.DOWN || state.getValue(THICKNESS) != Thickness.TIP || rand.nextInt(4) != 0) return;
		BlockPos p = pos.up();
		int i = 0;
		while (i < 11 && world.getBlockState(p).getBlock() == this) {
			p = p.up();
			i++;
		}
		Material m = world.getBlockState(p.up()).getMaterial();
		if (m == Material.WATER || m == Material.LAVA) {
			world.spawnParticle(m == Material.WATER ? EnumParticleTypes.DRIP_WATER : EnumParticleTypes.DRIP_LAVA, pos.getX() + 0.5D, pos.getY() + 0.05D,
					pos.getZ() + 0.5D, 0.0D, 0.0D, 0.0D);
		}
	}
}
