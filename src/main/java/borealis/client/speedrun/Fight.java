package borealis.client.speedrun;

import net.minecraft.network.play.client.CPacketHeldItemChange;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/** Sword fighting and eating for the speedrun bot. */
final class Fight {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private final Bot bot;
	private int eatTicks = -1, foodBefore;

	Fight(Bot bot) {
		this.bot = bot;
	}

	void holdWeapon() {
		Item[] best = { Items.DIAMOND_SWORD, Items.IRON_SWORD, Items.STONE_SWORD, Items.WOODEN_SWORD, Items.DIAMOND_AXE, Items.IRON_AXE,
				Items.STONE_AXE };
		for (Item i : best) {
			if (bot.inv.has(i)) {
				bot.inv.hold(i);
				return;
			}
		}
	}

	/**
	 * Goes for the entity and hits it at full swing. hitBox: the part to aim at (the dragon's head)
	 * or null for the entity itself. @return false once it's gone.
	 */
	boolean attack(final Entity e, Entity hitPart) {
		if (e == null || e.isDead || (e instanceof EntityLivingBase && ((EntityLivingBase) e).getHealth() <= 0)) {
			bot.keys.release();
			return false;
		}
		Entity aim = hitPart != null ? hitPart : e;
		AxisAlignedBB box = aim.getEntityBoundingBox();
		double ax = (box.minX + box.maxX) / 2, ay = box.minY + (box.maxY - box.minY) * 0.6, az = (box.minZ + box.maxZ) / 2;
		double dist = Math.sqrt(distToBox(box));
		// not getting any closer for 2 seconds while just out of reach (in a hole you dug, it on the
		// edge above): walking at it and jumping won't do, so let Nav find the way right up to it
		if (e != chaseE) {
			chaseE = e;
			chaseTicks = 0;
			chaseBest = Double.MAX_VALUE;
			chaseBestAt = 0;
			chaseNavUntil = 0;
		}
		chaseTicks++;
		if (dist < chaseBest - 0.3) {
			chaseBest = dist;
			chaseBestAt = chaseTicks;
		} else if (dist > 3.0 && chaseTicks - chaseBestAt > 40 && chaseTicks >= chaseNavUntil) {
			chaseNavUntil = chaseTicks + 100;
			chaseBestAt = chaseTicks;
			chaseBest = dist;
		}
		final boolean close = chaseTicks < chaseNavUntil;
		// out of reach with no ground to step on toward it (a hole, a ledge): let Nav find the way
		if ((close || dist > 4.5 || dist > 3.0 && !groundAhead() && e.onGround) && !(e instanceof EntityDragon)) {
			// walk over first (to the ground under a flying one: a blaze comes down to you)
			BlockPos to = new BlockPos(e.posX, e.posY, e.posZ);
			if (!e.onGround) {
				BlockPos g = null;
				for (int k = 0; k < 12 && g == null; k++) {
					BlockPos c = to.down(k);
					if (Nav.solid(c.down()) && Nav.passable(c) && Nav.passable(c.up())) g = c;
				}
				if (g == null) { // nothing under it but air or lava: wait for it here
					bot.keys.release();
					Nav.face(ax, ay, az);
					holdWeapon();
					return true;
				}
				to = g;
			}
			final BlockPos at = to;
			bot.nav.go((close ? "mobclose" : "mob") + e.getEntityId() + "/" + (at.getX() >> 2) + "," + (at.getZ() >> 2), new Nav.Goal() {
				public boolean reached(BlockPos feet) {
					return feet.distanceSq(at) <= (close ? 2.0 : 6.0);
				}
			}, at);
			return true;
		}
		Nav.face(ax, ay, az);
		holdWeapon();
		if (!(e instanceof EntityDragon)) {
			bot.keys.forward(dist > 2.6 && groundAhead()); // never off an edge (a blaze floats over the drop)
			bot.keys.jump(mc.player.isCollidedHorizontally && mc.player.onGround);
		} else {
			bot.keys.release();
		}
		// the server takes a hit on a dragon part from up to 6 blocks (feet to the part) when it's in sight
		boolean inReach = e instanceof EntityDragon ? mc.player.getDistanceSqToEntity(aim) < 5.4 * 5.4 && mc.player.canEntityBeSeen(aim) : dist <= 3.0;
		if (inReach && mc.player.getCooledAttackStrength(0.5F) >= 0.95F) {
			mc.playerController.attackEntity(mc.player, aim);
			mc.player.swingArm(EnumHand.MAIN_HAND);
		}
		return true;
	}

	private int usedAt;
	private Entity chaseE;
	private int chaseTicks, chaseBestAt, chaseNavUntil;
	private double chaseBest;

