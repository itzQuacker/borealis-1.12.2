package net.minecraft.backport.v1_21_11;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BP;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.v1_17.Copper;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.21.6 - 1.21.11 (Chase the Skies, The Copper Age, Mounts of Mayhem).
 * Block ids (BackportIds.BLOCKS_1_21_11, 2600-2699): 2600 copper torch; 2601 + waxed * 4 + stage: copper lanterns,
 * 2609-2616 copper bars, 2617-2624 copper chains, 2625-2632 copper chests (same order); 2633-2644 shelves; 2645 dried ghast; 2646-2649 copper golem statues.
 * Items (6600-6799): 6600-6604 copper sword, shovel, pickaxe, axe, hoe; 6605-6608 copper armour; 6609 copper horse armour;
 * 6610 copper nugget; 6611 netherite horse armour; 6612-6627 harnesses; 6628-6629 music discs tears, lava chicken;
 * 6630-6636 spears; 6637-6641 nautilus armour.
 * Entities (1210-1239): 1210 copper golem, 1211 happy ghast, 1212 nautilus, 1213 zombie nautilus, 1214 camel husk, 1215 parched.
 */
public class Backport12111 implements BackportEra {

	static final BackportIds.Range R = BackportIds.BLOCKS_1_21_11;
	static final String[] STAGE = { "", "exposed_", "weathered_", "oxidized_" };
	public static final String[] SHELF_WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped" };
	static final MapColor[] SHELF_COLORS = { MapColor.WOOD, MapColor.OBSIDIAN, MapColor.SAND, MapColor.DIRT, MapColor.ADOBE, MapColor.BROWN, MapColor.RED, MapColor.SNOW,
			MapColor.QUARTZ, MapColor.YELLOW, MapColor.PURPLE, MapColor.CYAN };

	public static Block COPPER_TORCH;
	public static final Block[][] LANTERNS = new Block[2][4], BARS = new Block[2][4], CHAINS = new Block[2][4], CHESTS = new Block[2][4];
	public static final Block[] SHELVES = new Block[SHELF_WOODS.length], STATUES = new Block[4];
	public static Item COPPER_SWORD, COPPER_SHOVEL, COPPER_PICKAXE, COPPER_AXE, COPPER_HOE, COPPER_HELMET, COPPER_CHESTPLATE, COPPER_LEGGINGS, COPPER_BOOTS,
			COPPER_HORSE_ARMOR, COPPER_NUGGET, NETHERITE_HORSE_ARMOR, MUSIC_DISC_TEARS, MUSIC_DISC_LAVA_CHICKEN;
	public static final Item[] SPEARS = new Item[7], NAUTILUS_ARMOR = new Item[5];
	static final String[] NAUTILUS_ARMORS = { "copper", "iron", "golden", "diamond", "netherite" };

	public String name() {
		return "1.21.11";
	}

	public void registerBlocks() {
		COPPER_TORCH = BP.reg(R, 2600, "copper_torch", new CopperAge.CopperTorch());
		for (int w = 0; w < 2; w++) {
			String wx = w == 1 ? "waxed_" : "";
			for (int s = 0; s < 4; s++) {
				int k = w * 4 + s;
				LANTERNS[w][s] = BP.reg(R, 2601 + k, wx + STAGE[s] + "copper_lantern", new CopperAge.Lantern());
				BARS[w][s] = BP.reg(R, 2609 + k, wx + STAGE[s] + "copper_bars", new CopperAge.Bars(s));
				CHAINS[w][s] = BP.reg(R, 2617 + k, wx + STAGE[s] + "copper_chain", new CopperAge.Chain());
				CHESTS[w][s] = BP.reg(R, 2625 + k, wx + STAGE[s] + "copper_chest", new CopperAge.Chest(s));
			}
		}
		for (int i = 0; i < SHELF_WOODS.length; i++) SHELVES[i] = BP.reg(R, 2633 + i, SHELF_WOODS[i] + "_shelf", new CopperAge.Shelf(SHELF_COLORS[i]));
		SkyItems.DRIED_GHAST = BP.reg(R, 2645, "dried_ghast", new SkyItems.DriedGhast());
		for (int s = 0; s < 4; s++) STATUES[s] = BP.reg(R, 2646 + s, STAGE[s] + "copper_golem_statue", new CopperAge.Statue(s));
	}

