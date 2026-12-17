package borealis.client.util;

import java.util.HashMap;
import java.util.Map;

import com.google.common.base.Optional;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

/**
 * Turns block names from newer versions (1.13+, e.g. "minecraft:white_wool",
 * "minecraft:oak_log" axis=y, "minecraft:stone_brick_slab" type=top) into 1.12
 * block states ("wool" color=white, "log" variant=oak, "stone_slab"
 * variant=stone_brick half=top...). Almost every .litematic file is made on a
 * newer version, so without this most of a schematic would be skipped.
 * Returns null for blocks 1.12 doesn't have.
 */
public final class LegacyBlocks {

	private LegacyBlocks() {
	}

	private static final String[] COLORS = { "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
			"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black" };
	private static final String[] WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak" };

	/** Plain renames (modern -> 1.12 name, optional fixed properties "key=value,..."). */
	private static final Map<String, String[]> RENAME = new HashMap<String, String[]>();

	private static void r(String modern, String old, String props) {
		RENAME.put(modern, new String[] { old, props });
	}

	static {
		r("grass_block", "grass", "");
		r("coarse_dirt", "dirt", "variant=coarse_dirt");
		r("podzol", "dirt", "variant=podzol");
		r("granite", "stone", "variant=granite");
		r("polished_granite", "stone", "variant=smooth_granite");
		r("diorite", "stone", "variant=diorite");
		r("polished_diorite", "stone", "variant=smooth_diorite");
		r("andesite", "stone", "variant=andesite");
		r("polished_andesite", "stone", "variant=smooth_andesite");
		r("red_sand", "sand", "variant=red_sand");
		r("stone_bricks", "stonebrick", "variant=stonebrick");
		r("mossy_stone_bricks", "stonebrick", "variant=mossy_stonebrick");
		r("cracked_stone_bricks", "stonebrick", "variant=cracked_stonebrick");
		r("chiseled_stone_bricks", "stonebrick", "variant=chiseled_stonebrick");
		r("chiseled_sandstone", "sandstone", "type=chiseled_sandstone");
		r("cut_sandstone", "sandstone", "type=smooth_sandstone");
		r("smooth_sandstone", "sandstone", "type=smooth_sandstone");
		r("chiseled_red_sandstone", "red_sandstone", "type=chiseled_red_sandstone");
		r("cut_red_sandstone", "red_sandstone", "type=smooth_red_sandstone");
		r("smooth_red_sandstone", "red_sandstone", "type=smooth_red_sandstone");
		r("prismarine_bricks", "prismarine", "variant=prismarine_bricks");
		r("dark_prismarine", "prismarine", "variant=dark_prismarine");
		r("chiseled_quartz_block", "quartz_block", "variant=chiseled");
		r("smooth_quartz", "double_stone_slab", "variant=quartz,seamless=true");
		r("smooth_stone", "double_stone_slab", "variant=stone,seamless=true");
		r("bricks", "brick_block", "");
		r("nether_bricks", "nether_brick", "");
		r("red_nether_bricks", "red_nether_brick", "");
		r("end_stone_bricks", "end_bricks", "");
		r("magma_block", "magma", "");
		r("nether_quartz_ore", "quartz_ore", "");
		r("terracotta", "hardened_clay", "");
		r("snow_block", "snow", "");
		r("snow", "snow_layer", "");
		r("melon", "melon_block", "");
		r("jack_o_lantern", "lit_pumpkin", "");
		r("carved_pumpkin", "pumpkin", "");
		r("note_block", "noteblock", "");
		r("powered_rail", "golden_rail", "");
		r("sugar_cane", "reeds", "");
		r("lily_pad", "waterlily", "");
		r("dead_bush", "deadbush", "");
		r("grass", "tallgrass", "type=tall_grass");
		r("short_grass", "tallgrass", "type=tall_grass");
		r("fern", "tallgrass", "type=fern");
		r("tall_grass", "double_plant", "variant=double_grass");
		r("large_fern", "double_plant", "variant=double_fern");
		r("sunflower", "double_plant", "variant=sunflower");
		r("lilac", "double_plant", "variant=syringa");
		r("rose_bush", "double_plant", "variant=double_rose");
		r("peony", "double_plant", "variant=paeonia");
		r("dandelion", "yellow_flower", "");
		r("poppy", "red_flower", "type=poppy");
		r("blue_orchid", "red_flower", "type=blue_orchid");
		r("allium", "red_flower", "type=allium");
		r("azure_bluet", "red_flower", "type=houstonia");
		r("red_tulip", "red_flower", "type=red_tulip");
		r("orange_tulip", "red_flower", "type=orange_tulip");
		r("white_tulip", "red_flower", "type=white_tulip");
		r("pink_tulip", "red_flower", "type=pink_tulip");
		r("oxeye_daisy", "red_flower", "type=oxeye_daisy");
		r("cobweb", "web", "");
		r("spawner", "mob_spawner", "");
		r("wet_sponge", "sponge", "wet=true");
		r("slime_block", "slime", "");
		r("nether_portal", "portal", "");
		r("mushroom_stem", "brown_mushroom_block", "variant=stem");
		r("infested_stone", "monster_egg", "variant=stone");
		r("infested_cobblestone", "monster_egg", "variant=cobblestone");
		r("infested_stone_bricks", "monster_egg", "variant=stone_brick");
		r("infested_mossy_stone_bricks", "monster_egg", "variant=mossy_brick");
		r("infested_cracked_stone_bricks", "monster_egg", "variant=cracked_brick");
		r("infested_chiseled_stone_bricks", "monster_egg", "variant=chiseled_brick");
		r("cobblestone_stairs", "stone_stairs", "");
		r("cobblestone_wall", "cobblestone_wall", "variant=normal");
		r("mossy_cobblestone_wall", "cobblestone_wall", "variant=mossy");
		r("oak_fence", "fence", "");
		r("oak_fence_gate", "fence_gate", "");
		r("oak_door", "wooden_door", "");
		r("oak_trapdoor", "trapdoor", "");
		r("oak_pressure_plate", "wooden_pressure_plate", "");
		r("attached_melon_stem", "melon_stem", "");
		r("attached_pumpkin_stem", "pumpkin_stem", "");
		r("shulker_box", "purple_shulker_box", "");
		r("cave_air", "air", "");
		r("void_air", "air", "");
	}