	/**
	 * Walks up to e and uses the item on it (shears on a sheep, gold on a piglin's hand isn't
	 * this: that's thrown). @return false once it can't (no item, e gone).
	 */
	boolean useOn(final Entity e, net.minecraft.item.Item it) {
		if (e == null || e.isDead || !bot.inv.has(it)) {
			bot.keys.release();
			return false;
		}
		AxisAlignedBB box = e.getEntityBoundingBox();
		double dist = Math.sqrt(distToBox(box));
		if (dist > 2.8) {
			final BlockPos at = new BlockPos(e.posX, e.posY, e.posZ);
			bot.nav.go("use" + e.getEntityId() + "/" + (at.getX() >> 1) + "," + (at.getZ() >> 1), new Nav.Goal() {
				public boolean reached(BlockPos feet) {
					return feet.distanceSq(at) <= 3.0;
				}
			}, at);
			return true;
		}
		bot.nav.reset();
		bot.keys.release();
		Nav.face((box.minX + box.maxX) / 2, box.minY + (box.maxY - box.minY) * 0.6, (box.minZ + box.maxZ) / 2);
		bot.inv.hold(it);
		if (++usedAt % 6 == 0) {
			mc.playerController.interactWithEntity(mc.player, e, EnumHand.MAIN_HAND);
			mc.player.swingArm(EnumHand.MAIN_HAND);
		}
		return true;
	}

	/** Ground a step ahead (at most one block down) and no lava there. */
	static boolean groundAhead() {
		double yaw = Math.toRadians(mc.player.rotationYaw);
		BlockPos p = new BlockPos(mc.player.posX - Math.sin(yaw) * 0.9, mc.player.posY + 0.5, mc.player.posZ + Math.cos(yaw) * 0.9);
		if (Nav.lava(p) || Nav.lava(p.down())) return false;
		return Nav.solid(p.down()) || Nav.solid(p.down(2)) || Nav.solid(p);
	}

	static double distToBox(AxisAlignedBB b) {
		double ex = mc.player.posX, ey = mc.player.posY + mc.player.getEyeHeight(), ez = mc.player.posZ;
		double dx = Math.max(Math.max(b.minX - ex, 0), ex - b.maxX);
		double dy = Math.max(Math.max(b.minY - ey, 0), ey - b.maxY);
		double dz = Math.max(Math.max(b.minZ - ez, 0), ez - b.maxZ);
		return dx * dx + dy * dy + dz * dz;
	}

	/** A hostile mob close enough to be a problem right now (not endermen that leave you alone). */
	private Entity current;

	private final java.util.Set<Integer> ignore = new java.util.HashSet<Integer>();
	private int currentTicks;

	/** Skeletons and the like hurt you from afar: deal with them from further out. */
	static boolean ranged(Entity e) {
		return e instanceof net.minecraft.entity.monster.AbstractSkeleton || e instanceof net.minecraft.entity.monster.EntityWitch
				|| e instanceof net.minecraft.entity.monster.EntityBlaze;
	}

	static boolean wearsGold() {
		for (net.minecraft.item.ItemStack s : mc.player.getArmorInventoryList()) {
			if (s.getItem() instanceof net.minecraft.item.ItemArmor
					&& ((net.minecraft.item.ItemArmor) s.getItem()).getArmorMaterial() == net.minecraft.item.ItemArmor.ArmorMaterial.GOLD) return true;
		}
		return false;
	}

	private int hurtAt = -1000;
	private float prevFall;

