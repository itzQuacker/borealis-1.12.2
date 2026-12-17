package net.minecraft.backport.v1_15.mob;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFlower;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWaterFlying;
import net.minecraft.entity.ai.EntityFlyHelper;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateFlying;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * 1.15 bee: flies between flowers and its hive. A bee that has visited a flower
 * carries nectar home, and each delivery fills the hive one step (5 = full).
 * Hit one and the bees nearby turn on you; a bee that stings poisons you and dies
 * soon after. Breeds with flowers.
 */
public class EntityBee extends EntityAnimal {

	private static final DataParameter<Byte> FLAGS = EntityDataManager.<Byte>createKey(13, DataSerializers.BYTE); // after EntityAgeable's 12
	private static final int ANGRY = 1, NECTAR = 2, STUNG = 4;

	@Nullable
	public BlockPos hivePos;
	@Nullable
	private BlockPos flowerPos;
	private int pollinateTicks, stayOutTicks, angerTicks, stungTicks;

	public EntityBee(World world) {
		super(world);
		this.setSize(0.7F, 0.6F);
		this.moveHelper = new EntityFlyHelper(this);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(FLAGS, Byte.valueOf((byte) 0));
	}

	private boolean flag(int f) {
		return (((Byte) this.dataManager.get(FLAGS)).byteValue() & f) != 0;
	}

	private void setBeeFlag(int f, boolean on) {
		byte b = ((Byte) this.dataManager.get(FLAGS)).byteValue();
		this.dataManager.set(FLAGS, Byte.valueOf((byte) (on ? b | f : b & ~f)));
	}

	public boolean isAngry() {
		return flag(ANGRY);
	}

	public boolean hasNectar() {
		return flag(NECTAR);
	}

	public void setNectar(boolean n) {
		setBeeFlag(NECTAR, n);
	}

	public boolean hasStung() {
		return flag(STUNG);
	}

	/** Makes this bee go after someone (hit, or its hive was robbed). */
	public void angerAt(EntityLivingBase target) {
		if (target == null || this.hasStung()) return;
		this.setAttackTarget(target);
		setBeeFlag(ANGRY, true);
		this.angerTicks = 400 + this.rand.nextInt(400);
	}

