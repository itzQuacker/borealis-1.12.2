package net.minecraft.backport.v1_20;

import java.util.Map;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.20 Trails & Tales blocks with behaviour. */
public final class Blocks120 {

	private Blocks120() {
	}

	/** A block entity that sends its NBT to the client whenever it changes. */
	public static abstract class SyncedTE extends TileEntity {
		public SPacketUpdateTileEntity getUpdatePacket() {
			return new SPacketUpdateTileEntity(this.pos, 120, this.getUpdateTag());
		}

		public NBTTagCompound getUpdateTag() {
			return this.writeToNBT(new NBTTagCompound());
		}

		void sync() {
			this.markDirty();
			if (this.world != null) {
				IBlockState s = this.world.getBlockState(this.pos);
				this.world.notifyBlockUpdate(this.pos, s, s, 3);
			}
		}
	}

	// ------------------------------------------------------------------ pink petals
	public static class PinkPetals extends BlockBush implements IGrowable {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		public static final PropertyInteger AMOUNT = PropertyInteger.create("flower_amount", 1, 4);
		static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 3 / 16D, 1);

		public PinkPetals() {
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(AMOUNT, Integer.valueOf(1)));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, AMOUNT });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex() | (((Integer) s.getValue(AMOUNT)).intValue() - 1) << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)).withProperty(AMOUNT, Integer.valueOf((m >> 2 & 3) + 1));
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public int quantityDropped(IBlockState state, int fortune, EaglercraftRandom rand) {
			return ((Integer) state.getValue(AMOUNT)).intValue();
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return true;
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			int a = ((Integer) state.getValue(AMOUNT)).intValue();
			if (a < 4) world.setBlockState(pos, state.withProperty(AMOUNT, Integer.valueOf(a + 1)), 2);
			else spawnAsEntity(world, pos, new ItemStack(this));
		}
	}

	/** Pink petals add one more flower when you use them on petals that aren't full. */
	public static class PetalsItem extends net.minecraft.item.ItemBlock {
		public PetalsItem(Block b) {
			super(b);
		}

		public net.minecraft.util.EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face, float x, float y,
				float z) {
			IBlockState s = world.getBlockState(pos);
			if (s.getBlock() == this.block && ((Integer) s.getValue(PinkPetals.AMOUNT)).intValue() < 4) {
				if (!world.isRemote) {
					world.setBlockState(pos, s.withProperty(PinkPetals.AMOUNT, Integer.valueOf(((Integer) s.getValue(PinkPetals.AMOUNT)).intValue() + 1)), 3);
					if (!player.capabilities.isCreativeMode) player.getHeldItem(hand).func_190918_g(1);
				}
				world.playSound(player, pos, SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS, 1.0F, 1.0F);
				return net.minecraft.util.EnumActionResult.SUCCESS;
			}
			return super.onItemUse(player, world, pos, hand, face, x, y, z);
		}
	}

	// ------------------------------------------------------------------ torchflower and pitcher plant
	/** A crop planted from seeds the sniffer digs up; turns into the full plant when it's done. */
	public static abstract class Crop extends BlockBush implements IGrowable {
		final int maxAge;
		final java.util.function.Supplier<Block> grown;
		final java.util.function.Supplier<Item> seed;

		Crop(int maxAge, java.util.function.Supplier<Block> grown, java.util.function.Supplier<Item> seed) {
			this.maxAge = maxAge;
			this.grown = grown;
			this.seed = seed;
			this.setTickRandomly(true);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(null);
			this.disableStats();
		}

		abstract PropertyInteger age();

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { age() });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Integer) s.getValue(age())).intValue();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(age(), Integer.valueOf(Math.min(m, this.maxAge)));
		}

		protected boolean canSustainBush(IBlockState state) {
			return state.getBlock() == Blocks.FARMLAND;
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			super.updateTick(world, pos, state, rand);
			if (world.getLightFromNeighbors(pos.up()) >= 9 && rand.nextInt(3) == 0) this.grow(world, rand, pos, state);
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return true;
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			int age = ((Integer) state.getValue(age())).intValue() + 1;
			if (age > this.maxAge) {
				Block g = this.grown.get();
				if (g instanceof DoublePlant) {
					if (!world.isAirBlock(pos.up())) return;
					world.setBlockState(pos, g.getDefaultState(), 2);
					world.setBlockState(pos.up(), g.getDefaultState().withProperty(DoublePlant.UPPER, Boolean.TRUE), 2);
				} else world.setBlockState(pos, g.getDefaultState(), 2);
			} else world.setBlockState(pos, state.withProperty(age(), Integer.valueOf(age)), 2);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return this.seed.get();
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(this.seed.get());
		}
	}

	public static class TorchflowerCrop extends Crop {
		public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 1);

		public TorchflowerCrop(java.util.function.Supplier<Block> grown, java.util.function.Supplier<Item> seed) {
			super(1, grown, seed);
		}

		PropertyInteger age() {
			return AGE;
		}
	}

	public static class PitcherCrop extends Crop {
		public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 4);

		public PitcherCrop(java.util.function.Supplier<Block> grown, java.util.function.Supplier<Item> seed) {
			super(4, grown, seed);
		}

		PropertyInteger age() {
			return AGE;
		}
	}

	/** A two-block-tall flower (pitcher plant). */
	public static class DoublePlant extends BlockBush {
		public static final PropertyBool UPPER = PropertyBool.create("upper");

		public DoublePlant() {
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(UPPER, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { UPPER });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Boolean) s.getValue(UPPER)).booleanValue() ? 1 : 0;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(UPPER, Boolean.valueOf((m & 1) != 0));
		}

		public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
			if (state.getBlock() != this) return super.canBlockStay(world, pos, state);
			if (((Boolean) state.getValue(UPPER)).booleanValue()) return world.getBlockState(pos.down()).getBlock() == this;
			return world.getBlockState(pos.up()).getBlock() == this && super.canBlockStay(world, pos, state);
		}

		public boolean canPlaceBlockAt(World world, BlockPos pos) {
			return super.canPlaceBlockAt(world, pos) && world.isAirBlock(pos.up());
		}

		public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
			world.setBlockState(pos.up(), this.getDefaultState().withProperty(UPPER, Boolean.TRUE), 2);
		}

		protected void checkAndDropBlock(World world, BlockPos pos, IBlockState state) {
			if (!this.canBlockStay(world, pos, state)) {
				boolean upper = ((Boolean) state.getValue(UPPER)).booleanValue();
				if (!upper) this.dropBlockAsItem(world, pos, state, 0);
				world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return ((Boolean) state.getValue(UPPER)).booleanValue() ? Items.AIR : Item.getItemFromBlock(this);
		}
	}

	// ------------------------------------------------------------------ sniffer egg
	public static class SnifferEgg extends Block {
		public static final PropertyInteger HATCH = PropertyInteger.create("hatch", 0, 2);
		static final AxisAlignedBB BOX = new AxisAlignedBB(1 / 16D, 0, 2 / 16D, 15 / 16D, 1, 14 / 16D);

		public SnifferEgg() {
			super(Material.DRAGON_EGG, MapColor.RED);
			this.setHardness(0.5F);
			this.setSoundType(SoundType.STONE);
			this.setTickRandomly(true);
			this.setCreativeTab(CreativeTabs.MISC);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { HATCH });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Integer) s.getValue(HATCH)).intValue();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(HATCH, Integer.valueOf(Math.min(2, m)));
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
			if (!world.isRemote) world.scheduleUpdate(pos, this, hatchTime(world, pos));
		}

		/** About 20 minutes per stage, twice as fast on moss. */
		static int hatchTime(World world, BlockPos pos) {
			int t = 12000 + world.rand.nextInt(600);
			return world.getBlockState(pos.down()).getBlock() == net.minecraft.backport.v1_17.Backport117.MOSS_BLOCK ? t / 2 : t;
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			int h = ((Integer) state.getValue(HATCH)).intValue();
			world.playSound(null, pos, SoundEvents.BLOCK_STONE_HIT, SoundCategory.BLOCKS, 0.7F, 0.9F + rand.nextFloat() * 0.2F);
			if (h < 2) {
				world.setBlockState(pos, state.withProperty(HATCH, Integer.valueOf(h + 1)), 2);
				world.scheduleUpdate(pos, this, hatchTime(world, pos));
			} else {
				world.setBlockToAir(pos);
				net.minecraft.backport.v1_20.mob.EntitySniffer s = new net.minecraft.backport.v1_20.mob.EntitySniffer(world);
				s.setGrowingAge(-24000);
				s.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, rand.nextFloat() * 360.0F, 0);
				world.spawnEntityInWorld(s);
			}
		}

		public void updateTickRandom(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		}
	}

	// ------------------------------------------------------------------ archaeology
	/** Suspicious sand / gravel: brush it to slowly uncover the item hidden in it. */
	public static class Suspicious extends BlockContainer {
		public static final PropertyInteger DUSTED = PropertyInteger.create("dusted", 0, 3);
		final Block plain;

		public Suspicious(Block plain, SoundType sound) {
			super(Material.SAND, plain == Blocks.GRAVEL ? MapColor.STONE : MapColor.SAND);
			this.plain = plain;
			this.setHardness(0.25F);
			this.setSoundType(sound);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { DUSTED });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Integer) s.getValue(DUSTED)).intValue();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(DUSTED, Integer.valueOf(m & 3));
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.MODEL;
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new ArchaeologyTE();
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR; // breaking it destroys what's inside
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof ArchaeologyTE) ((ArchaeologyTE) te).tick(state);
		}
	}

	public static class ArchaeologyTE extends SyncedTE {
		public ItemStack item = ItemStack.field_190927_a;
		public String lootTable = "";
		int brushes;
		long lastBrush;

		/** Called every few ticks while a player brushes it. Returns true once it's uncovered. */
		public boolean brush(EntityPlayer player, EnumFacing face) {
			long now = this.world.getTotalWorldTime();
			if (now - this.lastBrush < 10) return false;
			this.lastBrush = now;
			this.brushes++;
			IBlockState s = this.world.getBlockState(this.pos);
			if (!(s.getBlock() instanceof Suspicious)) return false;
			int dusted = Math.min(3, this.brushes / 3);
			if (this.brushes >= 10) {
				if (this.item.func_190926_b() && !this.lootTable.isEmpty()) this.item = Archaeology.roll(this.lootTable, this.world.rand);
				if (!this.item.func_190926_b()) {
					BlockPos out = this.pos.offset(face);
					EntityItem e = new EntityItem(this.world, out.getX() + 0.5D, out.getY() + 0.3D, out.getZ() + 0.5D, this.item.copy());
					e.motionX = e.motionY = e.motionZ = 0;
					this.world.spawnEntityInWorld(e);
				}
				this.world.playSound(null, this.pos, SoundEvents.BLOCK_SAND_BREAK, SoundCategory.BLOCKS, 1.0F, 1.0F);
				this.world.setBlockState(this.pos, ((Suspicious) s.getBlock()).plain.getDefaultState(), 3);
				return true;
			}
			if (dusted != ((Integer) s.getValue(Suspicious.DUSTED)).intValue())
				this.world.setBlockState(this.pos, s.withProperty(Suspicious.DUSTED, Integer.valueOf(dusted)), 3);
			this.world.scheduleUpdate(this.pos, s.getBlock(), 40);
			return false;
		}

		/** Not brushed for a while: it slowly covers up again. */
		void tick(IBlockState s) {
			if (this.world.getTotalWorldTime() - this.lastBrush < 40 || this.brushes == 0) return;
			this.brushes = Math.max(0, this.brushes - 2);
			int dusted = Math.min(3, this.brushes / 3);
			this.world.setBlockState(this.pos, s.withProperty(Suspicious.DUSTED, Integer.valueOf(dusted)), 3);
			if (this.brushes > 0) this.world.scheduleUpdate(this.pos, s.getBlock(), 40);
		}

		public NBTTagCompound writeToNBT(NBTTagCompound t) {
			super.writeToNBT(t);
			if (!this.item.func_190926_b()) t.setTag("item", this.item.writeToNBT(new NBTTagCompound()));
			if (!this.lootTable.isEmpty()) t.setString("LootTable", this.lootTable);
			return t;
		}

		public void readFromNBT(NBTTagCompound t) {
			super.readFromNBT(t);
			this.item = t.hasKey("item") ? new ItemStack(t.getCompoundTag("item")) : ItemStack.field_190927_a;
			this.lootTable = t.getString("LootTable");
		}
	}

	// ------------------------------------------------------------------ decorated pot
	public static class DecoratedPot extends BlockContainer {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		static final AxisAlignedBB BOX = new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, 1, 15 / 16D);

		public DecoratedPot() {
			super(Material.ROCK, MapColor.ADOBE);
			this.setHardness(0.0F);
			this.setSoundType(SoundType.STONE);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3));
		}

		public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new PotTE();
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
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

		public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof PotTE) ((PotTE) te).fromItem(stack);
		}

		/** Use an item on it to put it in (1.20.3: a pot holds one stack). */
		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y,
				float z) {
			TileEntity te = world.getTileEntity(pos);
			if (!(te instanceof PotTE)) return false;
			PotTE pot = (PotTE) te;
			ItemStack s = player.getHeldItem(hand);
			if (s.func_190926_b()) return false;
			boolean fits = pot.stack.func_190926_b() || (ItemStack.areItemsEqual(pot.stack, s) && ItemStack.areItemStackTagsEqual(pot.stack, s)
					&& pot.stack.func_190916_E() < pot.stack.getMaxStackSize());
			if (!world.isRemote) {
				if (fits) {
					if (pot.stack.func_190926_b()) {
						pot.stack = s.copy();
						pot.stack.func_190920_e(1);
					} else pot.stack.func_190917_f(1);
					if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
					world.playSound(null, pos, SoundEvents.BLOCK_STONE_HIT, SoundCategory.BLOCKS, 1.0F, 0.7F + 0.5F * pot.stack.func_190916_E() / 64.0F);
					pot.wobble = world.getTotalWorldTime();
					pot.sync();
				} else {
					world.playSound(null, pos, SoundEvents.BLOCK_STONE_HIT, SoundCategory.BLOCKS, 1.0F, 1.0F);
				}
			}
			return true;
		}

		public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack tool) {
			if (world.isRemote || !(te instanceof PotTE)) return;
			PotTE pot = (PotTE) te;
			if (!pot.stack.func_190926_b()) spawnAsEntity(world, pos, pot.stack);
			if (tool.func_190926_b() || net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.SILK_TOUCH, tool) > 0) {
				spawnAsEntity(world, pos, pot.toItem(this));
			} else { // a tool shatters it into its sherds
				world.playSound(null, pos, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1.0F, 0.6F);
				for (Item sherd : pot.sherds) spawnAsEntity(world, pos, new ItemStack(sherd == null ? Items.BRICK : sherd));
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public boolean hasComparatorInputOverride(IBlockState state) {
			return true;
		}

		public int getComparatorInputOverride(IBlockState s, World world, BlockPos pos) {
			TileEntity te = world.getTileEntity(pos);
			if (!(te instanceof PotTE) || ((PotTE) te).stack.func_190926_b()) return 0;
			ItemStack st = ((PotTE) te).stack;
			return 1 + st.func_190916_E() * 14 / st.getMaxStackSize();
		}
	}

	public static class PotTE extends SyncedTE {
		/** back, left, right, front (null = plain brick side). */
		public final Item[] sherds = new Item[4];
		public ItemStack stack = ItemStack.field_190927_a;
		public long wobble = -100;

		void fromItem(ItemStack s) {
			NBTTagCompound t = s.getSubCompound("BlockEntityTag");
			if (t != null) this.readSherds(t);
		}

		ItemStack toItem(Block b) {
			ItemStack s = new ItemStack(b);
			boolean any = false;
			for (Item i : this.sherds) any |= i != null && i != Items.BRICK;
			if (any) this.writeSherds(s.func_190925_c("BlockEntityTag"));
			return s;
		}

		void writeSherds(NBTTagCompound t) {
			NBTTagList l = new NBTTagList();
			for (Item i : this.sherds) l.appendTag(new net.minecraft.nbt.NBTTagString(String.valueOf(Item.REGISTRY.getNameForObject(i == null ? Items.BRICK : i))));
			t.setTag("sherds", l);
		}

		void readSherds(NBTTagCompound t) {
			NBTTagList l = t.getTagList("sherds", 8);
			for (int i = 0; i < 4; i++) {
				Item it = i < l.tagCount() ? Item.getByNameOrId(l.getStringTagAt(i)) : null;
				this.sherds[i] = it == Items.BRICK ? null : it;
			}
		}

		public NBTTagCompound writeToNBT(NBTTagCompound t) {
			super.writeToNBT(t);
			this.writeSherds(t);
			if (!this.stack.func_190926_b()) t.setTag("item", this.stack.writeToNBT(new NBTTagCompound()));
			return t;
		}

		public void readFromNBT(NBTTagCompound t) {
			super.readFromNBT(t);
			this.readSherds(t);
			this.stack = t.hasKey("item") ? new ItemStack(t.getCompoundTag("item")) : ItemStack.field_190927_a;
		}
	}

	/** Draws the decorated pot: a 14x16x14 body with a sherd pattern (or plain side) on each side and a neck on top. */
	public static class PotRenderer extends TileEntitySpecialRenderer<PotTE> {
		static final ResourceLocation BASE = new ResourceLocation("textures/entity/decorated_pot/decorated_pot_base.png");
		static final ResourceLocation SIDE = new ResourceLocation("textures/entity/decorated_pot/decorated_pot_side.png");

		public void func_192841_a(PotTE te, double x, double y, double z, float pt, int destroy, float alpha) {
			int facing = te.hasWorldObj() ? te.getBlockMetadata() & 3 : 0;
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) x + 0.5F, (float) y, (float) z + 0.5F);
			GlStateManager.rotate(-EnumFacing.getHorizontal(facing).getHorizontalAngle() + 180.0F, 0.0F, 1.0F, 0.0F);
			if (te.hasWorldObj()) { // a little wobble when something goes in
				float t = te.getWorld().getTotalWorldTime() - te.wobble + pt;
				if (t >= 0 && t < 10) GlStateManager.rotate((float) Math.sin(t * 1.2F) * 4.0F * (1 - t / 10.0F), 0.0F, 0.0F, 1.0F);
			}
			GlStateManager.translate(-0.5F, 0.0F, -0.5F);
			float a = 1 / 16F, b = 15 / 16F;
			// sides: front (south, toward the player who placed it), back, left, right
			sideQuad(te.sherds[3], a, b, b, b, b, a, b, a); // front at z=b facing +z
			sideQuad(te.sherds[0], b, a, a, a, a, b, a, b); // back at z=a facing -z
			sideQuad(te.sherds[1], a, a, a, b, a, a, a, b); // left at x=a facing -x
			sideQuad(te.sherds[2], b, b, b, a, b, b, b, a); // right at x=b facing +x
			this.bindTexture(BASE);
			Tessellator tess = Tessellator.getInstance();
			WorldRenderer w = tess.getBuffer();
			w.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
			// top and bottom of the body
			quad(w, a, 1, b, b, 1, b, b, 1, a, a, 1, a, 0, 13 / 32F, 14 / 32F, 27 / 32F, 0, 1, 0);
			quad(w, a, 0, a, b, 0, a, b, 0, b, a, 0, b, 14 / 32F, 13 / 32F, 28 / 32F, 27 / 32F, 0, -1, 0);
			// the neck: 8 wide, 3 tall, then a 10-wide rim 1 tall
			box(w, 4 / 16F, 1, 4 / 16F, 12 / 16F, 1 + 3 / 16F, 12 / 16F, 0, 0);
			box(w, 3 / 16F, 1 + 3 / 16F, 3 / 16F, 13 / 16F, 1 + 4 / 16F, 13 / 16F, 0, 5 / 32F);
			tess.draw();
			GlStateManager.popMatrix();
		}

		void sideQuad(Item sherd, float x0, float z0, float x1, float z1, float nx0, float nz0, float nx1, float nz1) {
			this.bindTexture(Archaeology.patternTexture(sherd, SIDE));
			Tessellator tess = Tessellator.getInstance();
			WorldRenderer w = tess.getBuffer();
			w.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
			float nx = Math.signum((x0 + x1) / 2 - 0.5F), nz = Math.signum((z0 + z1) / 2 - 0.5F);
			if (Math.abs(x0 - x1) > 0.01F) nx = 0;
			if (Math.abs(z0 - z1) > 0.01F) nz = 0;
			// u 1..15 of the 16-wide pattern, v 0..16
			w.pos(x0, 1, z0).tex(1 / 16F, 0).normal(nx, 0, nz).endVertex();
			w.pos(x0, 0, z0).tex(1 / 16F, 1).normal(nx, 0, nz).endVertex();
			w.pos(x1, 0, z1).tex(15 / 16F, 1).normal(nx, 0, nz).endVertex();
			w.pos(x1, 1, z1).tex(15 / 16F, 0).normal(nx, 0, nz).endVertex();
			tess.draw();
		}

		static void quad(WorldRenderer w, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
				float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
			w.pos(x0, y0, z0).tex(u0, v0).normal(nx, ny, nz).endVertex();
			w.pos(x1, y1, z1).tex(u1, v0).normal(nx, ny, nz).endVertex();
			w.pos(x2, y2, z2).tex(u1, v1).normal(nx, ny, nz).endVertex();
			w.pos(x3, y3, z3).tex(u0, v1).normal(nx, ny, nz).endVertex();
		}

		static void box(WorldRenderer w, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v) {
			float du = 8 / 32F, dv = 3 / 32F;
			quad(w, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, u, v, u + du, v + dv, 0, 0, 1);
			quad(w, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, u, v, u + du, v + dv, 0, 0, -1);
			quad(w, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, u, v, u + du, v + dv, -1, 0, 0);
			quad(w, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, u, v, u + du, v + dv, 1, 0, 0);
			quad(w, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, u, v, u + du, v + du, 0, 1, 0);
		}
	}

	// ------------------------------------------------------------------ chiseled bookshelf
	public static class ChiseledBookshelf extends BlockContainer {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		public static final PropertyBool[] SLOTS = new PropertyBool[6];
		static {
			for (int i = 0; i < 6; i++) SLOTS[i] = PropertyBool.create("slot_" + i + "_occupied");
		}

		public ChiseledBookshelf() {
			super(Material.WOOD, MapColor.WOOD);
			this.setHardness(1.5F);
			this.setSoundType(SoundType.WOOD);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			IBlockState s = this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH);
			for (PropertyBool p : SLOTS) s = s.withProperty(p, Boolean.FALSE);
			this.setDefaultState(s);
		}

		protected BlockStateContainer createBlockState() {
			IProperty<?>[] p = new IProperty<?>[7];
			p[0] = FACING;
			for (int i = 0; i < 6; i++) p[i + 1] = SLOTS[i];
			return new BlockStateContainer(this, p);
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3));
		}

		public IBlockState getActualState(IBlockState s, IBlockAccess world, BlockPos pos) {
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof BookshelfTE) for (int i = 0; i < 6; i++) s = s.withProperty(SLOTS[i], Boolean.valueOf(!((BookshelfTE) te).books[i].func_190926_b()));
			return s;
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.MODEL;
		}

		public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new BookshelfTE();
		}

		static boolean isBook(ItemStack s) {
			Item i = s.getItem();
			return i == Items.BOOK || i == Items.WRITABLE_BOOK || i == Items.WRITTEN_BOOK || i == Items.ENCHANTED_BOOK || i == Items.KNOWLEDGE_BOOK;
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy,
				float hz) {
			EnumFacing f = (EnumFacing) state.getValue(FACING);
			if (side != f) return false;
			// which of the 3x2 slots was clicked
			float u = f == EnumFacing.NORTH ? 1 - hx : f == EnumFacing.SOUTH ? hx : f == EnumFacing.WEST ? hz : 1 - hz;
			int col = Math.min(2, (int) (u * 3)), row = hy >= 0.5F ? 0 : 1, slot = row * 3 + col;
			TileEntity te = world.getTileEntity(pos);
			if (!(te instanceof BookshelfTE)) return false;
			BookshelfTE b = (BookshelfTE) te;
			ItemStack held = player.getHeldItem(hand);
			if (b.books[slot].func_190926_b()) {
				if (!isBook(held)) return false;
				if (!world.isRemote) {
					b.books[slot] = held.copy();
					b.books[slot].func_190920_e(1);
					if (!player.capabilities.isCreativeMode) held.func_190918_g(1);
					b.last = slot;
					b.sync();
					world.notifyNeighborsOfStateChange(pos, this, false);
				}
				world.playSound(player, pos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1.0F, 1.2F);
			} else {
				if (!world.isRemote) {
					ItemStack out = b.books[slot];
					b.books[slot] = ItemStack.field_190927_a;
					if (!player.inventory.addItemStackToInventory(out)) player.dropItem(out, false);
					b.last = slot;
					b.sync();
					world.notifyNeighborsOfStateChange(pos, this, false);
				}
				world.playSound(player, pos, SoundEvents.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 1.0F, 1.2F);
			}
			return true;
		}

		public void breakBlock(World world, BlockPos pos, IBlockState state) {
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof BookshelfTE) for (ItemStack s : ((BookshelfTE) te).books) if (!s.func_190926_b()) spawnAsEntity(world, pos, s);
			super.breakBlock(world, pos, state);
		}

		public boolean hasComparatorInputOverride(IBlockState state) {
			return true;
		}

		/** 1.20: the number of the slot last put in or taken out (1-6). */
		public int getComparatorInputOverride(IBlockState s, World world, BlockPos pos) {
			TileEntity te = world.getTileEntity(pos);
			return te instanceof BookshelfTE && ((BookshelfTE) te).last >= 0 ? ((BookshelfTE) te).last + 1 : 0;
		}
	}

	public static class BookshelfTE extends SyncedTE {
		public final ItemStack[] books = new ItemStack[6];
		public int last = -1;

		public BookshelfTE() {
			for (int i = 0; i < 6; i++) this.books[i] = ItemStack.field_190927_a;
		}

		public NBTTagCompound writeToNBT(NBTTagCompound t) {
			super.writeToNBT(t);
			NBTTagList l = new NBTTagList();
			for (int i = 0; i < 6; i++) {
				if (this.books[i].func_190926_b()) continue;
				NBTTagCompound c = this.books[i].writeToNBT(new NBTTagCompound());
				c.setByte("Slot", (byte) i);
				l.appendTag(c);
			}
			t.setTag("Items", l);
			t.setInteger("last_interacted_slot", this.last);
			return t;
		}

		public void readFromNBT(NBTTagCompound t) {
			super.readFromNBT(t);
			for (int i = 0; i < 6; i++) this.books[i] = ItemStack.field_190927_a;
			NBTTagList l = t.getTagList("Items", 10);
			for (int i = 0; i < l.tagCount(); i++) {
				NBTTagCompound c = l.getCompoundTagAt(i);
				int s = c.getByte("Slot");
				if (s >= 0 && s < 6) this.books[s] = new ItemStack(c);
			}
			this.last = t.hasKey("last_interacted_slot") ? t.getInteger("last_interacted_slot") : -1;
			if (this.world != null && this.world.isRemote) this.world.markBlockRangeForRenderUpdate(this.pos, this.pos);
		}
	}

	// ------------------------------------------------------------------ calibrated sculk sensor
	/** A sculk sensor that faces a way and listens twice as far (16 blocks). */
	public static class CalibratedSensor extends net.minecraft.backport.v1_17.Misc117.SculkSensor {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;

		public CalibratedSensor() {
			this.setDefaultState(this.blockState.getBaseState().withProperty(PHASE, Phase.INACTIVE).withProperty(FACING, EnumFacing.NORTH));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { PHASE, FACING });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Phase) s.getValue(PHASE)).ordinal() | ((EnumFacing) s.getValue(FACING)).getHorizontalIndex() << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(PHASE, Phase.values()[Math.min(2, m & 3)]).withProperty(FACING, EnumFacing.getHorizontal(m >> 2 & 3));
		}

		public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		protected double range() {
			return 16.0D;
		}
	}

	// ------------------------------------------------------------------ cherry leaves
	/** Spawns falling pink petals under cherry leaves (client). */
	public static void cherryPetals(World world, BlockPos pos, EaglercraftRandom rand) {
		if (rand.nextInt(10) != 0 || !world.isAirBlock(pos.down())) return;
		world.spawnParticle(EnumParticleTypes.FALLING_DUST, pos.getX() + rand.nextDouble(), pos.getY() - 0.05D, pos.getZ() + rand.nextDouble(), 0, 0, 0,
				Block.getStateId(Blocks.CONCRETE.getStateFromMeta(6)));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void registerTileRenderers(Map map) {
		map.put(PotTE.class, new PotRenderer());
	}
}
