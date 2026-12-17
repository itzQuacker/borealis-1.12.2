package net.minecraft.backport.v1_19;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** 1.19 boat with a chest: one seat, and 27 slots you open by sneaking and using the boat. */
public class EntityChestBoat extends EntityBoat {

	/** The chest boat item for each boat type (by ordinal). */
	public static final Item[] ITEMS = new Item[EntityBoat.Type.values().length];

	private final InventoryBasic chest = new InventoryBasic("Boat with Chest", true, 27) {
		public boolean isUsableByPlayer(EntityPlayer player) {
			return !EntityChestBoat.this.isDead && player.getDistanceSqToEntity(EntityChestBoat.this) <= 64.0D;
		}
	};
	private boolean dropContents = true;

	public EntityChestBoat(World world) {
		super(world);
	}

	public EntityChestBoat(World world, double x, double y, double z) {
		super(world, x, y, z);
	}

	public Item getItemBoat() {
		Item i = ITEMS[this.getBoatType().ordinal()];
		return i != null ? i : super.getItemBoat();
	}

	protected boolean canFitPassenger(Entity passenger) {
		return this.getPassengers().isEmpty();
	}

	public void updatePassenger(Entity passenger) {
		super.updatePassenger(passenger);
		if (this.isPassenger(passenger)) { // the seat is in front of the chest
			Vec3d v = new Vec3d(0.15D, 0.0D, 0.0D).rotateYaw(-this.rotationYaw * 0.017453292F - ((float) Math.PI / 2F));
			passenger.setPosition(passenger.posX + v.xCoord, passenger.posY, passenger.posZ + v.zCoord);
		}
	}

	public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
		if (player.isSneaking()) {
			if (!this.world.isRemote) player.displayGUIChest(this.chest);
			return true;
		}
		return super.processInitialInteract(player, hand);
	}

	public void setDead() {
		if (!this.world.isRemote && this.dropContents && !this.isDead) InventoryHelper.dropInventoryItems(this.world, this, this.chest);
		super.setDead();
	}

	public Entity changeDimension(int dim) {
		this.dropContents = false;
		return super.changeDimension(dim);
	}

	protected void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		NBTTagList list = new NBTTagList();
		for (int i = 0; i < this.chest.getSizeInventory(); i++) {
			ItemStack s = this.chest.getStackInSlot(i);
			if (s.func_190926_b()) continue;
			NBTTagCompound t = new NBTTagCompound();
			t.setByte("Slot", (byte) i);
			s.writeToNBT(t);
			list.appendTag(t);
		}
		tag.setTag("Items", list);
	}

	protected void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		NBTTagList list = tag.getTagList("Items", 10);
		for (int i = 0; i < list.tagCount(); i++) {
			NBTTagCompound t = list.getCompoundTagAt(i);
			int slot = t.getByte("Slot") & 255;
			if (slot < this.chest.getSizeInventory()) this.chest.setInventorySlotContents(slot, new ItemStack(t));
		}
	}
}
