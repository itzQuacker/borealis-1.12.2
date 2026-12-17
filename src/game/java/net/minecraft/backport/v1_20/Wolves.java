package net.minecraft.backport.v1_20;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.entity.RenderWolf;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.20.5 wolves: nine variants picked by biome, and wolf armour (made from armadillo
 * scutes) that a tamed wolf's owner can put on it. The armour soaks up damage until it
 * breaks, shows cracks as it wears, can be dyed, repaired with scutes, and cut off with shears.
 */
public final class Wolves {

	private Wolves() {
	}

	public static final String[] VARIANTS = { "pale", "ashen", "black", "chestnut", "rusty", "snowy", "spotted", "striped", "woods" };
	static final ResourceLocation[][] TEX = new ResourceLocation[9][3];

	public static int variantFor(World world, BlockPos pos) {
		Biome b = world.getBiome(pos);
		String n = b.getBiomeName().toLowerCase();
		if (b instanceof net.minecraft.world.biome.BiomeSavanna) return 6;
		if (b instanceof net.minecraft.world.biome.BiomeMesa) return 7;
		if (b instanceof net.minecraft.world.biome.BiomeJungle) return 4;
		if (b instanceof net.minecraft.world.biome.BiomeTaiga) {
			if (b.isSnowyBiome()) return 1;
			if (n.contains("mega spruce") || n.contains("redwood")) return 3;
			if (n.contains("mega")) return 2;
			return 0;
		}
		if (b.isSnowyBiome()) return 5;
		if (b instanceof net.minecraft.world.biome.BiomeForest) return 8;
		return 0;
	}

	public static ResourceLocation texture(EntityWolf w) {
		int v = w.getDataManager().get(EntityWolf.BP_VARIANT).intValue();
		if (v < 0 || v > 8) v = 0;
		int k = w.isTamed() ? 1 : w.isAngry() ? 2 : 0;
		if (TEX[v][k] == null) {
			String base = v == 0 ? "wolf" : "wolf_" + VARIANTS[v];
			TEX[v][k] = new ResourceLocation("textures/entity/wolf/" + base + (k == 1 ? "_tame" : k == 2 ? "_angry" : "") + ".png");
		}
		return TEX[v][k];
	}

	static void sync(EntityWolf w) {
		ItemStack a = w.bpArmor;
		int c = -1;
		if (!a.func_190926_b()) {
			NBTTagCompound d = a.getSubCompound("display");
			c = d != null && d.hasKey("color", 99) ? d.getInteger("color") & 0xFFFFFF : -2;
		}
		w.getDataManager().set(EntityWolf.BP_ARMOR, Integer.valueOf(c));
		int crack = 0;
		if (!a.func_190926_b() && a.getMaxDamage() > 0) {
			float left = 1.0F - (float) a.getItemDamage() / a.getMaxDamage();
			crack = left < 0.25F ? 3 : left < 0.5F ? 2 : left < 0.75F ? 1 : 0;
		}
		w.getDataManager().set(EntityWolf.BP_CRACK, Integer.valueOf(crack));
	}

