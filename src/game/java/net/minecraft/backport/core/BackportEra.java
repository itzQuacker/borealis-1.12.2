package net.minecraft.backport.core;

/**
 * One update's worth of backported content (blocks, items, entities). Each
 * method is called once at startup, in the game's own registration order, on
 * both the client and the singleplayer server.
 */
public interface BackportEra {

	/** A short name for logs and errors, like "1.13". */
	String name();

	/** Called from Block.registerBlocks(), before the state ids are worked out. */
	void registerBlocks();

	/** Called from Item.registerItems(), after the vanilla items. */
	void registerItems();

	/** Called from EntityList.init(), after the vanilla entities. */
	void registerEntities();

	/** Called at the end of Bootstrap.register(): fire spread, smelting and other links between things. */
	void postInit();

	/** Fuel time in ticks for this update's items, or -1 to use vanilla's rule (TileEntityFurnace.getItemBurnTime). */
	int burnTime(net.minecraft.item.ItemStack stack);

	/** Called from TileEntity's static registration: this update's block entities. */
	default void registerTileEntities() {
	}

	/** Called at the end of BiomeDecorator.decorate (every overworld biome, new chunks only). */
	default void decorate(net.minecraft.world.World world, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.world.biome.Biome biome,
			net.minecraft.util.math.BlockPos chunkCorner) {
	}

	/**
	 * A saved chunk from before this generation existed is loading (singleplayer server):
	 * add this update's features inside that chunk only. fromVersion is the chunk's old
	 * BackportRegistry.RETRO_VERSION.
	 */
	default void retrogen(net.minecraft.world.World world, net.minecraft.world.chunk.Chunk chunk, int fromVersion) {
	}

	/** Called every tick for each server world. */
	default void serverTick(net.minecraft.world.WorldServer world) {
	}

	/** Client only: renderers for this update's entities (RenderManager constructor). */
	default void registerRenders(net.minecraft.client.renderer.entity.RenderManager manager) {
	}

	/** Called from ChunkGeneratorHell.populate (new nether chunks only). */
	default void decorateNether(net.minecraft.world.World world, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.util.math.BlockPos chunkCorner) {
	}
}
