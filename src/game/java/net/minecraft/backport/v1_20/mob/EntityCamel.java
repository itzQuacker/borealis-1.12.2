package net.minecraft.backport.v1_20.mob;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * 1.20 camel: a tall mount for two that needs no taming (just a saddle). Instead of
 * jumping it dashes forward (hold and let go of jump), then needs a few seconds to
 * recover. It sits down now and then; breed with cactus.
 */
public class EntityCamel extends AbstractHorse {

	private static final DataParameter<Boolean> SITTING = EntityDataManager.<Boolean>createKey(15, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> DASH = EntityDataManager.<Integer>createKey(16, DataSerializers.VARINT);
	int sitTimer;

	public EntityCamel(World world) {
		super(world);
		this.setSize(1.7F, 2.375F);
		this.stepHeight = 1.5F;
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SITTING, Boolean.FALSE);
		this.dataManager.register(DASH, Integer.valueOf(0));
	}

	public boolean isSitting() {
		return this.dataManager.get(SITTING).booleanValue();
	}

	/** Ticks of dash cooldown left (the model leans forward while it's high). */
	public int getDash() {
		return this.dataManager.get(DASH).intValue();
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.09D);
		this.getEntityAttribute(JUMP_STRENGTH).setBaseValue(0.42D);
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance d, @Nullable IEntityLivingData data) {
		data = super.onInitialSpawn(d, data);
		this.setHorseTamed(true);
		return data;
	}

	public boolean isBreedingItem(ItemStack s) {
		return s.getItem() == Item.getItemFromBlock(Blocks.CACTUS);
	}

	public EntityAgeable createChild(EntityAgeable mate) {
		EntityCamel c = new EntityCamel(this.world);
		c.setHorseTamed(true);
		return c;
	}

	public boolean canMateWith(EntityAnimal other) {
		return other != this && other instanceof EntityCamel && this.isInLove() && other.isInLove();
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		if (this.isChild() || s.getItem() == Items.SPAWN_EGG) return super.processInteract(player, hand);
		if (player.isSneaking()) {
			this.openGUI(player);
			return true;
		}
		if (this.isBreedingItem(s)) {
			if (!this.world.isRemote && this.getGrowingAge() == 0 && !this.isInLove()) {
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				this.setInLove(player);
				return true;
			}
			if (this.getHealth() < this.getMaxHealth()) {
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
				this.heal(2.0F);
				return true;
			}
		}
		if (!this.isHorseSaddled() && s.getItem() == Items.SADDLE) {
			if (!this.world.isRemote) {
				this.horseChest.setInventorySlotContents(0, s.splitStack(1));
				this.updateHorseSlots();
			}
			this.playSound(SoundEvents.ENTITY_HORSE_SADDLE, 0.5F, 1.0F);
			return true;
		}
		if (this.isHorseSaddled() && this.canFitPassenger(player)) {
			if (!this.world.isRemote) {
				this.dataManager.set(SITTING, Boolean.FALSE);
				player.rotationYaw = this.rotationYaw;
				player.rotationPitch = this.rotationPitch;
				player.startRiding(this);
			}
			return true;
		}
		return super.processInteract(player, hand);
	}

	protected boolean canFitPassenger(Entity passenger) {
		return this.getPassengers().size() < 2;
	}

	public double getMountedYOffset() {
		return this.isSitting() ? 0.75D : 1.7D;
	}

	public void updatePassenger(Entity passenger) {
		super.updatePassenger(passenger);
		int i = this.getPassengers().indexOf(passenger);
		if (i < 0) return;
		float off = this.getPassengers().size() > 1 ? (i == 0 ? 0.5F : -0.7F) : 0.5F;
		Vec3d v = new Vec3d(0, 0, off).rotateYaw(-this.renderYawOffset * 0.017453292F);
		passenger.setPosition(this.posX + v.xCoord, this.posY + this.getMountedYOffset() + passenger.getYOffset(), this.posZ + v.zCoord);
	}

	/** Only the front rider steers. */
	@Nullable
	public Entity getControllingPassenger() {
		return this.getPassengers().isEmpty() ? null : this.getPassengers().get(0);
	}

	public void func_191986_a(float strafe, float up, float forward) {
		// a dash instead of a jump
		if (this.isBeingRidden() && this.jumpPower > 0.0F) {
			if (this.onGround && this.getDash() == 0) {
				float f = MathHelper.sin(this.rotationYaw * 0.017453292F), c = MathHelper.cos(this.rotationYaw * 0.017453292F);
				double power = 1.4D * this.jumpPower;
				this.motionX += -f * power;
				this.motionZ += c * power;
				this.motionY += 0.3D * this.jumpPower;
				this.isAirBorne = true;
				if (!this.world.isRemote) this.dataManager.set(DASH, Integer.valueOf(55));
				this.playSound(SoundEvents.ENTITY_HORSE_GALLOP, 0.8F, 0.8F);
			}
			this.jumpPower = 0.0F;
		}
		if (this.isSitting()) {
			strafe = 0;
			forward = 0;
		}
		super.func_191986_a(strafe, up, forward);
	}

	public void setJumpPower(int p) {
		if (this.getDash() == 0) super.setJumpPower(p);
	}

	public boolean canJump() {
		return this.isHorseSaddled() && this.getDash() == 0;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote) return;
		if (this.getDash() > 0) this.dataManager.set(DASH, Integer.valueOf(this.getDash() - 1));
		if (this.isBeingRidden()) return;
		// sit down for a while now and then
		if (--this.sitTimer <= 0) {
			boolean sit = !this.isSitting() && this.rand.nextInt(3) == 0 && this.onGround;
			this.dataManager.set(SITTING, Boolean.valueOf(sit));
			this.sitTimer = sit ? 600 + this.rand.nextInt(1200) : 400 + this.rand.nextInt(1600);
		}
		if (this.isSitting()) {
			this.getNavigator().clearPathEntity();
			this.motionX = 0;
			this.motionZ = 0;
		}
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || (this.isSitting() && !this.isBeingRidden());
	}

	public boolean attackEntityFrom(net.minecraft.util.DamageSource src, float amt) {
		if (!this.world.isRemote) this.dataManager.set(SITTING, Boolean.FALSE);
		return super.attackEntityFrom(src, amt);
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setBoolean("Sitting", this.isSitting());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.dataManager.set(SITTING, Boolean.valueOf(tag.getBoolean("Sitting")));
	}

	protected SoundEvent getAmbientSound() {
		return net.minecraft.backport.core.BPSounds.get("entity.camel.ambient");
	}

	protected SoundEvent getHurtSound(net.minecraft.util.DamageSource s) {
		return net.minecraft.backport.core.BPSounds.get("entity.camel.hurt");
	}

	protected SoundEvent getDeathSound() {
		return net.minecraft.backport.core.BPSounds.get("entity.camel.death");
	}

	public boolean func_190677_dK() { // can wear armour
		return false;
	}

	public boolean func_190685_dA() { // can be saddled
		return true;
	}

	static boolean isRider(EntityLivingBase e) {
		return e.getRidingEntity() instanceof EntityCamel;
	}
}
