package net.minecraft.backport.v1_17;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCake;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.17 items with behaviour: spyglass, glow berries, powder snow bucket, candles. */
public final class Items117 {

	private Items117() {
	}

	/** Spyglass: hold use to zoom in (EntityRenderer and GuiIngame draw the zoom and the scope). */
	public static class Spyglass extends Item {
		public Spyglass() {
			this.setMaxStackSize(1);
			this.setCreativeTab(CreativeTabs.TOOLS);
		}

		public int getMaxItemUseDuration(ItemStack stack) {
			return 1200;
		}

		public EnumAction getItemUseAction(ItemStack stack) {
			return EnumAction.SPYGLASS;
		}

		public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			player.setActiveHand(hand);
			player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_GENERIC, 1.0F, 1.6F);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
		}

		/** True while the player looks through a spyglass. */
		public static boolean scoping(EntityPlayer p) {
			return p != null && p.isHandActive() && p.getActiveItemStack().getItem() instanceof Spyglass;
		}
	}

	/** Glow berries: eat them, or plant them under a block to start cave vines. */
	public static class GlowBerries extends ItemFood {
		public GlowBerries() {
			super(2, 0.1F, false);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float x, float y, float z) {
			BlockPos p = pos.offset(facing);
			if (facing != EnumFacing.DOWN || !world.isAirBlock(p) || !Backport117.CAVE_VINES.canPlaceBlockAt(world, p)) return EnumActionResult.PASS;
			if (!world.isRemote) {
				world.setBlockState(p, Backport117.CAVE_VINES.getDefaultState(), 11);
				if (!player.capabilities.isCreativeMode) player.getHeldItem(hand).func_190918_g(1);
			}
			world.playSound(player, p, SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS, 1.0F, 0.8F);
			return EnumActionResult.SUCCESS;
		}
	}

	/** Powder snow bucket: places powder snow and gives the bucket back. */
	public static class PowderSnowBucket extends Item {
		public PowderSnowBucket() {
			this.setMaxStackSize(1);
			this.setCreativeTab(CreativeTabs.MISC);
			this.setContainerItem(Items.BUCKET);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float x, float y, float z) {
			BlockPos p = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
			if (!world.getBlockState(p).getBlock().isReplaceable(world, p)) return EnumActionResult.FAIL;
			if (!world.isRemote) {
				world.setBlockState(p, Backport117.POWDER_SNOW.getDefaultState(), 11);
				if (!player.capabilities.isCreativeMode) player.setHeldItem(hand, new ItemStack(Items.BUCKET));
			}
			world.playSound(player, p, SoundEvents.BLOCK_SNOW_PLACE, SoundCategory.BLOCKS, 1.0F, 1.0F);
			return EnumActionResult.SUCCESS;
		}
	}

	/** Called by ItemBucket: an empty bucket scoops up powder snow. */
	public static ItemStack scoop(World world, EntityPlayer player, BlockPos pos, ItemStack bucket) {
		if (Backport117.POWDER_SNOW == null || world.getBlockState(pos).getBlock() != Backport117.POWDER_SNOW) return null;
		world.setBlockToAir(pos);
		player.playSound(SoundEvents.BLOCK_SNOW_BREAK, 1.0F, 1.0F);
		if (player.capabilities.isCreativeMode) {
			if (!player.inventory.hasItemStack(new ItemStack(Backport117.POWDER_SNOW_BUCKET))) player.inventory.addItemStackToInventory(new ItemStack(Backport117.POWDER_SNOW_BUCKET));
			return bucket;
		}
		ItemStack full = new ItemStack(Backport117.POWDER_SNOW_BUCKET);
		bucket.func_190918_g(1);
		if (bucket.func_190926_b()) return full;
		if (!player.inventory.addItemStackToInventory(full)) player.dropItem(full, false);
		return bucket;
	}

	/** Candle item: adds candles to a candle of the same colour (up to 4), or puts one on an uneaten cake. */
	public static class CandleItem extends ItemBlock {
		public CandleItem(Block b) {
			super(b);
		}

		/** The client checks this before using the item: adding to a candle or topping a cake counts as placeable. */
		public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side, EntityPlayer player, ItemStack stack) {
			IBlockState s = world.getBlockState(pos);
			if (s.getBlock() == this.block && ((Integer) s.getValue(Misc117.Candle.CANDLES)).intValue() < 4) return true;
			if (s.getBlock() == Blocks.CAKE && ((Integer) s.getValue(BlockCake.BITES)).intValue() == 0 && side == EnumFacing.UP) return true;
			return super.canPlaceBlockOnSide(world, pos, side, player, stack);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float x, float y, float z) {
			IBlockState s = world.getBlockState(pos);
			ItemStack stack = player.getHeldItem(hand);
			if (s.getBlock() == this.block && ((Integer) s.getValue(Misc117.Candle.CANDLES)).intValue() < 4) {
				if (!world.isRemote) {
					world.setBlockState(pos, s.withProperty(Misc117.Candle.CANDLES, Integer.valueOf(((Integer) s.getValue(Misc117.Candle.CANDLES)).intValue() + 1)), 11);
					if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
				}
				world.playSound(player, pos, SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 1.0F, 1.0F);
				return EnumActionResult.SUCCESS;
			}
			if (s.getBlock() == Blocks.CAKE && ((Integer) s.getValue(BlockCake.BITES)).intValue() == 0 && facing == EnumFacing.UP) {
				Block cake = Backport117.CANDLE_CAKES[((Misc117.Candle) this.block).colour + 1];
				if (!world.isRemote) {
					world.setBlockState(pos, cake.getDefaultState(), 11);
					if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
				}
				world.playSound(player, pos, SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 1.0F, 1.0F);
				return EnumActionResult.SUCCESS;
			}
			return super.onItemUse(player, world, pos, hand, facing, x, y, z);
		}
	}
}
