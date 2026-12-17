package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BPSounds;
import net.minecraft.backport.v1_16.BlockPillar;
import net.minecraft.backport.v1_17.Lush;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.21.4 The Garden Awakens: pale moss, pale hanging moss, the creaking heart, resin and eyeblossoms. */
public final class Pale {

	private Pale() {
	}

	/** Pale moss block: bone meal spreads it (and pale moss carpets) over nearby stone and dirt. */
	public static class MossBlock extends Lush.Moss {
		public MossBlock() {
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public MapColor getMapColor(IBlockState s, IBlockAccess w, BlockPos p) {
			return MapColor.SILVER;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			for (int i = 0; i < 40; i++) {
				BlockPos p = pos.add(rand.nextInt(7) - 3, rand.nextInt(3) - 1, rand.nextInt(7) - 3);
				Block b = world.getBlockState(p).getBlock();
				if ((b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS) && world.isAirBlock(p.up())) {
					world.setBlockState(p, this.getDefaultState(), 2);
					if (rand.nextInt(3) == 0) world.setBlockState(p.up(), Backport121.PALE_MOSS_CARPET.getDefaultState(), 2);
				}
			}
		}
	}

	/** Pale hanging moss: hangs under leaves and blocks; the bottom piece is the tip. */
	public static class HangingMoss extends Block {
		public static final PropertyBool TIP = PropertyBool.create("tip");
		static final AxisAlignedBB BOX = new AxisAlignedBB(0.0625D, 0, 0.0625D, 0.9375D, 1, 0.9375D);

		public HangingMoss() {
			super(Material.VINE, MapColor.SILVER);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(TIP, Boolean.TRUE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { TIP });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Boolean) s.getValue(TIP)).booleanValue() ? 1 : 0;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(TIP, Boolean.valueOf(m == 1));
		}

