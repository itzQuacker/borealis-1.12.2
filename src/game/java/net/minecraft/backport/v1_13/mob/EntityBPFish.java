package net.minecraft.backport.v1_13.mob;

import net.minecraft.backport.core.BPWaterMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** 1.13 cod and salmon: small schools that swim about and dart away from players. They drop raw fish. */
public class EntityBPFish extends BPWaterMob {

	/** 1.12 fish metadata: 0 cod, 1 salmon. */
	private final int fishMeta;

	public EntityBPFish(World world, int fishMeta) {
		super(world);
		this.fishMeta = fishMeta;
		this.setSize(fishMeta == 1 ? 0.7F : 0.5F, fishMeta == 1 ? 0.4F : 0.3F);
		this.experienceValue = 1;
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class, 8.0F, 1.6D, 1.4D));
		this.tasks.addTask(4, new EntityAIWander(this, 1.0D, 20));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(3.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.7D);
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
		this.entityDropItem(new ItemStack(this.isBurning() ? Items.COOKED_FISH : Items.FISH, 1, fishMeta), 0.0F);
		if (this.rand.nextInt(20) == 0) this.entityDropItem(new ItemStack(Items.DYE, 1, 15), 0.0F); // bone meal
	}

	public int getMaxSpawnedInChunk() {
		return 8;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_GUARDIAN_FLOP;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_GUARDIAN_FLOP;
	}

	protected float getSoundVolume() {
		return 0.4F;
	}

	public boolean isSalmon() {
		return fishMeta == 1;
	}

	public net.minecraft.item.Item bpBucket() {
		return this.isSalmon() ? net.minecraft.backport.v1_13.Backport113.SALMON_BUCKET : net.minecraft.backport.v1_13.Backport113.COD_BUCKET;
	}

	public static class Cod extends EntityBPFish {
		public Cod(World world) {
			super(world, 0);
		}
	}

	public static class Salmon extends EntityBPFish {
		public Salmon(World world) {
			super(world, 1);
		}
	}
}
