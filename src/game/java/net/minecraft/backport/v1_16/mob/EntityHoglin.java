package net.minecraft.backport.v1_16.mob;

import net.minecraft.backport.v1_16.Backport116;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * 1.16 hoglin: a hostile nether boar of the crimson forests. Its headbutt tosses
 * you into the air; it's scared of warped fungus, breeds with crimson fungus and
 * turns into a zoglin if taken out of the nether.
 */
public class EntityHoglin extends EntityAnimal implements IMob {

	private int attackTimer;
	private int timeOutsideNether;

	public EntityHoglin(World world) {
		super(world);
		this.setSize(1.3964844F, 1.4F);
		this.experienceValue = 5;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIAvoidWarped(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 1.4D) {
			public boolean shouldExecute() {
				return EntityHoglin.this.isChild() && super.shouldExecute();
			}
		});
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new EntityAIAttackMelee(this, 1.0D, true) {
			public boolean shouldExecute() {
				return !EntityHoglin.this.isChild() && super.shouldExecute();
			}
		});
		this.tasks.addTask(4, new EntityAIFollowParent(this, 0.6D));
		this.tasks.addTask(6, new EntityAIWander(this, 0.4D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true) {
			public boolean shouldExecute() {
				return !EntityHoglin.this.isChild() && EntityHoglin.this.world.getDifficulty() != EnumDifficulty.PEACEFUL && super.shouldExecute();
			}
		});
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6.0D);
	}

	public int getAttackTimer() {
		return this.attackTimer;
	}

	/** The 1.16 hoglin headbutt, shared with the zoglin. */
	static boolean headbutt(EntityLivingBase self, Entity target) {
		float dmg = (float) self.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
		float f = !self.isChild() && (int) dmg > 0 ? dmg / 2.0F + self.getRNG().nextInt((int) dmg) : dmg;
		boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(self), f);
		if (hit && target instanceof EntityLivingBase) {
			EntityLivingBase t = (EntityLivingBase) target;
			double resist = t.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
			double k = 1.0D - resist;
			if (k > 0.0D) {
				double dx = t.posX - self.posX, dz = t.posZ - self.posZ;
				float spin = (float) (self.getRNG().nextInt(21) - 10) * (float) Math.PI / 180F;
				double len = Math.max(Math.sqrt(dx * dx + dz * dz), 0.001D);
				double nx = dx / len, nz = dz / len;
				double rx = nx * Math.cos(spin) - nz * Math.sin(spin), rz = nx * Math.sin(spin) + nz * Math.cos(spin);
				double s = k * (self.getRNG().nextFloat() * 0.5F + 0.2F);
				t.addVelocity(rx * s, k * self.getRNG().nextFloat() * 0.5F + 0.15D, rz * s);
				t.velocityChanged = true;
			}
		}
		return hit;
	}

	public boolean attackEntityAsMob(Entity e) {
		this.attackTimer = 10;
		this.world.setEntityState(this, (byte) 4);
		this.playSound(SoundEvents.ENTITY_POLAR_BEAR_WARNING, 1.0F, 0.7F);
		return headbutt(this, e);
	}

	public void handleStatusUpdate(byte id) {
		if (id == 4) this.attackTimer = 10;
		else super.handleStatusUpdate(id);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.attackTimer > 0) --this.attackTimer;
		if (!this.world.isRemote && this.world.provider.getDimensionType() != DimensionType.NETHER && !this.isAIDisabled()) {
			if (++this.timeOutsideNether > 300) convert(this, new EntityZoglin(this.world));
		}
	}

	static void convert(EntityLivingBase from, net.minecraft.entity.EntityLiving to) {
		to.setLocationAndAngles(from.posX, from.posY, from.posZ, from.rotationYaw, from.rotationPitch);
		if (from.isChild() && to instanceof EntityZoglin) ((EntityZoglin) to).setChildFlag(true);
		if (from.hasCustomName()) to.setCustomNameTag(from.getCustomNameTag());
		to.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.NAUSEA, 200, 0));
		from.world.spawnEntityInWorld(to);
		from.playSound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1.0F, 0.6F);
		from.setDead();
	}

	public boolean getCanSpawnHere() {
		BlockPos below = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ).down();
		return Backport116.CRIMSON_NYLIUM != null && this.world.getBlockState(below).getBlock() == Backport116.CRIMSON_NYLIUM
				&& this.world.getDifficulty() != EnumDifficulty.PEACEFUL;
	}

	public int getMaxSpawnedInChunk() {
		return 4;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return Backport116.CRIMSON_FUNGUS != null && stack.getItem() == Item.getItemFromBlock(Backport116.CRIMSON_FUNGUS);
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		return new EntityHoglin(this.world);
	}

	protected boolean canDespawn() {
		return !this.isInLove() && !this.hasCustomName();
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("TimeInOverworld", this.timeOutsideNether);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.timeOutsideNether = tag.getInteger("TimeInOverworld");
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		int n = 2 + this.rand.nextInt(3 + looting);
		this.dropItem(this.isBurning() ? Items.COOKED_PORKCHOP : Items.PORKCHOP, n);
		if (this.rand.nextInt(2 + looting) > 0) this.dropItem(Items.LEATHER, 1);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_PIG_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_PIG_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_PIG_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * 0.55F;
	}

	/** Runs away from warped fungus (and nether portals/respawn anchors in vanilla). */
	static class AIAvoidWarped extends EntityAIBase {
		private final EntityCreature mob;
		private BlockPos scary;
		private Vec3d target;

		AIAvoidWarped(EntityCreature mob) {
			this.mob = mob;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (Backport116.WARPED_FUNGUS == null || this.mob.ticksExisted % 10 != 0) return false;
			this.scary = null;
			BlockPos c = new BlockPos(this.mob);
			Block w = Backport116.WARPED_FUNGUS;
			for (BlockPos p : BlockPos.getAllInBox(c.add(-7, -3, -7), c.add(7, 3, 7))) {
				if (this.mob.world.getBlockState(p).getBlock() == w) {
					this.scary = p;
					break;
				}
			}
			if (this.scary == null) return false;
			this.target = RandomPositionGenerator.findRandomTargetBlockAwayFrom(this.mob, 16, 7, new Vec3d(this.scary));
			return this.target != null;
		}

		public boolean continueExecuting() {
			return !this.mob.getNavigator().noPath();
		}

		public void startExecuting() {
			this.mob.setAttackTarget(null);
			this.mob.getNavigator().tryMoveToXYZ(this.target.xCoord, this.target.yCoord, this.target.zCoord, 1.3D);
		}
	}

}