	/** Owner using wolf armour, scutes (repair) or shears (take it off) on their wolf. */
	public static boolean interact(EntityWolf w, EntityPlayer p, EnumHand hand) {
		ItemStack s = p.getHeldItem(hand);
		Item armor = Mobs1205.WOLF_ARMOR, scute = Mobs1205.ARMADILLO_SCUTE;
		if (armor == null || !w.isTamed() || !w.isOwner(p) || w.isChild()) return false;
		if (s.getItem() == armor && w.bpArmor.func_190926_b()) {
			if (!w.world.isRemote) {
				w.bpArmor = s.splitStack(1);
				if (p.capabilities.isCreativeMode) s.func_190917_f(1);
				sync(w);
				w.playSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.0F, 1.0F);
			}
			return true;
		}
		if (s.getItem() == scute && !w.bpArmor.func_190926_b() && w.bpArmor.getItemDamage() > 0) {
			if (!w.world.isRemote) {
				w.bpArmor.setItemDamage(Math.max(0, w.bpArmor.getItemDamage() - w.bpArmor.getMaxDamage() / 8));
				if (!p.capabilities.isCreativeMode) s.func_190918_g(1);
				sync(w);
				w.playSound(SoundEvents.ITEM_ARMOR_EQUIP_GENERIC, 1.0F, 1.2F);
			}
			return true;
		}
		if (s.getItem() == Items.SHEARS && !w.bpArmor.func_190926_b() && !w.isSitting()) {
			if (!w.world.isRemote) {
				w.entityDropItem(w.bpArmor, 0.5F);
				w.bpArmor = ItemStack.field_190927_a;
				sync(w);
				w.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 1.0F, 1.0F);
				s.damageItem(1, p);
			}
			return true;
		}
		return false;
	}

	/** Wolf armour takes the hit (all of it) unless the damage goes through armour. Returns true if the wolf is unhurt. */
	public static boolean absorb(EntityWolf w, DamageSource src, float amount) {
		if (w.world.isRemote || w.bpArmor.func_190926_b() || src.isUnblockable() || amount <= 0) return false;
		int dmg = Math.max(1, (int) amount);
		w.bpArmor.setItemDamage(w.bpArmor.getItemDamage() + dmg);
		if (w.bpArmor.getItemDamage() >= w.bpArmor.getMaxDamage()) {
			w.bpArmor = ItemStack.field_190927_a;
			w.playSound(SoundEvents.ENTITY_ITEM_BREAK, 1.0F, 0.8F);
		} else {
			w.playSound(SoundEvents.ENTITY_ITEM_BREAK, 0.4F, 1.6F);
		}
		sync(w);
		return true;
	}

	public static void write(EntityWolf w, NBTTagCompound t) {
		t.setString("variant", "minecraft:" + VARIANTS[Math.max(0, Math.min(8, w.getDataManager().get(EntityWolf.BP_VARIANT).intValue()))]);
		if (!w.bpArmor.func_190926_b()) t.setTag("body_armor_item", w.bpArmor.writeToNBT(new NBTTagCompound()));
	}

	public static void read(EntityWolf w, NBTTagCompound t) {
		String v = t.getString("variant");
		for (int i = 0; i < 9; i++) if (v.endsWith(VARIANTS[i])) w.getDataManager().set(EntityWolf.BP_VARIANT, Integer.valueOf(i));
		w.bpArmor = t.hasKey("body_armor_item") ? new ItemStack(t.getCompoundTag("body_armor_item")) : ItemStack.field_190927_a;
		sync(w);
	}

	/** Draws the armour over the wolf: the scute shell, its dye (if any) and cracks. */
	public static class ArmorLayer implements LayerRenderer<EntityWolf> {
		static final ResourceLocation BASE = new ResourceLocation("textures/entity/equipment/wolf_body/armadillo_scute.png");
		static final ResourceLocation OVERLAY = new ResourceLocation("textures/entity/equipment/wolf_body/armadillo_scute_overlay.png");
		static final ResourceLocation[] CRACKS = { null, new ResourceLocation("textures/entity/wolf/wolf_armor_crackiness_low.png"),
				new ResourceLocation("textures/entity/wolf/wolf_armor_crackiness_medium.png"), new ResourceLocation("textures/entity/wolf/wolf_armor_crackiness_high.png") };
		final RenderWolf renderer;

		public ArmorLayer(RenderWolf r) {
			this.renderer = r;
		}

		public void doRenderLayer(EntityWolf w, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
			int a = w.getDataManager().get(EntityWolf.BP_ARMOR).intValue();
			if (a == -1) return;
			GlStateManager.pushMatrix();
			GlStateManager.scale(1.08F, 1.08F, 1.08F);
			GlStateManager.translate(0.0F, -0.1F, 0.0F);
			GlStateManager.enablePolygonOffset();
			GlStateManager.doPolygonOffset(-1.0F, -1.0F);
			this.renderer.bindTexture(BASE);
			this.renderer.getMainModel().render(w, limbSwing, amt, age, yaw, pitch, scale);
			if (a >= 0) {
				this.renderer.bindTexture(OVERLAY);
				GlStateManager.color((a >> 16 & 255) / 255.0F, (a >> 8 & 255) / 255.0F, (a & 255) / 255.0F, 1.0F);
				this.renderer.getMainModel().render(w, limbSwing, amt, age, yaw, pitch, scale);
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			}
			int c = w.getDataManager().get(EntityWolf.BP_CRACK).intValue();
			if (c > 0 && c < 4) {
				GlStateManager.enableBlend();
				this.renderer.bindTexture(CRACKS[c]);
				this.renderer.getMainModel().render(w, limbSwing, amt, age, yaw, pitch, scale);
				GlStateManager.disableBlend();
			}
			GlStateManager.disablePolygonOffset();
			GlStateManager.popMatrix();
		}

		public boolean shouldCombineTextures() {
			return false;
		}
	}
}
