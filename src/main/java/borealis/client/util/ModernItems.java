package borealis.client.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;

/**
 * Blocks and items added after 1.12 (deepslate, copper, cherry wood...)
 * reach a 1.12 client as some old item, usually named after the real one
 * ("Deepslate Bricks") or keeping its id in the item data. The built-in
 * modern textures carry their real models (models/item/bc_modern/...,
 * listed in bc_modern_items.txt with their English names); this swaps that
 * model in wherever such a stand-in is drawn: inventory, hand, dropped.
 */
public final class ModernItems {

	/** English name (lower case) -> id, and the ids. */
	private static final Map<String, String> byName = new HashMap<String, String>();
	private static final Map<String, Boolean> ids = new HashMap<String, Boolean>();
	/** Looked-up models per name / id ("" = none), so drawing stays cheap. */
	private static final Map<String, IBakedModel> cache = new HashMap<String, IBakedModel>();
	private static final IBakedModel NONE_MARK = null;
	/** Modern tint (layer 0) per id; no entry = not tinted. */
	private static final Map<String, Integer> tints = new HashMap<String, Integer>();
	private static String lastId;
	/** Ids with a separate held model (spears, spyglass...). */
	private static final Map<String, Boolean> held = new HashMap<String, Boolean>();
	private static final Map<String, IBakedModel> handCache = new HashMap<String, IBakedModel>();

	private ModernItems() {
	}

