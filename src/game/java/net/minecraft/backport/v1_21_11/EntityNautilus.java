package net.minecraft.backport.v1_21_11;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.passive.IAnimals;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.21.11 nautilus: a sea creature you tame with pufferfish, saddle and ride underwater
 * (it steers where you look and gives you Breath of the Nautilus, so you don't drown). It can
 * wear nautilus armour. The zombie nautilus is its undead, hostile version that drowned ride.
 */
public class EntityNautilus extends EntityCreature implements IAnimals {

	private static final DataParameter<Boolean> SADDLED = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> TAMED = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> ARMOR = EntityDataManager.<Integer>createKey(14, DataSerializers.VARINT); // -1 none, else tier
	public final boolean zombie;

	public EntityNautilus(World w) {
		this(w, false);
	}

	public EntityNautilus(World w, boolean zombie) {
		super(w);
		this.zombie = zombie;
		this.setSize(1.0F, 0.9F);
		if (zombie) this.experienceValue = 5;
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SADDLED, Boolean.FALSE);
		this.dataManager.register(TAMED, Boolean.FALSE);
		this.dataManager.register(ARMOR, Integer.valueOf(-1));
	}

	public boolean saddled() {
		return this.dataManager.get(SADDLED).booleanValue();
	}

	public boolean tamed() {
		return this.zombie || this.dataManager.get(TAMED).booleanValue();
	}

	public int armorTier() {
		return this.dataManager.get(ARMOR).intValue();
	}

	protected PathNavigate getNewNavigator(World w) {
		return new PathNavigateSwimmer(this, w);
	}

	protected void initEntityAI() {
		if (this.zombie) {
			this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.2D, false));
			this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
		}
		this.tasks.addTask(5, new Swim(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(this.zombie ? 20.0D : 15.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4.0D);
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean isPushedByWater() {
		return false;
	}

	public boolean getCanSpawnHere() {
		return this.world.getBlockState(new net.minecraft.util.math.BlockPos(this)).getMaterial() == net.minecraft.block.material.Material.WATER && super.getCanSpawnHere();
	}

	public void onEntityUpdate() {
		int air = this.getAir();
		super.onEntityUpdate();
		if (this.isEntityAlive() && !this.isInWater()) {
			this.setAir(air - 1);
			if (this.getAir() == -20) {
				this.setAir(0);
				this.attackEntityFrom(DamageSource.drown, 2.0F);
			}
		} else this.setAir(300);
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		if (this.zombie) return false;
		if (!this.tamed()) {
			if (s.getItem() == Items.FISH && s.getMetadata() == 3) { // pufferfish
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				if (!this.world.isRemote && this.rand.nextInt(3) == 0) {
					this.dataManager.set(TAMED, Boolean.TRUE);
					this.world.setEntityState(this, (byte) 7);
				}
				return true;
			}
			return false;
		}
		if (s.getItem() == Items.SADDLE && !this.saddled()) {
			if (!this.world.isRemote) {
				this.dataManager.set(SADDLED, Boolean.TRUE);
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			}
			return true;
		}
		int tier = armorTierOf(s);
		if (tier >= 0 && this.armorTier() < 0) {
			if (!this.world.isRemote) {
				this.dataManager.set(ARMOR, Integer.valueOf(tier));
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			}
			return true;
		}
		if (this.saddled() && !this.isBeingRidden() && !player.isSneaking()) {
			if (!this.world.isRemote) player.startRiding(this);
			return true;
		}
		return false;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 7) for (int i = 0; i < 7; i++)
			this.world.spawnParticle(EnumParticleTypes.HEART, this.posX + (this.rand.nextDouble() - 0.5D), this.posY + 1, this.posZ + (this.rand.nextDouble() - 0.5D), 0, 0, 0);
		else super.handleStatusUpdate(id);
	}

	static int armorTierOf(ItemStack s) {
		for (int i = 0; i < Backport12111.NAUTILUS_ARMOR.length; i++) if (Backport12111.NAUTILUS_ARMOR[i] != null && s.getItem() == Backport12111.NAUTILUS_ARMOR[i]) return i;
		return -1;
	}

	public int getTotalArmorValue() {
		int[] a = { 4, 6, 5, 9, 11 }; // copper, iron, gold, diamond, netherite
		return super.getTotalArmorValue() + (this.armorTier() >= 0 ? a[this.armorTier()] : 0);
	}

	// ------------------------------------------------------------------ riding underwater

	public Entity getControllingPassenger() {
		return this.getPassengers().isEmpty() ? null : this.getPassengers().get(0);
	}

	public boolean canBeSteered() {
		return this.getControllingPassenger() instanceof EntityLivingBase && this.saddled();
	}

	public double getMountedYOffset() {
		return this.height * 0.85D;
	}

	public boolean shouldDismountInWater(Entity rider) {
		return false;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (!this.world.isRemote && this.isBeingRidden() && this.getControllingPassenger() instanceof EntityLivingBase)
			((EntityLivingBase) this.getControllingPassenger()).addPotionEffect(new PotionEffect(MobEffects.WATER_BREATHING, 60, 0, true, false)); // Breath of the Nautilus
	}

	public void func_191986_a(float strafe, float vertical, float forward) {
		Entity c = this.getControllingPassenger();
		if (this.isBeingRidden() && this.canBeSteered()) {
			EntityLivingBase r = (EntityLivingBase) c;
			this.rotationYaw = r.rotationYaw;
			this.prevRotationYaw = this.rotationYaw;
			this.renderYawOffset = this.rotationYaw;
			this.rotationYawHead = this.rotationYaw;
			this.rotationPitch = r.rotationPitch * 0.5F;
			if (this.canPassengerSteer()) {
				float f = r.field_191988_bg;
				Vec3d look = r.getLook(1.0F);
				double speed = this.isInWater() ? 0.09D : 0.02D;
				this.motionX += look.xCoord * f * speed;
				this.motionY += (this.isInWater() ? look.yCoord * f * speed : -0.04D);
				this.motionZ += look.zCoord * f * speed;
				float yr = r.rotationYaw * 0.017453292F;
				this.motionX += MathHelper.cos(yr) * r.moveStrafing * speed * 0.5D;
				this.motionZ += MathHelper.sin(yr) * r.moveStrafing * speed * 0.5D;
				this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
				double drag = this.isInWater() ? 0.88D : 0.91D;
				this.motionX *= drag;
				this.motionY *= drag;
				this.motionZ *= drag;
			} else this.motionX = this.motionY = this.motionZ = 0;
			return;
		}
		if (this.isInWater()) {
			this.func_191958_b(strafe, vertical, forward, 0.02F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;
		} else super.func_191986_a(strafe, vertical, forward);
	}

	public boolean attackEntityAsMob(Entity e) {
		boolean hit = e.attackEntityFrom(DamageSource.causeMobDamage(this), (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
		if (hit) this.applyEnchantments(this, e);
		return hit;
	}

	protected boolean canDespawn() {
		return !this.tamed() || this.zombie && !this.isBeingRidden();
	}

	public void writeEntityToNBT(NBTTagCompound t) {
		super.writeEntityToNBT(t);
		t.setBoolean("saddled", this.saddled());
		t.setBoolean("tamed", this.dataManager.get(TAMED).booleanValue());
		t.setInteger("armor", this.armorTier());
	}

	public void readEntityFromNBT(NBTTagCompound t) {
		super.readEntityFromNBT(t);
		this.dataManager.set(SADDLED, Boolean.valueOf(t.getBoolean("saddled")));
		this.dataManager.set(TAMED, Boolean.valueOf(t.getBoolean("tamed")));
		this.dataManager.set(ARMOR, Integer.valueOf(t.hasKey("armor") ? t.getInteger("armor") : -1));
	}

	protected void dropFewItems(boolean hit, int looting) {
		if (!this.zombie && this.rand.nextInt(3) == 0) this.entityDropItem(new ItemStack(net.minecraft.item.Item.getByNameOrId("nautilus_shell")), 0.0F);
		if (this.zombie) this.entityDropItem(new ItemStack(Items.ROTTEN_FLESH, this.rand.nextInt(3)), 0.0F);
		if (this.saddled()) this.entityDropItem(new ItemStack(Items.SADDLE), 0.0F);
		if (this.armorTier() >= 0) this.entityDropItem(new ItemStack(Backport12111.NAUTILUS_ARMOR[this.armorTier()]), 0.0F);
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get(this.zombie ? "entity.zombie_nautilus.ambient" : "entity.nautilus.ambient");
	}

	protected SoundEvent getHurtSound(DamageSource s) {
		return BPSounds.get(this.zombie ? "entity.zombie_nautilus.hurt" : "entity.nautilus.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get(this.zombie ? "entity.zombie_nautilus.death" : "entity.nautilus.death");
	}

	/** Zombie nautilus: registered as its own mob. */
	public static class Zombie extends EntityNautilus {
		public Zombie(World w) {
			super(w, true);
		}

		public boolean isEntityUndead() {
			return true;
		}

		public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance d, net.minecraft.entity.IEntityLivingData data) {
			data = super.onInitialSpawn(d, data);
			if (!this.world.isRemote && this.rand.nextInt(2) == 0) { // ridden by a drowned with a trident or spear
				net.minecraft.entity.Entity rider = net.minecraft.entity.EntityList.createEntityByIDFromName(new net.minecraft.util.ResourceLocation("drowned"), this.world);
				if (rider instanceof net.minecraft.entity.EntityLiving) {
					rider.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0);
					((net.minecraft.entity.EntityLiving) rider).onInitialSpawn(d, null);
					rider.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND, new ItemStack(Backport12111.SPEARS[this.rand.nextInt(4)]));
					this.world.spawnEntityInWorld(rider);
					rider.startRiding(this);
				}
			}
			return data;
		}
	}

	/** Wanders through the water. */
	static class Swim extends EntityAIBase {
		final EntityNautilus n;

		Swim(EntityNautilus n) {
			this.n = n;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return this.n.isInWater() && !this.n.isBeingRidden() && this.n.getNavigator().noPath() && this.n.getRNG().nextInt(40) == 0;
		}

		public void startExecuting() {
			Vec3d v = net.minecraft.entity.ai.RandomPositionGenerator.findRandomTarget(this.n, 10, 5);
			if (v != null) this.n.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, 0.8D);
		}

		public boolean continueExecuting() {
			return !this.n.getNavigator().noPath();
		}
	}
}
