package net.minecraft.backport.v1_17;

import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.17 lightning rod, light block, powder snow, candles, candle cakes and the sculk sensor. */
public final class Misc117 {

	private Misc117() {
	}

	/** Lightning rod: lightning nearby strikes it instead, and it gives a redstone pulse when hit. */
	public static class LightningRod extends BlockDirectional {
		public static final PropertyBool POWERED = PropertyBool.create("powered");
		static final java.util.Map<World, java.util.Set<BlockPos>> RODS = new java.util.IdentityHashMap<World, java.util.Set<BlockPos>>();

		public LightningRod() {
			super(Material.IRON);
			this.setHardness(3.0F);
			this.setResistance(6.0F);
			this.setSoundType(SoundType.METAL);
			this.setCreativeTab(CreativeTabs.REDSTONE);
			this.setTickRandomly(true);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP).withProperty(POWERED, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, POWERED });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getIndex() | (((Boolean) s.getValue(POWERED)).booleanValue() ? 8 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(m & 7)).withProperty(POWERED, Boolean.valueOf((m & 8) != 0));
		}

		public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, facing);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			switch (((EnumFacing) state.getValue(FACING)).getAxis()) {
			case X:
				return new AxisAlignedBB(0.0D, 0.375D, 0.375D, 1.0D, 0.625D, 0.625D);
			case Z:
				return new AxisAlignedBB(0.375D, 0.375D, 0.0D, 0.625D, 0.625D, 1.0D);
			default:
				return new AxisAlignedBB(0.375D, 0.0D, 0.375D, 0.625D, 1.0D, 0.625D);
			}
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

		static void track(World world, BlockPos pos) {
			java.util.Set<BlockPos> s = RODS.get(world);
			if (s == null) RODS.put(world, s = new java.util.HashSet<BlockPos>());
			s.add(new BlockPos(pos));
		}

		public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
			if (!world.isRemote) track(world, pos);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(POWERED)).booleanValue()) {
				world.setBlockState(pos, state.withProperty(POWERED, Boolean.FALSE), 3);
				world.notifyNeighborsOfStateChange(pos, this, false);
			} else if (!world.isRemote) {
				track(world, pos);
			}
		}

		public boolean canProvidePower(IBlockState state) {
			return true;
		}

		public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return ((Boolean) state.getValue(POWERED)).booleanValue() ? 15 : 0;
		}

		public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return ((Boolean) state.getValue(POWERED)).booleanValue() && state.getValue(FACING) == side ? 15 : 0;
		}

		/**
		 * Called from WorldServer when it picks where lightning strikes: an exposed rod
		 * within 64 blocks takes the strike. Returns the rod's tip, or null.
		 */
		public static BlockPos redirect(World world, BlockPos strike) {
			java.util.Set<BlockPos> s = RODS.get(world);
			if (s == null) return null;
			BlockPos best = null;
			for (java.util.Iterator<BlockPos> it = s.iterator(); it.hasNext();) {
				BlockPos p = it.next();
				if (!world.isBlockLoaded(p)) continue;
				if (!(world.getBlockState(p).getBlock() instanceof LightningRod)) {
					it.remove();
					continue;
				}
				if (p.distanceSq(strike.getX(), p.getY(), strike.getZ()) > 64 * 64 || !world.canSeeSky(p.up())) continue;
				if (best == null || p.distanceSq(strike) < best.distanceSq(strike)) best = p;
			}
			if (best != null) {
				IBlockState st = world.getBlockState(best);
				world.setBlockState(best, st.withProperty(POWERED, Boolean.TRUE), 3);
				world.notifyNeighborsOfStateChange(best, st.getBlock(), false);
				world.scheduleUpdate(best, st.getBlock(), 8);
				return best.up();
			}
			return null;
		}
	}

	/** The light block: an invisible light source (level 0-15), set with the light item. */
	public static class Light extends Block {
		public static final PropertyInteger LEVEL = PropertyInteger.create("level", 0, 15);

		public Light() {
			super(Material.AIR);
			this.setBlockUnbreakable();
			this.setResistance(3600000.8F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(LEVEL, Integer.valueOf(15)));
			this.translucent = true;
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { LEVEL });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Integer) s.getValue(LEVEL)).intValue();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(LEVEL, Integer.valueOf(m & 15));
		}

		public int getLightValue(IBlockState state) {
			return ((Integer) state.getValue(LEVEL)).intValue();
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.INVISIBLE;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return NULL_AABB;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
			return true;
		}

		/** You can only aim at it (to break it or change its level) while holding a light. */
		public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) {
			EntityPlayer p = net.minecraft.client.Minecraft.getMinecraft().player;
			return p != null && Item.getItemFromBlock(this) == p.getHeldItemMainhand().getItem();
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			if (player.getHeldItem(hand).getItem() != Item.getItemFromBlock(this)) return false;
			if (!world.isRemote) world.setBlockState(pos, state.withProperty(LEVEL, Integer.valueOf((((Integer) state.getValue(LEVEL)).intValue() + 1) & 15)), 3);
			return true;
		}

		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}
	}

	/** Powder snow: you sink into it and slowly freeze, unless you wear leather boots. */
	public static class PowderSnow extends Block {
		public PowderSnow() {
			super(Material.CRAFTED_SNOW, MapColor.SNOW);
			this.setHardness(0.25F);
			this.setSoundType(SoundType.SNOW);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		static boolean walksOn(Entity e) {
			if (e instanceof EntityFallingBlock) return true;
			return e instanceof EntityLivingBase && ((EntityLivingBase) e).getItemStackFromSlot(EntityEquipmentSlot.FEET).getItem() == Items.LEATHER_BOOTS
					&& !e.isSneaking();
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return NULL_AABB;
		}

		public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB box, List<AxisAlignedBB> list, Entity entity,
				boolean actual) {
			if (entity != null && walksOn(entity) && entity.posY > pos.getY() + 1 - 1.0E-5D) addCollisionBoxToList(pos, box, list, FULL_BLOCK_AABB);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return true;
		}

		public boolean isPassable(IBlockAccess world, BlockPos pos) {
			return true;
		}

		/** You can be completely inside powder snow without suffocating; it's the cold that hurts. */
		public boolean causesSuffocation(IBlockState state) {
			return false;
		}

		public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity e) {
			if (walksOn(e)) return;
			e.bpInPowderSnow = true;
			e.motionX *= 0.9D;
			e.motionZ *= 0.9D;
			if (e.motionY < -0.06D) e.motionY = -0.06D;
			e.fallDistance = 0.0F;
			if (e.isBurning()) {
				e.extinguish();
				if (!world.isRemote) world.setBlockToAir(pos);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}
	}


	/** Candles: 1-4 per block, light with flint and steel (3 light per candle), put out by hand. */
	public static class Candle extends Block {
		public static final PropertyInteger CANDLES = PropertyInteger.create("candles", 1, 4);
		public static final PropertyBool LIT = PropertyBool.create("lit");
		static final AxisAlignedBB[] BOXES = { new AxisAlignedBB(7 / 16D, 0, 7 / 16D, 9 / 16D, 6 / 16D, 9 / 16D),
				new AxisAlignedBB(5 / 16D, 0, 6 / 16D, 11 / 16D, 6 / 16D, 9 / 16D), new AxisAlignedBB(5 / 16D, 0, 6 / 16D, 10 / 16D, 6 / 16D, 11 / 16D),
				new AxisAlignedBB(5 / 16D, 0, 5 / 16D, 11 / 16D, 6 / 16D, 10 / 16D) };
		public final int colour; // -1 = plain candle

		public Candle(int colour) {
			super(Material.CIRCUITS, colour < 0 ? MapColor.SAND : MapColor.func_193558_a(net.minecraft.item.EnumDyeColor.byMetadata(colour)));
			this.colour = colour;
			this.setHardness(0.1F);
			this.setSoundType(SoundType.CLOTH);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(CANDLES, Integer.valueOf(1)).withProperty(LIT, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { CANDLES, LIT });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Integer) s.getValue(CANDLES)).intValue() - 1 | (((Boolean) s.getValue(LIT)).booleanValue() ? 4 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(CANDLES, Integer.valueOf((m & 3) + 1)).withProperty(LIT, Boolean.valueOf((m & 4) != 0));
		}

		public int getLightValue(IBlockState state) {
			return ((Boolean) state.getValue(LIT)).booleanValue() ? 3 * ((Integer) state.getValue(CANDLES)).intValue() : 0;
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOXES[((Integer) state.getValue(CANDLES)).intValue() - 1];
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

		public boolean canPlaceBlockAt(World world, BlockPos pos) {
			BlockPos d = pos.down();
			BlockFaceShape s = world.getBlockState(d).func_193401_d(world, d, EnumFacing.UP);
			return super.canPlaceBlockAt(world, pos) && (s == BlockFaceShape.SOLID || s == BlockFaceShape.CENTER || s == BlockFaceShape.CENTER_BIG);
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (!this.canPlaceBlockAt(world, pos) && world.getBlockState(pos.down()).getBlock() != this) {
				BlockPos d = pos.down();
				BlockFaceShape s = world.getBlockState(d).func_193401_d(world, d, EnumFacing.UP);
				if (s == BlockFaceShape.UNDEFINED || s == BlockFaceShape.BOWL) world.destroyBlock(pos, true);
			}
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			if (player.getHeldItem(hand).func_190926_b() && ((Boolean) state.getValue(LIT)).booleanValue()) {
				world.setBlockState(pos, state.withProperty(LIT, Boolean.FALSE), 11);
				world.playSound(player, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.5F, 1.6F);
				return true;
			}
			return false;
		}

		public int quantityDropped(IBlockState state, int fortune, EaglercraftRandom random) {
			return ((Integer) state.getValue(CANDLES)).intValue();
		}

		public int damageDropped(IBlockState state) {
			return 0;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Item.getItemFromBlock(this);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(this);
		}

		public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
			if (!((Boolean) state.getValue(LIT)).booleanValue()) return;
			double[][] wicks = { { 8, 8 }, { 6, 7, 10, 8 }, { 7, 6, 9, 9, 6, 9 }, { 6, 6, 9, 6, 7, 9, 10, 9 } };
			int n = ((Integer) state.getValue(CANDLES)).intValue();
			double[] w = wicks[n - 1];
			for (int i = 0; i + 1 < w.length; i += 2) {
				double px = pos.getX() + w[i] / 16.0D, pz = pos.getZ() + w[i + 1] / 16.0D, py = pos.getY() + 0.5D;
				if (rand.nextFloat() < 0.3F) world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, px, py, pz, 0.0D, 0.0D, 0.0D);
				world.spawnParticle(EnumParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
			}
		}
	}

	/** A cake with a candle on top. Eating a slice gives the candle back. */
	public static class CandleCake extends Block {
		public final Candle candle;
		static final AxisAlignedBB BOX = new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, 0.5D, 15 / 16D);

		public CandleCake(Candle candle) {
			super(Material.CAKE);
			this.candle = candle;
			this.setHardness(0.5F);
			this.setSoundType(SoundType.CLOTH);
			this.setDefaultState(this.blockState.getBaseState().withProperty(Candle.LIT, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { Candle.LIT });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Boolean) s.getValue(Candle.LIT)).booleanValue() ? 1 : 0;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(Candle.LIT, Boolean.valueOf((m & 1) != 0));
		}

		public int getLightValue(IBlockState state) {
			return ((Boolean) state.getValue(Candle.LIT)).booleanValue() ? 3 : 0;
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

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			ItemStack held = player.getHeldItem(hand);
			if (held.getItem() == Items.FLINT_AND_STEEL || held.getItem() == Items.FIRE_CHARGE) return false;
			if (((Boolean) state.getValue(Candle.LIT)).booleanValue() && held.func_190926_b()) {
				world.setBlockState(pos, state.withProperty(Candle.LIT, Boolean.FALSE), 11);
				return true;
			}
			if (!player.canEat(false)) return false;
			if (!world.isRemote) {
				spawnAsEntity(world, pos, new ItemStack(this.candle));
				world.setBlockState(pos, Blocks.CAKE.getDefaultState().withProperty(net.minecraft.block.BlockCake.BITES, Integer.valueOf(1)), 3);
			}
			player.getFoodStats().addStats(2, 0.1F);
			return true;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (!world.getBlockState(pos.down()).getMaterial().isSolid()) world.destroyBlock(pos, true);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Item.getItemFromBlock(this.candle);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(Items.CAKE);
		}

		public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(Candle.LIT)).booleanValue()) {
				world.spawnParticle(EnumParticleTypes.FLAME, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 0.0D, 0.0D, 0.0D);
			}
		}
	}

	/**
	 * Lights candles, candle cakes and unlit campfires with flint and steel / a fire
	 * charge (called from ItemFlintAndSteel and ItemFireball). Returns true if it lit something.
	 */
	public static boolean light(World world, BlockPos pos, EntityPlayer player) {
		IBlockState s = world.getBlockState(pos);
		if (s.getBlock() instanceof Candle || s.getBlock() instanceof CandleCake) {
			if (((Boolean) s.getValue(Candle.LIT)).booleanValue()) return false;
			world.setBlockState(pos, s.withProperty(Candle.LIT, Boolean.TRUE), 11);
			world.playSound(player, pos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0F, 1.0F);
			return true;
		}
		return false;
	}

	/** The sculk sensor: picks up movement within 8 blocks (sneaking doesn't count) and sends a redstone signal. */
	public static class SculkSensor extends Block {
		public enum Phase implements IStringSerializable {
			INACTIVE, ACTIVE, COOLDOWN;

			public String getName() {
				return this.name().toLowerCase();
			}
		}

		public static final PropertyEnum<Phase> PHASE = PropertyEnum.<Phase>create("sculk_sensor_phase", Phase.class);
		static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 0.5D, 1);

		public SculkSensor() {
			super(Material.CLAY, MapColor.CYAN);
			this.setHardness(1.5F);
			this.setSoundType(SoundType.SLIME);
			this.setLightLevel(1 / 15.0F);
			this.setCreativeTab(CreativeTabs.REDSTONE);
			this.setDefaultState(this.blockState.getBaseState().withProperty(PHASE, Phase.INACTIVE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { PHASE });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Phase) s.getValue(PHASE)).ordinal();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(PHASE, Phase.values()[Math.min(2, m)]);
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

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
			return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
		}

		public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
			if (!world.isRemote) world.scheduleUpdate(pos, this, 2);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			Phase ph = (Phase) state.getValue(PHASE);
			if (ph == Phase.ACTIVE) {
				world.setBlockState(pos, state.withProperty(PHASE, Phase.COOLDOWN), 3);
				world.notifyNeighborsOfStateChange(pos, this, false);
				world.scheduleUpdate(pos, this, 1);
			} else if (ph == Phase.COOLDOWN) {
				world.setBlockState(pos, state.withProperty(PHASE, Phase.INACTIVE), 3);
				world.scheduleUpdate(pos, this, 2);
			} else {
				Entity heard = this.heard(world, pos);
				if (heard != null) {
					world.setBlockState(pos, state.withProperty(PHASE, Phase.ACTIVE), 3);
					net.minecraft.backport.v1_19.Sculk.sensorActivated(world, pos, heard);
					world.notifyNeighborsOfStateChange(pos, this, false);
					world.playSound(null, pos, SoundEvents.BLOCK_NOTE_HAT, SoundCategory.BLOCKS, 1.0F, 0.6F + rand.nextFloat() * 0.4F);
					world.scheduleUpdate(pos, this, 40);
				} else {
					world.scheduleUpdate(pos, this, 2);
				}
			}
		}

		/** Something moving nearby that isn't sneaking (players in creative spectating don't count). */
		Entity heard(World world, BlockPos pos) {
			double r = this.range();
			for (Entity e : world.getEntitiesWithinAABBExcludingEntity(null, new AxisAlignedBB(pos).expandXyz(r))) {
				if (e.isSneaking() || (e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator())) continue;
				if (e instanceof net.minecraft.backport.v1_19.mob.EntityWarden || e instanceof net.minecraft.entity.item.EntityXPOrb) continue;
				double moved = Math.abs(e.posX - e.lastTickPosX) + Math.abs(e.posY - e.lastTickPosY) + Math.abs(e.posZ - e.lastTickPosZ);
				if (moved > 0.01D && e.getDistanceSq(pos) <= r * r && !muffled(world, pos, e)) return e;
			}
			return null;
		}

		/** How far it hears (8 blocks; 16 for the 1.20 calibrated sensor). */
		protected double range() {
			return 8.0D;
		}

		/** Wool between the sensor and the sound blocks it (1.19). */
		static boolean muffled(World world, BlockPos pos, Entity e) {
			net.minecraft.util.math.RayTraceResult r = world.rayTraceBlocks(new net.minecraft.util.math.Vec3d(pos.getX() + 0.5D, pos.getY() + 0.75D, pos.getZ() + 0.5D),
					new net.minecraft.util.math.Vec3d(e.posX, e.posY + 0.1D, e.posZ), false, true, false);
			if (r == null || r.getBlockPos() == null) return false;
			net.minecraft.block.Block b = world.getBlockState(r.getBlockPos()).getBlock();
			return b == net.minecraft.init.Blocks.WOOL || b == net.minecraft.init.Blocks.CARPET;
		}

		public boolean canProvidePower(IBlockState state) {
			return true;
		}

		public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return state.getValue(PHASE) == Phase.ACTIVE ? 15 : 0;
		}

		public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return side == EnumFacing.UP ? this.getWeakPower(state, world, pos, side) : 0;
		}
	}
}
