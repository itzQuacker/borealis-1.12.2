package net.minecraft.backport.core;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.init.SoundEvents;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * A mob that lives in water (1.13 fish, dolphins): it paths through water like
 * the 1.12 guardian, doesn't sink, and out of water it flops about and runs out
 * of air.
 */
public abstract class BPWaterMob extends EntityCreature implements net.minecraft.entity.passive.IAnimals { // IAnimals: so the server sends it to players

	protected BPWaterMob(World world) {
		super(world);
		this.moveHelper = new SwimMoveHelper(this);
	}

	protected PathNavigate getNewNavigator(World world) {
		return new PathNavigateSwimmer(this, world);
	}

	/** The bucket this mob can be scooped into with a water bucket (null: none). */
	public net.minecraft.item.Item bpBucket() {
		return null;
	}

	protected boolean processInteract(net.minecraft.entity.player.EntityPlayer player, net.minecraft.util.EnumHand hand) {
		if (ItemMobBucket.scoop(this, player, hand, this.bpBucket())) return true;
		return super.processInteract(player, hand);
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean isPushedByWater() {
		return false;
	}

	/** Air in ticks out of water before it starts to suffocate. */
	protected int maxAirOutOfWater() {
		return 300;
	}

	public void onEntityUpdate() {
		int air = this.getAir();
		super.onEntityUpdate();
		if (this.isEntityAlive() && !this.isInWater()) {
			this.setAir(--air);
			if (air <= -20) {
				this.setAir(0);
				this.attackEntityFrom(DamageSource.drown, 2.0F);
			}
		} else {
			this.setAir(maxAirOutOfWater());
		}
	}

	public void onLivingUpdate() {
		if (!this.isInWater() && this.onGround && this.isCollidedVertically) {
			// flopping on land
			this.motionY += 0.4D;
			this.motionX += (this.rand.nextFloat() * 2.0F - 1.0F) * 0.05F;
			this.motionZ += (this.rand.nextFloat() * 2.0F - 1.0F) * 0.05F;
			this.onGround = false;
			this.isAirBorne = true;
			this.playSound(SoundEvents.ENTITY_GUARDIAN_FLOP, this.getSoundVolume(), this.getSoundPitch());
		}
		super.onLivingUpdate();
	}

	public void func_191986_a(float strafe, float up, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			this.func_191958_b(strafe, up, forward, 0.01F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;
			if (this.getAttackTarget() == null && this.getNavigator().noPath()) this.motionY -= 0.005D;
		} else {
			super.func_191986_a(strafe, up, forward);
		}
	}

	public float getBlockPathWeight(BlockPos pos) {
		return this.world.getBlockState(pos).getMaterial() == Material.WATER ? 10.0F : -100.0F;
	}

	public boolean getCanSpawnHere() {
		return this.world.getBlockState(new BlockPos(this)).getMaterial() == Material.WATER && this.posY > 40.0D;
	}

	public boolean isNotColliding() {
		return this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this);
	}

	protected boolean canDespawn() {
		return true;
	}

	/** Steers towards the path point in 3D (the 1.12 guardian's movement, without the guardian). */
	static class SwimMoveHelper extends EntityMoveHelper {

		private final BPWaterMob mob;

		SwimMoveHelper(BPWaterMob mob) {
			super(mob);
			this.mob = mob;
		}

		public void onUpdateMoveHelper() {
			if (this.action == EntityMoveHelper.Action.MOVE_TO && !this.mob.getNavigator().noPath() && this.mob.isInWater()) {
				double dx = this.posX - this.mob.posX, dy = this.posY - this.mob.posY, dz = this.posZ - this.mob.posZ;
				double dist = (double) MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
				if (dist < 1.0E-4D) {
					this.mob.setAIMoveSpeed(0.0F);
					return;
				}
				dy /= dist;
				float yaw = (float) (MathHelper.atan2(dz, dx) * (180D / Math.PI)) - 90.0F;
				this.mob.rotationYaw = this.limitAngle(this.mob.rotationYaw, yaw, 90.0F);
				this.mob.renderYawOffset = this.mob.rotationYaw;
				float speed = (float) (this.speed * this.mob.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
				this.mob.setAIMoveSpeed(this.mob.getAIMoveSpeed() + (speed - this.mob.getAIMoveSpeed()) * 0.125F);
				this.mob.motionY += (double) this.mob.getAIMoveSpeed() * dy * 0.1D;
				this.mob.rotationPitch = this.limitAngle(this.mob.rotationPitch, (float) (-Math.asin(dy) * (180D / Math.PI)), 5.0F);
			} else {
				this.mob.setAIMoveSpeed(0.0F);
			}
		}
	}
}
