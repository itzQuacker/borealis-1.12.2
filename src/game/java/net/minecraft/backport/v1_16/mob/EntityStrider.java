package net.minecraft.backport.v1_16.mob;

import net.minecraft.backport.v1_16.Backport116;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * 1.16 strider: walks on lava, shivers (and turns purple) on solid ground,
 * breeds with warped fungus. Saddle one and steer it with a warped fungus on a stick.
 */
public class EntityStrider extends EntityAnimal {

	private static final DataParameter<Boolean> COLD = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> SADDLED = EntityDataManager.<Boolean>createKey(14, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> BOOST = EntityDataManager.<Integer>createKey(15, DataSerializers.VARINT);
	private boolean boosting;
	private int boostTime, totalBoostTime;

	public EntityStrider(World world) {
		super(world);
		this.setSize(0.9F, 1.7F);
		this.isImmuneToFire = true;
		this.setPathPriority(PathNodeType.WATER, -1.0F);
		this.setPathPriority(PathNodeType.LAVA, 0.0F);
		this.setPathPriority(PathNodeType.DANGER_FIRE, 0.0F);
		this.setPathPriority(PathNodeType.DAMAGE_FIRE, 0.0F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(COLD, Boolean.valueOf(false));
		this.dataManager.register(SADDLED, Boolean.valueOf(false));
		this.dataManager.register(BOOST, Integer.valueOf(0));
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new EntityAIPanic(this, 1.65D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		java.util.Set<Item> lure = new java.util.HashSet<Item>();
		if (Backport116.WARPED_FUNGUS != null) lure.add(Item.getItemFromBlock(Backport116.WARPED_FUNGUS));
		if (Backport116.WARPED_FUNGUS_ON_A_STICK != null) lure.add(Backport116.WARPED_FUNGUS_ON_A_STICK);
		this.tasks.addTask(3, new EntityAITempt(this, 1.4D, false, lure));
		this.tasks.addTask(5, new EntityAIFollowParent(this, 1.1D));
		this.tasks.addTask(7, new EntityAIWander(this, 1.0D, 60));
		this.tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(9, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.175D);
	}

	public boolean isCold() {
		return this.dataManager.get(COLD).booleanValue();
	}

	public boolean getSaddled() {
		return this.dataManager.get(SADDLED).booleanValue();
	}

	/** True when standing in or on lava. */
	boolean onLava() {
		BlockPos feet = new BlockPos(this.posX, this.posY + 0.2D, this.posZ);
		return this.world.getBlockState(feet).getMaterial() == Material.LAVA || this.world.getBlockState(feet.down()).getMaterial() == Material.LAVA
				&& this.posY - feet.getY() < 0.25D;
	}

	public void onUpdate() {
		super.onUpdate();
		if (!this.world.isRemote) {
			boolean cold = !this.onLava() && !(this.getRidingEntity() instanceof EntityStrider && !((EntityStrider) this.getRidingEntity()).isCold());
			if (cold != this.isCold()) this.dataManager.set(COLD, Boolean.valueOf(cold));
		}
	}

	public float getAIMoveSpeed() {
		return super.getAIMoveSpeed() * (this.isCold() ? 0.66F : 1.0F);
	}

	public void func_191986_a(float strafe, float up, float forward) {
		Entity rider = this.getControllingPassenger();
		boolean steered = this.isBeingRidden() && this.canBeSteered();
		if (steered) {
			this.rotationYaw = rider.rotationYaw;
			this.prevRotationYaw = this.rotationYaw;
			this.rotationPitch = rider.rotationPitch * 0.5F;
			this.setRotation(this.rotationYaw, this.rotationPitch);
			this.renderYawOffset = this.rotationYaw;
			this.rotationYawHead = this.rotationYaw;
			if (this.boosting && this.boostTime++ > this.totalBoostTime) this.boosting = false;
			if (!this.canPassengerSteer()) {
				this.motionX = this.motionY = this.motionZ = 0.0D;
				return;
			}
			float f = (float) this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() * (this.isCold() ? 0.35F : 0.55F);
			if (this.boosting) f += f * 1.15F * MathHelper.sin((float) this.boostTime / (float) this.totalBoostTime * (float) Math.PI);
			this.setAIMoveSpeed(f);
			strafe = 0.0F;
			forward = 1.0F;
		}
		if ((this.isServerWorld() || this.canPassengerSteer()) && (this.isInLava() || this.onLava())) {
			this.walkOnLava(strafe, forward);
			return;
		}
		super.func_191986_a(strafe, up, forward);
	}

	/** Ground-style movement across the top of the lava. */
	private void walkOnLava(float strafe, float forward) {
		BlockPos feet = new BlockPos(this.posX, this.posY + 0.2D, this.posZ);
		int top = feet.getY();
		while (top < 255 && this.world.getBlockState(new BlockPos(this.posX, top + 1, this.posZ)).getMaterial() == Material.LAVA) top++;
		double surface = (this.world.getBlockState(new BlockPos(this.posX, top, this.posZ)).getMaterial() == Material.LAVA ? top : top - 1) + 0.9D;
		if (this.posY < surface - 0.3D) {
			this.motionY = 0.12D; // climb back up to the surface
		} else if (this.motionY <= 0.0D) {
			this.motionY = (surface - this.posY) * 0.5D;
			this.onGround = true;
		}
		float slip = 0.546F;
		this.func_191958_b(strafe, 0.0F, forward, this.getAIMoveSpeed() * 0.16277136F / (slip * slip * slip));
		this.moveEntity(net.minecraft.entity.MoverType.SELF, this.motionX, this.motionY, this.motionZ);
		this.motionX *= slip;
		this.motionZ *= slip;
		this.motionY *= 0.5D;
		this.fallDistance = 0.0F;
		this.prevLimbSwingAmount = this.limbSwingAmount;
		double dx = this.posX - this.prevPosX, dz = this.posZ - this.prevPosZ;
		float s = Math.min(1.0F, MathHelper.sqrt(dx * dx + dz * dz) * 4.0F);
		this.limbSwingAmount += (s - this.limbSwingAmount) * 0.4F;
		this.limbSwing += this.limbSwingAmount;
	}

	public boolean isNotColliding() {
		return this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this) && this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty();
	}

	public boolean getCanSpawnHere() {
		return true;
	}

	public boolean canBreatheUnderwater() {
		return false;
	}

	protected boolean canDespawn() {
		return !this.getSaddled() && !this.hasCustomName() && !this.isBeingRidden();
	}

	public Entity getControllingPassenger() {
		return this.getPassengers().isEmpty() ? null : this.getPassengers().get(0);
	}

	public boolean canBeSteered() {
		Entity e = this.getControllingPassenger();
		if (!(e instanceof EntityPlayer) || Backport116.WARPED_FUNGUS_ON_A_STICK == null) return false;
		EntityPlayer p = (EntityPlayer) e;
		return p.getHeldItemMainhand().getItem() == Backport116.WARPED_FUNGUS_ON_A_STICK || p.getHeldItemOffhand().getItem() == Backport116.WARPED_FUNGUS_ON_A_STICK;
	}

	public double getMountedYOffset() {
		return this.height - (this.isCold() ? 0.35D : 0.19D);
	}

	public boolean boost() {
		if (this.boosting) return false;
		this.boosting = true;
		this.boostTime = 0;
		this.totalBoostTime = this.rand.nextInt(841) + 140;
		this.dataManager.set(BOOST, Integer.valueOf(this.totalBoostTime));
		return true;
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		if (BOOST.equals(key) && this.world.isRemote) {
			this.boosting = true;
			this.boostTime = 0;
			this.totalBoostTime = this.dataManager.get(BOOST).intValue();
		}
		super.notifyDataManagerChange(key);
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		if (!this.isChild() && !this.getSaddled() && stack.getItem() == Items.SADDLE) {
			if (!this.world.isRemote) {
				this.dataManager.set(SADDLED, Boolean.valueOf(true));
				this.playSound(SoundEvents.ENTITY_PIG_SADDLE, 0.5F, 1.0F);
			}
			if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
			return true;
		}
		if (super.processInteract(player, hand)) return true;
		if (this.getSaddled() && !this.isBeingRidden() && !player.isSneaking() && !this.isBreedingItem(stack)) {
			if (!this.world.isRemote) player.startRiding(this);
			return true;
		}
		return false;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return Backport116.WARPED_FUNGUS != null && stack.getItem() == Item.getItemFromBlock(Backport116.WARPED_FUNGUS);
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		return new EntityStrider(this.world);
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setBoolean("Saddle", this.getSaddled());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.dataManager.set(SADDLED, Boolean.valueOf(tag.getBoolean("Saddle")));
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		this.dropItem(Items.STRING, 2 + this.rand.nextInt(4 + looting));
		if (this.getSaddled()) this.dropItem(Items.SADDLE, 1);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_SPIDER_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_SPIDER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SPIDER_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * 0.7F;
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
		this.playSound(this.onLava() ? SoundEvents.BLOCK_LAVA_POP : SoundEvents.ENTITY_PIG_STEP, 0.15F, 1.0F);
	}
}
