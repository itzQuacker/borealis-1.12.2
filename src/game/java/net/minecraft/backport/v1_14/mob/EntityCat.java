package net.minecraft.backport.v1_14.mob;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * 1.14 cat: the village cat split off from the ocelot. Eleven coats, tamed with
 * raw fish like before, and a tamed cat wears a collar you can dye.
 */
public class EntityCat extends EntityOcelot {

	public static final String[] COATS = { "tabby", "black", "red", "siamese", "british_shorthair", "calico", "persian", "ragdoll", "white", "jellie", "all_black" };
	private static final DataParameter<Integer> COAT = EntityDataManager.<Integer>createKey(16, DataSerializers.VARINT);
	private static final DataParameter<Integer> COLLAR = EntityDataManager.<Integer>createKey(17, DataSerializers.VARINT);

	public EntityCat(World world) {
		super(world);
		this.setTameSkin(1); // keeps the ocelot code from spawning ocelot kittens with it
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(COAT, Integer.valueOf(0));
		this.dataManager.register(COLLAR, Integer.valueOf(EnumDyeColor.RED.getDyeDamage()));
	}

	public int getCoat() {
		return Math.max(0, Math.min(COATS.length - 1, this.dataManager.get(COAT).intValue()));
	}

	public void setCoat(int c) {
		this.dataManager.set(COAT, Integer.valueOf(c));
	}

	/** Collar colour as dye damage (EnumDyeColor.byDyeDamage). */
	public int getCollar() {
		return this.dataManager.get(COLLAR).intValue();
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, IEntityLivingData data) {
		data = super.onInitialSpawn(difficulty, data);
		this.setCoat(this.rand.nextInt(COATS.length - 1)); // all_black only comes from swamp huts
		return data;
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		if (this.isTamed() && this.isOwner(player) && stack.getItem() instanceof ItemDye) {
			int dye = stack.getMetadata();
			if (dye != this.getCollar()) {
				if (!this.world.isRemote) this.dataManager.set(COLLAR, Integer.valueOf(dye));
				if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
				return true;
			}
		}
		return super.processInteract(player, hand);
	}

	public EntityOcelot createChild(EntityAgeable mate) {
		EntityCat c = new EntityCat(this.world);
		c.setCoat(this.rand.nextBoolean() || !(mate instanceof EntityCat) ? this.getCoat() : ((EntityCat) mate).getCoat());
		if (this.isTamed()) {
			c.setOwnerId(this.getOwnerId());
			c.setTamed(true);
			c.dataManager.set(COLLAR, Integer.valueOf(this.getCollar()));
		}
		return c;
	}

	public String getName() {
		return this.hasCustomName() ? this.getCustomNameTag() : net.minecraft.util.text.translation.I18n.translateToLocal("entity.cat.name");
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("CatType", this.getCoat());
		tag.setByte("CollarColor", (byte) this.getCollar());
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.setCoat(tag.getInteger("CatType"));
		if (tag.hasKey("CollarColor")) this.dataManager.set(COLLAR, Integer.valueOf(tag.getByte("CollarColor")));
	}

	public boolean isNotColliding() {
		return this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this) && this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
				&& !this.world.containsAnyLiquid(this.getEntityBoundingBox());
	}
}
