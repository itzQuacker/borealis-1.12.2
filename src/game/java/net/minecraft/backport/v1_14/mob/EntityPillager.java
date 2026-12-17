package net.minecraft.backport.v1_14.mob;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.AbstractIllager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;

/**
 * 1.14 pillager: pulls back its crossbow, waits a moment and shoots. Roams in
 * patrols led by a captain wearing the ominous banner; killing a captain gives
 * you Bad Omen, which starts a raid when you walk into a village.
 */
public class EntityPillager extends AbstractIllager implements IRangedAttackMob {

	public EntityPillager(World world) {
		super(world);
		this.setSize(0.6F, 1.95F);
	}

	protected void initEntityAI() {
		super.initEntityAI();
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(3, new EntityAICrossbowAttack(this, 1.0D, 8.0F));
		this.tasks.addTask(8, new EntityAIWander(this, 0.6D));
		this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 15.0F, 1.0F));
		this.tasks.addTask(10, new EntityAIWatchClosest(this, EntityLiving.class, 15.0F));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[] { AbstractIllager.class }));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityVillager>(this, EntityVillager.class, false));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityIronGolem>(this, EntityIronGolem.class, true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.35D);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24.0D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, IEntityLivingData data) {
		this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(net.minecraft.backport.v1_14.Backport114.CROSSBOW));
		this.setEnchantmentBasedOnDifficulty(difficulty);
		return super.onInitialSpawn(difficulty, data);
	}

	/** Makes this pillager a patrol captain with an ominous banner. */
	public void makeCaptain() {
		ItemStack banner = new ItemStack(Items.BANNER, 1, 15);
		net.minecraft.nbt.NBTTagCompound bet = banner.func_190925_c("BlockEntityTag");
		net.minecraft.nbt.NBTTagList patterns = new net.minecraft.nbt.NBTTagList();
		String[][] p = { { "mr", "6" }, { "bs", "7" }, { "cs", "8" }, { "bo", "7" }, { "ms", "15" }, { "hh", "7" }, { "mc", "7" }, { "bo", "15" } };
		for (String[] q : p) {
			net.minecraft.nbt.NBTTagCompound t = new net.minecraft.nbt.NBTTagCompound();
			t.setString("Pattern", q[0]);
			t.setInteger("Color", Integer.parseInt(q[1]));
			patterns.appendTag(t);
		}
		bet.setTag("Patterns", patterns);
		bet.setInteger("Base", 15);
		banner.setStackDisplayName("§6§oOminous Banner");
		this.setItemStackToSlot(EntityEquipmentSlot.HEAD, banner);
		this.setDropChance(EntityEquipmentSlot.HEAD, 2.0F);
	}

	public boolean isOnSameTeam(net.minecraft.entity.Entity e) {
		if (super.isOnSameTeam(e)) return true;
		return e instanceof AbstractIllager && this.getTeam() == null && e.getTeam() == null;
	}

	protected ResourceLocation getLootTable() {
		return LootTableList.EMPTY;
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		int n = this.rand.nextInt(3 + looting);
		for (int i = 0; i < n; i++) this.dropItem(Items.ARROW, 1);
	}

	public void attackEntityWithRangedAttack(EntityLivingBase target, float distanceFactor) {
		ItemStack crossbow = this.getHeldItemMainhand();
		if (crossbow.getItem() instanceof net.minecraft.backport.v1_14.ItemCrossbow) {
			// aim at the target, a little above its middle
			double dx = target.posX - this.posX, dz = target.posZ - this.posZ;
			double dy = target.getEntityBoundingBox().minY + target.height / 3.0F - (this.posY + this.getEyeHeight() - 0.1D);
			double flat = MathHelper.sqrt(dx * dx + dz * dz);
			this.rotationYaw = (float) (MathHelper.atan2(dz, dx) * (180D / Math.PI)) - 90.0F;
			this.rotationPitch = (float) -(MathHelper.atan2(dy + flat * 0.2D, flat) * (180D / Math.PI));
			net.minecraft.backport.v1_14.ItemCrossbow.fire(this.world, this, net.minecraft.util.EnumHand.MAIN_HAND, crossbow, 1.6F,
					(float) (14 - this.world.getDifficulty().getDifficultyId() * 4));
		}
	}

	/** Charging flag (illager data bit 2) so clients can show the pull-back pose. */
	public void setCharging(boolean charging) {
		this.func_193079_a(2, charging);
	}

	public boolean isCharging() {
		return this.func_193078_a(2);
	}

	/** Raid / patrol captain (wears the ominous banner). */
	public boolean isCaptain() {
		ItemStack head = this.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
		return head.getItem() == Items.BANNER && head.hasDisplayName() && head.getDisplayName().contains("Ominous Banner");
	}

	public void onDeath(net.minecraft.util.DamageSource cause) {
		super.onDeath(cause);
		net.minecraft.backport.v1_14.raid.Raids.onRaiderDeath(this, cause);
	}

	public boolean func_193096_dj() {
		return this.func_193078_a(1);
	}

	public void setSwingingArms(boolean swinging) {
		this.func_193079_a(1, swinging);
	}

	public AbstractIllager.IllagerArmPose func_193077_p() {
		if (this.isCharging()) return AbstractIllager.IllagerArmPose.CROSSBOW_CHARGE;
		if (this.getHeldItemMainhand().getItem() instanceof net.minecraft.backport.v1_14.ItemCrossbow) return AbstractIllager.IllagerArmPose.CROSSBOW_HOLD;
		return this.func_193096_dj() ? AbstractIllager.IllagerArmPose.ATTACKING : AbstractIllager.IllagerArmPose.NEUTRAL;
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_VINDICATION_ILLAGER_AMBIENT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VINDICATION_ILLAGER_DEATH;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_VINDICATION_ILLAGER_HURT;
	}

}
