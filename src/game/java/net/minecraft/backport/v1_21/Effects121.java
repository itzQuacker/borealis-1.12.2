package net.minecraft.backport.v1_21;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionHelper;
import net.minecraft.potion.PotionType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.21 effects (34 wind charged, 35 weaving, 36 oozing, 37 infested, 38 trial omen, 39 raid omen),
 * their potions, and the mace enchantments (104 density, 105 breach, 106 wind burst).
 */
public final class Effects121 {

	private Effects121() {
	}

	public static Potion WIND_CHARGED, WEAVING, OOZING, INFESTED, TRIAL_OMEN, RAID_OMEN;
	public static Enchantment DENSITY, BREACH, WIND_BURST;
	public static PotionType WIND_CHARGED_POTION, WEAVING_POTION, OOZING_POTION, INFESTED_POTION;

	public static Potion BAD_OMEN() {
		return net.minecraft.backport.v1_14.raid.RaidEffects.BAD_OMEN;
	}

	static class Eff extends Potion {
		Eff(boolean bad, int colour, String name) {
			super(bad, colour);
			this.setPotionName("effect." + name);
			this.bpIcon = new ResourceLocation("textures/mob_effect/" + name + ".png");
		}

		public boolean isReady(int duration, int amplifier) {
			return false;
		}
	}

	public static void registerEffects() {
		WIND_CHARGED = new Eff(true, 12438015, "wind_charged");
		WEAVING = new Eff(true, 7891290, "weaving");
		OOZING = new Eff(true, 10092451, "oozing");
		INFESTED = new Eff(true, 9214860, "infested");
		TRIAL_OMEN = new Eff(false, 1484454, "trial_omen");
		RAID_OMEN = new Eff(false, 14565464, "raid_omen");
		Potion[] p = { WIND_CHARGED, WEAVING, OOZING, INFESTED, TRIAL_OMEN, RAID_OMEN };
		String[] n = { "wind_charged", "weaving", "oozing", "infested", "trial_omen", "raid_omen" };
		for (int i = 0; i < p.length; i++) Potion.REGISTRY.register(34 + i, new ResourceLocation(n[i]), p[i]);
	}

	/** Called while vanilla registers potion types (before the registry is closed). */
	public static void registerPotionTypes() {
		WIND_CHARGED_POTION = type("wind_charged", WIND_CHARGED);
		WEAVING_POTION = type("weaving", WEAVING);
		OOZING_POTION = type("oozing", OOZING);
		INFESTED_POTION = type("infested", INFESTED);
	}

	static PotionType type(String name, Potion p) {
		PotionType t = new PotionType(new PotionEffect[] { new PotionEffect(p, 3600) });
		PotionType.bpRegister(name, t);
		return t;
	}

	/** Called at the end of vanilla's brewing setup. */
	public static void registerBrewing() {
		if (Backport121.BREEZE_ROD != null) PotionHelper.bpMix(PotionTypes.AWKWARD, Backport121.BREEZE_ROD, WIND_CHARGED_POTION);
		PotionHelper.bpMix(PotionTypes.AWKWARD, Item.getItemFromBlock(Blocks.WEB), WEAVING_POTION);
		PotionHelper.bpMix(PotionTypes.AWKWARD, Item.getItemFromBlock(Blocks.SLIME_BLOCK), OOZING_POTION);
		PotionHelper.bpMix(PotionTypes.AWKWARD, Item.getItemFromBlock(Blocks.STONE), INFESTED_POTION);
	}

	public static void registerEnchantments() {
		DENSITY = ench(104, "density", 5, Enchantment.Rarity.UNCOMMON, false);
		BREACH = ench(105, "breach", 4, Enchantment.Rarity.RARE, false);
		WIND_BURST = ench(106, "wind_burst", 3, Enchantment.Rarity.RARE, true);
	}

	static Enchantment ench(int id, String name, int max, Enchantment.Rarity r, boolean treasure) {
		Enchantment e = new Enchantment(r, EnumEnchantmentType.BP_MACE, new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND }) {
			{
				this.setName(name);
			}

			public int getMaxLevel() {
				return max;
			}

			public int getMinEnchantability(int l) {
				return 5 + (l - 1) * 8;
			}

			public int getMaxEnchantability(int l) {
				return this.getMinEnchantability(l) + 20;
			}

			public boolean isTreasureEnchantment() {
				return treasure;
			}

			/** Density and Breach don't go together; neither do they with Smite/Bane (sharpness-like). */
			protected boolean canApplyTogether(Enchantment o) {
				if ((this == DENSITY && o == BREACH) || (this == BREACH && o == DENSITY)) return false;
				return super.canApplyTogether(o);
			}
		};
		Enchantment.REGISTRY.register(id, new ResourceLocation(name), e);
		return e;
	}

	/** When an entity with one of the 1.21 effects dies (or is hurt, for Infested). */
	public static void onDeath(EntityLivingBase e) {
		World w = e.world;
		if (w.isRemote) return;
		BlockPos p = new BlockPos(e);
		if (WIND_CHARGED != null && e.isPotionActive(WIND_CHARGED)) EntityWindCharge.burst(w, e.posX, e.posY + 0.5D, e.posZ, null, 3.0F);
		if (WEAVING != null && e.isPotionActive(WEAVING)) {
			for (int i = 0; i < 2 + w.rand.nextInt(2); i++) {
				BlockPos q = p.add(w.rand.nextInt(3) - 1, w.rand.nextInt(2), w.rand.nextInt(3) - 1);
				if (w.isAirBlock(q)) w.setBlockState(q, Blocks.WEB.getDefaultState(), 3);
			}
		}
		if (OOZING != null && e.isPotionActive(OOZING)) {
			for (int i = 0; i < 2; i++) {
				EntitySlime s = new EntitySlime(w);
				s.setLocationAndAngles(e.posX, e.posY, e.posZ, w.rand.nextFloat() * 360, 0);
				s.bpSetSize(2);
				w.spawnEntityInWorld(s);
			}
		}
	}

	public static void onHurt(EntityLivingBase e, DamageSource src) {
		if (e.world.isRemote || INFESTED == null || !e.isPotionActive(INFESTED) || e.world.rand.nextFloat() >= 0.1F) return;
		for (int i = 0; i < 1 + e.world.rand.nextInt(2); i++) {
			EntitySilverfish s = new EntitySilverfish(e.world);
			s.setLocationAndAngles(e.posX, e.posY + 0.5D, e.posZ, e.world.rand.nextFloat() * 360, 0);
			e.world.spawnEntityInWorld(s);
		}
	}

	static boolean isMaceItem(Item i) {
		return i == Backport121.MACE || i == Items.BOOK || i == Items.ENCHANTED_BOOK;
	}
}
