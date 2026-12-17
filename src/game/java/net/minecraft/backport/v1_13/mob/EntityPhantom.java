package net.minecraft.backport.v1_13.mob;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * 1.13 phantom: an undead flyer that comes for players who haven't slept in
 * three days. It circles high above, then swoops down to bite and climbs away
 * again. Burns in daylight; drops phantom membrane.
 */
public class EntityPhantom extends EntityLiving implements IMob {

	private Vec3d orbitCentre;
	private float orbitAngle, orbitRadius = 12.0F, orbitHeight = 18.0F;
	private int swoopCooldown = 100;
	private boolean swooping;
	private EntityPlayer target;

	public EntityPhantom(World world) {
		super(world);
		this.setSize(0.9F, 0.5F);
		this.experienceValue = 5;
		this.setNoGravity(true);
		this.orbitAngle = this.rand.nextFloat() * 6.2831855F;
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.UNDEAD;
	}

	public void fall(float distance, float damageMultiplier) {
	}

	protected void updateFallState(double y, boolean onGroundIn, net.minecraft.block.state.IBlockState state, BlockPos pos) {
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) return;
		// burn in daylight, like other undead
		if (this.world.isDaytime()) {
			float b = this.getBrightness();
			if (b > 0.5F && this.world.canSeeSky(new BlockPos(this)) && this.rand.nextFloat() * 30.0F < (b - 0.4F) * 2.0F) this.setFire(8);
		}
		if (this.orbitCentre == null) this.orbitCentre = new Vec3d(this.posX, this.posY, this.posZ);
		if (this.target == null || !this.target.isEntityAlive() || this.target.isSpectator() || this.target.capabilities.isCreativeMode
				|| this.getDistanceSqToEntity(this.target) > 64 * 64) {
			this.target = this.world.getNearestAttackablePlayer(this, 64.0D, 64.0D);
			this.swooping = false;
		}
		Vec3d goal;
		double speed;
		if (this.target != null) {
			this.orbitCentre = new Vec3d(this.target.posX, this.target.posY, this.target.posZ);
			if (!this.swooping && --this.swoopCooldown <= 0) {
				this.swooping = true;
			}
		}
		if (this.swooping && this.target != null) {
			goal = new Vec3d(this.target.posX, this.target.posY + this.target.height * 0.5D, this.target.posZ);
			speed = 0.6D;
			if (this.getEntityBoundingBox().expandXyz(0.2D).intersectsWith(this.target.getEntityBoundingBox())) {
				this.attackEntityAsMob(this.target);
				this.swooping = false;
				this.swoopCooldown = 60 + this.rand.nextInt(100);
			} else if (this.isCollidedHorizontally || this.hurtTime > 0) {
				this.swooping = false;
				this.swoopCooldown = 20;
			}
		} else {
			this.orbitAngle += 0.05F;
			goal = this.orbitCentre.addVector(MathHelper.cos(this.orbitAngle) * this.orbitRadius, this.orbitHeight, MathHelper.sin(this.orbitAngle) * this.orbitRadius);
			speed = 0.3D;
		}
		double dx = goal.xCoord - this.posX, dy = goal.yCoord - this.posY, dz = goal.zCoord - this.posZ;
		double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (d > 0.01D) {
			this.motionX += (dx / d * speed - this.motionX) * 0.1D;
			this.motionY += (dy / d * speed - this.motionY) * 0.1D;
			this.motionZ += (dz / d * speed - this.motionZ) * 0.1D;
		}
		this.rotationYaw = -((float) MathHelper.atan2(this.motionX, this.motionZ)) * (180F / (float) Math.PI);
		this.renderYawOffset = this.rotationYaw;
		this.rotationPitch = (float) (-MathHelper.atan2(this.motionY, Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ)) * (180D / Math.PI));
	}

	public void func_191986_a(float strafe, float up, float forward) {
		this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
		this.motionX *= 0.95D;
		this.motionY *= 0.95D;
		this.motionZ *= 0.95D;
	}

	public boolean attackEntityAsMob(net.minecraft.entity.Entity e) {
		boolean hit = e.attackEntityFrom(DamageSource.causeMobDamage(this), (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
		if (hit) this.applyEnchantments(this, e);
		return hit;
	}

	public boolean getCanSpawnHere() {
		return this.world.getDifficulty() != EnumDifficulty.PEACEFUL;
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
		if (net.minecraft.backport.v1_13.Backport113.PHANTOM_MEMBRANE == null) return;
		int n = this.rand.nextInt(2 + looting);
		if (n > 0) this.entityDropItem(new ItemStack(net.minecraft.backport.v1_13.Backport113.PHANTOM_MEMBRANE, n), 0.0F);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_VEX_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_VEX_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VEX_DEATH;
	}

	protected float getSoundPitch() {
		return 0.6F + this.rand.nextFloat() * 0.2F;
	}

	public void writeEntityToNBT(NBTTagCompound c) {
		super.writeEntityToNBT(c);
	}

	public boolean isInRangeToRenderDist(double distance) {
		return true;
	}
}
