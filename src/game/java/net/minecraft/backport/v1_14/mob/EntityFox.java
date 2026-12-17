package net.minecraft.backport.v1_14.mob;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * 1.14 fox: red in taigas, white in snowy ones. Sleeps through the day, hunts
 * chickens and rabbits at night, keeps away from players, breeds with sweet berries.
 */
public class EntityFox extends EntityAnimal {

	private static final DataParameter<Integer> TYPE = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Boolean> SLEEPING = EntityDataManager.<Boolean>createKey(14, DataSerializers.BOOLEAN);

	public EntityFox(World world) {
		super(world);
		this.setSize(0.6F, 0.7F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(TYPE, Integer.valueOf(0));
		this.dataManager.register(SLEEPING, Boolean.valueOf(false));
	}

	public int getFoxType() {
		return this.dataManager.get(TYPE).intValue();
	}

	public void setFoxType(int t) {
		this.dataManager.set(TYPE, Integer.valueOf(t));
	}

	public boolean isFoxSleeping() {
		return this.dataManager.get(SLEEPING).booleanValue();
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new AISleep());
		this.tasks.addTask(2, new EntityAIPanic(this, 2.2D));
		this.tasks.addTask(3, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(4, new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class, 16.0F, 1.6D, 1.4D) {
			public boolean shouldExecute() {
				return !EntityFox.this.isInLove() && super.shouldExecute();
			}
		});
		this.tasks.addTask(5, new EntityAITempt(this, 1.0D, net.minecraft.backport.v1_14.Backport114.SWEET_BERRIES, false));
		this.tasks.addTask(6, new EntityAILeapAtTarget(this, 0.4F));
		this.tasks.addTask(7, new EntityAIAttackMelee(this, 1.2D, true));
		this.tasks.addTask(8, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(10, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(11, new EntityAIWatchClosest(this, EntityPlayer.class, 24.0F));
		this.tasks.addTask(12, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityChicken>(this, EntityChicken.class, 10, false, false, null));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityRabbit>(this, EntityRabbit.class, 10, false, false, null));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	public boolean attackEntityAsMob(net.minecraft.entity.Entity e) {
		return e.attackEntityFrom(DamageSource.causeMobDamage(this), (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
	}

	public boolean attackEntityFrom(DamageSource src, float amount) {
		this.dataManager.set(SLEEPING, Boolean.valueOf(false));
		return super.attackEntityFrom(src, amount);
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, IEntityLivingData data) {
		data = super.onInitialSpawn(difficulty, data);
		this.setFoxType(this.world.getBiome(new BlockPos(this)).isSnowyBiome() ? 1 : 0);
		return data;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == net.minecraft.backport.v1_14.Backport114.SWEET_BERRIES;
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		EntityFox f = new EntityFox(this.world);
		f.setFoxType(this.rand.nextBoolean() ? this.getFoxType() : (mate instanceof EntityFox ? ((EntityFox) mate).getFoxType() : this.getFoxType()));
		return f;
	}

	public float getEyeHeight() {
		return this.height * 0.4F;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setString("Type", this.getFoxType() == 1 ? "snow" : "red");
		tag.setBoolean("Sleeping", this.isFoxSleeping());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.setFoxType("snow".equals(tag.getString("Type")) ? 1 : 0);
		this.dataManager.set(SLEEPING, Boolean.valueOf(tag.getBoolean("Sleeping")));
	}

	protected SoundEvent getAmbientSound() {
		return this.isFoxSleeping() ? null : SoundEvents.ENTITY_WOLF_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_WOLF_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_WOLF_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * 1.4F;
	}

	protected float getSoundVolume() {
		return 0.5F;
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		if (this.rand.nextInt(4) == 0 && net.minecraft.backport.v1_14.Backport114.SWEET_BERRIES != null)
			this.entityDropItem(new ItemStack(net.minecraft.backport.v1_14.Backport114.SWEET_BERRIES), 0.0F);
	}

	/** Curls up in the shade during the day when nothing is around. */
	class AISleep extends EntityAIBase {
		AISleep() {
			this.setMutexBits(7);
		}

		boolean canSleep() {
			EntityFox f = EntityFox.this;
			if (!f.world.isDaytime() || f.isInWater() || f.getAttackTarget() != null || f.isInLove() || !f.onGround) return false;
			EntityLivingBase hurt = f.getAITarget();
			if (hurt != null && f.ticksExisted - f.getRevengeTimer() < 200) return false;
			return f.world.getClosestPlayerToEntity(f, 12.0D) == null || f.world.getClosestPlayerToEntity(f, 12.0D).isSneaking();
		}

		public boolean shouldExecute() {
			return EntityFox.this.rand.nextInt(100) == 0 && canSleep();
		}

		public boolean continueExecuting() {
			return canSleep();
		}

		public void startExecuting() {
			EntityFox.this.getNavigator().clearPathEntity();
			EntityFox.this.dataManager.set(SLEEPING, Boolean.valueOf(true));
		}

		public void resetTask() {
			EntityFox.this.dataManager.set(SLEEPING, Boolean.valueOf(false));
		}
	}
}
