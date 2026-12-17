package net.minecraft.backport.v1_21_11;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityFlying;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.passive.IAnimals;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.21.6 happy ghast: a big, gentle flying mob. Put a harness on it and up to four players
 * can ride on top; the first rider steers (it flies where they look, jump to rise).
 * Ghastlings (babies, from rehydrated dried ghasts) follow players holding snowballs and
 * grow up after 20 minutes; feeding them snowballs speeds that up.
 */
public class EntityHappyGhast extends EntityFlying implements IAnimals {

	private static final DataParameter<Integer> HARNESS = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT); // -1 none, else dye colour
	private static final DataParameter<Boolean> BABY = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	int growTime = 24000;
	BlockPos home;

	public EntityHappyGhast(World w) {
		super(w);
		this.setSize(4.0F, 4.0F);
		this.moveHelper = new net.minecraft.entity.ai.EntityMoveHelper(this) {
			public void onUpdateMoveHelper() { // fly straight at the target, gently
				if (this.action != Action.MOVE_TO) return;
				double dx = this.posX - EntityHappyGhast.this.posX, dy = this.posY - EntityHappyGhast.this.posY, dz = this.posZ - EntityHappyGhast.this.posZ;
				double d = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
				if (d < 1.0D) {
					this.action = Action.WAIT;
					return;
				}
				double sp = 0.035D * this.speed;
				EntityHappyGhast.this.motionX += dx / d * sp;
				EntityHappyGhast.this.motionY += dy / d * sp;
				EntityHappyGhast.this.motionZ += dz / d * sp;
				EntityHappyGhast.this.rotationYaw = -((float) MathHelper.atan2(EntityHappyGhast.this.motionX, EntityHappyGhast.this.motionZ)) * (180F / (float) Math.PI);
				EntityHappyGhast.this.renderYawOffset = EntityHappyGhast.this.rotationYaw;
			}
		};
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(HARNESS, Integer.valueOf(-1));
		this.dataManager.register(BABY, Boolean.FALSE);
	}

	public int harness() {
		return this.dataManager.get(HARNESS).intValue();
	}

	public boolean isChild() {
		return this.dataManager.get(BABY).booleanValue();
	}

	public void setBaby(boolean b) {
		this.dataManager.set(BABY, Boolean.valueOf(b));
		this.setSize(b ? 0.95F : 4.0F, b ? 0.95F : 4.0F);
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		super.notifyDataManagerChange(key);
		if (BABY.equals(key)) this.setSize(this.isChild() ? 0.95F : 4.0F, this.isChild() ? 0.95F : 4.0F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(2, new FollowSnowball(this));
		this.tasks.addTask(5, new Wander(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.field_193334_e);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(16.0D);
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		int color = SkyItems.harnessColor(s);
		if (this.isChild()) {
			if (s.getItem() == Items.SNOWBALL) {
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				this.growTime -= 2400;
				this.spawnHearts();
				return true;
			}
			return false;
		}
		if (color >= 0 && this.harness() < 0) {
			if (!this.world.isRemote) {
				this.dataManager.set(HARNESS, Integer.valueOf(color));
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				this.playSound(BPSounds.get("entity.happy_ghast.equip"), 1.0F, 1.0F);
			}
			return true;
		}
		if (s.getItem() == Items.SHEARS && this.harness() >= 0 && !this.isBeingRidden()) {
			if (!this.world.isRemote) {
				this.entityDropItem(new ItemStack(SkyItems.HARNESS[this.harness()]), 2.0F);
				this.dataManager.set(HARNESS, Integer.valueOf(-1));
				this.playSound(BPSounds.get("entity.happy_ghast.unequip"), 1.0F, 1.0F);
			}
			return true;
		}
		if (this.harness() >= 0 && this.getPassengers().size() < 4 && !player.isSneaking()) {
			if (!this.world.isRemote) player.startRiding(this);
			return true;
		}
		return super.processInteract(player, hand);
	}

	void spawnHearts() {
		for (int i = 0; i < 5; i++)
			this.world.spawnParticle(EnumParticleTypes.HEART, this.posX + (this.rand.nextDouble() - 0.5D), this.posY + this.height, this.posZ + (this.rand.nextDouble() - 0.5D), 0, 0, 0);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (!this.world.isRemote && this.isChild() && --this.growTime <= 0) {
			this.setBaby(false);
			this.playSound(BPSounds.get("entity.happy_ghast.ambient"), 2.0F, 1.0F);
		}
		if (this.home == null) this.home = new BlockPos(this);
	}

	// ------------------------------------------------------------------ riding

	protected boolean canFitPassenger(Entity e) {
		return this.getPassengers().size() < 4;
	}

	public Entity getControllingPassenger() {
		return this.getPassengers().isEmpty() || this.harness() < 0 ? null : this.getPassengers().get(0);
	}

	public boolean canBeSteered() {
		return this.getControllingPassenger() instanceof EntityLivingBase;
	}

	public double getMountedYOffset() {
		return this.height;
	}

	public void updatePassenger(Entity p) {
		if (!this.isPassenger(p)) return;
		int i = this.getPassengers().indexOf(p);
		double ox = (i & 1) == 0 ? -0.6D : 0.6D, oz = i < 2 ? 0.6D : -0.6D;
		float yaw = this.renderYawOffset * 0.017453292F;
		double rx = ox * MathHelper.cos(yaw) - oz * MathHelper.sin(yaw), rz = ox * MathHelper.sin(yaw) + oz * MathHelper.cos(yaw);
		p.setPosition(this.posX + rx, this.posY + this.getMountedYOffset() + p.getYOffset(), this.posZ + rz);
	}

	public void func_191986_a(float strafe, float vertical, float forward) {
		Entity c = this.getControllingPassenger();
		if (this.isBeingRidden() && c instanceof EntityLivingBase) {
			EntityLivingBase r = (EntityLivingBase) c;
			this.rotationYaw = r.rotationYaw;
			this.prevRotationYaw = this.rotationYaw;
			this.renderYawOffset = this.rotationYaw;
			this.rotationYawHead = this.rotationYaw;
			if (this.canPassengerSteer()) {
				float f = r.field_191988_bg, s = r.moveStrafing * 0.6F;
				Vec3d look = r.getLook(1.0F);
				double speed = 0.06D;
				double vx = look.xCoord * f, vy = look.yCoord * f, vz = look.zCoord * f;
				float yr = r.rotationYaw * 0.017453292F;
				vx += MathHelper.cos(yr) * s;
				vz += MathHelper.sin(yr) * s;
				if (riderJumping(r)) vy += 0.6D;
				this.motionX += vx * speed;
				this.motionY += vy * speed;
				this.motionZ += vz * speed;
				this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
				this.motionX *= 0.85D;
				this.motionY *= 0.85D;
				this.motionZ *= 0.85D;
			} else {
				this.motionX = this.motionY = this.motionZ = 0;
			}
			return;
		}
		super.func_191986_a(strafe, vertical, forward);
	}

	/** Client: is the steering player holding jump? */
	static boolean riderJumping(EntityLivingBase r) {
		if (r.world.isRemote && r instanceof net.minecraft.client.entity.EntityPlayerSP) return ((net.minecraft.client.entity.EntityPlayerSP) r).movementInput.jump;
		return false;
	}

	public boolean shouldDismountInWater(Entity rider) {
		return false;
	}

	// ------------------------------------------------------------------ misc

	public void fall(float distance, float mult) {
	}

	protected void updateFallState(double y, boolean onGround, net.minecraft.block.state.IBlockState state, BlockPos pos) {
	}

	protected boolean canDespawn() {
		return false;
	}

	public void writeEntityToNBT(NBTTagCompound t) {
		super.writeEntityToNBT(t);
		t.setInteger("harness", this.harness());
		t.setBoolean("baby", this.isChild());
		t.setInteger("grow", this.growTime);
	}

	public void readEntityFromNBT(NBTTagCompound t) {
		super.readEntityFromNBT(t);
		this.dataManager.set(HARNESS, Integer.valueOf(t.hasKey("harness") ? t.getInteger("harness") : -1));
		this.setBaby(t.getBoolean("baby"));
		if (t.hasKey("grow")) this.growTime = t.getInteger("grow");
	}

	protected void dropFewItems(boolean hit, int looting) {
		if (this.harness() >= 0) this.entityDropItem(new ItemStack(SkyItems.HARNESS[this.harness()]), 1.0F);
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get(this.isBeingRidden() ? "entity.happy_ghast.riding" : "entity.happy_ghast.ambient");
	}

	protected SoundEvent getHurtSound(DamageSource s) {
		return BPSounds.get("entity.happy_ghast.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.happy_ghast.death");
	}

	protected float getSoundVolume() {
		return this.isChild() ? 0.6F : 1.5F;
	}

	public float getEyeHeight() {
		return this.isChild() ? 0.5F : 2.6F;
	}

	// ------------------------------------------------------------------ AI

	/** Drifts around its home, keeping low. */
	static class Wander extends EntityAIBase {
		final EntityHappyGhast g;

		Wander(EntityHappyGhast g) {
			this.g = g;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return !this.g.isBeingRidden() && !this.g.getMoveHelper().isUpdating() && this.g.getRNG().nextInt(40) == 0;
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			BlockPos h = this.g.home != null ? this.g.home : new BlockPos(this.g);
			double x = h.getX() + (this.g.getRNG().nextDouble() * 2 - 1) * 16, z = h.getZ() + (this.g.getRNG().nextDouble() * 2 - 1) * 16;
			int ground = this.g.world.getHeight(new BlockPos(x, 0, z)).getY();
			double y = Math.max(ground + 2, Math.min(ground + 8, this.g.posY + (this.g.getRNG().nextDouble() * 2 - 1) * 4));
			this.g.getMoveHelper().setMoveTo(x, y, z, 1.0D);
		}
	}

	/** Ghastlings (and harnessed adults) follow a nearby player holding a snowball. */
	static class FollowSnowball extends EntityAIBase {
		final EntityHappyGhast g;
		EntityPlayer target;

		FollowSnowball(EntityHappyGhast g) {
			this.g = g;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.g.isBeingRidden()) return false;
			this.target = this.g.world.getClosestPlayerToEntity(this.g, 16.0D);
			return this.target != null && (this.target.getHeldItemMainhand().getItem() == Items.SNOWBALL || this.target.getHeldItemOffhand().getItem() == Items.SNOWBALL);
		}

		public void updateTask() {
			if (this.g.getDistanceSqToEntity(this.target) > 9.0D)
				this.g.getMoveHelper().setMoveTo(this.target.posX, this.target.posY + this.target.getEyeHeight() + (this.g.isChild() ? 0.5D : 1.5D), this.target.posZ, 1.2D);
			this.g.getLookHelper().setLookPositionWithEntity(this.target, 10.0F, 10.0F);
		}
	}
}
