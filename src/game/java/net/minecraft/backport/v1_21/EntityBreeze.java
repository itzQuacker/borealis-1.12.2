package net.minecraft.backport.v1_21;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * 1.21 breeze: lives in trial chambers. It leaps about and shoots wind charges that
 * knock you back; arrows and other projectiles bounce off it (only melee hurts it).
 * It takes no fall damage and drops breeze rods.
 */
public class EntityBreeze extends EntityMob {

	int shootCooldown, jumpCooldown;

	public EntityBreeze(World world) {
		super(world);
		this.setSize(0.6F, 1.77F);
		this.experienceValue = 10;
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new AIBreeze());
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.6D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.63D * 0.4D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1.0D);
	}

	public boolean attackEntityFrom(DamageSource src, float amt) {
		if (src.isProjectile()) { // projectiles bounce off
			this.playSound(BPSounds.get("entity.breeze.deflect"), 1.0F, 1.0F);
			return false;
		}
		return super.attackEntityFrom(src, amt);
	}

	public void fall(float d, float m) {
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote && this.rand.nextInt(3) == 0)
			this.world.spawnParticle(EnumParticleTypes.CLOUD, this.posX + (this.rand.nextDouble() - 0.5D) * 0.6D, this.posY + 0.1D,
					this.posZ + (this.rand.nextDouble() - 0.5D) * 0.6D, 0, 0.02D, 0);
		if (this.shootCooldown > 0) this.shootCooldown--;
		if (this.jumpCooldown > 0) this.jumpCooldown--;
	}

	protected void dropFewItems(boolean hit, int looting) {
		int n = 1 + this.rand.nextInt(2 + looting);
		if (Backport121.BREEZE_ROD != null) this.entityDropItem(new ItemStack(Backport121.BREEZE_ROD, n), 0.0F);
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get("entity.breeze.idle_ground");
	}

	protected SoundEvent getHurtSound(DamageSource s) {
		return BPSounds.get("entity.breeze.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.breeze.death");
	}

	/** Keeps 4-10 blocks from its target, leaps now and then, and shoots wind charges. */
	class AIBreeze extends EntityAIBase {
		AIBreeze() {
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntityLivingBase t = EntityBreeze.this.getAttackTarget();
			return t != null && t.isEntityAlive();
		}

		public void updateTask() {
			EntityBreeze b = EntityBreeze.this;
			EntityLivingBase t = b.getAttackTarget();
			if (t == null) return;
			b.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);
			double d = b.getDistanceSqToEntity(t);
			boolean sees = b.getEntitySenses().canSee(t);
			if (d > 100.0D || !sees) b.getNavigator().tryMoveToEntityLiving(t, 1.2D);
			else if (d < 16.0D && b.onGround && b.jumpCooldown <= 0) { // too close: leap away
				double dx = b.posX - t.posX, dz = b.posZ - t.posZ, l = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
				b.motionX = dx / l * 0.7D;
				b.motionZ = dz / l * 0.7D;
				b.motionY = 0.8D;
				b.jumpCooldown = 20;
				b.playSound(BPSounds.get("entity.breeze.jump"), 1.0F, 1.0F);
			} else b.getNavigator().clearPathEntity();
			if (b.onGround && b.jumpCooldown <= 0 && b.rand.nextInt(60) == 0) { // and sometimes just leaps
				float yaw = b.rand.nextFloat() * (float) Math.PI * 2;
				b.motionX = MathHelper.cos(yaw) * 0.5D;
				b.motionZ = MathHelper.sin(yaw) * 0.5D;
				b.motionY = 0.9D;
				b.jumpCooldown = 30;
			}
			if (sees && d < 20 * 20 && b.shootCooldown <= 0) {
				EntityWindCharge c = new EntityWindCharge(b.world, b);
				double dx = t.posX - b.posX, dy = t.posY + t.height * 0.4D - (b.posY + b.getEyeHeight() - 0.1D), dz = t.posZ - b.posZ;
				c.setThrowableHeading(dx, dy, dz, 0.7F, 5.0F);
				b.world.spawnEntityInWorld(c);
				b.playSound(BPSounds.get("entity.breeze.shoot"), 1.5F, 1.0F);
				b.shootCooldown = 40 + b.rand.nextInt(20);
			}
		}
	}
}
