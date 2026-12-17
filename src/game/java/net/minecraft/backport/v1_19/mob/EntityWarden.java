package net.minecraft.backport.v1_19.mob;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.backport.v1_19.Backport119;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.19 warden: blind, it finds you by sound. Every vibration it hears (anything moving
 * that isn't sneaking, projectiles landing, sculk sensors going off) makes it angrier at
 * whoever made it; at 80 anger it roars and hunts them. It hits for 30 (45 on hard),
 * disables shields, fires a sonic boom through walls and armour at targets it can't reach,
 * and gives Darkness to players around it. It digs back into the ground after a minute
 * of quiet. 500 health; drops a sculk catalyst.
 */
public class EntityWarden extends EntityMob {

	public static final int IDLE = 0, EMERGING = 1, DIGGING = 2, SNIFFING = 3, ROARING = 4, SONIC = 5;
	private static final DataParameter<Integer> POSE = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT);
	private static final DataParameter<Integer> ANGER = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);

	/** Anger (0-150) per entity id. */
	final Map<Integer, Integer> anger = new HashMap<Integer, Integer>();
	int poseTicks, listenCooldown, quietTicks, sonicCooldown, unreachableTicks, heartbeat;
	/** Client: tendril twitch timer. */
	public int tendrilTicks;
	/** Client: ticks spent in the current pose (for the animations). */
	public int clientPoseTicks;
	private int lastPose;

	public EntityWarden(World world) {
		super(world);
		this.setSize(0.9F, 2.9F);
		this.experienceValue = 5;
		this.stepHeight = 1.0F;
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(POSE, Integer.valueOf(IDLE));
		this.dataManager.register(ANGER, Integer.valueOf(0));
	}

	public int getPose() {
		return this.dataManager.get(POSE).intValue();
	}

	void setPose(int p, int ticks) {
		this.dataManager.set(POSE, Integer.valueOf(p));
		this.poseTicks = ticks;
	}

	/** The highest anger it has at anyone (0-150), synced so the heart can beat faster. */
	public int getAnger() {
		return this.dataManager.get(ANGER).intValue();
	}

	public void startEmerging() {
		this.setPose(EMERGING, 134);
		this.playSound(BPSounds.get("entity.warden.emerge"), 5.0F, 1.0F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.2D, true));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 0.5D));
		this.tasks.addTask(7, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500.0D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(30.0D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0D);
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.getPose() != IDLE;
	}

	/** Something made a vibration it heard. */
	public void hear(Entity source, int amount) {
		if (this.world.isRemote || source == this || this.getPose() == EMERGING || this.getPose() == DIGGING) return;
		Entity who = source;
		if (source instanceof EntityArrow && ((EntityArrow) source).shootingEntity != null) who = ((EntityArrow) source).shootingEntity;
		if (source instanceof EntityThrowable && ((EntityThrowable) source).getThrower() != null) who = ((EntityThrowable) source).getThrower();
		if (!(who instanceof EntityLivingBase) || who instanceof EntityWarden || who instanceof EntityArmorStand) return;
		if (who instanceof EntityPlayer && (((EntityPlayer) who).capabilities.isCreativeMode || ((EntityPlayer) who).isSpectator())) return;
		Integer old = this.anger.get(Integer.valueOf(who.getEntityId()));
		this.anger.put(Integer.valueOf(who.getEntityId()), Integer.valueOf(Math.min(150, (old == null ? 0 : old.intValue()) + amount)));
		this.quietTicks = 0;
		this.getLookHelper().setLookPosition(source.posX, source.posY + source.getEyeHeight(), source.posZ, 30.0F, 30.0F);
		this.world.setEntityState(this, (byte) 61);
		this.playSound(BPSounds.get("entity.warden.tendril_clicks"), 5.0F, 1.0F);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) {
			if (this.tendrilTicks > 0) this.tendrilTicks--;
			int pose = this.getPose();
			if (pose != this.lastPose) {
				this.lastPose = pose;
				this.clientPoseTicks = 0;
			} else this.clientPoseTicks++;
			if (pose == EMERGING || pose == DIGGING) {
				IBlockState below = this.world.getBlockState(new BlockPos(this).down());
				for (int i = 0; i < 6; i++) this.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, this.posX + (this.rand.nextDouble() - 0.5D) * 1.4D,
						this.posY + 0.1D, this.posZ + (this.rand.nextDouble() - 0.5D) * 1.4D, 0, 0.1D, 0, net.minecraft.block.Block.getStateId(below));
			}
			return;
		}
		int pose = this.getPose();
		if (pose != IDLE) {
			this.motionX = 0;
			this.motionZ = 0;
			if (--this.poseTicks <= 0) {
				if (pose == DIGGING) {
					this.setDead();
					return;
				}
				if (pose == ROARING) {
					EntityLivingBase t = this.mostHated();
					if (t != null) this.setAttackTarget(t);
				}
				if (pose == SNIFFING) {
					EntityPlayer p = this.world.getClosestPlayerToEntity(this, 24.0D);
					if (p != null) this.hear(p, 35);
				}
				if (pose == SONIC) this.sonicBoom();
				this.setPose(IDLE, 0);
			}
			if (pose == SONIC && this.getAttackTarget() != null)
				this.getLookHelper().setLookPositionWithEntity(this.getAttackTarget(), 90.0F, 90.0F);
			return;
		}
		// listen: something moving nearby that isn't sneaking (one sound every 2 seconds)
		if (this.listenCooldown > 0) this.listenCooldown--;
		else {
			for (EntityLivingBase e : this.world.getEntitiesWithinAABB(EntityLivingBase.class, this.getEntityBoundingBox().expandXyz(16.0D))) {
				if (e == this || e.isSneaking() || e instanceof EntityWarden) continue;
				double moved = Math.abs(e.posX - e.lastTickPosX) + Math.abs(e.posY - e.lastTickPosY) + Math.abs(e.posZ - e.lastTickPosZ);
				if (moved > 0.02D) {
					this.hear(e, e instanceof EntityPlayer ? 35 : 10);
					this.listenCooldown = 40;
					break;
				}
			}
		}
		if (this.ticksExisted % 20 == 0) {
			int max = 0;
			for (Iterator<Map.Entry<Integer, Integer>> it = this.anger.entrySet().iterator(); it.hasNext();) {
				Map.Entry<Integer, Integer> en = it.next();
				Entity e = this.world.getEntityByID(en.getKey().intValue());
				int a = en.getValue().intValue() - 1;
				if (e == null || !e.isEntityAlive() || a <= 0) it.remove();
				else {
					en.setValue(Integer.valueOf(a));
					max = Math.max(max, a);
				}
			}
			this.dataManager.set(ANGER, Integer.valueOf(max));
		}
		EntityLivingBase target = this.getAttackTarget();
		if (target != null && (!target.isEntityAlive() || this.angerAt(target) < 40 || target.getDistanceSqToEntity(this) > 32 * 32
				|| (target instanceof EntityPlayer && (((EntityPlayer) target).capabilities.isCreativeMode || ((EntityPlayer) target).isSpectator())))) {
			this.setAttackTarget(null);
			target = null;
		}
		if (target == null) {
			EntityLivingBase h = this.mostHated();
			if (h != null && this.angerAt(h) >= 80) {
				this.setPose(ROARING, 84);
				this.playSound(BPSounds.get("entity.warden.roar"), 3.0F, 1.0F);
				return;
			}
			if (this.anger.isEmpty() && ++this.quietTicks > 1200) {
				this.setPose(DIGGING, 100);
				this.playSound(BPSounds.get("entity.warden.dig"), 5.0F, 1.0F);
				return;
			}
			if (!this.anger.isEmpty() && this.rand.nextInt(300) == 0) {
				this.setPose(SNIFFING, 84);
				this.playSound(BPSounds.get("entity.warden.sniff"), 5.0F, 1.0F);
				return;
			}
		} else {
			this.quietTicks = 0;
			if (this.sonicCooldown > 0) this.sonicCooldown--;
			boolean reachable = this.getDistanceSqToEntity(target) < 3.0D * 3.0D || !this.getNavigator().noPath();
			this.unreachableTicks = reachable ? 0 : this.unreachableTicks + 1;
			double dx = target.posX - this.posX, dz = target.posZ - this.posZ, dy = target.posY - this.posY;
			if (this.sonicCooldown <= 0 && (this.unreachableTicks > 40 || this.getDistanceSqToEntity(target) > 6 * 6) && dx * dx + dz * dz < 15 * 15
					&& Math.abs(dy) < 20) {
				this.setPose(SONIC, 34);
				this.playSound(BPSounds.get("entity.warden.sonic_charge"), 3.0F, 1.0F);
			}
		}
		// Darkness pulses out to players nearby
		if (this.ticksExisted % 120 == 0) {
			for (EntityPlayer p : this.world.getEntitiesWithinAABB(EntityPlayer.class, this.getEntityBoundingBox().expandXyz(20.0D))) {
				if (!p.capabilities.isCreativeMode && !p.isSpectator() && Backport119.DARKNESS != null)
					p.addPotionEffect(new PotionEffect(Backport119.DARKNESS, 260, 0, false, false));
			}
		}
		// the heart beats faster the angrier it is
		int beat = 40 - MathHelper.clamp(this.getAnger() / 4, 0, 30);
		if (++this.heartbeat >= beat) {
			this.heartbeat = 0;
			this.playSound(BPSounds.get("entity.warden.heartbeat"), 2.0F, 1.0F);
		}
	}

	int angerAt(Entity e) {
		Integer a = this.anger.get(Integer.valueOf(e.getEntityId()));
		return a == null ? 0 : a.intValue();
	}

	@Nullable
	EntityLivingBase mostHated() {
		EntityLivingBase best = null;
		int bestA = 0;
		for (Map.Entry<Integer, Integer> en : this.anger.entrySet()) {
			Entity e = this.world.getEntityByID(en.getKey().intValue());
			if (e instanceof EntityLivingBase && e.isEntityAlive() && en.getValue().intValue() > bestA
					|| (e instanceof EntityPlayer && en.getValue().intValue() == bestA && best != null && !(best instanceof EntityPlayer))) {
				best = (EntityLivingBase) e;
				bestA = en.getValue().intValue();
			}
		}
		return best;
	}

	void sonicBoom() {
		EntityLivingBase t = this.getAttackTarget();
		if (t == null || !t.isEntityAlive()) return;
		Vec3d from = new Vec3d(this.posX, this.posY + 1.6D, this.posZ);
		Vec3d to = new Vec3d(t.posX, t.posY + t.height / 2, t.posZ);
		Vec3d d = to.subtract(from);
		double len = d.lengthVector();
		if (len > 20) return;
		Vec3d n = d.normalize();
		if (this.world instanceof net.minecraft.world.WorldServer) {
			for (int i = 1; i < (int) len + 7; i++) {
				Vec3d p = from.add(new Vec3d(n.xCoord * i, n.yCoord * i, n.zCoord * i));
				((net.minecraft.world.WorldServer) this.world).spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, p.xCoord, p.yCoord, p.zCoord, 1, 0, 0, 0,
						0.0D);
			}
		}
		this.playSound(BPSounds.get("entity.warden.sonic_boom"), 3.0F, 1.0F);
		DamageSource src = new EntityDamageSource("sonic_boom", this) {
			{
				this.setDamageBypassesArmor();
				this.setMagicDamage();
			}
		};
		if (t.attackEntityFrom(src, 10.0F)) {
			double kb = 1.0D - t.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
			t.motionX += n.xCoord * 2.5D * kb;
			t.motionY += 0.5D * kb;
			t.motionZ += n.zCoord * 2.5D * kb;
			t.velocityChanged = true;
		}
		this.sonicCooldown = 40;
	}

	public boolean attackEntityAsMob(Entity e) {
		this.world.setEntityState(this, (byte) 4);
		boolean hit = super.attackEntityAsMob(e);
		if (hit && e instanceof EntityPlayer && ((EntityPlayer) e).isActiveItemStackBlocking()) ((EntityPlayer) e).func_190777_m(true);
		this.playSound(BPSounds.get("entity.warden.attack_impact"), 1.0F, 1.0F);
		return hit;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		int pose = this.getPose();
		if (pose == EMERGING || pose == DIGGING) return false;
		boolean r = super.attackEntityFrom(source, amount);
		if (r && !this.world.isRemote && source.getEntity() instanceof EntityLivingBase) {
			this.hear(source.getEntity(), 100);
			if (this.getAttackTarget() == null && pose == IDLE) this.setAttackTarget((EntityLivingBase) source.getEntity());
		}
		return r;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 61) this.tendrilTicks = 10;
		else super.handleStatusUpdate(id);
	}

	protected void dropFewItems(boolean hit, int looting) {
		if (Backport119.SCULK_CATALYST != null) this.entityDropItem(new ItemStack(Backport119.SCULK_CATALYST), 0.0F);
	}

	protected boolean canDespawn() {
		return false;
	}

	public boolean canBePushed() {
		return false;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("QuietTicks", this.quietTicks);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.quietTicks = tag.getInteger("QuietTicks");
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get(this.getAttackTarget() != null ? "entity.warden.angry" : "entity.warden.ambient");
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return BPSounds.get("entity.warden.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.warden.death");
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
		this.playSound(BPSounds.get("entity.warden.step"), 10.0F, 1.0F);
	}

	protected float getSoundVolume() {
		return 4.0F;
	}

	public boolean isNonBoss() {
		return true;
	}

	public AxisAlignedBB bpBox() {
		return this.getEntityBoundingBox();
	}
}
