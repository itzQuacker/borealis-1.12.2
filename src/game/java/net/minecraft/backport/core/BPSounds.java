package net.minecraft.backport.core;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

/**
 * Sound events newer versions added. They're registered after all the 1.12 sounds, and
 * sounds.json (tools/backport_assets_modern.py) points each one at a fitting 1.12 sound
 * until a resource pack brings the real ones.
 */
public final class BPSounds {

	private BPSounds() {
	}

	static final String[] NAMES = {
			// 1.19
			"item.goat_horn.sound.0", "item.goat_horn.sound.1", "item.goat_horn.sound.2", "item.goat_horn.sound.3", "item.goat_horn.sound.4",
			"item.goat_horn.sound.5", "item.goat_horn.sound.6", "item.goat_horn.sound.7", "music_disc.5",
			"entity.warden.ambient", "entity.warden.angry", "entity.warden.heartbeat", "entity.warden.sonic_boom", "entity.warden.sonic_charge",
			"entity.warden.emerge", "entity.warden.dig", "entity.warden.roar", "entity.warden.sniff", "entity.warden.step", "entity.warden.hurt",
			"entity.warden.death", "entity.warden.attack_impact", "entity.warden.tendril_clicks",
			"block.sculk_shrieker.shriek", "block.sculk_catalyst.bloom", "block.sculk.spread",
			"entity.allay.ambient_with_item", "entity.allay.ambient_without_item", "entity.allay.item_given", "entity.allay.item_taken",
			"entity.allay.item_thrown", "entity.allay.hurt", "entity.allay.death",
			"entity.frog.ambient", "entity.frog.eat", "entity.frog.tongue", "entity.frog.lay_spawn", "entity.frog.hurt", "entity.frog.death",
			"entity.frog.step", "entity.frog.long_jump", "entity.tadpole.grow_up", "entity.tadpole.flop", "entity.tadpole.hurt",
			"entity.tadpole.death",
			// 1.20
			"music_disc.relic", "entity.camel.ambient", "entity.camel.hurt", "entity.camel.death", "entity.camel.dash", "entity.sniffer.idle",
			"entity.sniffer.hurt", "entity.sniffer.death", "entity.sniffer.step", "entity.sniffer.sniffing", "entity.sniffer.drop_seed",
			"block.sniffer_egg.plop", "block.sniffer_egg.crack", "item.brush.brushing",
			// 1.20.5
			"entity.armadillo.ambient", "entity.armadillo.hurt", "entity.armadillo.hurt_reduced", "entity.armadillo.death", "entity.armadillo.roll",
			"entity.armadillo.unroll_finish", "entity.armadillo.scute_drop", "entity.armadillo.brush",
			// 1.21
			"entity.wind_charge.wind_burst", "entity.wind_charge.throw", "item.mace.smash_ground", "item.mace.smash_ground_heavy", "item.ominous_bottle.dispose",
			"entity.breeze.idle_ground", "entity.breeze.hurt", "entity.breeze.death", "entity.breeze.jump", "entity.breeze.shoot", "entity.breeze.deflect",
			"entity.bogged.ambient", "entity.bogged.hurt", "entity.bogged.death", "music_disc.creator", "music_disc.creator_music_box", "music_disc.precipice",
			// 1.21.4
			"block.creaking_heart.idle", "block.creaking_heart.spawn", "block.creaking_heart.hurt", "entity.creaking.ambient", "entity.creaking.freeze",
			"entity.creaking.unfreeze", "entity.creaking.sway", "entity.creaking.death", "block.eyeblossom.open", "block.eyeblossom.close",
			// 1.21.5
			"block.dry_grass.ambient", "item.bundle.insert", "item.bundle.remove_one", "item.bundle.drop_contents",
			// 1.21.9
			"entity.copper_golem.step", "entity.copper_golem.hurt", "entity.copper_golem.death", "entity.copper_golem.spawn", "entity.copper_golem.item_get",
			"entity.copper_golem.item_drop", "entity.copper_golem.item_no_drop",
			// 1.21.6
			"entity.happy_ghast.ambient", "entity.happy_ghast.riding", "entity.happy_ghast.hurt", "entity.happy_ghast.death", "entity.happy_ghast.equip",
			"entity.happy_ghast.unequip", "entity.ghastling.spawn", "block.dried_ghast.transition", "music_disc.tears", "music_disc.lava_chicken",
			// 1.21.11
			"item.spear.hit", "entity.nautilus.ambient", "entity.nautilus.hurt", "entity.nautilus.death", "entity.zombie_nautilus.ambient", "entity.zombie_nautilus.hurt",
			"entity.zombie_nautilus.death", "entity.parched.ambient", "entity.parched.hurt", "entity.parched.death", "entity.camel_husk.ambient", "entity.camel_husk.hurt",
			"entity.camel_husk.death" };

	public static void registerAll() {
		for (String n : NAMES) SoundEvent.bpRegister(n);
	}

	/** A sound registered here (or a vanilla one) by its modern name. */
	public static SoundEvent get(String name) {
		SoundEvent e = SoundEvent.REGISTRY.getObject(new ResourceLocation(name));
		return e != null ? e : net.minecraft.init.SoundEvents.UI_BUTTON_CLICK;
	}
}
