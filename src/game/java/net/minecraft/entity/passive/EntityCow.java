package net.minecraft.entity.passive;

import net.minecraft.network.datasync.EntityDataManager;

import net.minecraft.network.datasync.DataSerializers;

import net.minecraft.network.datasync.DataParameter;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;

public class EntityCow extends EntityAnimal {
	// Borealis (1.21.5): temperate / warm / cold variant
	private static final DataParameter<Integer> BP_VARIANT = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);

	public int bpVariant() {
		return this.dataManager.get(BP_VARIANT).intValue();
	}

	public void bpSetVariant(int v) {
		this.dataManager.set(BP_VARIANT, Integer.valueOf(Math.max(0, Math.min(2, v))));
	}

	public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance d, @javax.annotation.Nullable net.minecraft.entity.IEntityLivingData data) {
		data = super.onInitialSpawn(d, data);
		this.bpSetVariant(net.minecraft.backport.v1_21.Spring.variantAt(this.world, new net.minecraft.util.math.BlockPos(this)));
		return data;
	}

	public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setString("variant", net.minecraft.backport.v1_21.Spring.NAMES[this.bpVariant()]);
	}

	public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.bpSetVariant(java.util.Arrays.asList(net.minecraft.backport.v1_21.Spring.NAMES).indexOf(compound.getString("variant")));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(BP_VARIANT, Integer.valueOf(0));
	}

	public EntityCow(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 1.4F);
	}

	public static void registerFixesCow(DataFixer fixer) {
		EntityLiving.registerFixesMob(fixer, EntityCow.class);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new EntityAITempt(this, 1.25D, Items.WHEAT, false));
		this.tasks.addTask(4, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.20000000298023224D);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_COW_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource p_184601_1_) {
		return SoundEvents.ENTITY_COW_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_COW_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(SoundEvents.ENTITY_COW_STEP, 0.15F, 1.0F);
	}

	/**
	 * Returns the volume for the sounds this mob makes.
	 */
	protected float getSoundVolume() {
		return 0.4F;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return LootTableList.ENTITIES_COW;
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack itemstack = player.getHeldItem(hand);

		if (itemstack.getItem() == Items.BUCKET && !player.capabilities.isCreativeMode && !this.isChild()) {
			player.playSound(SoundEvents.ENTITY_COW_MILK, 1.0F, 1.0F);
			itemstack.func_190918_g(1);

			if (itemstack.func_190926_b()) {
				player.setHeldItem(hand, new ItemStack(Items.MILK_BUCKET));
			} else if (!player.inventory.addItemStackToInventory(new ItemStack(Items.MILK_BUCKET))) {
				player.dropItem(new ItemStack(Items.MILK_BUCKET), false);
			}

			return true;
		} else {
			return super.processInteract(player, hand);
		}
	}

	public EntityCow createChild(EntityAgeable ageable) {
		EntityCow c = new EntityCow(this.world);
		c.bpSetVariant(ageable instanceof EntityCow && this.rand.nextBoolean() ? ((EntityCow) ageable).bpVariant() : this.bpVariant());
		return c;
	}

	public float getEyeHeight() {
		return this.isChild() ? this.height : 1.3F;
	}
}
