package net.minecraft.backport.v1_15;

import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * 1.15 Buzzy Bees (blocks and items so far; bees and hives come with the mobs).
 *
 * Block ids (BackportIds.BLOCKS_1_15, 1300-1339): 1300 honey_block  1301 honeycomb_block  1302 beehive  1303 bee_nest
 * Entity ids (BackportIds.ENTITIES_1_15, 1050-1059): 1050 bee
 * Item ids (BackportIds.ITEMS_1_15, 5400-5449): 5400 honey_bottle  5401 honeycomb
 */
public class Backport115 implements BackportEra {

	public static Block HONEY_BLOCK, HONEYCOMB_BLOCK, BEEHIVE, BEE_NEST;
	public static Item HONEY_BOTTLE, HONEYCOMB;

	public String name() {
		return "1.15";
	}

	public void registerBlocks() {
		BackportIds.Range r = BackportIds.BLOCKS_1_15;
		HONEY_BLOCK = BackportRegistry.block(r, 1300, "honey_block", new BlockHoney()).setUnlocalizedName("honey_block");
		HONEYCOMB_BLOCK = BackportRegistry.block(r, 1301, "honeycomb_block",
				new BlockSimple(Material.CLAY, MapColor.ADOBE, 0.6F, 0.6F, SoundType.WOOD, CreativeTabs.DECORATIONS)).setUnlocalizedName("honeycomb_block");
		BEEHIVE = BackportRegistry.block(r, 1302, "beehive", new net.minecraft.backport.v1_15.mob.BlockBeehive(false)).setUnlocalizedName("beehive");
		BEE_NEST = BackportRegistry.block(r, 1303, "bee_nest", new net.minecraft.backport.v1_15.mob.BlockBeehive(true)).setUnlocalizedName("bee_nest");
	}

	public void registerItems() {
		BackportRegistry.itemBlock(HONEY_BLOCK);
		BackportRegistry.itemBlock(HONEYCOMB_BLOCK);
		BackportRegistry.itemBlock(BEEHIVE);
		BackportRegistry.itemBlock(BEE_NEST);
		HONEY_BOTTLE = BackportRegistry.item(BackportIds.ITEMS_1_15, 5400, "honey_bottle", new ItemHoneyBottle()).setUnlocalizedName("honey_bottle");
		HONEYCOMB = BackportRegistry.item(BackportIds.ITEMS_1_15, 5401, "honeycomb", new Item() {
			// 1.17: honeycomb waxes copper so it stops oxidizing
			public net.minecraft.util.EnumActionResult onItemUse(net.minecraft.entity.player.EntityPlayer player, net.minecraft.world.World world,
					net.minecraft.util.math.BlockPos pos, net.minecraft.util.EnumHand hand, net.minecraft.util.EnumFacing facing, float x, float y, float z) {
				return net.minecraft.backport.v1_17.Copper.wax(world, pos, player, player.getHeldItem(hand)) ? net.minecraft.util.EnumActionResult.SUCCESS
						: net.minecraft.util.EnumActionResult.PASS;
			}
		}.setCreativeTab(CreativeTabs.MATERIALS)).setUnlocalizedName("honeycomb");
	}

	public void registerEntities() {
		BackportRegistry.mob(BackportIds.ENTITIES_1_15, 1050, "bee", net.minecraft.backport.v1_15.mob.EntityBee.class, net.minecraft.backport.v1_15.mob.EntityBee::new,
				15582019, 4400155);
	}

	public void registerTileEntities() {
		BackportRegistry.tileEntity("beehive", net.minecraft.backport.v1_15.mob.TileEntityBeehive.class, net.minecraft.backport.v1_15.mob.TileEntityBeehive::new);
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		rm.bpRegisterRender(net.minecraft.backport.v1_15.mob.EntityBee.class, new net.minecraft.backport.v1_15.mob.RenderBee(rm));
	}

	public void decorate(net.minecraft.world.World world, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.world.biome.Biome biome,
			net.minecraft.util.math.BlockPos corner) {
		net.minecraft.backport.v1_15.mob.BeeNests.decorate(world, rand, biome, corner);
	}

	public void postInit() {
	}

	public int burnTime(ItemStack stack) {
		return -1;
	}

	/** Standing on honey halves your jump. */
	public static float jumpFactor(Entity entity) {
		if (HONEY_BLOCK == null || entity.world == null) return 1.0F;
		BlockPos below = new BlockPos(entity.posX, entity.getEntityBoundingBox().minY - 0.5D, entity.posZ);
		return entity.world.getBlockState(below).getBlock() == HONEY_BLOCK ? 0.5F : 1.0F;
	}
}
