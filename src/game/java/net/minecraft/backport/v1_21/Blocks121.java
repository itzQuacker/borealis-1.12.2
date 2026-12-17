package net.minecraft.backport.v1_21;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BlockBPDoor;
import net.minecraft.backport.v1_13.BlockBPTrapDoor;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.backport.v1_17.Copper;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.21 Tricky Trials blocks with behaviour. */
public final class Blocks121 {

	private Blocks121() {
	}

	// ------------------------------------------------------------------ copper additions (they age like 1.17 copper)
	public static class Chiseled extends BlockSimple {
		final boolean ages;

		public Chiseled(int stage, boolean waxed) {
			super(Material.IRON, Copper.COLORS[stage], 3.0F, 6.0F, SoundType.METAL, CreativeTabs.BUILDING_BLOCKS);
			this.ages = !waxed;
			this.setTickRandomly(this.ages);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (this.ages) Copper.age(world, pos, state, rand);
		}
	}

	/** Copper grate: see-through, lets light through. */
	public static class Grate extends Chiseled {
		public Grate(int stage, boolean waxed) {
			super(stage, waxed);
			this.setLightOpacity(0);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return world.getBlockState(pos.offset(side)).getBlock() != this && super.shouldSideBeRendered(state, world, pos, side);
		}
	}

	/** Copper bulb: a redstone pulse toggles it; oxidized bulbs give less light (15, 12, 8, 4). */
	public static class Bulb extends Chiseled {
		public static final PropertyBool LIT = PropertyBool.create("lit"), POWERED = PropertyBool.create("powered");
		final int stage;

		public Bulb(int stage, boolean waxed) {
			super(stage, waxed);
			this.stage = stage;
			this.setDefaultState(this.blockState.getBaseState().withProperty(LIT, Boolean.FALSE).withProperty(POWERED, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { LIT, POWERED });
		}

		public int getMetaFromState(IBlockState s) {
			return (((Boolean) s.getValue(LIT)).booleanValue() ? 1 : 0) | (((Boolean) s.getValue(POWERED)).booleanValue() ? 2 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(LIT, Boolean.valueOf((m & 1) != 0)).withProperty(POWERED, Boolean.valueOf((m & 2) != 0));
		}

		public int getLightValue(IBlockState s) {
			return ((Boolean) s.getValue(LIT)).booleanValue() ? new int[] { 15, 12, 8, 4 }[this.stage] : 0;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (world.isRemote) return;
			boolean powered = world.isBlockPowered(pos);
			if (powered != ((Boolean) state.getValue(POWERED)).booleanValue()) {
				IBlockState s = state.withProperty(POWERED, Boolean.valueOf(powered));
				if (powered) {
					s = s.withProperty(LIT, Boolean.valueOf(!((Boolean) state.getValue(LIT)).booleanValue()));
					world.playSound(null, pos, SoundEvents.BLOCK_METAL_PRESSPLATE_CLICK_ON, SoundCategory.BLOCKS, 1.0F, 1.2F);
				}
				world.setBlockState(pos, s, 3);
			}
		}

		public boolean hasComparatorInputOverride(IBlockState state) {
			return true;
		}

		public int getComparatorInputOverride(IBlockState s, World world, BlockPos pos) {
			return ((Boolean) s.getValue(LIT)).booleanValue() ? 15 : 0;
		}
	}

	public static class Door extends BlockBPDoor {
		final boolean ages;

		public Door(boolean waxed) {
			super(Material.IRON, 3.0F, SoundType.METAL);
			this.ages = !waxed;
			this.setTickRandomly(this.ages);
		}

		/** Copper doors open by hand, like wooden ones. */
		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y,
				float z) {
			BlockPos lower = state.getValue(HALF) == EnumDoorHalf.LOWER ? pos : pos.down();
			IBlockState l = pos.equals(lower) ? state : world.getBlockState(lower);
			if (l.getBlock() != this) return false;
			l = l.cycleProperty(OPEN);
			world.setBlockState(lower, l, 10);
			world.markBlockRangeForRenderUpdate(lower, pos);
			world.playSound(player, pos, ((Boolean) l.getValue(OPEN)).booleanValue() ? SoundEvents.BLOCK_IRON_DOOR_OPEN : SoundEvents.BLOCK_IRON_DOOR_CLOSE,
					SoundCategory.BLOCKS, 1.0F, 1.2F);
			return true;
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (this.ages && state.getValue(HALF) == EnumDoorHalf.LOWER) Copper.age(world, pos, state, rand);
		}
	}

	public static class Trapdoor extends BlockBPTrapDoor {
		final boolean ages;

