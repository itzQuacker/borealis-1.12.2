package net.minecraft.backport.v1_16.mob;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;

/**
 * 1.16 piglin: attacks players who aren't wearing any gold armour. Hand it a gold
 * ingot (or drop one near it) and it admires it for a few seconds, then gives
 * something back from the 1.16 bartering list. Turns into a zombie pigman after
 * 15 seconds outside the nether.
 */
public class EntityPiglin extends EntityMob {

	private int admireTicks, overworldTicks;

	public EntityPiglin(World world) {
		super(world);
		this.setSize(0.6F, 1.95F);
		this.experienceValue = 5;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
		this.tasks.addTask(7, new EntityAIWanderAvoidWater(this, 0.8D));
		this.tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true, false,
				p -> p != null && !wearsGold(p) && this.admireTicks == 0));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.35D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
	}

	static boolean wearsGold(EntityLivingBase e) {
		for (ItemStack s : e.getArmorInventoryList()) {
			if (s.getItem() instanceof ItemArmor && ((ItemArmor) s.getItem()).getArmorMaterial() == ItemArmor.ArmorMaterial.GOLD) return true;
		}
		return false;
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData data) {
		data = super.onInitialSpawn(difficulty, data);
		this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
		if (this.rand.nextFloat() < 0.1F) this.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		return data;
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack held = player.getHeldItem(hand);
		if (held.getItem() == Items.GOLD_INGOT && this.admireTicks == 0) {
			if (!this.world.isRemote) {
				if (!player.capabilities.isCreativeMode) held.func_190918_g(1);
				startAdmiring();
			}
			return true;
		}
		return super.processInteract(player, hand);
	}

	private void startAdmiring() {
		this.admireTicks = 120;
		this.setAttackTarget(null);
		this.getNavigator().clearPathEntity();
		this.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(Items.GOLD_INGOT));
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) return;
		if (this.admireTicks > 0) {
			this.getNavigator().clearPathEntity();
			if (--this.admireTicks == 0) {
				this.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, ItemStack.field_190927_a);
				this.entityDropItem(Barter.roll(this.rand), 0.5F);
				this.playSound(SoundEvents.ENTITY_ZOMBIE_PIG_AMBIENT, 1.0F, 1.4F);
			}
		} else if (this.ticksExisted % 10 == 0 && this.getAttackTarget() == null) {
			// walk over to gold lying nearby and pick it up
			List<EntityItem> items = this.world.getEntitiesWithinAABB(EntityItem.class, this.getEntityBoundingBox().expand(8.0D, 3.0D, 8.0D));
			for (EntityItem it : items) {
				if (it.getEntityItem().getItem() != Items.GOLD_INGOT || it.cannotPickup()) continue;
				if (this.getDistanceSqToEntity(it) < 2.5D) {
					it.getEntityItem().func_190918_g(1);
					if (it.getEntityItem().func_190926_b()) it.setDead();
					startAdmiring();
				} else {
					this.getNavigator().tryMoveToEntityLiving(it, 1.0D);
				}
				break;
			}
		}
		if (this.world.provider.getDimensionType() != DimensionType.NETHER && !this.isAIDisabled()) {
			if (++this.overworldTicks > 300) zombify();
		} else {
			this.overworldTicks = 0;
		}
	}

	private void zombify() {
		EntityPigZombie z = new EntityPigZombie(this.world);
		z.copyLocationAndAnglesFrom(this);
		z.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).copy());
		this.world.spawnEntityInWorld(z);
		this.setDead();
	}

	public void writeEntityToNBT(NBTTagCompound c) {
		super.writeEntityToNBT(c);
		c.setInteger("TimeInOverworld", this.overworldTicks);
	}

	public void readEntityFromNBT(NBTTagCompound c) {
		super.readEntityFromNBT(c);
		this.overworldTicks = c.getInteger("TimeInOverworld");
	}

	public boolean getCanSpawnHere() {
		return this.world.getBlockState(new net.minecraft.util.math.BlockPos(this).down()).getBlock() != Blocks.NETHER_WART_BLOCK && super.getCanSpawnHere();
	}

	protected boolean isValidLightLevel() {
		return true;
	}

	/** 1.20: a charged creeper's explosion makes a piglin drop its head. */
	public void onDeath(net.minecraft.util.DamageSource cause) {
		super.onDeath(cause);
		if (!this.world.isRemote && cause.getEntity() instanceof net.minecraft.entity.monster.EntityCreeper) {
			net.minecraft.entity.monster.EntityCreeper c = (net.minecraft.entity.monster.EntityCreeper) cause.getEntity();
			if (c.getPowered() && c.isAIEnabled()) {
				c.incrementDroppedSkulls();
				this.entityDropItem(new net.minecraft.item.ItemStack(net.minecraft.init.Items.SKULL, 1, 6), 0.0F);
			}
		}
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_ZOMBIE_PIG_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_ZOMBIE_PIG_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_ZOMBIE_PIG_DEATH;
	}

	protected float getSoundPitch() {
		return 1.3F + this.rand.nextFloat() * 0.2F;
	}

	/**
	 * The 1.16.1 piglin bartering table (the version speedruns are played on; 1.16.2 later halved the
	 * pearls): 423 in all, ender pearls 20 of them (4 to 8), fire resistance potions 20. Soul speed
	 * boots and books (13) aren't in 1.12: those rolls give a fire resistance potion instead.
	 */
	static final class Barter {
		private static final Object[][] TABLE = { { "fire_res_book", 5, 1, 1 }, { "fire_res_boots", 8, 1, 1 }, { "fire_res_splash", 10, 1, 1 },
				{ "fire_res", 10, 1, 1 }, { "iron_nugget", 10, 9, 36 }, { "quartz", 20, 8, 16 }, { "glowstone_dust", 20, 5, 12 },
				{ "magma_cream", 20, 2, 6 }, { "ender_pearl", 20, 4, 8 }, { "string", 20, 8, 24 }, { "fire_charge", 40, 1, 5 },
				{ "gravel", 40, 8, 16 }, { "leather", 40, 4, 10 }, { "nether_brick", 40, 4, 16 }, { "obsidian", 40, 1, 1 },
				{ "crying_obsidian", 40, 1, 3 }, { "soul_sand", 40, 4, 16 } };

		static ItemStack roll(net.lax1dude.eaglercraft.EaglercraftRandom rand) {
			int total = 0;
			for (Object[] e : TABLE) total += ((Integer) e[1]).intValue();
			int r = rand.nextInt(total);
			for (Object[] e : TABLE) {
				r -= ((Integer) e[1]).intValue();
				if (r < 0) {
					String name = (String) e[0];
					if (name.startsWith("fire_res")) {
						ItemStack pot = new ItemStack(name.equals("fire_res_splash") ? Items.SPLASH_POTION : Items.POTIONITEM);
						return net.minecraft.potion.PotionUtils.addPotionToItemStack(pot, net.minecraft.init.PotionTypes.FIRE_RESISTANCE);
					}
					Item item = Item.getByNameOrId(name);
					if (item == null) break;
					int min = ((Integer) e[2]).intValue(), max = ((Integer) e[3]).intValue();
					return new ItemStack(item, min + rand.nextInt(max - min + 1));
				}
			}
			return new ItemStack(Items.GOLD_NUGGET, 3);
		}
	}
}