	/** Slab name (without _slab) -> 1.12 slab block, variant, double block. */
	private static final Map<String, String[]> SLABS = new HashMap<String, String[]>();

	static {
		SLABS.put("stone", new String[] { "stone_slab", "stone", "double_stone_slab" });
		SLABS.put("smooth_stone", new String[] { "stone_slab", "stone", "double_stone_slab" });
		SLABS.put("sandstone", new String[] { "stone_slab", "sand", "double_stone_slab" });
		SLABS.put("cut_sandstone", new String[] { "stone_slab", "sand", "double_stone_slab" });
		SLABS.put("petrified_oak", new String[] { "stone_slab", "wood_old", "double_stone_slab" });
		SLABS.put("cobblestone", new String[] { "stone_slab", "cobblestone", "double_stone_slab" });
		SLABS.put("brick", new String[] { "stone_slab", "brick", "double_stone_slab" });
		SLABS.put("stone_brick", new String[] { "stone_slab", "stone_brick", "double_stone_slab" });
		SLABS.put("nether_brick", new String[] { "stone_slab", "nether_brick", "double_stone_slab" });
		SLABS.put("quartz", new String[] { "stone_slab", "quartz", "double_stone_slab" });
		SLABS.put("red_sandstone", new String[] { "stone_slab2", "red_sandstone", "double_stone_slab2" });
		SLABS.put("cut_red_sandstone", new String[] { "stone_slab2", "red_sandstone", "double_stone_slab2" });
		SLABS.put("purpur", new String[] { "purpur_slab", null, "purpur_double_slab" });
		for (String w : WOODS) SLABS.put(w, new String[] { "wooden_slab", w, "double_wooden_slab" });
	}

