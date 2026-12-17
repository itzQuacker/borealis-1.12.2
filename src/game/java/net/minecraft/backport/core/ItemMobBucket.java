package net.minecraft.backport.core;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.13+ buckets of fish (and axolotls, tadpoles): use a water bucket on the mob to
 * scoop it up; empty the bucket to pour the water and let the mob out again.
 * The mob is kept in the bucket's "EntityTag" (so a tropical fish keeps its colours).
 */
public class ItemMobBucket extends Item {

	public final ResourceLocation mob;

	public ItemMobBucket(String mob) {
		this.mob = new ResourceLocation(mob);
		this.setMaxStackSize(1);
		this.setCreativeTab(CreativeTabs.MISC);
		this.setContainerItem(Items.BUCKET);
	}

	/** Called by the mob's processInteract when a player uses a water bucket on it. */
	public static boolean scoop(EntityLiving mob, EntityPlayer player, EnumHand hand, Item bucket) {
		ItemStack held = player.getHeldItem(hand);
		if (bucket == null || held.getItem() != Items.WATER_BUCKET || !mob.isEntityAlive()) return false;
		mob.playSound(SoundEvents.ITEM_BUCKET_FILL, 1.0F, 1.0F);
		if (!mob.world.isRemote) {
			ItemStack full = new ItemStack(bucket);
			NBTTagCompound tag = new NBTTagCompound();
			mob.writeToNBTOptional(tag);
			tag.removeTag("Pos");
			tag.removeTag("Motion");
			tag.removeTag("UUIDMost");
			tag.removeTag("UUIDLeast");
			if (mob.hasCustomName()) full.setStackDisplayName(mob.getCustomNameTag());
			full.func_190925_c("EntityTag").merge(tag);
			if (player.capabilities.isCreativeMode) {
				if (!player.inventory.addItemStackToInventory(full)) player.dropItem(full, false);
			} else {
				held.func_190918_g(1);
				if (held.func_190926_b()) player.setHeldItem(hand, full);
				else if (!player.inventory.addItemStackToInventory(full)) player.dropItem(full, false);
			}
			mob.setDead();
		}
		return true;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float x, float y, float z) {
		ItemStack stack = player.getHeldItem(hand);
		BlockPos p = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
		if (!world.getBlockState(p).getBlock().isReplaceable(world, p) && !BackportWater.isWater(world.getBlockState(p))) return EnumActionResult.FAIL;
		world.playSound(player, p, SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1.0F, 1.0F);
		if (!world.isRemote) {
			if (!BackportWater.isWater(world.getBlockState(p))) world.setBlockState(p, Blocks.FLOWING_WATER.getDefaultState(), 11);
			Entity e = EntityList.createEntityByIDFromName(this.mob, world);
			if (e != null) {
				NBTTagCompound tag = stack.getSubCompound("EntityTag");
				if (tag != null) {
					NBTTagCompound full = e.writeToNBT(new NBTTagCompound());
					full.merge(tag);
					e.readFromNBT(full);
				} else if (e instanceof EntityLiving) {
					((EntityLiving) e).onInitialSpawn(world.getDifficultyForLocation(p), null);
				}
				e.setLocationAndAngles(p.getX() + 0.5D, p.getY() + 0.1D, p.getZ() + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
				if (e instanceof EntityLiving) ((EntityLiving) e).enablePersistence();
				world.spawnEntityInWorld(e);
			}
			if (!player.capabilities.isCreativeMode) player.setHeldItem(hand, new ItemStack(Items.BUCKET));
		}
		return EnumActionResult.SUCCESS;
	}
}
