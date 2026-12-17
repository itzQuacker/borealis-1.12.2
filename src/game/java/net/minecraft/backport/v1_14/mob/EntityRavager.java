package net.minecraft.backport.v1_14.mob;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.AbstractIllager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * 1.14 ravager: a huge illager beast. 100 health, hard-hitting headbutt that
 * throws you back, tramples through leaves and crops while it walks.
 */
public class EntityRavager extends EntityMob {

	private int attackTick, stunTick, roarTick;

	public EntityRavager(World world) {
		super(world);
		this.setSize(1.95F, 2.2F);
		this.stepHeight = 1.0F;
		this.experienceValue = 20;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(4, new EntityAIAttackMelee(this, 1.0D, true));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.4D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(10, new EntityAILookIdle(this));
		this.targetTasks.addTask(2, new EntityAIHurtByTarget(this, true, new Class[] { AbstractIllager.class }));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
		this.targetTasks.addTask(4, new EntityAINearestAttackableTarget<EntityVillager>(this, EntityVillager.class, true));
		this.targetTasks.addTask(4, new EntityAINearestAttackableTarget<EntityIronGolem>(this, EntityIronGolem.class, false));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(100.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.75D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(12.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
	}

	public boolean isOnSameTeam(Entity e) {
		if (super.isOnSameTeam(e)) return true;
		return (e instanceof AbstractIllager || e instanceof EntityRavager) && this.getTeam() == null && e.getTeam() == null;
	}

	public int getAttackTick() {
		return this.attackTick;
	}

	public int getStunTick() {
		return this.stunTick;
	}

	public int getRoarTick() {
		return this.roarTick;
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.stunTick > 0 || this.roarTick > 0;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.attackTick > 0) --this.attackTick;
		if (this.stunTick > 0) { // dazed after hitting a shield, then it roars
			this.getNavigator().clearPathEntity();
			this.motionX = this.motionZ = 0.0D;
			if (this.world.isRemote && this.rand.nextInt(6) == 0) {
				this.world.spawnParticle(net.minecraft.util.EnumParticleTypes.SPELL_MOB, this.posX + this.rand.nextGaussian() * 0.6D,
						this.posY + this.height - 0.5D, this.posZ + this.rand.nextGaussian() * 0.6D, 0.21D, 0.21D, 0.21D);
			}
			if (--this.stunTick == 0) {
				this.roarTick = 20;
				this.playSound(SoundEvents.ENTITY_POLAR_BEAR_WARNING, 1.0F, 0.5F);
				this.world.setEntityState(this, (byte) 39);
			}
		}
		if (this.roarTick > 0) {
			this.motionX = this.motionZ = 0.0D;
			if (--this.roarTick == 10 && !this.world.isRemote) this.roar();
		}
		if (!this.world.isRemote && this.isCollidedHorizontally && this.world.getGameRules().getBoolean("mobGriefing")) {
			AxisAlignedBB bb = this.getEntityBoundingBox().expandXyz(0.2D);
			boolean broke = false;
			for (int x = MathHelper.floor(bb.minX); x <= MathHelper.floor(bb.maxX); ++x)
				for (int y = MathHelper.floor(bb.minY); y <= MathHelper.floor(bb.maxY); ++y)
					for (int z = MathHelper.floor(bb.minZ); z <= MathHelper.floor(bb.maxZ); ++z) {
						BlockPos p = new BlockPos(x, y, z);
						Material m = this.world.getBlockState(p).getMaterial();
						if (m == Material.LEAVES || m == Material.PLANTS || m == Material.VINE) broke = this.world.destroyBlock(p, true) || broke;
					}
			if (!broke && this.onGround) this.jump();
		}
	}

	/** 1.14 roar: knocks back and hurts everything nearby that isn't on the illagers' side. */
	private void roar() {
		for (net.minecraft.entity.EntityLivingBase e : this.world.getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class,
				this.getEntityBoundingBox().expandXyz(4.0D))) {
			if (e == this || e instanceof AbstractIllager || e instanceof EntityRavager) continue;
			e.attackEntityFrom(DamageSource.causeMobDamage(this), 6.0F);
			double dx = e.posX - this.posX, dz = e.posZ - this.posZ;
			double d = Math.max(dx * dx + dz * dz, 0.001D);
			e.addVelocity(dx / d * 4.0D, 0.2D, dz / d * 4.0D);
			e.velocityChanged = true;
		}
	}

	public void handleStatusUpdate(byte id) {
		if (id == 39) {
			this.stunTick = 0;
			this.roarTick = 20;
		} else if (id == 40) {
			this.stunTick = 40;
		} else if (id == 4) {
			this.attackTick = 10;
			this.playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK, 1.0F, 0.6F);
		} else {
			super.handleStatusUpdate(id);
		}
	}

	public boolean attackEntityAsMob(Entity e) {
		this.attackTick = 10;
		this.world.setEntityState(this, (byte) 4);
		this.playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK, 1.0F, 0.6F);
		boolean blocking = e instanceof EntityPlayer && ((EntityPlayer) e).isActiveItemStackBlocking();
		float before = e instanceof net.minecraft.entity.EntityLivingBase ? ((net.minecraft.entity.EntityLivingBase) e).getHealth() : 0.0F;
		boolean hit = super.attackEntityAsMob(e);
		if (blocking && ((net.minecraft.entity.EntityLivingBase) e).getHealth() >= before) {
			// 1.14: a ravager that hits a raised shield is stunned for 2 seconds, then roars
			this.stunTick = 40;
			this.world.setEntityState(this, (byte) 40);
			this.playSound(SoundEvents.ENTITY_POLAR_BEAR_WARNING, 1.0F, 0.6F);
			return hit;
		}
		if (hit) {
			double dx = e.posX - this.posX, dz = e.posZ - this.posZ;
			double d = Math.max(dx * dx + dz * dz, 0.001D);
			e.addVelocity(dx / d * 4.0D, 0.2D, dz / d * 4.0D);
			e.velocityChanged = true;
		}
		return hit;
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return false;
	}

	public double getMountedYOffset() {
		return 2.1D;
	}

	protected boolean canDespawn() {
		return !(this.getPassengers().size() > 0) && super.canDespawn();
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		this.entityDropItem(new ItemStack(Items.SADDLE), 0.0F);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_POLAR_BEAR_WARNING;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_IRONGOLEM_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_IRONGOLEM_DEATH;
	}

	protected float getSoundPitch() {
		return 0.6F;
	}

}