	static Item item(int id, String name, Item i) {
		return BackportRegistry.item(BackportIds.ITEMS_1_21_11, id, name, i).setUnlocalizedName(name);
	}

	public void registerItems() {
		COPPER_SWORD = item(6600, "copper_sword", new net.minecraft.item.ItemSword(Item.ToolMaterial.COPPER));
		COPPER_SHOVEL = item(6601, "copper_shovel", new net.minecraft.item.ItemSpade(Item.ToolMaterial.COPPER));
		COPPER_PICKAXE = item(6602, "copper_pickaxe", new CopperAge.Pickaxe());
		COPPER_AXE = item(6603, "copper_axe", new CopperAge.Axe());
		COPPER_HOE = item(6604, "copper_hoe", new net.minecraft.item.ItemHoe(Item.ToolMaterial.COPPER));
		COPPER_HELMET = item(6605, "copper_helmet", new ItemArmor(ItemArmor.ArmorMaterial.COPPER, 1, EntityEquipmentSlot.HEAD));
		COPPER_CHESTPLATE = item(6606, "copper_chestplate", new ItemArmor(ItemArmor.ArmorMaterial.COPPER, 1, EntityEquipmentSlot.CHEST));
		COPPER_LEGGINGS = item(6607, "copper_leggings", new ItemArmor(ItemArmor.ArmorMaterial.COPPER, 2, EntityEquipmentSlot.LEGS));
		COPPER_BOOTS = item(6608, "copper_boots", new ItemArmor(ItemArmor.ArmorMaterial.COPPER, 1, EntityEquipmentSlot.FEET));
		COPPER_HORSE_ARMOR = item(6609, "copper_horse_armor", new Item().setMaxStackSize(1).setCreativeTab(CreativeTabs.MISC));
		COPPER_NUGGET = item(6610, "copper_nugget", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		NETHERITE_HORSE_ARMOR = item(6611, "netherite_horse_armor", new Item().setMaxStackSize(1).setCreativeTab(CreativeTabs.MISC));
		for (int i = 0; i < 16; i++) SkyItems.HARNESS[i] = item(6612 + i, SkyItems.colorName(i) + "_harness", new Item().setMaxStackSize(1).setCreativeTab(CreativeTabs.TRANSPORTATION));
		MUSIC_DISC_TEARS = disc(6628, "tears");
		MUSIC_DISC_LAVA_CHICKEN = disc(6629, "lava_chicken");
		for (int i = 0; i < 7; i++) SPEARS[i] = item(6630 + i, Mayhem.SPEAR_TIERS[i] + "_spear", new Mayhem.Spear(Mayhem.MATERIALS[i]));
		for (int i = 0; i < 5; i++) NAUTILUS_ARMOR[i] = item(6637 + i, NAUTILUS_ARMORS[i] + "_nautilus_armor", new Item().setMaxStackSize(1).setCreativeTab(CreativeTabs.COMBAT));
	}

	static Item disc(int id, String n) {
		Item d = BackportRegistry.item(BackportIds.ITEMS_1_21_11, id, "music_disc_" + n, new net.minecraft.item.ItemRecord(n, net.minecraft.backport.core.BPSounds.get("music_disc." + n)) {
		});
		d.setUnlocalizedName("record");
		return d;
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_21_11;
		BackportRegistry.mob(r, 1210, "copper_golem", EntityCopperGolem.class, EntityCopperGolem::new, 13460542, 4565552);
		BackportRegistry.mob(r, 1211, "happy_ghast", EntityHappyGhast.class, EntityHappyGhast::new, 16382457, 10527935);
		BackportRegistry.mob(r, 1212, "nautilus", EntityNautilus.class, EntityNautilus::new, 9725844, 14984566);
		BackportRegistry.mob(r, 1213, "zombie_nautilus", EntityNautilus.Zombie.class, EntityNautilus.Zombie::new, 4423760, 9725844);
		BackportRegistry.mob(r, 1214, "camel_husk", MayhemMobs.CamelHusk.class, MayhemMobs.CamelHusk::new, 13148551, 7232575);
		BackportRegistry.mob(r, 1215, "parched", MayhemMobs.Parched.class, MayhemMobs.Parched::new, 14272163, 9139803);
	}

	public void registerTileEntities() {
		BackportRegistry.tileEntity("copper_chest", CopperAge.ChestTE.class, CopperAge.ChestTE::new);
		BackportRegistry.tileEntity("shelf", CopperAge.ShelfTE.class, CopperAge.ShelfTE::new);
		BackportRegistry.tileEntity("copper_golem_statue", CopperAge.StatueTE.class, CopperAge.StatueTE::new);
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		Renders12111.register(rm);
	}

	public void postInit() {
		for (Block[][] set : new Block[][][] { LANTERNS, BARS, CHAINS, CHESTS }) Copper.link(set[0], set[1]);
		Copper.chain(STATUES);
		for (Block s : SHELVES) net.minecraft.init.Blocks.FIRE.setFireInfo(s, 5, 20);
		BackportRegistry.addSpawn(EntityNautilus.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 2, 1, 1, b -> b instanceof net.minecraft.world.biome.BiomeOcean);
		BackportRegistry.addSpawn(EntityNautilus.Zombie.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 1, 1, 1, b -> b instanceof net.minecraft.world.biome.BiomeOcean);
		BackportRegistry.addSpawn(MayhemMobs.CamelHusk.class, net.minecraft.entity.EnumCreatureType.MONSTER, 3, 1, 1, b -> b instanceof net.minecraft.world.biome.BiomeDesert);
		BackportRegistry.addSpawn(MayhemMobs.Parched.class, net.minecraft.entity.EnumCreatureType.MONSTER, 20, 1, 3, b -> b instanceof net.minecraft.world.biome.BiomeDesert);
		net.minecraft.item.crafting.FurnaceRecipes f = net.minecraft.item.crafting.FurnaceRecipes.instance();
		for (Item i : new Item[] { COPPER_SWORD, COPPER_SHOVEL, COPPER_PICKAXE, COPPER_AXE, COPPER_HOE, COPPER_HELMET, COPPER_CHESTPLATE, COPPER_LEGGINGS, COPPER_BOOTS,
				COPPER_HORSE_ARMOR })
			f.addSmeltingRecipe(new ItemStack(i, 1, 32767), new ItemStack(COPPER_NUGGET), 0.1F);
	}

	public int burnTime(ItemStack stack) {
		for (Block s : SHELVES) if (stack.getItem() == Item.getItemFromBlock(s)) return 300;
		return -1;
	}

	public void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
	}

	/** Dried ghasts lie around soul sand in the nether (new chunks). */
	public void decorateNether(World world, EaglercraftRandom rand, BlockPos corner) {
		if (SkyItems.DRIED_GHAST == null || rand.nextInt(12) != 0) return;
		for (int i = 0; i < 16; i++) {
			BlockPos p = corner.add(8 + rand.nextInt(16), 30 + rand.nextInt(60), 8 + rand.nextInt(16));
			net.minecraft.block.Block below = world.getBlockState(p.down()).getBlock();
			if (world.isAirBlock(p) && (below == net.minecraft.init.Blocks.SOUL_SAND || below == Block.getBlockFromName("soul_soil"))) {
				world.setBlockState(p, SkyItems.DRIED_GHAST.getDefaultState().withProperty(SkyItems.DriedGhast.FACING, net.minecraft.util.EnumFacing.getHorizontal(rand.nextInt(4))), 2);
				return;
			}
		}
	}
}
