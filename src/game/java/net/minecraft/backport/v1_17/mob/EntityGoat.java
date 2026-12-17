package net.minecraft.backport.v1_17.mob;

import java.util.List;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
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
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * 1.17 goat: lives on mountains, jumps high, takes less fall damage, gives milk, and
 * now and then lowers its head and rams whatever is nearby (screaming goats, 2%, do it
 * far more often). A ram that hits a log, stone or ore drops a goat horn (1.19).
 */
public class EntityGoat extends EntityAnimal {

	private static final DataParameter<Boolean> SCREAMING = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> RAM = EntityDataManager.<Integer>createKey(14, DataSerializers.VARINT); // ticks of head-down, >0 while ramming
	private int ramCooldown;
	private boolean hornDropped;

	public EntityGoat(World world) {
		super(world);
		this.setSize(0.9F, 1.3F);
		this.ramCooldown = 600 + this.rand.nextInt(5400);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SCREAMING, Boolean.FALSE);
		this.dataManager.register(RAM, Integer.valueOf(0));
	}

	public boolean isScreaming() {
		return this.dataManager.get(SCREAMING).booleanValue();
	}

	public int getRam() {
		return this.dataManager.get(RAM).intValue();
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new net.minecraft.entity.ai.EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new AIRam());
		this.tasks.addTask(4, new EntityAITempt(this, 1.25D, Items.WHEAT, false));
		this.tasks.addTask(5, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) {
		data = super.onInitialSpawn(d, data);
		if (this.rand.nextFloat() < 0.02F) this.dataManager.set(SCREAMING, Boolean.TRUE);
		return data;
	}

	protected float getJumpUpwardsMotion() {
		return 0.42F * 1.3F;
	}

	public void fall(float distance, float multiplier) {
		super.fall(distance - 10.0F, multiplier);
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		if (s.getItem() == Items.BUCKET && !this.isChild()) { // milking
			player.playSound(SoundEvents.ENTITY_COW_MILK, 1.0F, 1.2F);
			s.func_190918_g(1);
			if (s.func_190926_b()) player.setHeldItem(hand, new ItemStack(Items.MILK_BUCKET));
			else if (!player.inventory.addItemStackToInventory(new ItemStack(Items.MILK_BUCKET))) player.dropItem(new ItemStack(Items.MILK_BUCKET), false);
			return true;
		}
		return super.processInteract(player, hand);
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Items.WHEAT;
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		EntityGoat g = new EntityGoat(this.world);
		if (this.rand.nextFloat() < 0.02F) g.dataManager.set(SCREAMING, Boolean.TRUE);
		return g;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setBoolean("IsScreamingGoat", this.isScreaming());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.dataManager.set(SCREAMING, Boolean.valueOf(tag.getBoolean("IsScreamingGoat")));
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_SHEEP_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_SHEEP_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SHEEP_DEATH;
	}

	protected float getSoundPitch() {
		return super.getSoundPitch() * (this.isScreaming() ? 1.6F : 0.8F);
	}

	/** Pick something nearby, lower the head for a second, then charge in a straight line. */
	class AIRam extends EntityAIBase {
		Vec3d dir;
		int phase;

		AIRam() {
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntityGoat g = EntityGoat.this;
			if (g.isChild() || g.isInWater() || !g.onGround) return false;
			if (--g.ramCooldown > 0) return false;
			g.ramCooldown = g.isScreaming() ? 100 + g.rand.nextInt(200) : 600 + g.rand.nextInt(5400);
			List<EntityLivingBase> l = g.world.getEntitiesWithinAABB(EntityLivingBase.class, g.getEntityBoundingBox().expandXyz(12.0D),
					e -> e != g && !(e instanceof EntityGoat) && !(e instanceof EntityPlayer && (((EntityPlayer) e).isSneaking() || ((EntityPlayer) e).capabilities.isCreativeMode)));
			if (l.isEmpty()) return false;
			EntityLivingBase t = l.get(g.rand.nextInt(l.size()));
			this.dir = new Vec3d(t.posX - g.posX, 0.0D, t.posZ - g.posZ).normalize();
			return true;
		}

		public void startExecuting() {
			this.phase = 0;
			EntityGoat.this.getNavigator().clearPathEntity();
			EntityGoat.this.hornDropped = false;
		}

		public boolean continueExecuting() {
			return this.phase < 60 && EntityGoat.this.isEntityAlive();
		}

		public void resetTask() {
			EntityGoat.this.dataManager.set(RAM, Integer.valueOf(0));
		}

		public void updateTask() {
			EntityGoat g = EntityGoat.this;
			this.phase++;
			g.rotationYaw = g.renderYawOffset = g.rotationYawHead = (float) (MathHelper.atan2(this.dir.zCoord, this.dir.xCoord) * (180D / Math.PI)) - 90.0F;
			g.dataManager.set(RAM, Integer.valueOf(this.phase));
			if (this.phase < 20) return; // head down, getting ready
			g.motionX = this.dir.xCoord * 0.4D;
			g.motionZ = this.dir.zCoord * 0.4D;
			for (EntityLivingBase e : g.world.getEntitiesWithinAABB(EntityLivingBase.class, g.getEntityBoundingBox().expandXyz(0.3D), e -> e != g && !(e instanceof EntityGoat))) {
				e.attackEntityFrom(DamageSource.causeMobDamage(g), g.isChild() ? 1.0F : 2.0F);
				e.knockBack(g, 2.5F, -this.dir.xCoord, -this.dir.zCoord);
				e.velocityChanged = true;
				g.playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK, 1.0F, 1.4F);
				this.phase = 60;
				return;
			}
			if (g.isCollidedHorizontally) {
				net.minecraft.util.math.BlockPos hit = new net.minecraft.util.math.BlockPos(g.posX + this.dir.xCoord, g.posY + 0.5D, g.posZ + this.dir.zCoord);
				net.minecraft.block.Block b = g.world.getBlockState(hit).getBlock();
				boolean hard = b instanceof net.minecraft.block.BlockLog || b == net.minecraft.init.Blocks.STONE || b instanceof net.minecraft.block.BlockOre
						|| b == net.minecraft.init.Blocks.PACKED_ICE || b == net.minecraft.init.Blocks.COAL_ORE;
				if (hard && !g.hornDropped && !g.world.isRemote && net.minecraft.backport.v1_17.Backport117.GOAT_HORN != null) {
					g.hornDropped = true;
					g.entityDropItem(net.minecraft.backport.v1_19.Items119.GoatHorn.of(net.minecraft.backport.v1_17.Backport117.GOAT_HORN, (g.isScreaming() ? 4 : 0) + g.getRNG().nextInt(4)), 0.5F);
				}
				g.playSound(SoundEvents.BLOCK_WOOD_HIT, 1.0F, 0.8F);
				this.phase = 60;
			}
		}
	}

}
