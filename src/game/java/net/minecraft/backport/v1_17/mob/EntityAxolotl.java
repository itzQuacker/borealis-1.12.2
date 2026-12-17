package net.minecraft.backport.v1_17.mob;

import net.minecraft.backport.core.ItemMobBucket;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * 1.17 axolotl: lives in (lush cave) water, hunts fish, squid and drowned, plays dead
 * to heal when badly hurt, dries out after 5 minutes on land, and helps players fight:
 * when it kills something near you, you get Regeneration. Breed with a bucket of
 * tropical fish; pick up with a water bucket. Five colours, blue is rare (1 in 1200 babies).
 */
public class EntityAxolotl extends EntityAnimal {

	public static final String[] VARIANTS = { "lucy", "wild", "gold", "cyan", "blue" };
	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Boolean> PLAYING_DEAD = EntityDataManager.<Boolean>createKey(14, DataSerializers.BOOLEAN);
	private int moist = 6000, deadTicks;

	public EntityAxolotl(World world) {
		super(world);
		this.setSize(0.75F, 0.42F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(VARIANT, Integer.valueOf(0));
		this.dataManager.register(PLAYING_DEAD, Boolean.FALSE);
	}

	public int getVariant() {
		return Math.max(0, Math.min(4, this.dataManager.get(VARIANT).intValue()));
	}

	public void setVariant(int v) {
		this.dataManager.set(VARIANT, Integer.valueOf(v));
	}

	public boolean isPlayingDead() {
		return this.dataManager.get(PLAYING_DEAD).booleanValue();
	}

	static boolean prey(EntityLivingBase e) {
		return e.isInWater() && (e instanceof EntitySquid || e instanceof EntityGuardian || e instanceof net.minecraft.backport.v1_13.mob.EntityDrowned
				|| e instanceof net.minecraft.backport.v1_13.mob.EntityBPFish || e instanceof net.minecraft.backport.v1_13.mob.EntityTropicalFish
				|| e instanceof net.minecraft.backport.v1_13.mob.EntityPufferfish);
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new EntityAIMate(this, 0.2D));
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, true));
		this.tasks.addTask(3, new EntityAITempt(this, 1.1D, false, java.util.Collections.<Item>singleton(net.minecraft.backport.v1_13.Backport113.TROPICAL_FISH_BUCKET)));
		this.tasks.addTask(4, new EntityAIFollowParent(this, 1.1D));
		this.tasks.addTask(6, new EntityAIWander(this, 1.0D, 60));
		this.tasks.addTask(8, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<EntityLivingBase>(this, EntityLivingBase.class, 10, true, false, e -> prey(e)));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean isPushedByWater() {
		return false;
	}

	public boolean attackEntityAsMob(Entity e) {
		boolean hit = e.attackEntityFrom(DamageSource.causeMobDamage(this), 2.0F);
		if (hit && e instanceof EntityLivingBase && ((EntityLivingBase) e).getHealth() <= 0.0F && !this.world.isRemote) {
			// helping a player: they get Regeneration and lose Mining Fatigue
			for (EntityPlayer p : this.world.getEntitiesWithinAABB(EntityPlayer.class, this.getEntityBoundingBox().expandXyz(20.0D))) {
				p.removePotionEffect(MobEffects.MINING_FATIGUE);
				p.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, 100, 0));
			}
		}
		return hit;
	}

	public boolean attackEntityFrom(DamageSource src, float amount) {
		boolean r = super.attackEntityFrom(src, amount);
		if (r && !this.world.isRemote && this.isInWater() && !this.isPlayingDead() && this.getHealth() < this.getMaxHealth() / 2.0F
				&& this.rand.nextInt(3) < 2 && this.getHealth() > 0.0F) {
			this.dataManager.set(PLAYING_DEAD, Boolean.TRUE);
			this.deadTicks = 200;
			this.setAttackTarget(null);
			this.getNavigator().clearPathEntity();
			this.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, 200, 0));
		}
		return r;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) return;
		if (this.isPlayingDead() && --this.deadTicks <= 0) this.dataManager.set(PLAYING_DEAD, Boolean.FALSE);
		if (this.isWet()) this.moist = 6000;
		else if (--this.moist < 0 && this.ticksExisted % 20 == 0) this.attackEntityFrom(DamageSource.drown, 1.0F); // drying out
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.isPlayingDead();
	}

	/** Swims freely in water (no sinking), walks slowly on land. */
	public void func_191986_a(float strafe, float up, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			this.func_191958_b(strafe, up, forward, this.isPlayingDead() ? 0.0F : 0.02F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;
			if (this.getAttackTarget() == null && !this.isPlayingDead()) this.motionY -= 0.005D;
		} else {
			super.func_191986_a(strafe, up, forward);
		}
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		if (ItemMobBucket.scoop(this, player, hand, net.minecraft.backport.v1_17.Backport117.AXOLOTL_BUCKET)) return true;
		return super.processInteract(player, hand);
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == net.minecraft.backport.v1_13.Backport113.TROPICAL_FISH_BUCKET;
	}

	/** Feeding a bucket of tropical fish leaves you a water bucket. */
	protected void consumeItemFromStack(EntityPlayer player, ItemStack stack) {
		if (!player.capabilities.isCreativeMode) {
			stack.func_190918_g(1);
			ItemStack water = new ItemStack(Items.WATER_BUCKET);
			if (stack.func_190926_b()) player.setHeldItem(player.getActiveHand() == null ? EnumHand.MAIN_HAND : player.getActiveHand(), water);
			else if (!player.inventory.addItemStackToInventory(water)) player.dropItem(water, false);
		}
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		EntityAxolotl a = new EntityAxolotl(this.world);
		if (this.rand.nextInt(1200) == 0) a.setVariant(4);
		else a.setVariant(this.rand.nextBoolean() || !(mate instanceof EntityAxolotl) ? this.getVariant() : ((EntityAxolotl) mate).getVariant());
		return a;
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) {
		data = super.onInitialSpawn(d, data);
		this.setVariant(this.rand.nextInt(4));
		return data;
	}

	public boolean getCanSpawnHere() {
		BlockPos p = new BlockPos(this);
		return p.getY() < 60 && this.world.getBlockState(p).getMaterial() == Material.WATER && !this.world.canSeeSky(p);
	}

	public boolean isNotColliding() {
		return this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this);
	}

	protected boolean canDespawn() {
		return false;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("Variant", this.getVariant());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.setVariant(tag.getInteger("Variant"));
	}

	protected SoundEvent getAmbientSound() {
		return this.isInWater() ? null : SoundEvents.ENTITY_SILVERFISH_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_SILVERFISH_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SILVERFISH_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * 1.4F;
	}
}
