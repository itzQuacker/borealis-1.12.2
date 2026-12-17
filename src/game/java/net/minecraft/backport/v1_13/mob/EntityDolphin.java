package net.minecraft.backport.v1_13.mob;

import net.minecraft.backport.core.BPWaterMob;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * 1.13 dolphin: friendly, swims alongside players who swim nearby, and bites
 * back when hit (the whole pod joins in).
 */
public class EntityDolphin extends BPWaterMob {

	public EntityDolphin(World world) {
		super(world);
		this.setSize(0.9F, 0.6F);
		this.experienceValue = 0;
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new EntityAIAttackMelee(this, 1.2D, true));
		this.tasks.addTask(2, new FollowSwimmer(this));
		this.tasks.addTask(5, new EntityAIWander(this, 1.0D, 10));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.2D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
	}

	public boolean attackEntityAsMob(Entity target) {
		boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
		if (hit) this.applyEnchantments(this, target);
		return hit;
	}

	/** Dolphins can stay out of water for a while (2 minutes) before drying out. */
	protected int maxAirOutOfWater() {
		return 2400;
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
		this.entityDropItem(new ItemStack(this.isBurning() ? Items.COOKED_FISH : Items.FISH, 1, 0), 0.0F);
	}

	public int getMaxSpawnedInChunk() {
		return 4;
	}

	protected SoundEvent getAmbientSound() {
		return this.isInWater() ? SoundEvents.ENTITY_SQUID_AMBIENT : null;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_SQUID_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SQUID_DEATH;
	}

	/** Swim along with a player who is swimming close by. */
	static class FollowSwimmer extends EntityAIBase {
		private final EntityDolphin dolphin;
		private EntityPlayer player;

		FollowSwimmer(EntityDolphin d) {
			this.dolphin = d;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			this.player = this.dolphin.world.getClosestPlayerToEntity(this.dolphin, 10.0D);
			return this.player != null && this.player.isInWater() && !this.player.isSpectator() && this.dolphin.getAttackTarget() == null;
		}

		public boolean continueExecuting() {
			return this.player != null && this.player.isInWater() && this.dolphin.getDistanceSqToEntity(this.player) < 256.0D;
		}

		public void updateTask() {
			this.dolphin.getLookHelper().setLookPositionWithEntity(this.player, 10.0F, 10.0F);
			if (this.dolphin.getDistanceSqToEntity(this.player) > 6.0D) this.dolphin.getNavigator().tryMoveToEntityLiving(this.player, 1.2D);
			else this.dolphin.getNavigator().clearPathEntity();
		}
	}
}
