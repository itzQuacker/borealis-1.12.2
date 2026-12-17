package net.minecraft.backport.v1_21_11;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.v1_17.Copper;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.21.9 The Copper Age: copper torches, lanterns, bars, chains and chests that oxidize
 * (honeycomb waxes them, an axe scrapes them), wooden shelves, and copper tools and armour.
 */
public final class CopperAge {

	private CopperAge() {
	}

	/** Copper torch: a torch with a green copper flame. */
	public static class CopperTorch extends BlockTorch {
		public CopperTorch() {
			this.setHardness(0.0F);
			this.setLightLevel(14 / 15.0F);
			this.setSoundType(SoundType.WOOD);
		}

		public void randomDisplayTick(IBlockState s, World w, BlockPos p, EaglercraftRandom r) {
			EnumFacing f = (EnumFacing) s.getValue(FACING);
			double x = p.getX() + 0.5D, y = p.getY() + 0.7D, z = p.getZ() + 0.5D;
			if (f.getAxis().isHorizontal()) {
				EnumFacing o = f.getOpposite();
				x += 0.27D * o.getFrontOffsetX();
				y += 0.22D;
				z += 0.27D * o.getFrontOffsetZ();
			}
			w.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0, 0, 0);
			w.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, 0.3D, 1.0D, 0.45D); // green flame
		}
	}

	/** Lantern that oxidizes. */
	public static class Lantern extends net.minecraft.backport.v1_14.BlockLantern {
		public Lantern() {
			super(15);
			this.setTickRandomly(true);
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			Copper.age(w, p, s, r);
		}
	}

	/** Copper bars: iron bars that oxidize. */
	public static class Bars extends BlockPane {
		public Bars(int stage) {
			super(Material.IRON, true);
			this.setHardness(5.0F);
			this.setResistance(6.0F);
			this.setSoundType(SoundType.METAL);
			this.setTickRandomly(true);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			Copper.age(w, p, s, r);
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT_MIPPED;
		}
	}

	/** Copper chain. */
	public static class Chain extends net.minecraft.backport.v1_14.BlockChain {
		public Chain() {
			this.setTickRandomly(true);
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			Copper.age(w, p, s, r);
		}
	}

	// ------------------------------------------------------------------ copper chest

	/** Copper chest: a chest that oxidizes (its contents stay when it changes). Copper golems sort items out of it. */
	public static class Chest extends BlockChest {
		public final int stage;

		public Chest(int stage) {
			super(BlockChest.Type.BASIC);
			this.stage = stage;
			this.setHardness(3.0F);
			this.setResistance(6.0F);
			this.setSoundType(SoundType.METAL);
			this.setTickRandomly(true);
		}

		public TileEntity createNewTileEntity(World w, int meta) {
			return new ChestTE();
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			Copper.age(w, p, s, r);
		}

		public MapColor getMapColor(IBlockState s, IBlockAccess w, BlockPos p) {
			return Copper.COLORS[this.stage];
		}
	}

	public static class ChestTE extends TileEntityChest {
		public ChestTE() {
			super(BlockChest.Type.BASIC);
		}

		public int stage() {
			return this.getBlockType() instanceof Chest ? ((Chest) this.getBlockType()).stage : this.itemStage;
		}

		/** Item rendering: which stage to draw. */
		public int itemStage;

		public String getName() {
			return this.hasCustomName() ? super.getName() : "container.copper_chest";
		}
	}

	// ------------------------------------------------------------------ shelves

	/** Shelf: holds three items you can see. Right-click with an item puts it in the slot you aim at (and takes back what was there). */
	public static class Shelf extends Block implements ITileEntityProvider {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		static final AxisAlignedBB[] BOXES = { new AxisAlignedBB(0, 0, 0.5D, 1, 1, 1), new AxisAlignedBB(0, 0, 0, 0.5D, 1, 1), new AxisAlignedBB(0, 0, 0, 1, 1, 0.5D),
				new AxisAlignedBB(0.5D, 0, 0, 1, 1, 1) }; // south, west, north, east (horizontal index)

		public Shelf(MapColor color) {
			super(Material.WOOD, color);
			this.setHardness(2.0F);
			this.setResistance(3.0F);
			this.setSoundType(SoundType.WOOD);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.isBlockContainer = true;
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m));
		}

		public IBlockState withRotation(IBlockState s, Rotation r) {
			return s.withProperty(FACING, r.rotate((EnumFacing) s.getValue(FACING)));
		}

		public IBlockState withMirror(IBlockState s, Mirror m) {
			return s.withRotation(m.toRotation((EnumFacing) s.getValue(FACING)));
		}

		public IBlockState onBlockPlaced(World w, BlockPos p, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public boolean isOpaqueCube(IBlockState s) {
			return false;
		}

		public boolean isFullCube(IBlockState s) {
			return false;
		}

		public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return BOXES[((EnumFacing) s.getValue(FACING)).getHorizontalIndex()];
		}

		public TileEntity createNewTileEntity(World w, int meta) {
			return new ShelfTE();
		}

		/** Which of the three slots the player aimed at (left to right as you face the shelf). */
		static int slot(EnumFacing facing, float hx, float hz) {
			float along;
			switch (facing) {
			case NORTH: along = 1 - hx; break;
			case SOUTH: along = hx; break;
			case WEST: along = hz; break;
			default: along = 1 - hz; break;
			}
			return Math.max(0, Math.min(2, (int) (along * 3)));
		}

		public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
			if (side != s.getValue(FACING)) return false;
			TileEntity te = w.getTileEntity(p);
			if (!(te instanceof ShelfTE)) return false;
			if (w.isRemote) return true;
			ShelfTE shelf = (ShelfTE) te;
			int i = slot(side, hx, hz);
			ItemStack held = player.getHeldItem(hand);
			ItemStack there = shelf.items[i];
			if (held.func_190926_b() && there.func_190926_b()) return false;
			shelf.items[i] = held.func_190926_b() ? ItemStack.field_190927_a : held.copy();
			player.setHeldItem(hand, there);
			shelf.sync();
			w.playSound(null, p, held.func_190926_b() ? SoundEvents.ENTITY_ITEMFRAME_REMOVE_ITEM : SoundEvents.ENTITY_ITEMFRAME_ADD_ITEM, SoundCategory.BLOCKS, 1.0F, 1.0F);
			return true;
		}

		public void breakBlock(World w, BlockPos p, IBlockState s) {
			TileEntity te = w.getTileEntity(p);
			if (te instanceof ShelfTE) for (ItemStack i : ((ShelfTE) te).items) if (!i.func_190926_b()) InventoryHelper.spawnItemStack(w, p.getX(), p.getY(), p.getZ(), i);
			super.breakBlock(w, p, s);
			w.removeTileEntity(p);
		}

		public boolean hasComparatorInputOverride(IBlockState s) {
			return true;
		}

		public int getComparatorInputOverride(IBlockState s, World w, BlockPos p) {
			TileEntity te = w.getTileEntity(p);
			if (!(te instanceof ShelfTE)) return 0;
			int n = 0;
			for (int i = 0; i < 3; i++) if (!((ShelfTE) te).items[i].func_190926_b()) n |= 1 << i;
			return n;
		}
	}

	public static class ShelfTE extends TileEntity {
		public final ItemStack[] items = { ItemStack.field_190927_a, ItemStack.field_190927_a, ItemStack.field_190927_a };

		void sync() {
			this.markDirty();
			IBlockState s = this.world.getBlockState(this.pos);
			this.world.notifyBlockUpdate(this.pos, s, s, 3);
		}

		public NBTTagCompound writeToNBT(NBTTagCompound t) {
			super.writeToNBT(t);
			for (int i = 0; i < 3; i++) t.setTag("Item" + i, this.items[i].writeToNBT(new NBTTagCompound()));
			return t;
		}

		public void readFromNBT(NBTTagCompound t) {
			super.readFromNBT(t);
			for (int i = 0; i < 3; i++) this.items[i] = t.hasKey("Item" + i) ? new ItemStack(t.getCompoundTag("Item" + i)) : ItemStack.field_190927_a;
		}

		public SPacketUpdateTileEntity getUpdatePacket() {
			return new SPacketUpdateTileEntity(this.pos, 120, this.getUpdateTag());
		}

		public NBTTagCompound getUpdateTag() {
			return this.writeToNBT(new NBTTagCompound());
		}
	}

	// ------------------------------------------------------------------ tools (1.12 keeps some tool constructors protected)

	public static class Pickaxe extends ItemPickaxe {
		public Pickaxe() {
			super(net.minecraft.item.Item.ToolMaterial.COPPER);
		}
	}

	public static class Axe extends ItemAxe {
		public Axe() {
			super(net.minecraft.item.Item.ToolMaterial.COPPER);
		}
	}

	public static EnumBlockRenderType chestRender() {
		return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
	}

	/**
	 * Copper golem statue (1.21.9): what a fully oxidized copper golem turns into.
	 * Empty hand changes its pose (standing, running, sitting, star); an axe scrapes
	 * it back into a living golem. It keeps oxidizing like other copper.
	 */
	public static class Statue extends Block implements ITileEntityProvider {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		public static final net.minecraft.block.properties.PropertyInteger POSE = net.minecraft.block.properties.PropertyInteger.create("pose", 0, 3);
		static final AxisAlignedBB BOX = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 1.0D, 0.8125D);
		public final int stage;

		public Statue(int stage) {
			super(Material.IRON, Copper.COLORS[stage]);
			this.stage = stage;
			this.setHardness(3.0F);
			this.setResistance(6.0F);
			this.setSoundType(SoundType.METAL);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setTickRandomly(true);
			this.isBlockContainer = true;
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(POSE, Integer.valueOf(0)));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, POSE });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex() | ((Integer) s.getValue(POSE)).intValue() << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)).withProperty(POSE, Integer.valueOf(m >> 2 & 3));
		}

		public IBlockState withRotation(IBlockState s, Rotation r) {
			return s.withProperty(FACING, r.rotate((EnumFacing) s.getValue(FACING)));
		}

		public IBlockState withMirror(IBlockState s, Mirror m) {
			return s.withRotation(m.toRotation((EnumFacing) s.getValue(FACING)));
		}

		public IBlockState onBlockPlaced(World w, BlockPos p, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState s) {
			return net.minecraft.util.EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
		}

		public boolean isOpaqueCube(IBlockState s) {
			return false;
		}

		public boolean isFullCube(IBlockState s) {
			return false;
		}

		public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return BOX;
		}

		public TileEntity createNewTileEntity(World w, int meta) {
			return new StatueTE();
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			Copper.age(w, p, s, r);
		}

		public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
			ItemStack held = player.getHeldItem(hand);
			if (held.getItem() instanceof ItemAxe) {
				if (!w.isRemote) { // scraped back to life, one stage less oxidized
					EntityCopperGolem g = new EntityCopperGolem(w);
					g.setStage(Math.max(0, this.stage - 1));
					float yaw = ((EnumFacing) s.getValue(FACING)).getHorizontalAngle();
					g.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, yaw, 0.0F);
					g.rotationYawHead = yaw;
					w.setBlockToAir(p);
					w.spawnEntityInWorld(g);
					held.damageItem(1, player);
					w.playSound(null, p, SoundEvents.BLOCK_METAL_BREAK, SoundCategory.BLOCKS, 1.0F, 1.0F);
				}
				return true;
			}
			if (held.func_190926_b()) {
				if (!w.isRemote) {
					w.setBlockState(p, s.withProperty(POSE, Integer.valueOf((((Integer) s.getValue(POSE)).intValue() + 1) & 3)), 3);
					w.playSound(null, p, SoundEvents.BLOCK_METAL_HIT, SoundCategory.BLOCKS, 1.0F, 1.2F);
				}
				return true;
			}
			return false;
		}

		public MapColor getMapColor(IBlockState s, IBlockAccess w, BlockPos p) {
			return Copper.COLORS[this.stage];
		}
	}

	public static class StatueTE extends TileEntity {
		/** Item rendering: which stage to draw. */
		public int itemStage;

		public int stage() {
			Block b = this.getBlockType();
			return b instanceof Statue ? ((Statue) b).stage : this.itemStage;
		}
	}
}
