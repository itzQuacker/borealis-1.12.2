package net.minecraft.backport;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.peyton.eagler.minecraft.EntityConstructor;

/**
 * The one place backported content is wired into 1.12.2.
 *
 * Hooks (each is a single line in the vanilla class):
 *  - Block.registerBlocks(), just before REGISTRY.validateKey(): registerBlocks()
 *  - Item.registerItems(), at the end: registerItems()
 *  - EntityList.init(), before the last line: registerEntities()
 *
 * Every id is checked against its update's range in {@link BackportIds} and
 * against everything already registered, so two features can't share a number.
 * Later phases add their update to {@link #ERAS}.
 */
public final class BackportRegistry {

	private static final List<BackportEra> ERAS = new ArrayList<BackportEra>();
	private static final Map<Integer, String> USED_BLOCKS = new HashMap<Integer, String>();
	private static final Map<Integer, String> USED_ITEMS = new HashMap<Integer, String>();
	private static final Map<Integer, String> USED_ENTITIES = new HashMap<Integer, String>();

	static {
		// one line per update, oldest first
		ERAS.add(new net.minecraft.backport.v1_13.Backport113());
		ERAS.add(new net.minecraft.backport.v1_14.Backport114());
		ERAS.add(new net.minecraft.backport.v1_15.Backport115());
		ERAS.add(new net.minecraft.backport.v1_16.Backport116());
		ERAS.add(new net.minecraft.backport.v1_17.Backport117());
		ERAS.add(new net.minecraft.backport.v1_19.Backport119());
		ERAS.add(new net.minecraft.backport.v1_20.Backport120());
		ERAS.add(new net.minecraft.backport.v1_21.Backport121());
		ERAS.add(new net.minecraft.backport.v1_21_11.Backport12111());
	}

	private BackportRegistry() {
	}

	/** The updates that are wired in, oldest first. */
	public static List<BackportEra> eras() {
		return ERAS;
	}

