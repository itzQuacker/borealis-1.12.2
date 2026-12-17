package net.minecraft.backport.v1_16.mob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** 1.16 zoglin: an undead hoglin that attacks every mob in sight except creepers and other zoglins. */
public class EntityZoglin extends EntityMob {

	private static final DataParameter<Boolean> BABY = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);
	private int attackTimer;

	public EntityZoglin(World world) {
		super(world);
		this.setSize(1.3964844F, 1.4F);
		this.experienceValue = 5;
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(BABY, Boolean.valueOf(false));
	}

	public boolean isChild() {
		return this.dataManager.get(BABY).booleanValue();
	}

	public void setChildFlag(boolean b) {
		this.dataManager.set(BABY, Boolean.valueOf(b));
		if (b) this.setSize(0.6982422F, 0.7F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, true));
		this.tasks.addTask(6, new EntityAIWander(this, 0.4D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityLivingBase>(this, EntityLivingBase.class, 10, true, false,
				e -> !(e instanceof EntityZoglin) && !(e instanceof EntityCreeper) && !(e instanceof net.minecraft.entity.item.EntityArmorStand)));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6.0D);
	}

	public int getAttackTimer() {
		return this.attackTimer;
	}

	public boolean attackEntityAsMob(Entity e) {
		this.attackTimer = 10;
		this.world.setEntityState(this, (byte) 4);
		this.playSound(SoundEvents.ENTITY_ZOMBIE_PIG_ANGRY, 1.0F, 0.7F);
		return EntityHoglin.headbutt(this, e);
	}

	public void handleStatusUpdate(byte id) {
		if (id == 4) this.attackTimer = 10;
		else super.handleStatusUpdate(id);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.attackTimer > 0) --this.attackTimer;
	}

	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.UNDEAD;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		if (this.isChild()) tag.setBoolean("IsBaby", true);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		if (tag.getBoolean("IsBaby")) this.setChildFlag(true);
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		this.dropItem(Items.ROTTEN_FLESH, 1 + this.rand.nextInt(3 + looting));
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_ZOMBIE_PIG_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_ZOMBIE_PIG_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_ZOMBIE_PIG_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * 0.6F;
	}
}
