package net.minecraft.backport.v1_14.mob;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.INpc;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityAIWatchClosest2;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

/**
 * 1.14 wandering trader: turns up near players now and then with two llamas,
 * sells five common and one rare item for emeralds, and leaves after about two days.
 */
public class EntityWanderingTrader extends EntityAgeable implements INpc, IMerchant {

	private EntityPlayer customer;
	private MerchantRecipeList recipes;
	private int despawnDelay;

	public EntityWanderingTrader(World world) {
		super(world);
		this.setSize(0.6F, 1.95F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityZombie>(this, EntityZombie.class, 8.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityEvoker>(this, EntityEvoker.class, 12.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityVindicator>(this, EntityVindicator.class, 8.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityVex>(this, EntityVex.class, 8.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityPillager>(this, EntityPillager.class, 15.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIPanic(this, 0.5D));
		this.tasks.addTask(4, new EntityAIWatchClosest2(this, EntityPlayer.class, 3.0F, 1.0F) {
			public boolean shouldExecute() {
				return EntityWanderingTrader.this.customer != null || super.shouldExecute();
			}
		});
		this.tasks.addTask(8, new EntityAIWanderAvoidWater(this, 0.35D) {
			public boolean shouldExecute() {
				return EntityWanderingTrader.this.customer == null && super.shouldExecute();
			}
		});
		this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(10, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5D);
	}

	public void setDespawnDelay(int ticks) {
		this.despawnDelay = ticks;
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		return null;
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		if (stack.getItem() == Items.NAME_TAG) {
			stack.interactWithEntity(player, this, hand);
			return true;
		}
		if (this.isEntityAlive() && this.customer == null && !this.isChild() && !player.isSneaking()) {
			if (!this.world.isRemote && !this.getRecipes(player).isEmpty()) {
				this.setCustomer(player);
				player.displayVillagerTradeGui(this);
			}
			return true;
		}
		return super.processInteract(player, hand);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (!this.world.isRemote) {
			if (this.customer != null && (this.customer.isDead || this.customer.getDistanceSqToEntity(this) > 64.0D)) this.setCustomer(null);
			if (this.despawnDelay > 0 && this.customer == null && --this.despawnDelay == 0) {
				for (net.minecraft.entity.passive.EntityLlama l : this.world.getEntitiesWithinAABB(net.minecraft.entity.passive.EntityLlama.class,
						this.getEntityBoundingBox().expandXyz(16.0D))) {
					if (l.getLeashed() && l.getLeashedToEntity() == this) l.setDead();
				}
				this.setDead();
			}
		}
	}

	public void setCustomer(EntityPlayer player) {
		this.customer = player;
	}

	public EntityPlayer getCustomer() {
		return this.customer;
	}

	public MerchantRecipeList getRecipes(EntityPlayer player) {
		if (this.recipes == null) this.populateTrades();
		return this.recipes;
	}

	public void setRecipes(MerchantRecipeList list) {
	}

	public void useRecipe(MerchantRecipe recipe) {
		recipe.incrementToolUses();
		this.livingSoundTime = -this.getTalkInterval();
		this.playSound(SoundEvents.ENTITY_VILLAGER_YES, this.getSoundVolume(), this.getSoundPitch());
		if (recipe.getRewardsExp()) {
			this.world.spawnEntityInWorld(new net.minecraft.entity.item.EntityXPOrb(this.world, this.posX, this.posY + 0.5D, this.posZ, 1 + this.rand.nextInt(4)));
		}
	}

	public void verifySellingItem(ItemStack stack) {
		if (!this.world.isRemote && this.livingSoundTime > -this.getTalkInterval() + 20) {
			this.livingSoundTime = -this.getTalkInterval();
			this.playSound(stack.func_190926_b() ? SoundEvents.ENTITY_VILLAGER_NO : SoundEvents.ENTITY_VILLAGER_YES, this.getSoundVolume(), this.getSoundPitch());
		}
	}

	public World func_190670_t_() {
		return this.world;
	}

	public BlockPos func_190671_u_() {
		return new BlockPos(this);
	}

	private static ItemStack s(Block b, int count, int meta) {
		return new ItemStack(b, count, meta);
	}

	private static ItemStack s(Item i, int count, int meta) {
		return new ItemStack(i, count, meta);
	}

	/** 1.14 wandering trader trades, using the 1.12 item (and backported blocks) closest to each. */
	private void populateTrades() {
		java.util.List<Object[]> common = new java.util.ArrayList<Object[]>();
		for (int i = 0; i < 6; i++) common.add(new Object[] { s(Blocks.SAPLING, 1, i), 5, 8 });
		for (int i = 0; i < 16; i++) common.add(new Object[] { s(Items.DYE, 3, i), 1, 12 });
		common.add(new Object[] { s(Items.SLIME_BALL, 1, 0), 4, 5 });
		common.add(new Object[] { s(Blocks.GLOWSTONE, 1, 0), 2, 5 });
		common.add(new Object[] { s(Blocks.SAND, 8, 0), 1, 8 });
		common.add(new Object[] { s(Blocks.SAND, 4, 1), 1, 6 });
		common.add(new Object[] { s(Blocks.DIRT, 3, 2), 1, 12 });
		common.add(new Object[] { s(Blocks.VINE, 1, 0), 1, 12 });
		common.add(new Object[] { s(Blocks.WATERLILY, 2, 0), 1, 5 });
		common.add(new Object[] { s(Blocks.CACTUS, 1, 0), 3, 8 });
		common.add(new Object[] { s(Blocks.REEDS, 1, 0), 1, 8 });
		common.add(new Object[] { s(Blocks.PUMPKIN, 1, 0), 1, 4 });
		common.add(new Object[] { s(Blocks.TALLGRASS, 1, 2), 1, 12 });
		common.add(new Object[] { s(Blocks.BROWN_MUSHROOM, 1, 0), 1, 12 });
		common.add(new Object[] { s(Blocks.RED_MUSHROOM, 1, 0), 1, 12 });
		common.add(new Object[] { s(Blocks.RED_FLOWER, 1, 0), 1, 12 });
		common.add(new Object[] { s(Blocks.YELLOW_FLOWER, 1, 0), 1, 12 });
		common.add(new Object[] { s(Items.WHEAT_SEEDS, 1, 0), 1, 12 });
		common.add(new Object[] { s(Items.BEETROOT_SEEDS, 1, 0), 1, 12 });
		common.add(new Object[] { s(Items.PUMPKIN_SEEDS, 1, 0), 1, 12 });
		common.add(new Object[] { s(Items.MELON_SEEDS, 1, 0), 1, 12 });
		if (net.minecraft.backport.v1_13.Backport113.KELP != null) {
			common.add(new Object[] { s(net.minecraft.backport.v1_13.Backport113.KELP, 1, 0), 3, 12 });
			common.add(new Object[] { s(net.minecraft.backport.v1_13.Backport113.SEA_PICKLE, 1, 0), 2, 5 });
		}
		java.util.List<Object[]> rare = new java.util.ArrayList<Object[]>();
		rare.add(new Object[] { s(Blocks.PACKED_ICE, 1, 0), 3, 6 });
		rare.add(new Object[] { s(Items.GUNPOWDER, 1, 0), 1, 8 });
		rare.add(new Object[] { s(Blocks.LOG, 1, 0), 1, 8 });
		rare.add(new Object[] { s(Blocks.LOG, 1, 1), 1, 8 });
		rare.add(new Object[] { s(Blocks.LOG, 1, 2), 1, 8 });
		rare.add(new Object[] { s(Blocks.LOG, 1, 3), 1, 8 });
		rare.add(new Object[] { s(Blocks.LOG2, 1, 0), 1, 8 });
		rare.add(new Object[] { s(Blocks.LOG2, 1, 1), 1, 8 });
		if (net.minecraft.backport.v1_13.Backport113.BLUE_ICE != null) rare.add(new Object[] { s(net.minecraft.backport.v1_13.Backport113.BLUE_ICE, 1, 0), 6, 6 });
		this.recipes = new MerchantRecipeList();
		java.util.Collections.shuffle(common, new java.util.Random(this.rand.nextLong()));
		for (int i = 0; i < 5; i++) add(common.get(i));
		add(rare.get(this.rand.nextInt(rare.size())));
	}

	private void add(Object[] t) {
		ItemStack sell = (ItemStack) t[0];
		this.recipes.add(new MerchantRecipe(new ItemStack(Items.EMERALD, ((Integer) t[1]).intValue()), ItemStack.field_190927_a, sell, 0, ((Integer) t[2]).intValue()));
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("DespawnDelay", this.despawnDelay);
		if (this.recipes != null) tag.setTag("Offers", this.recipes.getRecipiesAsTags());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.despawnDelay = tag.getInteger("DespawnDelay");
		if (tag.hasKey("Offers", 10)) this.recipes = new MerchantRecipeList(tag.getCompoundTag("Offers"));
	}

	protected boolean canDespawn() {
		return false;
	}

	protected SoundEvent getAmbientSound() {
		return this.customer != null ? SoundEvents.ENTITY_VILLAGER_TRADING : SoundEvents.ENTITY_VILLAGER_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.ENTITY_VILLAGER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VILLAGER_DEATH;
	}

	public float getEyeHeight() {
		return 1.62F;
	}
}
