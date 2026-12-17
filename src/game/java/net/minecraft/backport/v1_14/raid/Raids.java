package net.minecraft.backport.v1_14.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.backport.v1_14.mob.EntityPillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.Village;
import net.minecraft.world.DimensionType;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/**
 * 1.14 raids: killing a patrol or raid captain gives Bad Omen (I-V, 100 minutes);
 * walking into a village with Bad Omen uses it up and starts a raid there.
 */
public final class Raids {

	private static final Map<WorldServer, List<Raid>> RAIDS = new java.util.IdentityHashMap<WorldServer, List<Raid>>();

	private Raids() {
	}

	public static void onRaiderDeath(EntityPillager captain, DamageSource cause) {
		if (captain.world.isRemote || !captain.isCaptain() || RaidEffects.BAD_OMEN == null) return;
		if (!(cause.getEntity() instanceof EntityPlayer)) return;
		// 1.21: a captain drops an ominous bottle (drink it for Bad Omen) instead of giving Bad Omen straight away
		if (net.minecraft.backport.v1_21.Backport121.OMINOUS_BOTTLE != null) {
			captain.entityDropItem(net.minecraft.backport.v1_21.Items121.OminousBottle.of(captain.getRNG().nextInt(5)), 0.0F);
			return;
		}
		EntityPlayer p = (EntityPlayer) cause.getEntity();
		PotionEffect old = p.getActivePotionEffect(RaidEffects.BAD_OMEN);
		int level = old == null ? 0 : Math.min(4, old.getAmplifier() + 1);
		p.removePotionEffect(RaidEffects.BAD_OMEN);
		p.addPotionEffect(new PotionEffect(RaidEffects.BAD_OMEN, 120000, level, false, true));
	}

	public static void tick(WorldServer world) {
		List<Raid> list = RAIDS.get(world);
		if (list == null) {
			list = new ArrayList<Raid>();
			RAIDS.put(world, list);
		}
		for (int i = list.size() - 1; i >= 0; i--) {
			Raid r = list.get(i);
			r.tick();
			if (r.isOver()) list.remove(i);
		}
		if (world.getTotalWorldTime() % 20L != 0L || RaidEffects.BAD_OMEN == null) return;
		if (world.provider.getDimensionType() != DimensionType.OVERWORLD || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
		for (EntityPlayerMP p : world.getPlayers(EntityPlayerMP.class, x -> !x.isSpectator())) {
			PotionEffect omen = p.getActivePotionEffect(RaidEffects.BAD_OMEN);
			if (omen == null) continue;
			BlockPos pos = new BlockPos(p);
			Village v = world.getVillageCollection().getNearestVillage(pos, 0);
			if (v == null) continue;
			boolean busy = false;
			for (Raid r : list) if (r.village == v || r.covers(pos)) busy = true;
			if (busy) continue;
			p.removePotionEffect(RaidEffects.BAD_OMEN);
			list.add(new Raid(world, v, omen.getAmplifier() + 1));
		}
	}

	/** For tests and commands: the raids going on in a world. */
	public static int active(WorldServer world) {
		List<Raid> l = RAIDS.get(world);
		return l == null ? 0 : l.size();
	}
}
