package net.minecraft.backport.v1_14.mob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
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
 * 1.14 panda: lives in jungles, comes in seven personalities (normal, lazy,
 * worried, playful, brown, weak, aggressive). Tempted and bred with bamboo (and
 * they still take sugar cane). Aggressive pandas hit back.
 */
public class EntityPanda extends EntityAnimal {

	public static final String[] GENES = { "normal", "lazy", "worried", "playful", "brown", "weak", "aggressive" };
	private static final DataParameter<Integer> GENE = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);

	public EntityPanda(World world) {
		super(world);
		this.setSize(1.3F, 1.25F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(GENE, Integer.valueOf(0));
	}

	public int getGene() {
		return this.dataManager.get(GENE).intValue();
	}

	public void setGene(int g) {
		this.dataManager.set(GENE, Integer.valueOf(Math.max(0, Math.min(6, g))));
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D) {
			public boolean shouldExecute() {
				return EntityPanda.this.getGene() != 6 && super.shouldExecute();
			}
		});
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new EntityAIAttackMelee(this, 1.2D, true));
		java.util.Set<net.minecraft.item.Item> food = new java.util.HashSet<net.minecraft.item.Item>();
		food.add(Items.REEDS);
		if (net.minecraft.backport.v1_14.Backport114.BAMBOO != null) food.add(net.minecraft.item.Item.getItemFromBlock(net.minecraft.backport.v1_14.Backport114.BAMBOO));
		this.tasks.addTask(4, new EntityAITempt(this, 1.0D, false, food));
		this.tasks.addTask(5, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, this.getGene() == 1 ? 0.5D : 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true) {
			public boolean shouldExecute() {
				return EntityPanda.this.getGene() == 6 && super.shouldExecute();
			}
		});
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.15D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6.0D);
	}

	public boolean attackEntityAsMob(Entity e) {
		return e.attackEntityFrom(DamageSource.causeMobDamage(this), (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, IEntityLivingData data) {
		data = super.onInitialSpawn(difficulty, data);
		int r = this.rand.nextInt(100);
		// rough 1.14 odds: brown and weak are rare recessive genes
		this.setGene(r < 50 ? 0 : r < 60 ? 1 : r < 70 ? 2 : r < 80 ? 3 : r < 82 ? 4 : r < 90 ? 5 : 6);
		return data;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Items.REEDS || (net.minecraft.backport.v1_14.Backport114.BAMBOO != null
				&& stack.getItem() == net.minecraft.item.Item.getItemFromBlock(net.minecraft.backport.v1_14.Backport114.BAMBOO));
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		EntityPanda p = new EntityPanda(this.world);
		int g = this.rand.nextBoolean() ? this.getGene() : (mate instanceof EntityPanda ? ((EntityPanda) mate).getGene() : 0);
		p.setGene(this.rand.nextInt(32) == 0 ? this.rand.nextInt(7) : g);
		return p;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setString("MainGene", GENES[this.getGene()]);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		String g = tag.getString("MainGene");
		for (int i = 0; i < GENES.length; i++) if (GENES[i].equals(g)) this.setGene(i);
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_POLAR_BEAR_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_POLAR_BEAR_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_POLAR_BEAR_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * 1.3F;
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		if (net.minecraft.backport.v1_14.Backport114.BAMBOO != null) this.entityDropItem(new ItemStack(net.minecraft.backport.v1_14.Backport114.BAMBOO), 0.0F);
	}

}