	/** ModelBakery: load the list and have every modern item model loaded and baked with the rest. */
	public static void register(IResourceManager rm, Map<Item, List<String>> variantNames) {
		byName.clear();
		ids.clear();
		cache.clear();
		tints.clear();
		held.clear();
		handCache.clear();
		try {
			IResource res = rm.getResource(new ResourceLocation("bc_modern_items.txt"));
			BufferedReader r = new BufferedReader(new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8));
			String line;
			while ((line = r.readLine()) != null) {
				String[] f = line.split("\t", -1);
				String id = f[0].trim();
				if (id.isEmpty()) continue;
				ids.put(id, Boolean.TRUE);
				if (f.length > 1) {
					String name = f[1].trim().toLowerCase();
					if (!name.isEmpty() && !byName.containsKey(name)) byName.put(name, id);
				}
				if (f.length > 3 && f[3].trim().equals("h")) held.put(id, Boolean.TRUE);
				if (f.length > 2 && !f[2].trim().isEmpty()) {
					try {
						tints.put(id, Integer.parseInt(f[2].trim(), 16));
					} catch (NumberFormatException ignored) {
					}
				}
			}
			r.close();
		} catch (Exception e) {
			return; // no modern items in this pack
		}
		// extra variants on the barrier item: they're loaded, their textures stitched and baked
		Item host = Item.getItemFromBlock(Blocks.BARRIER);
		List<String> list = new java.util.ArrayList<String>();
		List<String> old = variantNames.get(host);
		if (old != null) list.addAll(old);
		else list.add("minecraft:barrier");
		for (String id : ids.keySet()) list.add("minecraft:bc_modern/" + id);
		for (String id : held.keySet()) list.add("minecraft:bc_modern/" + id + "__hand");
		variantNames.put(host, list);
	}

	/** RenderItem: the modern model for a stand-in, or null to draw it normally. */
	public static IBakedModel model(ItemStack s) {
		if (ids.isEmpty() || InvUtil.isEmpty(s)) return null;
		NBTTagCompound t = s.getTagCompound();
		if (t == null) return null; // a plain item: never a stand-in
		String id = null;
		if (s.hasDisplayName()) id = idForName(s.getDisplayName());
		if (id == null) id = idInData(t, 0);
		if (id == null) return null;
		lastId = id;
		if (cache.containsKey(id)) return cache.get(id);
		ModelManager mm = Minecraft.getMinecraft().getRenderItem().getItemModelMesher().getModelManager();
		IBakedModel m = mm.getModel(new ModelResourceLocation("bc_modern/" + id, "inventory"));
		if (m == mm.getMissingModel()) m = NONE_MARK;
		cache.put(id, m);
		return m;
	}

	/** The newer item a stand-in really is ("respawn_anchor", "iron_spear"...), or null. */
	public static String idOf(ItemStack s) {
		return model(s) != null ? lastId : null;
	}

	/** A stand-in for a spear (wooden ... netherite): right-click charges it like on newer versions. */
	public static boolean isSpear(ItemStack s) {
		if (s.getItem() instanceof net.minecraft.backport.v1_21_11.Mayhem.Spear) return true; // the game's own spears (singleplayer, LAN)
		return !ids.isEmpty() && model(s) != null && lastId != null && lastId.endsWith("_spear");
	}

	/**
	 * Lunge (spear enchantment on newer versions): jabbing pushes you forward. Newer
	 * clients do that push themselves (like Riptide), so a 1.12 client has to as well.
	 * Called on every left click, before the hit: the Lunge level to push with after it, or 0.
	 */
	public static int jabLevel() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null) return 0;
		ItemStack s = mc.player.getHeldItemMainhand();
		if (InvUtil.isEmpty(s) || s.getItem() instanceof net.minecraft.backport.v1_21_11.Mayhem.Spear) return 0; // the game's own spears: its server does the push
		// only spears can have Lunge, so any item with it is one (a renamed spear, or one the server sends as
		// an item this client can't match to a spear)
		if (!borealis.client.module.movement.SpearLunge.on()) return 0;
		int level = lungeLevel(s);
		if (level <= 0) return 0;
		if (mc.player.getCooledAttackStrength(0.5F) < 0.9F) return 0; // only a full jab lunges
		// Java Edition 1.21.11 lunge.json: not riding, not gliding, not in water
		if (mc.player.isRiding() || mc.player.isElytraFlying() || mc.player.isInWater()) return 0;
		if (mc.player.getFoodStats().getFoodLevel() < 6 && !mc.player.capabilities.isCreativeMode) return 0; // needs enough food to sprint
		return level;
	}

	/** The push itself, after the jab's hit (Java Edition's post_piercing_attack). */
	public static void lunge(int level) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null) return;
		int mode = borealis.client.module.movement.SpearLunge.mode();
		if (mode != 0) { // the server does the lunge: no push here, so you aren't pushed twice
			if (mc.isSingleplayer() || mc.getConnection() == null) return;
			net.minecraft.util.math.RayTraceResult r = mc.objectMouseOver;
			if (r != null && r.typeOfHit == net.minecraft.util.math.RayTraceResult.Type.ENTITY) return; // a real hit already went out
			mc.getConnection().sendPacket(net.minecraft.network.play.client.CPacketUseEntity.attack(standIn(mode)));
			return;
		}
		// apply_impulse: direction (0,0,1) in look space, coordinate_scale (1,0,1), magnitude 0.458 per level:
		// the look vector with its vertical part removed, added to your motion (no upward push)
		net.minecraft.util.math.Vec3d look = mc.player.getLookVec();
		double push = 0.458 * level;
		mc.player.motionX += look.xCoord * push;
		mc.player.motionZ += look.zCoord * push;
	}

	/**
	 * The stand-in target for a jab at nothing. Mode 2: the living mob or player more than 8 blocks
	 * away (too far for the server to hurt) closest to where you look. Otherwise, or when there's
	 * none: an entity number nothing in your world has. Never you, items, XP orbs or arrows
	 * (vanilla servers kick for attacking those).
	 */
	private static int standIn(int mode) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mode == 2) {
			net.minecraft.entity.Entity best = null;
			float bestAngle = Float.MAX_VALUE;
			for (net.minecraft.entity.Entity e : mc.world.loadedEntityList) {
				if (e == mc.player || !(e instanceof net.minecraft.entity.EntityLivingBase) || !e.isEntityAlive()) continue;
				if (mc.player.getDistanceSqToEntity(e) <= 64.0D) continue; // close enough to really get hit
				float a = CombatUtil.angleTo(e);
				if (a < bestAngle) {
					bestAngle = a;
					best = e;
				}
			}
			if (best != null) return best.getEntityId();
		}
		int id = 0x3FFFFF00;
		while (mc.world.getEntityByID(id) != null || id == mc.player.getEntityId()) id++;
		return id;
	}

	/** Lunge I..III from the spear's tooltip ("Lunge II", added for enchants 1.12 lacks) or its data. */
	private static int lungeLevel(ItemStack s) {
		NBTTagCompound t = s.getTagCompound();
		if (t == null) return 0;
		net.minecraft.nbt.NBTTagList lore = t.getCompoundTag("display").getTagList("Lore", 8);
		for (int i = 0; i < lore.tagCount(); i++) {
			String l = lore.getStringTagAt(i).replaceAll("\u00a7.", "").trim().toLowerCase();
			if (!l.startsWith("lunge")) continue;
			String r = l.substring(5).trim();
			return r.equals("iii") || r.equals("3") ? 3 : r.equals("ii") || r.equals("2") ? 2 : 1;
		}
		return hasLungeData(t, 0);
	}

	private static int hasLungeData(NBTTagCompound t, int depth) {
		for (String k : t.getKeySet()) {
			NBTBase b = t.getTag(k);
			if (b instanceof NBTTagCompound) {
				NBTTagCompound c = (NBTTagCompound) b;
				if (c.hasKey("minecraft:lunge")) return Math.max(1, Math.min(3, c.getInteger("minecraft:lunge")));
				if ("minecraft:lunge".equals(c.getString("id"))) return Math.max(1, Math.min(3, c.getInteger("lvl")));
				if (depth < 3) {
					int r = hasLungeData(c, depth + 1);
					if (r > 0) return r;
				}
			} else if (b instanceof net.minecraft.nbt.NBTTagList && depth < 3) {
				net.minecraft.nbt.NBTTagList list = (net.minecraft.nbt.NBTTagList) b;
				for (int i = 0; i < list.tagCount(); i++) {
					if (list.get(i) instanceof NBTTagCompound) {
						NBTTagCompound c = (NBTTagCompound) list.get(i);
						if ("minecraft:lunge".equals(c.getString("id"))) return Math.max(1, Math.min(3, c.getInteger("lvl")));
					}
				}
			}
		}
		return 0;
	}

	/** RenderItem: the held version (spears are bigger in your hand), or null. */
	public static IBakedModel handModel(ItemStack s) {
		if (held.isEmpty() || model(s) == null || !held.containsKey(lastId)) return null;
		String id = lastId;
		if (handCache.containsKey(id)) return handCache.get(id);
		ModelManager mm = Minecraft.getMinecraft().getRenderItem().getItemModelMesher().getModelManager();
		IBakedModel m = mm.getModel(new ModelResourceLocation("bc_modern/" + id + "__hand", "inventory"));
		if (m == mm.getMissingModel()) m = null;
		handCache.put(id, m);
		return m;
	}

	/**
	 * ItemColors: the colour for a stand-in drawn with its modern model (its modern tint, or
	 * none), or null to use the stand-in's own. Only called for stacks being drawn.
	 */
	public static Integer tint(ItemStack s) {
		if (ids.isEmpty() || InvUtil.isEmpty(s) || s.getTagCompound() == null) return null;
		if (model(s) == null) return null;
		Integer t = tints.get(lastId);
		return t == null ? Integer.valueOf(-1) : t;
	}

	/** "Deepslate Bricks", "1.17 Deepslate Bricks", "§bBlock of Copper"... -> its id. */
	private static String idForName(String display) {
		String n = display.replaceAll("§.", "").trim().toLowerCase();
		String id = byName.get(n);
		if (id != null) return id;
		// a version tag in front ("1.17 ", "[1.20] ")
		String stripped = n.replaceFirst("^[\\[(]?\\d+\\.\\d+(\\.\\d+)?[\\])]?\\s+", "");
		id = byName.get(stripped);
		if (id != null) return id;
		String guess = stripped.replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
		return ids.containsKey(guess) ? guess : null;
	}

	/** An original id like "minecraft:deepslate_bricks" kept anywhere in the item data. */
	private static String idInData(NBTTagCompound t, int depth) {
		for (String k : t.getKeySet()) {
			NBTBase b = t.getTag(k);
			if (b instanceof NBTTagString) {
				String v = ((NBTTagString) b).getString();
				if (v.startsWith("minecraft:")) {
					String id = v.substring(10);
					if (ids.containsKey(id)) return id;
				}
			} else if (b instanceof NBTTagCompound && depth < 3) {
				String r = idInData((NBTTagCompound) b, depth + 1);
				if (r != null) return r;
			}
		}
		return null;
	}
}