	/** A 1.12 state for a block from any version, or null if 1.12 has nothing like it. */
	public static IBlockState translate(String fullName, Map<String, String> props) {
		String name = fullName.startsWith("minecraft:") ? fullName.substring(10) : fullName;
		Map<String, String> p = new HashMap<String, String>(props);
		p.remove("waterlogged");

		// already a 1.12 name (old schematics, or blocks that kept their name)
		Block direct = Block.getBlockFromName("minecraft:" + name);
		if (direct != null && !RENAME.containsKey(name) && !name.endsWith("_slab") && !isColorOrWood(name)) {
			return apply(direct, p);
		}

		String[] rn = RENAME.get(name);
		if (rn != null) return build(rn[0], rn[1], p);

		// colours: white_wool, light_gray_concrete, red_stained_glass_pane, ...
		for (String c : COLORS) {
			if (!name.startsWith(c + "_")) continue;
			String rest = name.substring(c.length() + 1), old = c.equals("light_gray") ? "silver" : c;
			if (rest.equals("wool")) return build("wool", "color=" + old, p);
			if (rest.equals("carpet")) return build("carpet", "color=" + old, p);
			if (rest.equals("stained_glass")) return build("stained_glass", "color=" + old, p);
			if (rest.equals("stained_glass_pane")) return build("stained_glass_pane", "color=" + old, p);
			if (rest.equals("terracotta")) return build("stained_hardened_clay", "color=" + old, p);
			if (rest.equals("concrete")) return build("concrete", "color=" + old, p);
			if (rest.equals("concrete_powder")) return build("concrete_powder", "color=" + old, p);
			if (rest.equals("glazed_terracotta")) return build(old + "_glazed_terracotta", "", p);
			if (rest.equals("shulker_box")) return build(old + "_shulker_box", "", p);
			if (rest.equals("bed")) return build("bed", "", p);
			if (rest.equals("banner")) return build("standing_banner", "", p);
			if (rest.equals("wall_banner")) return build("wall_banner", "", p);
		}

		// woods: oak_planks, birch_log, dark_oak_leaves, spruce_slab, jungle_door, ...
		for (String w : WOODS) {
			if (!name.startsWith(w + "_")) continue;
			String rest = name.substring(w.length() + 1);
			boolean two = w.equals("acacia") || w.equals("dark_oak");
			if (rest.equals("planks")) return build("planks", "variant=" + w, p);
			if (rest.equals("sapling")) return build("sapling", "type=" + w, p);
			if (rest.equals("log") || rest.equals("wood")) {
				if (rest.equals("wood")) p.put("axis", "none");
				return build(two ? "log2" : "log", "variant=" + w, p);
			}
			if (rest.equals("leaves")) {
				boolean persistent = "true".equals(p.remove("persistent"));
				p.remove("distance");
				return build(two ? "leaves2" : "leaves", "variant=" + w + ",decayable=" + !persistent, p);
			}
			if (rest.equals("stairs")) return build(w + "_stairs", "", p);
			if (rest.equals("fence")) return build(w + "_fence", "", p);
			if (rest.equals("fence_gate")) return build(w + "_fence_gate", "", p);
			if (rest.equals("door")) return build(w + "_door", "", p);
			if (rest.equals("button")) return button("wooden_button", p);
			if (rest.equals("pressure_plate")) return build("wooden_pressure_plate", "", p);
			if (rest.equals("trapdoor")) return build("trapdoor", "", p);
			if (rest.equals("sign")) return build("standing_sign", "", p);
			if (rest.equals("wall_sign")) return build("wall_sign", "", p);
		}
		if (name.startsWith("stripped_") && (name.endsWith("_log") || name.endsWith("_wood"))) {
			return translate(name.substring(9), props); // 1.12 has no stripped logs: use the normal log
		}

		// slabs: type bottom / top / double
		if (name.endsWith("_slab")) {
			String[] sl = SLABS.get(name.substring(0, name.length() - 5));
			if (sl == null) return null;
			String type = p.remove("type");
			if ("double".equals(type)) return build(sl[2], sl[1] == null ? "" : "variant=" + sl[1], p);
			return build(sl[0], (sl[1] == null ? "" : "variant=" + sl[1] + ",") + "half=" + ("top".equals(type) ? "top" : "bottom"), p);
		}

		if (name.equals("quartz_pillar")) {
			String axis = p.remove("axis");
			return build("quartz_block", "variant=lines_" + (axis == null ? "y" : axis), p);
		}
		if (name.equals("furnace")) return build("true".equals(p.remove("lit")) ? "lit_furnace" : "furnace", "", p);
		if (name.equals("redstone_lamp")) return build("true".equals(p.remove("lit")) ? "lit_redstone_lamp" : "redstone_lamp", "", p);
		if (name.equals("redstone_ore")) return build("true".equals(p.remove("lit")) ? "lit_redstone_ore" : "redstone_ore", "", p);
		if (name.equals("torch")) return build("torch", "facing=up", p);
		if (name.equals("wall_torch")) return build("torch", "", p);
		if (name.equals("redstone_torch") || name.equals("redstone_wall_torch")) {
			boolean lit = !"false".equals(p.remove("lit"));
			return build(lit ? "redstone_torch" : "unlit_redstone_torch", name.equals("redstone_torch") ? "facing=up" : "", p);
		}
		if (name.equals("repeater")) return build("true".equals(p.remove("powered")) ? "powered_repeater" : "unpowered_repeater", "", p);
		if (name.equals("comparator")) return build("true".equals(p.remove("powered")) ? "powered_comparator" : "unpowered_comparator", "", p);
		if (name.equals("stone_button")) return button("stone_button", p);
		if (name.equals("lever")) return lever(p);
		if (name.equals("sign")) return build("standing_sign", "", p);
		if (name.endsWith("_wall_skull") || name.endsWith("_wall_head")) return build("skull", "", p);
		if (name.endsWith("_skull") || name.endsWith("_head")) {
			p.remove("rotation");
			return build("skull", "facing=up", p);
		}
		if (name.startsWith("potted_")) return build("flower_pot", "", new HashMap<String, String>());
		if (name.equals("water") || name.equals("lava") || name.equals("piston_head") || name.equals("moving_piston")
				|| name.equals("bubble_column")) {
			return null; // can't be placed as a block
		}
		return null; // added after 1.12
	}

