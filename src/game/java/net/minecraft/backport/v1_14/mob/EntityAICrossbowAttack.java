package net.minecraft.backport.v1_14.mob;

import net.minecraft.backport.v1_14.ItemCrossbow;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.EnumHand;

/** 1.14 RangedCrossbowAttackGoal: pull the crossbow back, wait a moment, shoot, repeat. */
public class EntityAICrossbowAttack extends EntityAIBase {

	enum State {
		UNCHARGED, CHARGING, CHARGED, READY
	}

	private final EntityPillager mob;
	private final double speed;
	private final float maxDistSq;
	private State state = State.UNCHARGED;
	private int seeTime, wait, repath;

	public EntityAICrossbowAttack(EntityPillager mob, double speed, float range) {
		this.mob = mob;
		this.speed = speed;
		this.maxDistSq = range * range;
		this.setMutexBits(3);
	}

	private boolean holding() {
		return this.mob.getHeldItemMainhand().getItem() instanceof ItemCrossbow;
	}

	public boolean shouldExecute() {
		EntityLivingBase t = this.mob.getAttackTarget();
		return t != null && t.isEntityAlive() && this.holding();
	}

	public boolean continueExecuting() {
		return this.shouldExecute();
	}

	public void resetTask() {
		this.mob.setSwingingArms(false);
		this.mob.setAttackTarget(null);
		this.seeTime = 0;
		if (this.mob.isHandActive()) {
			this.mob.resetActiveHand();
			this.mob.setCharging(false);
		}
		this.state = ItemCrossbow.isCharged(this.mob.getHeldItemMainhand()) ? State.CHARGED : State.UNCHARGED;
	}

	public void updateTask() {
		EntityLivingBase t = this.mob.getAttackTarget();
		if (t == null) return;
		this.mob.setSwingingArms(true);
		boolean see = this.mob.getEntitySenses().canSee(t);
		if (see != this.seeTime > 0) this.seeTime = 0;
		this.seeTime += see ? 1 : -1;
		double d = this.mob.getDistanceSq(t.posX, t.getEntityBoundingBox().minY, t.posZ);
		boolean approach = (d > this.maxDistSq || this.seeTime < 5) && this.wait == 0;
		if (approach) {
			if (--this.repath <= 0) {
				this.mob.getNavigator().tryMoveToEntityLiving(t, this.state == State.UNCHARGED ? this.speed : this.speed * 0.5D);
				this.repath = 10 + this.mob.getRNG().nextInt(10);
			}
		} else {
			this.repath = 0;
			this.mob.getNavigator().clearPathEntity();
		}
		this.mob.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);
		if (this.state == State.UNCHARGED) {
			if (ItemCrossbow.isCharged(this.mob.getHeldItemMainhand())) {
				this.state = State.CHARGED;
				this.wait = 20 + this.mob.getRNG().nextInt(20);
			} else if (!approach) {
				this.mob.setActiveHand(EnumHand.MAIN_HAND);
				this.state = State.CHARGING;
				this.mob.setCharging(true);
			}
		} else if (this.state == State.CHARGING) {
			if (!this.mob.isHandActive()) this.state = State.UNCHARGED;
			if (this.mob.getItemInUseMaxCount() >= ItemCrossbow.chargeTime(this.mob.getActiveItemStack())) {
				this.mob.stopActiveHand(); // loads the crossbow (ItemCrossbow.onPlayerStoppedUsing)
				this.state = State.CHARGED;
				this.wait = 20 + this.mob.getRNG().nextInt(20);
				this.mob.setCharging(false);
			}
		} else if (this.state == State.CHARGED) {
			if (--this.wait <= 0) {
				this.wait = 0;
				this.state = State.READY;
			}
		} else if (this.state == State.READY && see) {
			this.mob.attackEntityWithRangedAttack(t, 1.0F);
			this.state = State.UNCHARGED;
		}
	}
}
