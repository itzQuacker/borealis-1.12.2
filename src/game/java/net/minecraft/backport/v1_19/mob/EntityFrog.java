package net.minecraft.backport.v1_19.mob;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.backport.v1_19.Backport119;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.19 frog: temperate, warm or cold depending on where it grew up. It eats small slimes,
 * and small magma cubes turn into froglights of its colour. Breed two with slimeballs and
 * one of them lays frogspawn on the nearest water.
 */
public class EntityFrog extends EntityAnimal {

	public static final String[] VARIANTS = { "temperate", "warm", "cold" };
	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Integer> TONGUE = EntityDataManager.<Integer>createKey(14, DataSerializers.VARINT);
	boolean pregnant;

	public EntityFrog(World world) {
		super(world);
		this.setSize(0.5F, 0.5F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(VARIANT, Integer.valueOf(0));
		this.dataManager.register(TONGUE, Integer.valueOf(0));
	}

	public int getVariant() {
		return this.dataManager.get(VARIANT).intValue();
	}

	public void setVariant(int v) {
		this.dataManager.set(VARIANT, Integer.valueOf(Math.max(0, Math.min(2, v))));
	}

	/** Ticks left of the tongue flick (for the model). */
	public int getTongue() {
		return this.dataManager.get(TONGUE).intValue();
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 1.6D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new AILaySpawn());
		this.tasks.addTask(4, new EntityAITempt(this, 1.2D, Items.SLIME_BALL, false));
		this.tasks.addTask(5, new AIEat());
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
	}

	/** 0 temperate, 1 warm, 2 cold, from the biome. */
	public static int variantFor(World world, BlockPos pos) {
		Biome b = world.getBiome(pos);
		if (b instanceof net.minecraft.world.biome.BiomeHell) return 1;
		float t = b.getFloatTemperature(pos);
		if (b.isSnowyBiome() || t < 0.15F) return 2;
		if (t >= 0.95F || net.minecraft.backport.v1_19.Gen119.isMangroveSwamp(world, pos)) return 1;
		return 0;
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance d, @Nullable IEntityLivingData data) {
		data = super.onInitialSpawn(d, data);
		this.setVariant(variantFor(this.world, new BlockPos(this)));
		return data;
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Items.SLIME_BALL;
	}

	/** Frogs don't have babies: one of the pair gets ready to lay frogspawn instead. */
	public EntityAgeable createChild(EntityAgeable mate) {
		this.pregnant = true;
		this.setGrowingAge(6000);
		this.resetInLove();
		if (mate instanceof EntityAnimal) {
			((EntityAnimal) mate).setGrowingAge(6000);
			((EntityAnimal) mate).resetInLove();
		}
		return null;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (!this.world.isRemote && this.getTongue() > 0) this.dataManager.set(TONGUE, Integer.valueOf(this.getTongue() - 1));
	}

	public void fall(float distance, float mult) {
		super.fall(Math.max(0, distance - 5), mult); // frogs jump and land softly
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setString("variant", "minecraft:" + VARIANTS[this.getVariant()]);
		tag.setBoolean("Pregnant", this.pregnant);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		String v = tag.getString("variant");
		for (int i = 0; i < 3; i++) if (v.endsWith(VARIANTS[i])) this.setVariant(i);
		this.pregnant = tag.getBoolean("Pregnant");
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get("entity.frog.ambient");
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return BPSounds.get("entity.frog.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.frog.death");
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
		this.playSound(BPSounds.get("entity.frog.step"), 0.15F, 1.0F);
	}

	/** Hunts small slimes and small magma cubes with its tongue. */
	class AIEat extends EntityAIBase {
		EntityLiving prey;
		int timer;

		AIEat() {
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (EntityFrog.this.rand.nextInt(20) != 0) return false;
			List<EntitySlime> l = EntityFrog.this.world.getEntitiesWithinAABB(EntitySlime.class, EntityFrog.this.getEntityBoundingBox().expandXyz(10.0D),
					s -> s.isEntityAlive() && s.getSlimeSize() == 1);
			if (l.isEmpty()) return false;
			this.prey = l.get(0);
			return true;
		}

