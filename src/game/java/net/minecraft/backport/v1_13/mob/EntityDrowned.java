package net.minecraft.backport.v1_13.mob;

import net.minecraft.block.material.Material;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * 1.13 drowned: an underwater zombie. It walks the sea floor instead of floating
 * up, rises towards targets above it, isn't pushed by currents, and spawns in
 * dark ocean and river water.
 */
public class EntityDrowned extends EntityZombie {

	public EntityDrowned(World world) {
		super(world);
	}

	/** The zombie's AI minus its "swim to the surface" task: drowned stay down and walk the bottom. */
	protected void initEntityAI() {
		this.tasks.addTask(2, new net.minecraft.entity.ai.EntityAIZombieAttack(this, 1.0D, false));
		this.tasks.addTask(5, new net.minecraft.entity.ai.EntityAIMoveTowardsRestriction(this, 1.0D));
		this.tasks.addTask(7, new net.minecraft.entity.ai.EntityAIWander(this, 1.0D));
		this.tasks.addTask(8, new net.minecraft.entity.ai.EntityAIWatchClosest(this, net.minecraft.entity.player.EntityPlayer.class, 8.0F));
		this.tasks.addTask(8, new net.minecraft.entity.ai.EntityAILookIdle(this));
		this.applyEntityAI();
	}

	public void onLivingUpdate() {
		if (this.isInWater() && this.getAttackTarget() != null) {
			double dy = this.getAttackTarget().posY - this.posY;
			if (dy > 0.5D) this.motionY += 0.04D; // swim up to someone above
			double dx = this.getAttackTarget().posX - this.posX, dz = this.getAttackTarget().posZ - this.posZ;
			double d = Math.sqrt(dx * dx + dz * dz);
			if (d > 0.5D && dy > 1.0D) {
				this.motionX += dx / d * 0.012D;
				this.motionZ += dz / d * 0.012D;
			}
		}
		super.onLivingUpdate();
	}

	public boolean isPushedByWater() {
		return false;
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this);
		return this.world.getDifficulty() != EnumDifficulty.PEACEFUL && this.world.getBlockState(pos).getMaterial() == Material.WATER
				&& this.world.getLight(pos) < 8 && this.posY < this.world.getSeaLevel() - 3;
	}

	protected boolean func_190730_o() {
		return !this.isInWater();
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
		int n = this.rand.nextInt(3 + looting);
		if (n > 0) this.entityDropItem(new ItemStack(Items.ROTTEN_FLESH, n), 0.0F);
		if (wasRecentlyHit && this.rand.nextInt(100) < 11 + looting) this.entityDropItem(new ItemStack(Items.GOLD_INGOT), 0.0F);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_ZOMBIE_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_ZOMBIE_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_ZOMBIE_DEATH;
	}

	protected float getSoundPitch() {
		return 0.8F + this.rand.nextFloat() * 0.2F;
	}
}
