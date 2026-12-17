package borealis.client.util;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Lets you import a modern (1.13+) Java texture pack straight into the
 * Options > Resource Packs screen: while the zip is extracted, files are
 * renamed to their 1.12 names (textures/item -> textures/items,
 * wooden_sword -> wood_sword ...), crossbow textures become Borealis'
 * crossbow textures, item models get their texture paths fixed and
 * pack.mcmeta is marked as a 1.12 pack.
 *
 * (HUD sprites from modern packs need stitching into one image, which
 * isn't done here; that part is what the converted pack zip is for.)
 */
public final class PackConverter {

	private static final Map<String, String> ITEM = new HashMap<String, String>();
	private static final Map<String, String> BLOCK = new HashMap<String, String>();
	private static final Map<String, String> MODEL = new HashMap<String, String>();

	static {
		String[] items = { "wooden_sword", "wood_sword", "wooden_axe", "wood_axe", "wooden_hoe", "wood_hoe", "wooden_pickaxe",
				"wood_pickaxe", "wooden_shovel", "wood_shovel", "golden_sword", "gold_sword", "golden_axe", "gold_axe", "golden_hoe",
				"gold_hoe", "golden_pickaxe", "gold_pickaxe", "golden_shovel", "gold_shovel", "golden_helmet", "gold_helmet",
				"golden_chestplate", "gold_chestplate", "golden_leggings", "gold_leggings", "golden_boots", "gold_boots",
				"golden_apple", "apple_golden", "enchanted_golden_apple", "apple_golden", "firework_rocket", "fireworks",
				"totem_of_undying", "totem", "potion", "potion_bottle_drinkable", "splash_potion", "potion_bottle_splash",
				"lingering_potion", "potion_bottle_lingering", "glass_bottle", "potion_bottle_empty", "baked_potato", "potato_baked",
				"beef", "beef_raw", "cooked_beef", "beef_cooked", "chicken", "chicken_raw", "cooked_chicken", "chicken_cooked", "cod",
				"fish_cod_raw", "cooked_cod", "fish_cod_cooked", "salmon", "fish_salmon_raw", "cooked_salmon", "fish_salmon_cooked",
				"tropical_fish", "fish_clownfish_raw", "pufferfish", "fish_pufferfish_raw", "mutton", "mutton_raw", "cooked_mutton",
				"mutton_cooked", "porkchop", "porkchop_raw", "cooked_porkchop", "porkchop_cooked", "rabbit", "rabbit_raw",
				"cooked_rabbit", "rabbit_cooked", "melon_slice", "melon", "glistering_melon_slice", "melon_speckled", "golden_carrot",
				"carrot_golden", "poisonous_potato", "potato_poisonous", "lava_bucket", "bucket_lava", "water_bucket", "bucket_water",
				"milk_bucket", "bucket_milk", "bucket", "bucket_empty", "crossbow_standby", "bc_crossbow_standby",
				"crossbow_pulling_0", "bc_crossbow_pulling_0", "crossbow_pulling_1", "bc_crossbow_pulling_1", "crossbow_pulling_2",
				"bc_crossbow_pulling_2", "crossbow_arrow", "bc_crossbow_arrow", "crossbow_firework", "bc_crossbow_firework" };
		for (int i = 0; i < items.length; i += 2) ITEM.put(items[i], items[i + 1]);
		String[] blocks = { "cobweb", "web", "nether_quartz_ore", "quartz_ore", "fire_0", "fire_layer_0", "fire_1", "fire_layer_1",
				"dark_oak_planks", "planks_big_oak", "oak_planks", "planks_oak", "spruce_planks", "planks_spruce", "birch_planks",
				"planks_birch", "jungle_planks", "planks_jungle", "acacia_planks", "planks_acacia" };
		for (int i = 0; i < blocks.length; i += 2) BLOCK.put(blocks[i], blocks[i + 1]);
		String[] models = { "melon_slice", "melon", "glistering_melon_slice", "speckled_melon", "firework_rocket", "fireworks",
				"totem_of_undying", "totem", "potion", "bottle_drinkable", "splash_potion", "bottle_splash", "cobweb", "web",
				"tropical_fish", "clownfish" };
		for (int i = 0; i < models.length; i += 2) MODEL.put(models[i], models[i + 1]);
	}

	/** Full table (generated from the vanilla name lists): "block/oak_planks" -> ["blocks/planks_oak"], ... */
	private static final Map<String, java.util.List<String>> RENAMES = new HashMap<String, java.util.List<String>>();
	/** Modern entity texture paths that moved. */
	private static final Map<String, String> ENTITY = new HashMap<String, String>();

	static {
		for (int i = 0; i < PackRenames.PAIRS.length; i += 2) {
			java.util.List<String> l = RENAMES.get(PackRenames.PAIRS[i]);
			if (l == null) {
				l = new java.util.ArrayList<String>();
				RENAMES.put(PackRenames.PAIRS[i], l);
			}
			l.add(PackRenames.PAIRS[i + 1]);
		}
		String[] ent = { "entity/player/wide/steve", "entity/steve", "entity/player/slim/alex", "entity/alex", "entity/signs/oak",
				"entity/sign", "entity/end_crystal/end_crystal", "entity/endercrystal/endercrystal", "entity/iron_golem/iron_golem",
				"entity/iron_golem", "entity/snow_golem", "entity/snowman", "entity/equipment/wings/elytra", "entity/elytra",
				"entity/projectiles/arrow", "entity/arrow", "entity/projectiles/tipped_arrow", "entity/tipped_arrow",
				"entity/projectiles/spectral_arrow", "entity/spectral_arrow", "entity/chicken/temperate_chicken", "entity/chicken",
				"entity/cow/temperate_cow", "entity/cow/cow", "entity/pig/temperate_pig", "entity/pig/pig", "entity/boat/oak",
				"entity/boat/boat_oak", "entity/boat/spruce", "entity/boat/boat_spruce", "entity/boat/birch", "entity/boat/boat_birch",
				"entity/boat/jungle", "entity/boat/boat_jungle", "entity/boat/acacia", "entity/boat/boat_acacia", "entity/boat/dark_oak",
				"entity/boat/boat_darkoak" };
		for (int i = 0; i < ent.length; i += 2) ENTITY.put(ent[i], ent[i + 1]);
	}

	private PackConverter() {
	}

	/** Every place this file should go in a 1.12 pack (usually one; empty = leave it out). */
	public static java.util.List<Result> convertAll(String path, byte[] data) {
		java.util.List<Result> out = new java.util.ArrayList<Result>();
		try {
			String mc = "assets/minecraft/";
			if (path.startsWith(mc + "textures/")) {
				String rel = path.substring((mc + "textures/").length());
				int dot = rel.indexOf('.');
				String key = dot < 0 ? rel : rel.substring(0, dot), ext = dot < 0 ? "" : rel.substring(dot);
				// modern water is grey: it's kept, and ModernWater tints it in game
				java.util.List<String> targets = RENAMES.get(key);
				if (targets != null) {
					for (String t : targets) out.add(new Result(mc + "textures/" + t + ext, data));
					return out;
				}
				if (key.startsWith("entity/")) {
					if (key.startsWith("entity/chest/") || key.startsWith("entity/villager/") || key.startsWith("entity/zombie_villager/")
							|| key.startsWith("entity/horse/") || key.startsWith("entity/banner/") || key.startsWith("entity/shield/")) {
						return out; // these models changed shape since 1.12
					}
					String old = ENTITY.containsKey(key) ? ENTITY.get(key) : key.replace("light_gray", "silver");
					out.add(new Result(mc + "textures/" + old + ext, data));
					return out;
				}
			}
		} catch (RuntimeException e) {
			// fall through to the simple conversion
		}
		Result r = convert(path, data);
		if (r != null) out.add(r);
		return out;
	}

	/** Result of converting one file: where it goes and its (maybe rewritten) bytes. */
	public static final class Result {
		public final String path;
		public final byte[] data;

		Result(String path, byte[] data) {
			this.path = path;
			this.data = data;
		}
	}

	/**
	 * Converts one file from the pack (path relative to the pack root).
	 * Returns null to leave the file out (things 1.12 has no use for).
	 */
	public static Result convert(String path, byte[] data) {
		try {
			if (path.equals("pack.mcmeta")) return new Result(path, fixMeta(data));
			String mc = "assets/minecraft/";
			if (!path.startsWith(mc)) return new Result(path, data);
			String rel = path.substring(mc.length());
			if (rel.startsWith("textures/item/")) {
				String f = rel.substring("textures/item/".length());
				return new Result(mc + "textures/items/" + rename(f, ITEM), data);
			}
			if (rel.startsWith("textures/block/")) {
				String f = rel.substring("textures/block/".length());
				return new Result(mc + "textures/blocks/" + rename(f, BLOCK), data);
			}
			if (rel.equals("textures/entity/end_crystal/end_crystal.png")) {
				return new Result(mc + "textures/entity/endercrystal/endercrystal.png", data);
			}
			if (rel.equals("textures/misc/enchanted_glint_item.png")) return new Result(mc + "textures/misc/enchanted_item_glint.png", data);
			if (rel.equals("textures/entity/equipment/wings/elytra.png")) return new Result(mc + "textures/entity/elytra.png", data);
			if (rel.startsWith("textures/entity/equipment/humanoid/") || rel.startsWith("textures/entity/equipment/humanoid_leggings/")) {
				int layer = rel.contains("humanoid_leggings") ? 2 : 1;
				String f = rel.substring(rel.lastIndexOf('/') + 1).replace(".png", "");
				boolean overlay = f.endsWith("_overlay");
				String mat = f.replace("_overlay", "");
				return new Result(mc + "textures/models/armor/" + mat + "_layer_" + layer + (overlay ? "_overlay" : "") + ".png", data);
			}
			if (rel.startsWith("models/item/") && rel.endsWith(".json")) {
				String name = rel.substring("models/item/".length(), rel.length() - 5);
				String target = MODEL.containsKey(name) ? MODEL.get(name) : name;
				Result r = new Result(mc + "models/item/" + target + ".json", fixModel(data, target.equals("bow")));
				if (target.endsWith("_axe") && !target.endsWith("pickaxe")) r = new Result(r.path, keepMace(r.data));
				if (target.matches("(wooden|stone|iron|golden|diamond)_(sword|pickaxe|axe|shovel|hoe)|(leather|chainmail|iron|golden|diamond)_(helmet|chestplate|leggings|boots)")) {
					r = new Result(r.path, keepNetherite(r.data, target.substring(target.indexOf('_') + 1)));
				}
				return r;
			}
			if (rel.startsWith("models/block/") && rel.endsWith(".json")) return new Result(path, fixModel(data, false));
			if (rel.startsWith("textures/gui/sprites/") || rel.startsWith("items/") || rel.startsWith("atlases/")
					|| rel.startsWith("equipment/")) {
				return null; // modern-only folders that 1.12 never reads
			}
			return new Result(path, data);
		} catch (RuntimeException e) {
			return new Result(path, data); // never break an import over one odd file
		}
	}

	private static String rename(String file, Map<String, String> map) {
		int dot = file.indexOf('.');
		String base = dot < 0 ? file : file.substring(0, dot), ext = dot < 0 ? "" : file.substring(dot);
		String n = map.get(base);
		return (n == null ? base : n) + ext;
	}

	/** Marks the pack as a 1.12 pack (newer formats are rejected or flagged otherwise). */
	private static byte[] fixMeta(byte[] data) {
		JSONObject o = new JSONObject(new String(data, StandardCharsets.UTF_8));
		JSONObject pack = o.optJSONObject("pack");
		if (pack == null) return data;
		if (pack.optInt("pack_format", 3) <= 3) return data;
		pack.put("pack_format", 3);
		pack.remove("supported_formats");
		pack.remove("min_format");
		pack.remove("max_format");
		Object desc = pack.opt("description");
		if (desc instanceof JSONArray) { // keep it simple for the 1.12 menu
			StringBuilder sb = new StringBuilder();
			JSONArray a = (JSONArray) desc;
			for (int i = 0; i < a.length(); i++) {
				Object part = a.get(i);
				if (part instanceof JSONObject) sb.append(((JSONObject) part).optString("text"));
				else if (part instanceof String) sb.append(part);
			}
			pack.put("description", sb.toString().replace("\n", " "));
		}
		return o.toString(2).getBytes(StandardCharsets.UTF_8);
	}

	private static String fixRef(String ref) {
		String r = ref.startsWith("minecraft:") ? ref.substring(10) : ref;
		if (r.startsWith("item/")) {
			String n = r.substring(5);
			return "items/" + (ITEM.containsKey(n) ? ITEM.get(n) : n);
		}
		if (r.startsWith("block/")) {
			String n = r.substring(6);
			return "blocks/" + (BLOCK.containsKey(n) ? BLOCK.get(n) : n);
		}
		return r;
	}

	/** Rewrites texture paths and parents in a model to 1.12 names. */
	/** A pack's own tool / armour model keeps Borealis' netherite override (checked last, so theirs win). */
	private static byte[] keepNetherite(byte[] data, String kind) {
		JSONObject o = new JSONObject(new String(data, StandardCharsets.UTF_8));
		JSONArray old = o.optJSONArray("overrides");
		JSONArray ov = new JSONArray();
		ov.put(new JSONObject().put("predicate", new JSONObject().put("bc_netherite", 1)).put("model", "item/bc_netherite_" + kind));
		if (old != null) for (int i = 0; i < old.length(); i++) ov.put(old.get(i));
		o.put("overrides", ov);
		return o.toString(2).getBytes(StandardCharsets.UTF_8);
	}

	/** A pack's own axe model keeps Borealis' mace override (maces arrive as a stand-in axe). */
	private static byte[] keepMace(byte[] data) {
		JSONObject o = new JSONObject(new String(data, StandardCharsets.UTF_8));
		JSONArray ov = o.optJSONArray("overrides");
		if (ov == null) {
			ov = new JSONArray();
			o.put("overrides", ov);
		}
		ov.put(new JSONObject().put("predicate", new JSONObject().put("bc_mace", 1)).put("model", "item/bc_mace"));
		return o.toString(2).getBytes(StandardCharsets.UTF_8);
	}

	private static byte[] fixModel(byte[] data, boolean isBow) {
		JSONObject o = new JSONObject(new String(data, StandardCharsets.UTF_8));
		o.remove("gui_light");
		JSONObject tex = o.optJSONObject("textures");
		if (tex != null) {
			Iterator<String> keys = tex.keys();
			java.util.List<String> ks = new java.util.ArrayList<String>();
			while (keys.hasNext()) ks.add(keys.next());
			for (String k : ks) {
				Object v = tex.get(k);
				if (v instanceof String) tex.put(k, fixRef((String) v));
			}
		}
		String parent = o.optString("parent", null);
		if (parent != null) {
			String p = parent.startsWith("minecraft:") ? parent.substring(10) : parent;
			if (p.startsWith("item/")) {
				String n = p.substring(5);
				p = "item/" + (MODEL.containsKey(n) ? MODEL.get(n) : n);
			}
			o.put("parent", p);
		}
		if (isBow) { // keep Borealis' crossbow models working if the pack replaces the bow model
			JSONArray ov = o.optJSONArray("overrides");
			if (ov == null) {
				ov = new JSONArray();
				o.put("overrides", ov);
			}
			String[][] xb = { { "", "bc_crossbow_standby" }, { "pulling", "bc_crossbow_pulling_0" }, { "pull0.58", "bc_crossbow_pulling_1" },
					{ "pull1.0", "bc_crossbow_pulling_2" }, { "charge0.5", "bc_crossbow_arrow" }, { "charge1", "bc_crossbow_firework" } };
			for (String[] e : xb) {
				JSONObject pred = new JSONObject().put("bc_crossbow", 1);
				if (e[0].equals("pulling")) pred.put("pulling", 1);
				if (e[0].startsWith("pull") && !e[0].equals("pulling")) pred.put("pulling", 1).put("pull", Double.parseDouble(e[0].substring(4)));
				if (e[0].startsWith("charge")) pred.put("bc_charge", Double.parseDouble(e[0].substring(6)));
				ov.put(new JSONObject().put("predicate", pred).put("model", "item/" + e[1]));
			}
		}
		return o.toString(2).getBytes(StandardCharsets.UTF_8);
	}
}