	public static void registerBlocks() {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).registerBlocks();
	}

	public static void registerItems() {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).registerItems();
		net.minecraft.backport.core.BP.registerItems(); // items for blocks registered through BP
	}

	public static void registerEntities() {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).registerEntities();
	}

	/**
	 * Raise this when an update adds generation that old chunks should also get; each
	 * era's retrogen() receives the version the chunk had, so it can skip what it did before.
	 */
	public static final int RETRO_VERSION = 2; // 2: water lets more light through (1.13), so old chunks relight once

	public static void retrogen(net.minecraft.world.World world, net.minecraft.world.chunk.Chunk chunk, int fromVersion) {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).retrogen(world, chunk, fromVersion);
	}

	/** Called every tick for each server world (WorldServer.tick). */
	public static void serverTick(net.minecraft.world.WorldServer world) {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).serverTick(world);
	}

	/** Registers an entity with a spawn egg. */
	public static <T extends net.minecraft.entity.Entity> void mob(BackportIds.Range range, int id, String name, Class<T> cls,
			EntityConstructor<T> constructor, int eggPrimary, int eggSecondary) {
		entity(range, id, name, cls, constructor, name);
		net.minecraft.entity.EntityList.registerBackportEgg(name, eggPrimary, eggSecondary);
	}

	/** Adds a mob to the natural spawns of every biome the filter accepts (call from postInit). */
	public static void addSpawn(Class<? extends net.minecraft.entity.EntityLiving> cls, net.minecraft.entity.EnumCreatureType type, int weight, int min,
			int max, java.util.function.Predicate<net.minecraft.world.biome.Biome> biomes) {
		for (net.minecraft.world.biome.Biome b : net.minecraft.world.biome.Biome.REGISTRY) {
			if (biomes.test(b)) b.getSpawnableList(type).add(new net.minecraft.world.biome.Biome.SpawnListEntry(cls, weight, min, max));
		}
	}

	public static void registerTileEntities() {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).registerTileEntities();
	}

	public static void decorate(net.minecraft.world.World world, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.world.biome.Biome biome,
			net.minecraft.util.math.BlockPos chunkCorner) {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).decorate(world, rand, biome, chunkCorner);
	}

	public static void decorateNether(net.minecraft.world.World world, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.util.math.BlockPos chunkCorner) {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).decorateNether(world, rand, chunkCorner);
	}

	/** Registers a block entity as minecraft:name. */
	public static <T extends net.minecraft.tileentity.TileEntity> void tileEntity(String name, Class<T> cls, java.util.function.Supplier<T> ctor) {
		net.minecraft.tileentity.TileEntity.registerBackportTileEntity(name, cls, ctor);
	}

	/** Blocks that need a diamond (or better) pickaxe, like obsidian (1.16 ancient debris, netherite block). */
	public static boolean needsDiamondPickaxe(Block block) {
		return net.minecraft.backport.v1_16.Backport116.needsDiamondPickaxe(block);
	}

	/** Items that don't burn in fire or lava (1.16 netherite). */
	public static boolean isFireproof(net.minecraft.item.ItemStack stack) {
		return net.minecraft.backport.v1_16.Backport116.isFireproof(stack);
	}

	/** Jump strength multiplier from the block underfoot (1.15 honey: half). */
	public static float jumpFactor(net.minecraft.entity.Entity entity) {
		return net.minecraft.backport.v1_15.Backport115.jumpFactor(entity);
	}

	/** Recipes that aren't JSON (called from Bootstrap.register2 after the JSON recipes load). */
	public static void registerRecipes() {
		net.minecraft.backport.v1_16.Backport116.registerRecipes();
	}

	public static void postInit() {
		for (int i = 0; i < ERAS.size(); ++i) ERAS.get(i).postInit();
	}

	/** Fuel time for a backported item, or -1 for vanilla's rule. */
	public static int burnTime(net.minecraft.item.ItemStack stack) {
		for (int i = 0; i < ERAS.size(); ++i) {
			int t = ERAS.get(i).burnTime(stack);
			if (t >= 0) return t;
		}
		return -1;
	}

	// ---- helpers the updates call ----------------------------------------------------

	/** Registers a block as minecraft:name with a fixed id from the update's range. */
	public static <T extends Block> T block(BackportIds.Range range, int id, String name, T block) {
		claim(USED_BLOCKS, range, id, name, "block");
		if (BackportIds.isVanillaItemId(id)) throw new IllegalArgumentException("Backport block " + name + ": id " + id + " is a vanilla item id");
		Block.registerBackportBlock(id, name, block);
		return block;
	}

	/** The normal item for a backport block (same id as the block). */
	public static ItemBlock itemBlock(Block block) {
		ItemBlock item = new ItemBlock(block);
		Item.registerBackportItemBlock(block, item);
		return item;
	}

	/** A custom item for a backport block, such as a door or slab item. */
	public static <T extends Item> T itemBlock(Block block, T item) {
		Item.registerBackportItemBlock(block, item);
		return item;
	}

	/** Registers an item that isn't a block as minecraft:name. */
	public static <T extends Item> T item(BackportIds.Range range, int id, String name, T item) {
		claim(USED_ITEMS, range, id, name, "item");
		if (BackportIds.isVanillaItemId(id)) throw new IllegalArgumentException("Backport item " + name + ": id " + id + " is a vanilla item id");
		Item.registerBackportItem(id, name, item);
		return item;
	}

	/** Registers an entity as minecraft:name; the old-style name is used by /summon on old saves. */
	public static <T extends Entity> void entity(BackportIds.Range range, int id, String name, Class<T> cls,
			EntityConstructor<T> constructor, String oldName) {
		claim(USED_ENTITIES, range, id, name, "entity");
		EntityList.registerBackportEntity(id, name, cls, constructor, oldName);
	}

	private static void claim(Map<Integer, String> used, BackportIds.Range range, int id, String name, String kind) {
		if (!range.contains(id)) throw new IllegalArgumentException("Backport " + kind + " " + name + ": id " + id + " is outside " + range);
		String old = used.get(Integer.valueOf(id));
		if (old != null) throw new IllegalArgumentException("Backport " + kind + " " + name + ": id " + id + " is already " + old);
		used.put(Integer.valueOf(id), name);
	}
}