	protected PathNavigate getNewNavigator(World world) {
		PathNavigateFlying nav = new PathNavigateFlying(this, world);
		nav.func_192879_a(false); // no doors
		nav.func_192877_c(true); // can float
		nav.func_192878_b(true); // can pass open doors
		return nav;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIAttackMelee(this, 1.4D, true) {
			public boolean shouldExecute() {
				return EntityBee.this.isAngry() && !EntityBee.this.hasStung() && super.shouldExecute();
			}
		});
		this.tasks.addTask(2, new GoHome());
		this.tasks.addTask(3, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(5, new Pollinate());
		this.tasks.addTask(6, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(8, new EntityAIWanderAvoidWaterFlying(this, 1.0D));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[0]) {
			protected void setEntityAttackTarget(net.minecraft.entity.EntityCreature creature, EntityLivingBase target) {
				if (creature instanceof EntityBee) ((EntityBee) creature).angerAt(target);
				else super.setEntityAttackTarget(creature, target);
			}
		});
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.field_193334_e);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.field_193334_e).setBaseValue(0.6D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	public boolean attackEntityAsMob(Entity target) {
		boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(this), 2.0F);
		if (hit && target instanceof EntityLivingBase) {
			EnumDifficulty d = this.world.getDifficulty();
			int secs = d == EnumDifficulty.NORMAL ? 10 : d == EnumDifficulty.HARD ? 18 : 0;
			if (secs > 0) ((EntityLivingBase) target).addPotionEffect(new PotionEffect(MobEffects.POISON, secs * 20, 0));
			setBeeFlag(STUNG, true);
			setBeeFlag(ANGRY, false);
			this.setAttackTarget(null);
		}
		return hit;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) return;
		if (this.stayOutTicks > 0) --this.stayOutTicks;
		if (this.isAngry() && --this.angerTicks <= 0) {
			setBeeFlag(ANGRY, false);
			this.setAttackTarget(null);
		}
		if (this.hasStung() && ++this.stungTicks > 600 + this.rand.nextInt(600)) this.attackEntityFrom(DamageSource.generic, this.getMaxHealth());
	}

	public void fall(float distance, float damageMultiplier) {
	}

	protected void updateFallState(double y, boolean onGroundIn, net.minecraft.block.state.IBlockState state, BlockPos pos) {
	}

	public boolean isBreedingItem(ItemStack stack) {
		Item i = stack.getItem();
		Block b = Block.getBlockFromItem(i);
		return b instanceof BlockFlower || b instanceof net.minecraft.backport.v1_14.BlockBPFlower;
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		return new EntityBee(this.world);
	}

	static boolean isFlower(net.minecraft.block.state.IBlockState s) {
		Block b = s.getBlock();
		if (b instanceof BlockFlower || b instanceof net.minecraft.backport.v1_14.BlockBPFlower) return true;
		return b == Blocks.DOUBLE_PLANT && s.getValue(BlockDoublePlant.VARIANT) != BlockDoublePlant.EnumPlantType.GRASS
				&& s.getValue(BlockDoublePlant.VARIANT) != BlockDoublePlant.EnumPlantType.FERN;
	}

	private boolean wantsHome() {
		return this.hivePos != null && this.stayOutTicks <= 0 && !this.isAngry()
				&& (this.hasNectar() || !this.world.isDaytime() || this.world.isRaining());
	}

	public void writeEntityToNBT(NBTTagCompound c) {
		super.writeEntityToNBT(c);
		if (this.hivePos != null) c.setTag("HivePos", NBTUtil.createPosTag(this.hivePos));
		c.setBoolean("HasNectar", this.hasNectar());
		c.setBoolean("HasStung", this.hasStung());
		c.setInteger("CannotEnterHiveTicks", this.stayOutTicks);
	}

	public void readEntityFromNBT(NBTTagCompound c) {
		super.readEntityFromNBT(c);
		this.hivePos = c.hasKey("HivePos") ? NBTUtil.getPosFromTag(c.getCompoundTag("HivePos")) : null;
		setBeeFlag(NECTAR, c.getBoolean("HasNectar"));
		setBeeFlag(STUNG, c.getBoolean("HasStung"));
		this.stayOutTicks = c.getInteger("CannotEnterHiveTicks");
	}

	/** After leaving the hive, wait this long before going back in. */
	public void stayOut(int ticks) {
		this.stayOutTicks = ticks;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_SILVERFISH_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SILVERFISH_DEATH;
	}

	protected float getSoundPitch() {
		return 1.6F + this.rand.nextFloat() * 0.2F;
	}

	public boolean canBeLeashedTo(net.minecraft.entity.player.EntityPlayer player) {
		return true;
	}

	/** Fly back to the hive and go in (to drop off nectar, or for the night or rain). */
	class GoHome extends EntityAIBase {
		GoHome() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!wantsHome()) return false;
			TileEntity te = world.getTileEntity(hivePos);
			if (!(te instanceof TileEntityBeehive)) {
				hivePos = null;
				return false;
			}
			return true;
		}

		public void updateTask() {
			double d = getDistanceSq(hivePos);
			if (d < 4.0D) {
				TileEntity te = world.getTileEntity(hivePos);
				if (te instanceof TileEntityBeehive && ((TileEntityBeehive) te).tryEnter(EntityBee.this)) return;
				stayOut(400);
			} else if (getNavigator().noPath()) {
				getNavigator().tryMoveToXYZ(hivePos.getX() + 0.5D, hivePos.getY() + 0.5D, hivePos.getZ() + 0.5D, 1.0D);
			}
		}
	}

	/** Find a flower nearby, hover at it for a while, and come away with nectar. */
	class Pollinate extends EntityAIBase {
		Pollinate() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (hasNectar() || isAngry() || !world.isDaytime() || world.isRaining() || rand.nextInt(20) != 0) return false;
			flowerPos = findFlower();
			return flowerPos != null;
		}

		public boolean continueExecuting() {
			return flowerPos != null && !hasNectar() && isFlower(world.getBlockState(flowerPos)) && pollinateTicks < 600;
		}

		public void startExecuting() {
			pollinateTicks = 0;
		}

		public void updateTask() {
			++pollinateTicks;
			double d = getDistanceSq(flowerPos);
			if (d < 2.5D) {
				motionX *= 0.5D;
				motionZ *= 0.5D;
				if (pollinateTicks > 120 && rand.nextInt(40) == 0) setNectar(true);
			} else if (getNavigator().noPath()) {
				getNavigator().tryMoveToXYZ(flowerPos.getX() + 0.5D, flowerPos.getY() + 0.7D, flowerPos.getZ() + 0.5D, 1.0D);
			}
		}

		private BlockPos findFlower() {
			BlockPos me = new BlockPos(EntityBee.this);
			for (int i = 0; i < 40; i++) {
				BlockPos p = me.add(rand.nextInt(23) - 11, rand.nextInt(9) - 4, rand.nextInt(23) - 11);
				if (isFlower(world.getBlockState(p))) return p;
			}
			return null;
		}
	}
}