	Entity threat() {
		// hit by something (not a fall, not fire) in the last ticks: something is after you
		if (mc.player.hurtTime > 0 && mc.player.hurtTime >= mc.player.maxHurtTime - 2 && prevFall <= 3 && !mc.player.isBurning() && !mc.player.isInLava())
			hurtAt = mc.player.ticksExisted;
		if (!mc.player.onGround) prevFall = mc.player.fallDistance;
		else if (mc.player.hurtTime == 0) prevFall = 0;
		// stay on the one you're fighting until it's dead or gone (switching back and forth wastes hits)
		if (current != null && !current.isDead && ((EntityLivingBase) current).getHealth() > 0
				&& mc.player.getDistanceSqToEntity(current) < (ranged(current) ? 256 : 36) && mc.player.canEntityBeSeen(current)) {
			if (++currentTicks < 500) return current;
			ignore.add(Integer.valueOf(current.getEntityId())); // can't get at it: stop trying
		}
		current = null;
		currentTicks = 0;
		Entity best = null;
		double bd = Double.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof IMob) || !(e instanceof EntityLivingBase) || e.isDead || e instanceof EntityDragon) continue;
			if (e instanceof net.minecraft.backport.v1_19.mob.EntityWarden) continue; // never fight one: run
			if (e instanceof EntityEnderman && !((EntityEnderman) e).isScreaming()) continue;
			// piglins leave you alone while you wear gold: they're for trading then, not fighting
			if (e instanceof net.minecraft.backport.v1_16.mob.EntityPiglin && wearsGold()) continue;
			// zombie pigmen only fight back, and all of them at once: never start it. One that just hurt
			// you (you were hit in the last 3 seconds with it close) is after you, though
			if (e instanceof net.minecraft.entity.monster.EntityPigZombie && !(mc.player.ticksExisted - hurtAt < 60 && mc.player.getDistanceSqToEntity(e) < 16)) continue;
			if (((EntityLivingBase) e).getHealth() <= 0 || ignore.contains(Integer.valueOf(e.getEntityId()))) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			double range = ranged(e) ? 13 : 4.5;
			if (d > range * range) continue;
			if (!mc.player.canEntityBeSeen(e)) continue; // behind a wall: no danger yet
			if (e instanceof EntityCreeper) d *= 0.5; // creepers first, before they blow
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		current = best;
		return best;
	}

	/** Too hurt to fight it, or a creeper about to go off. */
	boolean shouldRun(Entity t) {
		if (t instanceof EntityCreeper && ((EntityCreeper) t).getCreeperState() > 0 && mc.player.getDistanceSqToEntity(t) < 4.5 * 4.5) return true;
		float hp = mc.player.getHealth();
		if (t instanceof net.minecraft.entity.monster.EntityBlaze) {
			// fireballs and burning add up fast: back off early, and only come back well healed
			if (hp <= 12) blazeRetreat = true;
			else if (hp >= 17) blazeRetreat = false;
			return blazeRetreat;
		}
		return hp <= 7;
	}

	private boolean blazeRetreat;

	/** Eats when hungry (or hurt and not full). @return true while eating. */
	boolean eat() {
		int food = mc.player.getFoodStats().getFoodLevel();
		if (settleTicks > 0) {
			// the client counts the food as eaten before the (lagging) server does, and switching
			// items now would make the server throw the meal away: keep the food in hand a moment
			settleTicks--;
			bot.keys.use(false);
			return true;
		}
		if (eatTicks >= 0) {
			eatTicks++;
			if (food > foodBefore) {
				bot.keys.use(false);
				failedEats = 0;
				eatTicks = -1;
				settleTicks = 30;
				return true;
			}
			if (eatTicks > 60 || (eatTicks > 8 && !mc.player.isHandActive()) || bot.inv.count(Inv.FOOD) == 0) {
				bot.keys.use(false);
				eatTicks = -1;
				// the server wouldn't let you eat: either it has something else in that hotbar slot
				// (a placement it undid), or it has you full whatever the client shows
				if (bot.inv.count(Inv.FOOD) > 0) {
					failedEats++;
					if (failedEats <= 2) {
						bot.inv.resync(mc.player.getHeldItemMainhand().getItem());
						mc.player.connection.sendPacket(new CPacketHeldItemChange(mc.player.inventory.currentItem));
					} else {
						failedEats = 0;
						mc.player.getFoodStats().setFoodLevel(20);
					}
				}
				return false;
			}
			bot.keys.use(true);
			return true;
		}
		if (!wantsFood()) return false;
		bot.keys.release();
		bot.dig.stop();
		bot.inv.hold(Inv.FOOD);
		mc.player.rotationPitch = -90; // look up, away from anything you could open
		foodBefore = food;
		eatTicks = 0;
		bot.keys.use(true);
		return true;
	}

	/** Hungry (or hurt and not full) and carrying food: eat() would start a meal now. */
	boolean wantsFood() {
		int food = mc.player.getFoodStats().getFoodLevel();
		float hp = mc.player.getHealth();
		// hurt and under 18 food heals only by eating (the body heals itself from 18 up)
		boolean hungry = food <= 13 || (hp < 18 && food < 18) || (hp < 12 && food < 20);
		return hungry && bot.inv.count(Inv.FOOD) > 0;
	}

	boolean eating() {
		return eatTicks >= 0 || settleTicks > 0;
	}

	private int settleTicks, failedEats;

	void reset() {
		if (eatTicks >= 0) bot.keys.use(false);
		eatTicks = -1;
		settleTicks = 0;
		current = null;
		ignore.clear();
	}

	/** Stops eating (a fight comes first). */
	void stopEating() {
		if (eatTicks >= 0) bot.keys.use(false);
		eatTicks = -1;
		settleTicks = 0;
	}
}