		public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
			return s.withProperty(TIP, Boolean.valueOf(w.getBlockState(p.down()).getBlock() != this));
		}

		public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return BOX;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return NULL_AABB;
		}

		public boolean isOpaqueCube(IBlockState s) {
			return false;
		}

		public boolean isFullCube(IBlockState s) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public boolean isReplaceable(IBlockAccess w, BlockPos p) {
			return false;
		}

		public boolean canPlaceBlockAt(World w, BlockPos p) {
			IBlockState up = w.getBlockState(p.up());
			return super.canPlaceBlockAt(w, p) && (up.getBlock() == this || up.isFullCube() || up.getMaterial() == Material.LEAVES);
		}

		public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) {
			IBlockState up = w.getBlockState(p.up());
			if (!(up.getBlock() == this || up.isFullCube() || up.getMaterial() == Material.LEAVES)) w.destroyBlock(p, true);
		}

		public Item getItemDropped(IBlockState s, EaglercraftRandom r, int f) {
			return Item.getItemFromBlock(this);
		}
	}

	// ------------------------------------------------------------------ creaking heart
	public enum HeartState implements IStringSerializable {
		UPROOTED, DORMANT, AWAKE;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	/**
	 * Creaking heart: sits in a pale oak trunk. At night it wakes and summons a creaking that
	 * can't be killed while the heart stands; break the heart and the creaking crumbles. When
	 * its creaking is hurt, resin grows on the logs around the heart.
	 */
	public static class CreakingHeart extends BlockPillar implements net.minecraft.block.ITileEntityProvider {
		public static final PropertyEnum<HeartState> STATE = PropertyEnum.<HeartState>create("creaking_heart_state", HeartState.class);

		public CreakingHeart() {
			super(Material.WOOD, MapColor.ADOBE, 10.0F, 10.0F, SoundType.WOOD);
			this.isBlockContainer = true;
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y).withProperty(STATE, HeartState.UPROOTED));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { AXIS, STATE });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing.Axis) s.getValue(AXIS)).ordinal() | ((HeartState) s.getValue(STATE)).ordinal() << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(AXIS, EnumFacing.Axis.values()[Math.min(2, m & 3)]).withProperty(STATE, HeartState.values()[Math.min(2, m >> 2 & 3)]);
		}

		public TileEntity createNewTileEntity(World w, int meta) {
			return new HeartTE();
		}

		public int getLightValue(IBlockState s) {
			return s.getValue(STATE) == HeartState.AWAKE ? 3 : 0;
		}

		public void breakBlock(World w, BlockPos p, IBlockState s) {
			TileEntity te = w.getTileEntity(p);
			if (te instanceof HeartTE) ((HeartTE) te).killCreaking();
			super.breakBlock(w, p, s);
			w.removeTileEntity(p);
		}

		public void randomDisplayTick(IBlockState s, World w, BlockPos p, EaglercraftRandom r) {
			if (s.getValue(STATE) == HeartState.AWAKE && r.nextInt(16) == 0)
				w.playSound(p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D, BPSounds.get("block.creaking_heart.idle"), SoundCategory.BLOCKS, 1.0F, 1.0F, false);
		}

		public boolean hasComparatorInputOverride(IBlockState s) {
			return true;
		}

		public int getComparatorInputOverride(IBlockState s, World w, BlockPos p) {
			TileEntity te = w.getTileEntity(p);
			if (!(te instanceof HeartTE) || ((HeartTE) te).creaking() == null) return 0;
			return 15 - (int) Math.min(14, ((HeartTE) te).creaking().getDistanceSq(p) / 32);
		}

		/** A heart is "rooted" when it sits between two pale oak logs along its axis. */
		static boolean rooted(World w, BlockPos p, IBlockState s) {
			EnumFacing.Axis a = (EnumFacing.Axis) s.getValue(AXIS);
			EnumFacing f = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, a);
			Block log = Backport121.PALE_OAK.log;
			return w.getBlockState(p.offset(f)).getBlock() == log && w.getBlockState(p.offset(f.getOpposite())).getBlock() == log;
		}
	}

	public static class HeartTE extends TileEntity implements ITickable {
		int creakingId = -1;

		EntityCreaking creaking() {
			if (this.creakingId < 0 || this.world == null) return null;
			net.minecraft.entity.Entity e = this.world.getEntityByID(this.creakingId);
			return e instanceof EntityCreaking && e.isEntityAlive() ? (EntityCreaking) e : null;
		}

		void killCreaking() {
			EntityCreaking c = this.creaking();
			if (c != null) c.crumble();
			this.creakingId = -1;
		}

		public void update() {
			if (this.world == null || this.world.isRemote || this.world.getTotalWorldTime() % 20 != 0) return;
			IBlockState s = this.world.getBlockState(this.pos);
			if (!(s.getBlock() instanceof CreakingHeart)) return;
			HeartState want = !CreakingHeart.rooted(this.world, this.pos, s) ? HeartState.UPROOTED : this.world.isDaytime() ? HeartState.DORMANT : HeartState.AWAKE;
			if (s.getValue(CreakingHeart.STATE) != want) this.world.setBlockState(this.pos, s.withProperty(CreakingHeart.STATE, want), 3);
			EntityCreaking c = this.creaking();
			if (want != HeartState.AWAKE) {
				if (c != null) {
					c.crumble();
					this.creakingId = -1;
				}
				return;
			}
			if (c != null) {
				if (c.getDistanceSq(this.pos) > 34 * 34) {
					c.crumble();
					this.creakingId = -1;
				}
				return;
			}
			// summon one near a player within 32 blocks
			EntityPlayer p = this.world.getClosestPlayer(this.pos.getX() + 0.5D, this.pos.getY(), this.pos.getZ() + 0.5D, 32.0D, false);
			if (p == null || p.isSpectator() || p.capabilities.isCreativeMode || this.world.rand.nextInt(3) != 0) return;
			for (int i = 0; i < 16; i++) {
				BlockPos q = this.pos.add(this.world.rand.nextInt(33) - 16, 0, this.world.rand.nextInt(33) - 16);
				q = this.world.getHeight(q);
				if (Math.abs(q.getY() - this.pos.getY()) > 8 || !this.world.getBlockState(q.down()).isFullCube()) continue;
				EntityCreaking e = new EntityCreaking(this.world);
				e.setLocationAndAngles(q.getX() + 0.5D, q.getY(), q.getZ() + 0.5D, this.world.rand.nextFloat() * 360, 0);
				e.home = this.pos;
				this.world.spawnEntityInWorld(e);
				this.creakingId = e.getEntityId();
				this.world.playSound(null, q, BPSounds.get("block.creaking_heart.spawn"), SoundCategory.BLOCKS, 1.0F, 1.0F);
				return;
			}
		}

		/** Its creaking was hit: the heart pulses and resin grows on the logs around it. */
		void hurtSignal() {
			this.world.playSound(null, this.pos, BPSounds.get("block.creaking_heart.hurt"), SoundCategory.BLOCKS, 1.0F, 1.0F);
			for (int i = 0; i < 2 + this.world.rand.nextInt(3); i++) {
				BlockPos p = this.pos.add(this.world.rand.nextInt(5) - 2, this.world.rand.nextInt(5) - 2, this.world.rand.nextInt(5) - 2);
				if (!this.world.isAirBlock(p)) continue;
				for (EnumFacing f : EnumFacing.values()) {
					if (this.world.getBlockState(p.offset(f)).getBlock() == Backport121.PALE_OAK.log) {
						this.world.setBlockState(p, Lush.GlowLichen.state(Backport121.RESIN_CLUMP, 1 << f.getIndex()), 3);
						break;
					}
				}
			}
		}
	}

	/** Resin clump: grows on blocks like glow lichen; always drops itself. Smelts into a resin brick. */
	public static class ResinClump extends Lush.GlowLichen {
		public ResinClump(boolean up, boolean down) {
			super(up, down);
			this.setLightLevel(0.0F);
			this.setSoundType(SoundType.SLIME);
			this.family = Backport121.RESIN_CLUMP;
		}

		public void harvestBlock(World w, EntityPlayer p, BlockPos pos, IBlockState s, TileEntity te, ItemStack tool) {
			if (!w.isRemote) spawnAsEntity(w, pos, new ItemStack(this.family[0], Integer.bitCount(faces(s))));
		}

		public MapColor getMapColor(IBlockState s, IBlockAccess w, BlockPos p) {
			return MapColor.ADOBE;
		}
	}

	/** Eyeblossom: opens at night (and glows a little), closes by day. */
	public static class Eyeblossom extends BlockBush {
		final boolean open;

		public Eyeblossom(boolean open) {
			this.open = open;
			this.setSoundType(SoundType.PLANT);
			this.setTickRandomly(true);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			if (open) this.setLightLevel(1 / 15.0F);
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			super.updateTick(w, p, s, r);
			boolean night = !w.isDaytime();
			if (night != this.open && w.getBlockState(p).getBlock() == this) {
				w.setBlockState(p, (night ? Backport121.OPEN_EYEBLOSSOM : Backport121.CLOSED_EYEBLOSSOM).getDefaultState(), 3);
				w.playSound(null, p, BPSounds.get(night ? "block.eyeblossom.open" : "block.eyeblossom.close"), SoundCategory.BLOCKS, 1.0F, 1.0F);
			}
		}

		public void randomDisplayTick(IBlockState s, World w, BlockPos p, EaglercraftRandom r) {
			if (this.open && r.nextInt(5) == 0)
				w.spawnParticle(EnumParticleTypes.REDSTONE, p.getX() + 0.3D + r.nextDouble() * 0.4D, p.getY() + 0.6D, p.getZ() + 0.3D + r.nextDouble() * 0.4D, 1.0D, 0.6D, 0.1D);
		}
	}
}
