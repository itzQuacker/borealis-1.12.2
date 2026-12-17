package net.minecraft.backport;

import java.util.List;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.client.renderer.color.IBlockColor;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeColorHelper;

/**
 * Client-only wiring for backported content.
 *  - BlockColors: waterlogged blocks tint their water box like real water.
 *  - RenderItem.registerItems(): each backport item uses models/item/<its name>.json.
 */
public final class BackportClient {

	private BackportClient() {
	}

	public static void registerBlockColors(BlockColors colors) {
		IBlockColor water = new IBlockColor() {
			public int colorMultiplier(IBlockState state, @Nullable IBlockAccess world, @Nullable BlockPos pos, int tintIndex) {
				if (tintIndex != 0) return -1;
				return borealis.client.util.ModernWater.tint(world != null && pos != null ? BiomeColorHelper.getWaterColorAtPos(world, pos) : 0xFFFFFF);
			}
		};
		java.util.List<Block> wet = new java.util.ArrayList<Block>();
		for (Block b : Block.REGISTRY) if (b instanceof net.minecraft.backport.core.Waterlogged) wet.add(b);
		colors.registerBlockColorHandler(water, wet.toArray(new Block[wet.size()]));
		IBlockColor foliage = new IBlockColor() {
			public int colorMultiplier(IBlockState state, @Nullable IBlockAccess world, @Nullable BlockPos pos, int tintIndex) {
				return world != null && pos != null ? BiomeColorHelper.getFoliageColorAtPos(world, pos) : net.minecraft.world.ColorizerFoliage.getFoliageColorBasic();
			}
		};
		List<Block> tinted = BackportClientHooks.FOLIAGE_TINTED;
		if (!tinted.isEmpty()) colors.registerBlockColorHandler(foliage, tinted.toArray(new Block[tinted.size()]));
		List<Block> dry = BackportClientHooks.DRY_FOLIAGE_TINTED;
		if (!dry.isEmpty()) colors.registerBlockColorHandler(new IBlockColor() {
			public int colorMultiplier(IBlockState state, @Nullable IBlockAccess world, @Nullable BlockPos pos, int tintIndex) {
				return 0xA36E3F; // dry foliage
			}
		}, dry.toArray(new Block[dry.size()]));
	}

	/** Item colours for backported blocks (foliage-tinted leaves). */
	public static void registerItemColors(net.minecraft.client.renderer.color.ItemColors colors) {
		if (net.minecraft.backport.v1_20.Mobs1205.WOLF_ARMOR != null) colors.registerItemColorHandler(new net.minecraft.client.renderer.color.IItemColor() {
			public int getColorFromItemstack(net.minecraft.item.ItemStack s, int tint) {
				if (tint != 1) return -1;
				net.minecraft.nbt.NBTTagCompound d = s.getSubCompound("display");
				return d != null && d.hasKey("color", 99) ? d.getInteger("color") : -1;
			}
		}, net.minecraft.backport.v1_20.Mobs1205.WOLF_ARMOR);
		List<Block> tinted = BackportClientHooks.FOLIAGE_TINTED;
		if (tinted.isEmpty()) return;
		colors.registerItemColorHandler(new net.minecraft.client.renderer.color.IItemColor() {
			public int getColorFromItemstack(net.minecraft.item.ItemStack stack, int tintIndex) {
				return net.minecraft.world.ColorizerFoliage.getFoliageColorBasic();
			}
		}, tinted.toArray(new Block[tinted.size()]));
	}

	/** Block entity renderers of the backport (hanging signs, decorated pots...). */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void registerTileRenderers(java.util.Map map) {
		map.put(net.minecraft.backport.v1_20.Signs120.HangingSignTE.class, new net.minecraft.backport.v1_20.Signs120.HangingRenderer());
		net.minecraft.backport.v1_20.Blocks120.registerTileRenderers(map);
		map.put(net.minecraft.backport.v1_21_11.CopperAge.ShelfTE.class, new net.minecraft.backport.v1_21_11.Renders12111.ShelfRenderer());
		map.put(net.minecraft.backport.v1_21_11.CopperAge.StatueTE.class, new net.minecraft.backport.v1_21_11.Renders12111.StatueRenderer());
	}

	public static void registerRenders(net.minecraft.client.renderer.entity.RenderManager manager) {
		for (net.minecraft.backport.core.BackportEra era : BackportRegistry.eras()) era.registerRenders(manager);
	}

	public static void registerItemModels(RenderItem render) {
		for (Item item : Item.REGISTRY) {
			int id = Item.getIdFromItem(item);
			if (!isBackportId(id)) continue;
			ResourceLocation name = Item.REGISTRY.getNameForObject(item);
			if (name != null) render.registerBackportItem(item, name.getResourcePath());
		}
	}

	/** Ids the backport hands out (see BackportIds): blocks 1000-4095 except vanilla items, items 5000+. */
	private static boolean isBackportId(int id) {
		return (id >= 1000 && id < 2256) || (id > 2267 && id < 32768);
	}
}
