package net.minecraft.backport.v1_14.raid;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.backport.v1_14.mob.EntityPillager;
import net.minecraft.backport.v1_14.mob.EntityRavager;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.village.Village;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/**
 * One 1.14 raid on a village: waves of illagers (3/5/7 for easy/normal/hard, plus
 * a bonus wave for Bad Omen II+), a 15 second pause before each wave, a boss bar
 * for everyone nearby, and Hero of the Village for the defenders on a win.
 */
public class Raid {

	// raiders per wave (index = wave number, 1.14.4 table)
	static final int[] PILLAGERS = { 0, 4, 3, 3, 4, 4, 4, 2 };
	static final int[] VINDICATORS = { 0, 0, 2, 0, 1, 4, 2, 5 };
	static final int[] RAVAGERS = { 0, 0, 0, 1, 0, 1, 0, 2 };
	static final int[] WITCHES = { 0, 0, 0, 0, 3, 0, 0, 1 };
	static final int[] EVOKERS = { 0, 0, 0, 0, 0, 1, 1, 2 };

	enum Status {
		ONGOING, VICTORY, LOSS, STOPPED
	}

	final WorldServer world;
	final BlockPos centre;
	final Village village;
	final int omen;
	final int waves;
	int wavesSpawned;
	int cooldown = 300;
	int ticks, endTicks, waveTicks;
	int villagersAtStart;
	Status status = Status.ONGOING;
	final List<EntityLiving> raiders = new ArrayList<EntityLiving>();
	final List<EntityPlayerMP> heroes = new ArrayList<EntityPlayerMP>();
	final BossInfoServer bar = new BossInfoServer(new TextComponentString("Raid"), BossInfo.Color.RED, BossInfo.Overlay.NOTCHED_10);

	Raid(WorldServer world, Village village, int omen) {
		this.world = world;
		this.village = village;
		this.centre = village.getCenter();
		this.omen = omen;
		EnumDifficulty d = world.getDifficulty();
		int base = d == EnumDifficulty.EASY ? 3 : d == EnumDifficulty.NORMAL ? 5 : 7;
		this.waves = base + (omen > 1 ? 1 : 0);
		this.villagersAtStart = this.villagers();
		this.bar.setPercent(0.0F);
	}

	boolean isOver() {
		return this.status == Status.STOPPED;
	}

	int villagers() {
		int r = Math.max(32, this.village.getVillageRadius() + 16);
		return this.world.getEntitiesWithinAABB(EntityVillager.class, new AxisAlignedBB(this.centre).expandXyz(r)).size();
	}

	boolean covers(BlockPos p) {
		return p.distanceSq(this.centre) < 96 * 96;
	}

