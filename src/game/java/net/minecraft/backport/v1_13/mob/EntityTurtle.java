package net.minecraft.backport.v1_13.mob;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.13 turtle: slow on the beach, quick in the water, breathes under water. Breeds
 * with seagrass; a baby that grows up drops a scute (5 make a turtle shell).
 */
public class EntityTurtle extends EntityAnimal {

	public EntityTurtle(World world) {
		super(world);
		this.setSize(1.2F, 0.4F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAIPanic(this, 1.2D));
		this.tasks.addTask(1, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(2, new EntityAITempt(this, 1.1D, Item.getItemFromBlock(net.minecraft.backport.v1_13.Backport113.SEAGRASS), false));
		this.tasks.addTask(3, new EntityAIFollowParent(this, 1.1D));
		this.tasks.addTask(5, new EntityAIWander(this, 1.0D, 40));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
	}

	public void func_191986_a(float strafe, float up, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			// paddle along quickly and don't sink
			this.func_191958_b(strafe, up, forward, 0.1F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;
			if (this.world.getBlockState(new BlockPos(this).up()).getMaterial() == Material.WATER) this.motionY += 0.004D;
		} else {
			super.func_191986_a(strafe, up, forward);
		}
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean isPushedByWater() {
		return false;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return net.minecraft.backport.v1_13.Backport113.SEAGRASS != null && stack.getItem() == Item.getItemFromBlock(net.minecraft.backport.v1_13.Backport113.SEAGRASS);
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		return new EntityTurtle(this.world);
	}

	protected void onGrowingAdult() {
		super.onGrowingAdult();
		if (!this.world.isRemote && net.minecraft.backport.v1_13.Backport113.SCUTE != null) this.entityDropItem(new ItemStack(net.minecraft.backport.v1_13.Backport113.SCUTE), 1.0F);
	}

	public boolean getCanSpawnHere() {
		BlockPos p = new BlockPos(this);
		return this.world.getBlockState(p.down()).getBlock() == Blocks.SAND && this.world.getLight(p) > 8 && super.getCanSpawnHere();
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
		int n = this.rand.nextInt(3);
		if (n > 0 && net.minecraft.backport.v1_13.Backport113.SEAGRASS != null) this.entityDropItem(new ItemStack(net.minecraft.backport.v1_13.Backport113.SEAGRASS, n), 0.0F);
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_SHULKER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SHULKER_DEATH;
	}
}