	private static boolean isColorOrWood(String name) {
		for (String c : COLORS) if (name.startsWith(c + "_")) return true;
		for (String w : WOODS) if (name.startsWith(w + "_")) return true;
		return false;
	}

	/** Modern buttons: face floor / wall / ceiling + facing. */
	private static IBlockState button(String old, Map<String, String> p) {
		String face = p.remove("face");
		if ("floor".equals(face)) p.put("facing", "up");
		else if ("ceiling".equals(face)) p.put("facing", "down");
		return build(old, "", p);
	}

	/** Modern levers: face + facing -> 1.12's up_x / up_z / down_x / down_z / north ... */
	private static IBlockState lever(Map<String, String> p) {
		String face = p.remove("face"), facing = p.remove("facing");
		String axis = "east".equals(facing) || "west".equals(facing) ? "x" : "z";
		String v = "floor".equals(face) ? "up_" + axis : "ceiling".equals(face) ? "down_" + axis : facing;
		if (v != null) p.put("facing", v);
		return build("lever", "", p);
	}

	private static IBlockState build(String old, String fixed, Map<String, String> p) {
		Block b = Block.getBlockFromName("minecraft:" + old);
		if (b == null) return null;
		if (b == Blocks.AIR) return null;
		if (fixed != null && !fixed.isEmpty()) {
			for (String kv : fixed.split(",")) {
				int eq = kv.indexOf('=');
				p.put(kv.substring(0, eq), kv.substring(eq + 1));
			}
		}
		return apply(b, p);
	}

	private static IBlockState apply(Block b, Map<String, String> p) {
		if (b == Blocks.AIR) return null;
		IBlockState s = b.getDefaultState();
		for (Map.Entry<String, String> e : p.entrySet()) {
			IProperty<?> prop = b.getBlockState().getProperty(e.getKey());
			if (prop != null) s = with(s, prop, e.getValue());
		}
		return s;
	}

	private static <T extends Comparable<T>> IBlockState with(IBlockState s, IProperty<T> prop, String value) {
		Optional<T> v = prop.parseValue(value);
		return v.isPresent() ? s.withProperty(prop, v.get()) : s;
	}

	/** Properties that don't matter for "is this block already right" (decay, power, connections...). */
	private static final java.util.Set<String> IGNORED = new java.util.HashSet<String>(java.util.Arrays.asList("decayable",
			"check_decay", "powered", "triggered", "snowy", "occupied", "nodrop", "enabled", "locked", "extended", "north",
			"south", "east", "west", "up", "down", "age", "stage", "power", "moisture", "distance", "in_wall", "attached",
			"disarmed", "suspended", "has_bottle_0", "has_bottle_1", "has_bottle_2", "eye", "conditional", "short"));

	/** Is the block already there (same block, same shape-defining properties)? */
	public static boolean matches(IBlockState cur, IBlockState want) {
		if (cur == want) return true;
		if (cur.getBlock() != want.getBlock()) return false;
		for (IProperty<?> prop : want.getPropertyNames()) {
			if (IGNORED.contains(prop.getName())) continue;
			// a stair's corner shape follows its neighbours by itself
			if (prop.getName().equals("shape") && want.getBlock() instanceof net.minecraft.block.BlockStairs) continue;
			if (!cur.getValue(prop).equals(want.getValue(prop))) return false;
		}
		return true;
	}
}
