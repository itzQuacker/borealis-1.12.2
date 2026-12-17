package net.minecraft.backport.v1_21;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.21.4 creaking: comes out of a creaking heart at night in the pale garden and stalks you,
 * but freezes while any player looks at it. It can't be hurt while its heart stands (hitting
 * it makes the heart grow resin); break the heart and it crumbles. Gone by daybreak.
 */
public class EntityCreaking extends EntityMob {

	private static final DataParameter<Boolean> FROZEN = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);
	public BlockPos home;

	public EntityCreaking(World world) {
		super(world);
		this.setSize(0.9F, 2.7F);
		this.experienceValue = 0;
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(FROZEN, Boolean.FALSE);
	}

	public boolean isFrozen() {
		return this.dataManager.get(FROZEN).booleanValue();
	}

	protected void initEntityAI() {
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, true));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.6D));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.4D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.isFrozen();
	}

	/** Is any (survival) player looking at it? */
	boolean watched() {
		for (EntityPlayer p : this.world.getEntitiesWithinAABB(EntityPlayer.class, this.getEntityBoundingBox().expandXyz(32.0D))) {
			if (p.isSpectator() || p.capabilities.isCreativeMode) continue;
			Vec3d look = p.getLook(1.0F).normalize();
			Vec3d to = new Vec3d(this.posX - p.posX, this.posY + this.height * 0.6D - (p.posY + p.getEyeHeight()), this.posZ - p.posZ);
			double d = to.lengthVector();
			if (d < 1.0E-3D) return true;
			if (look.dotProduct(to.normalize()) > 0.6D && p.canEntityBeSeen(this)) return true;
		}
		return false;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) return;
		boolean frozen = this.watched();
		if (frozen != this.isFrozen()) {
			this.dataManager.set(FROZEN, Boolean.valueOf(frozen));
			this.playSound(BPSounds.get(frozen ? "entity.creaking.freeze" : "entity.creaking.unfreeze"), 1.0F, 1.0F);
		}
		if (frozen) {
			this.getNavigator().clearPathEntity();
			this.motionX = 0;
			this.motionZ = 0;
		}
		if (this.home != null && this.ticksExisted % 20 == 0) {
			IBlockState s = this.world.getBlockState(this.home);
			if (!(s.getBlock() instanceof Pale.CreakingHeart) || this.world.isDaytime()) this.crumble();
		}
	}

	public boolean attackEntityAsMob(Entity e) {
		return !this.isFrozen() && super.attackEntityAsMob(e);
	}

	public boolean attackEntityFrom(DamageSource src, float amt) {
		if (this.home != null && src != DamageSource.outOfWorld) {
			if (!this.world.isRemote && src.getEntity() instanceof EntityPlayer) {
				TileEntity te = this.world.getTileEntity(this.home);
				if (te instanceof Pale.HeartTE) ((Pale.HeartTE) te).hurtSignal();
				this.playSound(BPSounds.get("entity.creaking.sway"), 1.0F, 1.0F);
				this.hurtTime = this.maxHurtTime = 10;
			}
			return false; // its heart protects it
		}
		return super.attackEntityFrom(src, amt);
	}

	/** Falls apart into dust (its heart was broken or it's day). */
	public void crumble() {
		if (this.world instanceof net.minecraft.world.WorldServer)
			((net.minecraft.world.WorldServer) this.world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, this.posX, this.posY + 1.2D, this.posZ, 30, 0.3D, 0.8D, 0.3D,
					0.05D, net.minecraft.block.Block.getStateId(Backport121.PALE_OAK.wood != null ? Backport121.PALE_OAK.wood.getDefaultState() : net.minecraft.init.Blocks.LOG.getDefaultState()));
		this.playSound(BPSounds.get("entity.creaking.death"), 1.0F, 1.0F);
		this.setDead();
	}

	protected boolean canDespawn() {
		return this.home == null;
	}

	public void writeEntityToNBT(NBTTagCompound t) {
		super.writeEntityToNBT(t);
		if (this.home != null) t.setLong("home_pos", this.home.toLong());
	}

	public void readEntityFromNBT(NBTTagCompound t) {
		super.readEntityFromNBT(t);
		if (t.hasKey("home_pos")) this.home = BlockPos.fromLong(t.getLong("home_pos"));
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get("entity.creaking.ambient");
	}

	protected SoundEvent getHurtSound(DamageSource s) {
		return BPSounds.get("entity.creaking.sway");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.creaking.death");
	}
}