		public Trapdoor(boolean waxed) {
			this.ages = !waxed;
			this.setSoundType(SoundType.METAL);
			this.setTickRandomly(this.ages);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			super.updateTick(world, pos, state, rand);
			if (this.ages) Copper.age(world, pos, state, rand);
		}
	}

	// ------------------------------------------------------------------ crafter
	/** Crafter: holds a 3x3 recipe; a redstone pulse crafts one item and pushes it out of its front. */
	public static class Crafter extends BlockContainer {
		public static final PropertyDirection FACING = BlockDirectional.FACING;
		public static final PropertyBool TRIGGERED = PropertyBool.create("triggered");

		public Crafter() {
			super(Material.ROCK, MapColor.STONE);
			this.setHardness(1.5F);
			this.setSoundType(SoundType.STONE);
			this.setCreativeTab(CreativeTabs.REDSTONE);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(TRIGGERED, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, TRIGGERED });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getIndex() | (((Boolean) s.getValue(TRIGGERED)).booleanValue() ? 8 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(m & 7)).withProperty(TRIGGERED, Boolean.valueOf((m & 8) != 0));
		}

		public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) {
			return net.minecraft.util.EnumBlockRenderType.MODEL;
		}

		public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.func_190914_a(pos, placer));
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new CrafterTE();
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y,
				float z) {
			if (!world.isRemote) {
				TileEntity te = world.getTileEntity(pos);
				if (te instanceof CrafterTE) player.displayGUIChest((CrafterTE) te);
			}
			return true;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			boolean p = world.isBlockPowered(pos);
			boolean t = ((Boolean) state.getValue(TRIGGERED)).booleanValue();
			if (p && !t) {
				world.setBlockState(pos, state.withProperty(TRIGGERED, Boolean.TRUE), 4);
				world.scheduleUpdate(pos, this, 4);
			} else if (!p && t) world.setBlockState(pos, state.withProperty(TRIGGERED, Boolean.FALSE), 4);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof CrafterTE) ((CrafterTE) te).craft(world, pos, (EnumFacing) state.getValue(FACING));
		}

		public void breakBlock(World world, BlockPos pos, IBlockState state) {
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof CrafterTE) net.minecraft.inventory.InventoryHelper.dropInventoryItems(world, pos, (CrafterTE) te);
			super.breakBlock(world, pos, state);
		}

		public boolean hasComparatorInputOverride(IBlockState state) {
			return true;
		}

		public int getComparatorInputOverride(IBlockState s, World world, BlockPos pos) {
			TileEntity te = world.getTileEntity(pos);
			if (!(te instanceof CrafterTE)) return 0;
			int n = 0;
			for (int i = 0; i < 9; i++) if (!((CrafterTE) te).getStackInSlot(i).func_190926_b()) n++;
			return n;
		}
	}

	/** The crafter's 3x3 grid (opens like a dispenser). */
	public static class CrafterTE extends TileEntityDispenser {
		public String getName() {
			return this.hasCustomName() ? super.getName() : "Crafter";
		}

		void craft(World world, BlockPos pos, EnumFacing facing) {
			InventoryCrafting grid = new InventoryCrafting(new Container() {
				public boolean canInteractWith(EntityPlayer p) {
					return false;
				}
			}, 3, 3);
			for (int i = 0; i < 9; i++) {
				ItemStack s = this.getStackInSlot(i).copy();
				if (!s.func_190926_b()) s.func_190920_e(1);
				grid.setInventorySlotContents(i, s);
			}
			IRecipe r = CraftingManager.func_192413_b(grid, world);
			if (r == null) {
				world.playSound(null, pos, SoundEvents.BLOCK_DISPENSER_FAIL, SoundCategory.BLOCKS, 1.0F, 1.2F);
				return;
			}
			ItemStack out = r.getCraftingResult(grid);
			NonNullList<ItemStack> rest = r.getRemainingItems(grid);
			for (int i = 0; i < 9; i++) {
				ItemStack s = this.getStackInSlot(i);
				if (!s.func_190926_b()) {
					s.func_190918_g(1);
					if (s.func_190926_b()) this.setInventorySlotContents(i, ItemStack.field_190927_a);
				}
				ItemStack left = rest.get(i);
				if (!left.func_190926_b()) {
					if (this.getStackInSlot(i).func_190926_b()) this.setInventorySlotContents(i, left);
					else spit(world, pos, facing, left);
				}
			}
			spit(world, pos, facing, out);
			this.markDirty();
			world.playSound(null, pos, SoundEvents.BLOCK_DISPENSER_DISPENSE, SoundCategory.BLOCKS, 1.0F, 1.3F);
		}

		static void spit(World world, BlockPos pos, EnumFacing f, ItemStack s) {
			if (s.func_190926_b()) return;
			BlockPos o = pos.offset(f);
			TileEntity te = world.getTileEntity(o);
			if (te instanceof net.minecraft.inventory.IInventory) { // straight into a chest or hopper in front
				s = net.minecraft.tileentity.TileEntityHopper.putStackInInventoryAllSlots(null, (net.minecraft.inventory.IInventory) te, s, f.getOpposite());
				if (s.func_190926_b()) return;
			}
			EntityItem e = new EntityItem(world, pos.getX() + 0.5D + f.getFrontOffsetX() * 0.7D, pos.getY() + 0.5D + f.getFrontOffsetY() * 0.7D,
					pos.getZ() + 0.5D + f.getFrontOffsetZ() * 0.7D, s);
			e.motionX = f.getFrontOffsetX() * 0.1D;
			e.motionY = f.getFrontOffsetY() * 0.1D;
			e.motionZ = f.getFrontOffsetZ() * 0.1D;
			world.spawnEntityInWorld(e);
		}
	}

	// ------------------------------------------------------------------ trial spawner
	public enum SpawnerState implements IStringSerializable {
		INACTIVE, WAITING_FOR_PLAYERS, ACTIVE, WAITING_FOR_REWARD_EJECTION, EJECTING_REWARD, COOLDOWN;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	/**
	 * Trial spawner: when players come near it spawns a wave of its mob (more for more
	 * players); once they're all beaten it throws out rewards and rests for 30 minutes.
	 * Players with Trial Omen make it ominous: more mobs, ominous loot and items.
	 */
	public static class TrialSpawner extends BlockContainer {
		public static final PropertyEnum<SpawnerState> STATE = PropertyEnum.<SpawnerState>create("trial_spawner_state", SpawnerState.class);
		public static final PropertyBool OMINOUS = PropertyBool.create("ominous");

		public TrialSpawner() {
			super(Material.ROCK, MapColor.STONE);
			this.setHardness(50.0F);
			this.setResistance(50.0F);
			this.setSoundType(SoundType.METAL);
			this.setLightOpacity(0);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(STATE, SpawnerState.INACTIVE).withProperty(OMINOUS, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { STATE, OMINOUS });
		}

		public int getMetaFromState(IBlockState s) {
			return ((SpawnerState) s.getValue(STATE)).ordinal() | (((Boolean) s.getValue(OMINOUS)).booleanValue() ? 8 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(STATE, SpawnerState.values()[Math.min(5, m & 7)]).withProperty(OMINOUS, Boolean.valueOf((m & 8) != 0));
		}

		public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) {
			return net.minecraft.util.EnumBlockRenderType.MODEL;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public int getLightValue(IBlockState s) {
			SpawnerState st = (SpawnerState) s.getValue(STATE);
			return st == SpawnerState.ACTIVE || st == SpawnerState.EJECTING_REWARD || st == SpawnerState.WAITING_FOR_REWARD_EJECTION ? 8
					: st == SpawnerState.WAITING_FOR_PLAYERS ? 4 : 0;
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new TrialSpawnerTE();
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public void randomDisplayTick(IBlockState s, World world, BlockPos pos, EaglercraftRandom rand) {
			SpawnerState st = (SpawnerState) s.getValue(STATE);
			if (st == SpawnerState.ACTIVE || st == SpawnerState.WAITING_FOR_PLAYERS)
				world.spawnParticle(((Boolean) s.getValue(OMINOUS)).booleanValue() ? EnumParticleTypes.SPELL_WITCH : EnumParticleTypes.FLAME, pos.getX() + rand.nextDouble(),
						pos.getY() + rand.nextDouble(), pos.getZ() + rand.nextDouble(), 0, 0, 0);
		}
	}

	public static class TrialSpawnerTE extends TileEntity implements ITickable {
		public String mob = "zombie";
		int toSpawn, cooldown, delay, ejecting;
		final List<Integer> alive = new ArrayList<Integer>();
		final Set<String> players = new HashSet<String>();

		public void update() {
			if (this.world == null || this.world.isRemote || this.world.getTotalWorldTime() % 5 != 0) return;
			IBlockState s = this.world.getBlockState(this.pos);
			if (!(s.getBlock() instanceof TrialSpawner)) return;
			SpawnerState st = (SpawnerState) s.getValue(TrialSpawner.STATE);
			boolean ominous = ((Boolean) s.getValue(TrialSpawner.OMINOUS)).booleanValue();
			List<EntityPlayer> near = this.world.getEntitiesWithinAABB(EntityPlayer.class, new AxisAlignedBB(this.pos).expandXyz(14.0D),
					p -> !p.isSpectator() && !p.capabilities.isCreativeMode);
			// a player with Bad Omen turns it into Trial Omen, and the spawners near them become ominous
			for (EntityPlayer p : near) {
				if (Effects121.BAD_OMEN() != null && p.isPotionActive(Effects121.BAD_OMEN())) {
					PotionEffect bo = p.getActivePotionEffect(Effects121.BAD_OMEN());
					p.removePotionEffect(Effects121.BAD_OMEN());
					p.addPotionEffect(new PotionEffect(Effects121.TRIAL_OMEN, 15 * 60 * 20 * (bo.getAmplifier() + 1), 0));
				}
				if (!ominous && p.isPotionActive(Effects121.TRIAL_OMEN)) {
					ominous = true;
					this.set(s, st, true);
					this.world.playSound(null, this.pos, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.BLOCKS, 1.0F, 1.4F);
				}
			}
			switch (st) {
			case INACTIVE:
			case WAITING_FOR_PLAYERS:
				if (!near.isEmpty()) {
					this.players.clear();
					for (EntityPlayer p : near) this.players.add(p.getCachedUniqueIdString());
					this.toSpawn = (ominous ? 9 : 6) + 2 * (near.size() - 1);
					this.alive.clear();
					this.set(s, SpawnerState.ACTIVE, ominous);
				} else if (st == SpawnerState.INACTIVE) this.set(s, SpawnerState.WAITING_FOR_PLAYERS, ominous);
				break;
			case ACTIVE: {
				for (EntityPlayer p : near) this.players.add(p.getCachedUniqueIdString());
				this.alive.removeIf(id -> {
					Entity e = this.world.getEntityByID(id.intValue());
					return e == null || !e.isEntityAlive();
				});
				int maxAlive = 2 + near.size();
				if (this.toSpawn > 0 && this.alive.size() < maxAlive && --this.delay <= 0) {
					this.spawn(ominous);
					this.delay = ominous ? 4 : 8;
				}
				if (this.toSpawn <= 0 && this.alive.isEmpty()) {
					this.set(s, SpawnerState.WAITING_FOR_REWARD_EJECTION, ominous);
					this.ejecting = 8;
				}
				break;
			}
			case WAITING_FOR_REWARD_EJECTION:
				if (--this.ejecting <= 0) {
					this.set(s, SpawnerState.EJECTING_REWARD, ominous);
					this.ejecting = this.players.size();
				}
				break;
			case EJECTING_REWARD:
				if (this.ejecting-- > 0) Loot121.ejectSpawnerReward(this.world, this.pos, ominous);
				else {
					this.cooldown = 36000 / 5;
					this.set(s, SpawnerState.COOLDOWN, false);
				}
				break;
			case COOLDOWN:
				if (--this.cooldown <= 0) this.set(s, SpawnerState.WAITING_FOR_PLAYERS, false);
				break;
			}
		}

		void set(IBlockState s, SpawnerState st, boolean ominous) {
			this.world.setBlockState(this.pos, s.withProperty(TrialSpawner.STATE, st).withProperty(TrialSpawner.OMINOUS, Boolean.valueOf(ominous)), 3);
		}

		void spawn(boolean ominous) {
			EaglercraftRandom r = this.world.rand;
			for (int tries = 0; tries < 10; tries++) {
				BlockPos p = this.pos.add(r.nextInt(9) - 4, r.nextInt(3) - 1, r.nextInt(9) - 4);
				if (!this.world.isAirBlock(p) || !this.world.isAirBlock(p.up()) || !this.world.getBlockState(p.down()).isFullCube()) continue;
				Entity e = EntityList.createEntityByIDFromName(new ResourceLocation(this.mob), this.world);
				if (!(e instanceof EntityLiving)) return;
				EntityLiving l = (EntityLiving) e;
				l.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, r.nextFloat() * 360.0F, 0);
				l.onInitialSpawn(this.world.getDifficultyForLocation(p), null);
				l.enablePersistence();
				if (ominous) Loot121.ominousGear(l, r);
				this.world.spawnEntityInWorld(l);
				l.spawnExplosionParticle();
				this.world.playSound(null, p, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.6F, 1.6F);
				this.alive.add(Integer.valueOf(l.getEntityId()));
				this.toSpawn--;
				return;
			}
		}

		public NBTTagCompound writeToNBT(NBTTagCompound t) {
			super.writeToNBT(t);
			t.setString("spawn_mob", this.mob);
			t.setInteger("cooldown", this.cooldown);
			return t;
		}

		public void readFromNBT(NBTTagCompound t) {
			super.readFromNBT(t);
			if (t.hasKey("spawn_mob")) this.mob = t.getString("spawn_mob");
			this.cooldown = t.getInteger("cooldown");
		}
	}

	// ------------------------------------------------------------------ vault
	public enum VaultState implements IStringSerializable {
		INACTIVE, ACTIVE, UNLOCKING, EJECTING;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	/** Vault: unlock it with a trial key (an ominous one for the ominous vault); each player gets its loot once. */
	public static class Vault extends BlockContainer {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		public static final PropertyEnum<VaultState> STATE = PropertyEnum.<VaultState>create("vault_state", VaultState.class);
		public final boolean ominous;

		public Vault(boolean ominous) {
			super(Material.IRON, MapColor.STONE);
			this.ominous = ominous;
			this.setHardness(50.0F);
			this.setResistance(50.0F);
			this.setSoundType(SoundType.METAL);
			this.setLightOpacity(0);
			this.setCreativeTab(ominous ? null : CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(STATE, VaultState.ACTIVE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, STATE });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex() | ((VaultState) s.getValue(STATE)).ordinal() << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)).withProperty(STATE, VaultState.values()[m >> 2 & 3]);
		}

		public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) {
			return net.minecraft.util.EnumBlockRenderType.MODEL;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public int getLightValue(IBlockState s) {
			return s.getValue(STATE) == VaultState.INACTIVE ? 6 : 12;
		}

		public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new VaultTE();
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y,
				float z) {
			ItemStack s = player.getHeldItem(hand);
			Item key = this.ominous ? Backport121.OMINOUS_TRIAL_KEY : Backport121.TRIAL_KEY;
			if (s.getItem() != key) return false;
			if (world.isRemote) return true;
			TileEntity te = world.getTileEntity(pos);
			if (!(te instanceof VaultTE) || state.getValue(STATE) != VaultState.ACTIVE) return true;
			VaultTE v = (VaultTE) te;
			if (v.rewarded.contains(player.getCachedUniqueIdString())) {
				world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.BLOCKS, 1.0F, 0.6F);
				return true;
			}
			if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			v.rewarded.add(player.getCachedUniqueIdString());
			v.toEject = 2 + world.rand.nextInt(3);
			v.markDirty();
			world.setBlockState(pos, state.withProperty(STATE, VaultState.UNLOCKING), 3);
			world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.0F, 1.4F);
			return true;
		}
	}

	public static class VaultTE extends TileEntity implements ITickable {
		final Set<String> rewarded = new HashSet<String>();
		int toEject, timer;

		public void update() {
			if (this.world == null || this.world.isRemote) return;
			IBlockState s = this.world.getBlockState(this.pos);
			if (!(s.getBlock() instanceof Vault)) return;
			VaultState st = (VaultState) s.getValue(Vault.STATE);
			if (st == VaultState.UNLOCKING && ++this.timer > 20) {
				this.timer = 0;
				this.world.setBlockState(this.pos, s.withProperty(Vault.STATE, VaultState.EJECTING), 3);
			} else if (st == VaultState.EJECTING && ++this.timer > 15) {
				this.timer = 0;
				if (this.toEject-- > 0) Loot121.ejectVaultReward(this.world, this.pos, ((Vault) s.getBlock()).ominous);
				else this.world.setBlockState(this.pos, s.withProperty(Vault.STATE, VaultState.ACTIVE), 3);
			}
		}

		public NBTTagCompound writeToNBT(NBTTagCompound t) {
			super.writeToNBT(t);
			NBTTagList l = new NBTTagList();
			for (String u : this.rewarded) l.appendTag(new NBTTagString(u));
			t.setTag("rewarded_players", l);
			return t;
		}

		public void readFromNBT(NBTTagCompound t) {
			super.readFromNBT(t);
			this.rewarded.clear();
			NBTTagList l = t.getTagList("rewarded_players", 8);
			for (int i = 0; i < l.tagCount(); i++) this.rewarded.add(l.getStringTagAt(i));
		}
	}

	/** Heavy core: a small, heavy block (the mace is made from it). */
	public static class HeavyCore extends BlockSimple {
		static final AxisAlignedBB BOX = new AxisAlignedBB(0.25D, 0, 0.25D, 0.75D, 0.5D, 0.75D);

		public HeavyCore() {
			super(Material.IRON, MapColor.IRON, 10.0F, 1200.0F, SoundType.METAL, CreativeTabs.MATERIALS);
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
	}
}