		public boolean continueExecuting() {
			return this.prey != null && this.prey.isEntityAlive() && this.timer < 200;
		}

		public void startExecuting() {
			this.timer = 0;
		}

		public void resetTask() {
			this.prey = null;
			EntityFrog.this.getNavigator().clearPathEntity();
		}

		public void updateTask() {
			EntityFrog f = EntityFrog.this;
			this.timer++;
			f.getLookHelper().setLookPositionWithEntity(this.prey, 30.0F, 30.0F);
			if (f.getDistanceSqToEntity(this.prey) > 2.5D * 2.5D) {
				if (this.timer % 10 == 1) f.getNavigator().tryMoveToEntityLiving(this.prey, 1.2D);
				return;
			}
			f.getNavigator().clearPathEntity();
			if (f.getTongue() == 0) {
				f.dataManager.set(TONGUE, Integer.valueOf(10));
				f.playSound(BPSounds.get("entity.frog.tongue"), 2.0F, 1.0F);
			} else if (f.getTongue() == 7) {
				f.playSound(BPSounds.get("entity.frog.eat"), 2.0F, 1.0F);
				if (this.prey instanceof EntityMagmaCube) {
					net.minecraft.block.Block light = Backport119.FROGLIGHTS[f.getVariant()];
					if (light != null) this.prey.entityDropItem(new ItemStack(light), 0.0F);
				} else {
					this.prey.entityDropItem(new ItemStack(Items.SLIME_BALL), 0.0F);
				}
				this.prey.setDead();
				this.prey = null;
			}
		}
	}

	/** After breeding: find still water and lay frogspawn on it. */
	class AILaySpawn extends EntityAIBase {
		BlockPos target;

		AILaySpawn() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!EntityFrog.this.pregnant || Backport119.FROGSPAWN == null) return false;
			BlockPos me = new BlockPos(EntityFrog.this);
			for (int i = 0; i < 40; i++) {
				BlockPos p = me.add(EntityFrog.this.rand.nextInt(17) - 8, EntityFrog.this.rand.nextInt(7) - 3, EntityFrog.this.rand.nextInt(17) - 8);
				if (EntityFrog.this.world.getBlockState(p).getMaterial() == Material.WATER && EntityFrog.this.world.isAirBlock(p.up())
						&& Backport119.FROGSPAWN.canPlaceBlockAt(EntityFrog.this.world, p.up())) {
					this.target = p;
					return true;
				}
			}
			return false;
		}

		public boolean continueExecuting() {
			return EntityFrog.this.pregnant && this.target != null && !EntityFrog.this.getNavigator().noPath();
		}

		public void startExecuting() {
			EntityFrog.this.getNavigator().tryMoveToXYZ(this.target.getX() + 0.5D, this.target.getY() + 1, this.target.getZ() + 0.5D, 1.0D);
		}

		public void updateTask() {
			EntityFrog f = EntityFrog.this;
			if (f.getDistanceSq(this.target.up()) < 4.0D && Backport119.FROGSPAWN.canPlaceBlockAt(f.world, this.target.up())) {
				f.world.setBlockState(this.target.up(), Backport119.FROGSPAWN.getDefaultState(), 3);
				f.playSound(BPSounds.get("entity.frog.lay_spawn"), 1.0F, 1.0F);
				f.pregnant = false;
				f.getNavigator().clearPathEntity();
			}
		}

		public void resetTask() {
			// if it lost its way but is standing on water, lay the spawn right here
			EntityFrog f = EntityFrog.this;
			BlockPos p = new BlockPos(f);
			if (f.pregnant && f.world.getBlockState(p.down()).getMaterial() == Material.WATER && Backport119.FROGSPAWN.canPlaceBlockAt(f.world, p)) {
				f.world.setBlockState(p, Backport119.FROGSPAWN.getDefaultState(), 3);
				f.pregnant = false;
			}
			this.target = null;
		}
	}

	static boolean isSlime(Item i) {
		return i == Items.SLIME_BALL;
	}

	static final net.minecraft.block.Block WATER = Blocks.WATER;
}
