package net.minecraft.backport.v1_19.mob;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.backport.core.BPSounds;
import net.minecraft.backport.v1_17.Backport117;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWanderAvoidWaterFlying;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityFlyHelper;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateFlying;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.19 allay: give it an item and it collects every matching item it finds nearby and
 * brings them to you (or to a note block that was played recently). It dances to a
 * jukebox; give a dancing allay an amethyst shard and it duplicates.
 */
public class EntityAllay extends EntityCreature implements net.minecraft.entity.passive.IAnimals { // IAnimals: so the server sends it to players

	private static final DataParameter<Boolean> DANCING = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);
	/** What it has collected so far (one stack). */
	ItemStack carried = ItemStack.field_190927_a;
	EaglercraftUUID liked;
	BlockPos noteBlock;
	int noteTicks, throwCooldown, duplicationCooldown;

	public EntityAllay(World world) {
		super(world);
		this.setSize(0.35F, 0.6F);
		this.moveHelper = new EntityFlyHelper(this) {
			public void onUpdateMoveHelper() {
				super.onUpdateMoveHelper();
				EntityAllay.this.setNoGravity(true);
			}
		};
		this.setNoGravity(true);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(DANCING, Boolean.FALSE);
	}

	public boolean isDancing() {
		return this.dataManager.get(DANCING).booleanValue();
	}

	protected PathNavigate getNewNavigator(World world) {
		PathNavigateFlying n = new PathNavigateFlying(this, world);
		n.func_192879_a(false);
		n.func_192877_c(true);
		n.func_192878_b(true);
		return n;
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new AIDeliver());
		this.tasks.addTask(2, new AICollect());
		this.tasks.addTask(3, new AIStayNear());
		this.tasks.addTask(5, new EntityAIWanderAvoidWaterFlying(this, 1.0D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.field_193334_e);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getEntityAttribute(SharedMonsterAttributes.field_193334_e).setBaseValue(0.7D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0D);
	}

	public ItemStack liked() {
		return this.getHeldItemMainhand();
	}

	boolean matches(ItemStack s) {
		ItemStack l = this.liked();
		return !l.func_190926_b() && s.getItem() == l.getItem() && s.getMetadata() == l.getMetadata() && ItemStack.areItemStackTagsEqual(s, l);
	}

	/** Items it threw itself (deliveries) are left alone. */
	boolean threw(EntityItem e) {
		String t = e.getThrower();
		return t != null && t.equals("allay:" + this.getCachedUniqueIdString());
	}

	@Nullable
	EntityPlayer likedPlayer() {
		return this.liked == null ? null : this.world.getPlayerEntityByUUID(this.liked);
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		if (this.isDancing() && s.getItem() == Backport117.AMETHYST_SHARD && this.duplicationCooldown <= 0) {
			if (!this.world.isRemote) {
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				EntityAllay twin = new EntityAllay(this.world);
				twin.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0);
				twin.enablePersistence();
				twin.duplicationCooldown = this.duplicationCooldown = 6000;
				this.world.spawnEntityInWorld(twin);
				this.world.setEntityState(this, (byte) 18);
			}
			return true;
		}
		if (this.liked().func_190926_b() && !s.func_190926_b()) {
			if (!this.world.isRemote) {
				ItemStack one = s.copy();
				one.func_190920_e(1);
				this.setHeldItem(EnumHand.MAIN_HAND, one);
				this.setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				this.liked = player.getUniqueID();
				this.playSound(BPSounds.get("entity.allay.item_given"), 2.0F, 1.0F);
			}
			return true;
		}
		if (!this.liked().func_190926_b() && s.func_190926_b() && hand == EnumHand.MAIN_HAND) {
			if (!this.world.isRemote) {
				player.setHeldItem(hand, this.liked());
				this.setHeldItem(EnumHand.MAIN_HAND, ItemStack.field_190927_a);
				if (!this.carried.func_190926_b()) {
					this.entityDropItem(this.carried, 0.5F);
					this.carried = ItemStack.field_190927_a;
				}
				this.liked = null;
				this.playSound(BPSounds.get("entity.allay.item_taken"), 2.0F, 1.0F);
			}
			return true;
		}
		return super.processInteract(player, hand);
	}

	/** A note block played at {@code pos}: allays within 16 blocks stay near it for 30 seconds. */
	public static void noteBlockPlayed(World world, BlockPos pos) {
		for (EntityAllay a : world.getEntitiesWithinAABB(EntityAllay.class, new AxisAlignedBB(pos).expandXyz(16.0D))) {
			if (!a.liked().func_190926_b()) {
				a.noteBlock = pos;
				a.noteTicks = 600;
			}
		}
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) {
			if (this.isDancing() && this.ticksExisted % 10 == 0)
				this.world.spawnParticle(EnumParticleTypes.NOTE, this.posX, this.posY + 0.8D, this.posZ, this.rand.nextInt(24) / 24.0D, 0, 0);
			return;
		}
		this.motionY *= 0.9D;
		if (this.throwCooldown > 0) this.throwCooldown--;
		if (this.duplicationCooldown > 0) this.duplicationCooldown--;
		if (this.noteTicks > 0 && --this.noteTicks == 0) this.noteBlock = null;
		if (this.noteBlock != null && this.world.getBlockState(this.noteBlock).getBlock() != Blocks.NOTEBLOCK) this.noteBlock = null;
		if (this.ticksExisted % 20 == 0) this.dataManager.set(DANCING, Boolean.valueOf(jukeboxNearby()));
		if (this.ticksExisted % 40 == 0 && this.getHealth() < this.getMaxHealth()) this.heal(1.0F);
	}

	boolean jukeboxNearby() {
		BlockPos me = new BlockPos(this);
		for (BlockPos p : BlockPos.getAllInBoxMutable(me.add(-10, -4, -10), me.add(10, 4, 10))) {
			IBlockState s = this.world.getBlockState(p);
			if (s.getBlock() == Blocks.JUKEBOX && ((Boolean) s.getValue(BlockJukebox.HAS_RECORD)).booleanValue()) return true;
		}
		return false;
	}

	public void fall(float distance, float mult) {
	}

	protected void updateFallState(double y, boolean onGround, IBlockState state, BlockPos pos) {
	}

	protected boolean canDespawn() {
		return false;
	}

	public boolean canBePushed() {
		return true;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 18) {
			for (int i = 0; i < 7; i++) this.world.spawnParticle(EnumParticleTypes.HEART, this.posX + this.rand.nextGaussian() * 0.3D, this.posY + 0.5D,
					this.posZ + this.rand.nextGaussian() * 0.3D, 0, 0, 0);
		} else super.handleStatusUpdate(id);
	}

	public float getBrightness() {
		return 1.0F;
	}

	public int getBrightnessForRender() {
		return 15728880;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		if (!this.carried.func_190926_b()) tag.setTag("Inventory", this.carried.writeToNBT(new NBTTagCompound()));
		if (this.liked != null) tag.setUniqueId("Liked", this.liked);
		tag.setInteger("DuplicationCooldown", this.duplicationCooldown);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.carried = tag.hasKey("Inventory") ? new ItemStack(tag.getCompoundTag("Inventory")) : ItemStack.field_190927_a;
		this.liked = tag.hasUniqueId("Liked") ? tag.getUniqueId("Liked") : null;
		this.duplicationCooldown = tag.getInteger("DuplicationCooldown");
	}

	protected void dropEquipment(boolean hit, int looting) {
		super.dropEquipment(hit, looting);
		if (!this.carried.func_190926_b()) this.entityDropItem(this.carried, 0.0F);
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get(this.liked().func_190926_b() ? "entity.allay.ambient_without_item" : "entity.allay.ambient_with_item");
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return BPSounds.get("entity.allay.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.allay.death");
	}

	/** Flies to the nearest matching item and picks it up. */
	class AICollect extends EntityAIBase {
		EntityItem target;

		AICollect() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			EntityAllay a = EntityAllay.this;
			if (a.liked().func_190926_b() || a.throwCooldown > 0) return false;
			if (!a.carried.func_190926_b() && a.carried.func_190916_E() >= a.carried.getMaxStackSize()) return false;
			List<EntityItem> l = a.world.getEntitiesWithinAABB(EntityItem.class, a.getEntityBoundingBox().expand(32.0D, 16.0D, 32.0D),
					e -> e.isEntityAlive() && a.matches(e.getEntityItem()) && !a.threw(e));
			EntityItem best = null;
			double bd = Double.MAX_VALUE;
			for (EntityItem e : l) {
				double d = a.getDistanceSqToEntity(e);
				if (d < bd) {
					bd = d;
					best = e;
				}
			}
			this.target = best;
			return best != null;
		}

		public boolean continueExecuting() {
			return this.target != null && this.target.isEntityAlive() && EntityAllay.this.throwCooldown <= 0;
		}

		public void updateTask() {
			EntityAllay a = EntityAllay.this;
			if (a.ticksExisted % 10 == 0) a.getNavigator().tryMoveToXYZ(this.target.posX, this.target.posY + 0.5D, this.target.posZ, 1.2D);
			if (a.getDistanceSqToEntity(this.target) < 2.25D) {
				ItemStack s = this.target.getEntityItem();
				int room = a.carried.func_190926_b() ? s.getMaxStackSize() : a.carried.getMaxStackSize() - a.carried.func_190916_E();
				int take = Math.min(room, s.func_190916_E());
				if (a.carried.func_190926_b()) {
					a.carried = s.copy();
					a.carried.func_190920_e(take);
				} else a.carried.func_190917_f(take);
				s.func_190918_g(take);
				if (s.func_190926_b()) this.target.setDead();
				else this.target.setEntityItemStack(s);
				a.playSound(net.minecraft.init.SoundEvents.ENTITY_ITEM_PICKUP, 0.2F, 1.5F);
				this.target = null;
			}
		}

		public void resetTask() {
			this.target = null;
		}
	}

	/** Brings what it collected to the note block it heard, or to the player who gave it the item. */
	class AIDeliver extends EntityAIBase {
		Vec3d dest;

		AIDeliver() {
			this.setMutexBits(1);
		}

		Vec3d where() {
			EntityAllay a = EntityAllay.this;
			if (a.noteBlock != null) return new Vec3d(a.noteBlock.getX() + 0.5D, a.noteBlock.getY() + 1.5D, a.noteBlock.getZ() + 0.5D);
			EntityPlayer p = a.likedPlayer();
			if (p != null && !p.isSpectator() && p.getDistanceSqToEntity(a) < 64 * 64) return new Vec3d(p.posX, p.posY + 1.0D, p.posZ);
			return null;
		}

		public boolean shouldExecute() {
			EntityAllay a = EntityAllay.this;
			if (a.carried.func_190926_b() || a.throwCooldown > 0) return false;
			// keep collecting while there are still items about (unless the stack is full)
			boolean full = a.carried.func_190916_E() >= a.carried.getMaxStackSize();
			if (!full && !a.world.getEntitiesWithinAABB(EntityItem.class, a.getEntityBoundingBox().expand(32.0D, 16.0D, 32.0D),
					e -> e.isEntityAlive() && a.matches(e.getEntityItem()) && !a.threw(e)).isEmpty())
				return false;
			this.dest = where();
			return this.dest != null;
		}

		public boolean continueExecuting() {
			return !EntityAllay.this.carried.func_190926_b() && (this.dest = where()) != null;
		}

		public void updateTask() {
			EntityAllay a = EntityAllay.this;
			if (a.ticksExisted % 10 == 0) a.getNavigator().tryMoveToXYZ(this.dest.xCoord, this.dest.yCoord, this.dest.zCoord, 1.2D);
			a.getLookHelper().setLookPosition(this.dest.xCoord, this.dest.yCoord, this.dest.zCoord, 30.0F, 30.0F);
			if (a.getDistanceSq(this.dest.xCoord, this.dest.yCoord, this.dest.zCoord) < 9.0D) {
				EntityItem e = new EntityItem(a.world, a.posX, a.posY + 0.3D, a.posZ, a.carried);
				Vec3d v = this.dest.subtract(a.posX, a.posY, a.posZ);
				e.motionX = v.xCoord * 0.1D; // lands at the target's feet
				e.motionY = 0.2D;
				e.motionZ = v.zCoord * 0.1D;
				e.setPickupDelay(10);
				e.setThrower("allay:" + a.getCachedUniqueIdString()); // so it doesn't pick its own delivery up again
				a.world.spawnEntityInWorld(e);
				a.carried = ItemStack.field_190927_a;
				a.throwCooldown = 60;
				a.playSound(BPSounds.get("entity.allay.item_thrown"), 1.0F, 1.0F);
				a.getNavigator().clearPathEntity();
			}
		}
	}

	/** Without work to do it hangs around the player who gave it the item (or the note block). */
	class AIStayNear extends EntityAIBase {
		AIStayNear() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			EntityAllay a = EntityAllay.this;
			if (a.liked().func_190926_b()) return false;
			if (a.noteBlock != null) return a.getDistanceSq(a.noteBlock) > 16 * 16;
			EntityPlayer p = a.likedPlayer();
			return p != null && a.getDistanceSqToEntity(p) > 16 * 16 && a.getDistanceSqToEntity(p) < 64 * 64;
		}

		public void startExecuting() {
			EntityAllay a = EntityAllay.this;
			if (a.noteBlock != null) a.getNavigator().tryMoveToXYZ(a.noteBlock.getX(), a.noteBlock.getY() + 2, a.noteBlock.getZ(), 1.2D);
			else {
				EntityPlayer p = a.likedPlayer();
				if (p != null) a.getNavigator().tryMoveToEntityLiving(p, 1.2D);
			}
		}

		public boolean continueExecuting() {
			return !EntityAllay.this.getNavigator().noPath();
		}
	}

	/** Wing flap angle for the model. */
	public float wing(float partialTicks) {
		return MathHelper.cos((this.ticksExisted + partialTicks) * 0.6F) * 0.6F;
	}
}
