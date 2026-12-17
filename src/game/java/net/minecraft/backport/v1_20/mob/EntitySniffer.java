package net.minecraft.backport.v1_20.mob;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.backport.v1_20.Backport120;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.20 sniffer: hatched from a sniffer egg, it sniffs about and digs up ancient seeds
 * (torchflower seeds or pitcher pods) from dirt, grass, moss and mud. Breed two with
 * torchflower seeds and they leave a sniffer egg.
 */
public class EntitySniffer extends EntityAnimal {

	public static final int IDLE = 0, SNIFFING = 1, DIGGING = 2, RISING = 3, HAPPY = 4;
	private static final DataParameter<Integer> STATE = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	int stateTicks, digCooldown = 2400;

	public EntitySniffer(World world) {
		super(world);
		this.setSize(1.9F, 1.75F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(STATE, Integer.valueOf(IDLE));
	}

	public int getState() {
		return this.dataManager.get(STATE).intValue();
	}

	void setState(int s, int ticks) {
		this.dataManager.set(STATE, Integer.valueOf(s));
		this.stateTicks = ticks;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new EntityAITempt(this, 1.25D, Backport120.TORCHFLOWER_SEEDS, false));
		this.tasks.addTask(4, new AIDig());
		this.tasks.addTask(5, new EntityAIFollowParent(this, 1.1D));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1D);
	}

	public boolean isBreedingItem(ItemStack s) {
		return s.getItem() == Backport120.TORCHFLOWER_SEEDS;
	}

	/** Breeding leaves a sniffer egg instead of a baby. */
	public EntityAgeable createChild(EntityAgeable mate) {
		this.entityDropItem(new ItemStack(Backport120.SNIFFER_EGG_ITEM), 0.0F);
		this.playSound(BPSounds.get("block.sniffer_egg.plop"), 1.0F, 1.0F);
		this.setGrowingAge(6000);
		this.resetInLove();
		if (mate instanceof EntityAnimal) {
			((EntityAnimal) mate).setGrowingAge(6000);
			((EntityAnimal) mate).resetInLove();
		}
		return null;
	}

	static boolean diggable(Block b) {
		return b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM || b == net.minecraft.backport.v1_17.Backport117.MOSS_BLOCK
				|| b == net.minecraft.backport.v1_17.Backport117.ROOTED_DIRT || b == net.minecraft.backport.v1_19.Backport119.MUD
				|| b == net.minecraft.backport.v1_19.Backport119.MUDDY_MANGROVE_ROOTS;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) {
			if (this.getState() == DIGGING) {
				IBlockState below = this.world.getBlockState(new BlockPos(this).down());
				for (int i = 0; i < 2; i++) this.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, this.posX + this.getLookVec().xCoord * 1.2D, this.posY + 0.1D,
						this.posZ + this.getLookVec().zCoord * 1.2D, 0, 0.15D, 0, Block.getStateId(below));
			}
			return;
		}
		if (this.digCooldown > 0) this.digCooldown--;
		if (this.getState() != IDLE && --this.stateTicks <= 0) {
			int s = this.getState();
			if (s == SNIFFING) this.setState(DIGGING, 120);
			else if (s == DIGGING) {
				this.entityDropItem(new ItemStack(this.rand.nextBoolean() ? Backport120.TORCHFLOWER_SEEDS : Backport120.PITCHER_POD), 0.5F);
				this.playSound(BPSounds.get("entity.sniffer.drop_seed"), 1.0F, 1.0F);
				this.setState(RISING, 30);
			} else if (s == RISING) this.setState(HAPPY, 40);
			else this.setState(IDLE, 0);
		}
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.getState() == DIGGING || this.getState() == RISING;
	}

	/** Every few minutes an adult that stands on soil sniffs, then digs up a seed. */
	class AIDig extends EntityAIBase {
		AIDig() {
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntitySniffer s = EntitySniffer.this;
			return !s.isChild() && s.digCooldown <= 0 && s.getState() == IDLE && s.onGround && s.rand.nextInt(100) == 0
					&& diggable(s.world.getBlockState(new BlockPos(s).down()).getBlock());
		}

		public void startExecuting() {
			EntitySniffer s = EntitySniffer.this;
			s.getNavigator().clearPathEntity();
			s.setState(SNIFFING, 40);
			s.playSound(BPSounds.get("entity.sniffer.sniffing"), 1.0F, 1.0F);
			s.digCooldown = 4800;
		}

		public boolean continueExecuting() {
			return EntitySniffer.this.getState() != IDLE;
		}
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("DigCooldown", this.digCooldown);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.digCooldown = tag.getInteger("DigCooldown");
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get("entity.sniffer.idle");
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return BPSounds.get("entity.sniffer.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.sniffer.death");
	}

	protected void playStepSound(BlockPos pos, Block block) {
		this.playSound(BPSounds.get("entity.sniffer.step"), 0.15F, 1.0F);
	}
}
