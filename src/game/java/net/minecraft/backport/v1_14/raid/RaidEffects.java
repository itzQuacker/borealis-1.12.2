package net.minecraft.backport.v1_14.raid;

import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;

/** 1.14 effects: Bad Omen (id 31) and Hero of the Village (id 32), with their own icons. */
public final class RaidEffects {

	public static Potion BAD_OMEN, HERO_OF_THE_VILLAGE;

	private RaidEffects() {
	}

	static class Effect extends Potion {
		Effect(boolean bad, int colour, String name, String icon) {
			super(bad, colour);
			this.setPotionName("effect." + name);
			this.bpIcon = new ResourceLocation("textures/mob_effect/" + icon + ".png");
		}

		public boolean isReady(int duration, int amplifier) {
			return false;
		}
	}

	public static void register() {
		BAD_OMEN = new Effect(false, 745784, "badOmen", "bad_omen");
		HERO_OF_THE_VILLAGE = new Effect(false, 4521796, "heroOfTheVillage", "hero_of_the_village").setBeneficial();
		Potion.REGISTRY.register(31, new ResourceLocation("bad_omen"), BAD_OMEN);
		Potion.REGISTRY.register(32, new ResourceLocation("hero_of_the_village"), HERO_OF_THE_VILLAGE);
	}
}