	void tick() {
		if (this.status == Status.STOPPED) return;
		this.updateBarPlayers();
		if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
			this.stop();
			return;
		}
		if (this.status != Status.ONGOING) { // show the result for a while, then go
			if (++this.endTicks > 600) this.stop();
			return;
		}
		if (++this.ticks > 48000) {
			this.stop();
			return;
		}
		if (this.villagersAtStart > 0 && this.ticks % 20 == 0 && this.villagers() == 0) {
			this.finish(Status.LOSS);
			return;
		}
		for (int i = this.raiders.size() - 1; i >= 0; i--) {
			EntityLiving e = this.raiders.get(i);
			boolean gone = e.isDead || e.getHealth() <= 0.0F || e.world != this.world;
			if (!gone && this.ticks % 20 == 0 && !this.world.loadedEntityList.contains(e)) gone = true; // unloaded with its chunk
			if (gone) this.raiders.remove(i);
		}
		if (this.raiders.isEmpty()) {
			if (this.wavesSpawned >= this.waves) {
				this.finish(Status.VICTORY);
				return;
			}
			// pause between waves; the bar fills back up while the next wave gets ready
			this.bar.setName(new TextComponentString("Raid"));
			this.bar.setPercent(1.0F - this.cooldown / 300.0F);
			if (--this.cooldown <= 0) {
				this.spawnWave();
				this.cooldown = 300;
			}
			return;
		}
		this.waveTicks++;
		float health = 0.0F;
		for (EntityLiving e : this.raiders) health += e.getHealth();
		this.bar.setPercent(Math.min(1.0F, health / Math.max(1.0F, this.raiderMaxTotal)));
		this.bar.setName(new TextComponentString(this.raiders.size() <= 2 && this.waveTicks > 600 ? "Raid - Raiders Remaining: " + this.raiders.size() : "Raid"));
		if (this.ticks % 40 == 0) {
			for (EntityLiving e : this.raiders) {
				// stragglers: head for the village; the last few glow so you can find them
				if (e.getAttackTarget() == null && e.getDistanceSq(this.centre) > 16 * 16 && !e.isRiding()) {
					e.getNavigator().tryMoveToXYZ(this.centre.getX() + 0.5D, this.centre.getY(), this.centre.getZ() + 0.5D, 1.0D);
				}
				if (e.getAttackTarget() == null) {
					List<EntityVillager> v = this.world.getEntitiesWithinAABB(EntityVillager.class, e.getEntityBoundingBox().expandXyz(16.0D));
					if (!v.isEmpty() && !(e instanceof EntityWitch)) e.setAttackTarget(v.get(this.world.rand.nextInt(v.size())));
				}
				if (this.raiders.size() <= 2 && this.waveTicks > 600) e.setGlowing(true);
			}
		}
	}

	private float raiderMaxTotal = 1.0F;

	private void updateBarPlayers() {
		for (EntityPlayerMP p : new ArrayList<EntityPlayerMP>(this.bar.getPlayers())) {
			if (p.world != this.world || !this.covers(new BlockPos(p)) || p.isDead) this.bar.removePlayer(p);
		}
		for (EntityPlayerMP p : this.world.getPlayers(EntityPlayerMP.class, x -> true)) {
			if (this.covers(new BlockPos(p)) && !this.bar.getPlayers().contains(p)) this.bar.addPlayer(p);
			if (this.covers(new BlockPos(p)) && !this.heroes.contains(p)) this.heroes.add(p);
		}
	}

	private void finish(Status s) {
		this.status = s;
		this.endTicks = 0;
		this.bar.setPercent(s == Status.VICTORY ? 0.0F : 1.0F);
		this.bar.setName(new TextComponentString(s == Status.VICTORY ? "Raid - Victory" : "Raid - Defeat"));
		if (s == Status.VICTORY) {
			for (EntityPlayerMP p : this.heroes) {
				if (p.isDead || p.isSpectator()) continue;
				p.addPotionEffect(new PotionEffect(RaidEffects.HERO_OF_THE_VILLAGE, 48000, Math.max(0, this.omen - 1), false, true));
			}
		}
	}

	void stop() {
		this.status = Status.STOPPED;
		this.bar.setVisible(false);
		for (EntityPlayerMP p : new ArrayList<EntityPlayerMP>(this.bar.getPlayers())) this.bar.removePlayer(p);
	}

	/** Where a wave comes in: on the ground about 32 blocks out, closer if that fails. */
	private BlockPos spawnPos() {
		for (int dist = 32; dist >= 8; dist -= 8) {
			for (int i = 0; i < 10; i++) {
				double a = this.world.rand.nextDouble() * Math.PI * 2.0D;
				BlockPos p = this.world.getTopSolidOrLiquidBlock(this.centre.add((int) (Math.cos(a) * dist), 0, (int) (Math.sin(a) * dist)));
				if (!this.world.isBlockLoaded(p) || !this.world.isAirBlock(p) || !this.world.isAirBlock(p.up())) continue;
				if (this.world.getBlockState(p.down()).getMaterial().isLiquid()) continue;
				return p;
			}
		}
		return null;
	}

	private void spawnWave() {
		BlockPos at = this.spawnPos();
		if (at == null) return;
		int w = Math.min(7, this.wavesSpawned + 1);
		boolean bonusDifficulty = this.world.getDifficulty() != EnumDifficulty.EASY;
		this.wavesSpawned++;
		this.waveTicks = 0;
		int pillagers = PILLAGERS[w] + (bonusDifficulty && w > 2 ? this.world.rand.nextInt(2) : 0);
		int vindicators = VINDICATORS[w] + (bonusDifficulty && w > 2 ? this.world.rand.nextInt(2) : 0);
		boolean leader = true;
		for (int i = 0; i < pillagers; i++) {
			EntityPillager p = new EntityPillager(this.world);
			this.add(p, at);
			if (leader) {
				p.makeCaptain();
				leader = false;
			}
		}
		for (int i = 0; i < vindicators; i++) this.add(new EntityVindicator(this.world), at);
		for (int i = 0; i < WITCHES[w]; i++) this.add(new EntityWitch(this.world), at);
		for (int i = 0; i < EVOKERS[w]; i++) this.add(new EntityEvoker(this.world), at);
		for (int i = 0; i < RAVAGERS[w]; i++) {
			EntityRavager r = new EntityRavager(this.world);
			this.add(r, at);
			// later ravagers bring a rider: a pillager on wave 5, an evoker on wave 7
			EntityLiving rider = w >= 7 ? new EntityEvoker(this.world) : w >= 5 ? new EntityPillager(this.world) : null;
			if (rider != null) {
				this.add(rider, at);
				rider.startRiding(r);
			}
		}
		this.raiderMaxTotal = 0.0F;
		for (EntityLiving e : this.raiders) this.raiderMaxTotal += e.getMaxHealth();
		for (EntityPlayerMP p : this.bar.getPlayers()) {
			// the raid horn (1.12 has no horn sound, so: a far-off dragon growl)
			this.world.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_ENDERDRAGON_GROWL, SoundCategory.HOSTILE, 0.6F, 0.5F);
		}
	}

	private void add(EntityLiving e, BlockPos at) {
		BlockPos p = at.add(this.world.rand.nextInt(5) - 2, 0, this.world.rand.nextInt(5) - 2);
		p = this.world.getTopSolidOrLiquidBlock(p);
		e.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, this.world.rand.nextFloat() * 360.0F, 0.0F);
		e.onInitialSpawn(this.world.getDifficultyForLocation(p), null);
		e.enablePersistence();
		this.world.spawnEntityInWorld(e);
		this.raiders.add(e);
	}
}
