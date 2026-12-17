package net.minecraft.backport.v1_13.mob;

import javax.annotation.Nullable;
import net.minecraft.backport.core.BPWaterMob;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * 1.13 tropical fish: two body shapes, six patterns and two of the 16 dye colours
 * (body and pattern), stored the 1.13 way in one number:
 * shape | pattern << 8 | body colour << 16 | pattern colour << 24.
 */
public class EntityTropicalFish extends BPWaterMob {

	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT);

	public EntityTropicalFish(World world) {
		super(world);
		this.setSize(0.5F, 0.4F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(VARIANT, Integer.valueOf(0));
	}

	public int getVariant() {
		return ((Integer) this.dataManager.get(VARIANT)).intValue();
	}

	public int shape() {
		return getVariant() & 1;
	}

	public int pattern() {
		return (getVariant() >> 8) & 255;
	}

	public int bodyColour() {
		return (getVariant() >> 16) & 15;
	}

	public int patternColour() {
		return (getVariant() >> 24) & 15;
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData data) {
		data = super.onInitialSpawn(difficulty, data);
		int body = this.rand.nextInt(16), pat = this.rand.nextInt(16);
		this.dataManager.set(VARIANT, Integer.valueOf(this.rand.nextInt(2) | this.rand.nextInt(6) << 8 | body << 16 | pat << 24));
		return data;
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
		this.entityDropItem(new ItemStack(Items.FISH, 1, 2), 0.0F);
	}

	public int getMaxSpawnedInChunk() {
		return 8;
	}

	public void writeEntityToNBT(NBTTagCompound c) {
		super.writeEntityToNBT(c);
		c.setInteger("Variant", getVariant());
	}

	public void readEntityFromNBT(NBTTagCompound c) {
		super.readEntityFromNBT(c);
		this.dataManager.set(VARIANT, Integer.valueOf(c.getInteger("Variant")));
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_GUARDIAN_FLOP;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_GUARDIAN_FLOP;
	}

	public net.minecraft.item.Item bpBucket() {
		return net.minecraft.backport.v1_13.Backport113.TROPICAL_FISH_BUCKET;
	}
}
