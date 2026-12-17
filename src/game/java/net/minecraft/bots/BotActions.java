package net.minecraft.bots;

import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;

/**
 * What a bot is doing (HeRoBot's "action pack"): actions that run once, every tick
 * or every N ticks (attack, use, jump, swing, drop, dropStack, swapHands), held
 * movement, sneak/sprint, smooth looking, and a built-in PvP fight mode for practice.
 */
public class BotActions {

	public enum Type {
		ATTACK, USE, JUMP, SWING, DROP, DROP_STACK, SWAP_HANDS
	}

	/** Per action: 0 off, -1 every tick, n = every n ticks; once = run next tick then stop. */
	final int[] interval = new int[Type.values().length];
	final int[] next = new int[Type.values().length];
	final boolean[] once = new boolean[Type.values().length];

	public float forward, strafe;
	public boolean sneak, sprint, autojump;
	float targetYaw = Float.NaN, targetPitch, turnPerTick;
	int turnTicks;
	Entity lookUpon;
	String lookPart = "eyes";
	// mining progress for held attack on a block
	BlockPos digPos;
	float digProgress;
	// fight mode
	public String fightTarget; // null = off, "" = nearest player
	public int fightLevel = 2; // 1 easy, 2 normal, 3 hard
	int strafeDir = 1, strafeTimer, eatTicks, shieldTicks, wtap;
	final EaglercraftRandom rand = new EaglercraftRandom();

	public void set(Type t, int every, boolean runOnce) {
		interval[t.ordinal()] = every;
		once[t.ordinal()] = runOnce;
		next[t.ordinal()] = 0;
	}

	public void stopAll(EntityPlayer p) {
		for (int i = 0; i < interval.length; i++) {
			interval[i] = 0;
			once[i] = false;
		}
		forward = strafe = 0;
		sneak = sprint = autojump = false;
		targetYaw = Float.NaN;
		lookUpon = null;
		fightTarget = null;
		if (p != null) {
			p.setSneaking(false);
			p.setSprinting(false);
			p.setJumping(false);
			if (p.isHandActive()) p.stopActiveHand();
		}
	}

	/** Keeps fight mode across a respawn, like a player who keeps fighting. */
	BotActions afterDeath() {
		BotActions a = new BotActions();
		a.fightTarget = this.fightTarget;
		a.fightLevel = this.fightLevel;
		return a;
	}

	public void lookAt(float yaw, float pitch, int ticks) {
		lookUpon = null;
		targetYaw = yaw;
		targetPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
		turnTicks = Math.max(0, ticks);
	}

	public void lookUpon(Entity e, String part) {
		lookUpon = e;
		lookPart = part;
	}

	void tick(EntityPlayerMPFake p) {
		if (fightTarget != null) fight(p);
		// looking
		if (lookUpon != null) {
			if (lookUpon.isDead) lookUpon = null;
			else face(p, aimPoint(p, lookUpon, lookPart), 180.0F);
		} else if (!Float.isNaN(targetYaw)) {
			if (turnTicks <= 0) {
				p.rotationYaw = targetYaw;
				p.rotationPitch = targetPitch;
				targetYaw = Float.NaN;
			} else {
				p.rotationYaw += MathHelper.wrapDegrees(targetYaw - p.rotationYaw) / turnTicks;
				p.rotationPitch += (targetPitch - p.rotationPitch) / turnTicks;
				turnTicks--;
			}
		}
		p.rotationYawHead = p.rotationYaw;
		// movement
		float speed = sneak ? 0.3F : 1.0F;
		if (p.isHandActive() && !fightUsingShield()) speed *= 0.2F;
		p.field_191988_bg = forward * speed;
		p.moveStrafing = strafe * speed;
		p.setSneaking(sneak);
		p.setSprinting(sprint && forward > 0 && !sneak && p.getFoodStats().getFoodLevel() > 6);
		boolean jumpNow = false;
		if (autojump && p.onGround && (forward != 0 || strafe != 0)) {
			Vec3d dir = p.getLookVec();
			BlockPos ahead = new BlockPos(p.posX + dir.xCoord * 0.8, p.posY + 0.5, p.posZ + dir.zCoord * 0.8);
			if (p.world.getBlockState(ahead).getMaterial().blocksMovement() && !p.world.getBlockState(ahead.up()).getMaterial().blocksMovement()) jumpNow = true;
		}
		// actions
		boolean jumpAction = false;
		for (Type t : Type.values()) {
			int i = t.ordinal();
			if (interval[i] == 0 && !once[i]) {
				if (t == Type.ATTACK) digPos = null;
				continue;
			}
			boolean run;
			if (once[i]) {
				run = true;
				once[i] = false;
			} else if (interval[i] < 0) run = true;
			else run = --next[i] <= 0;
			if (run && interval[i] > 0) next[i] = interval[i];
			if (t == Type.JUMP && (run || interval[i] < 0)) jumpAction = true;
			if (run && t != Type.JUMP) perform(p, t, interval[i] < 0);
		}
		p.setJumping(jumpAction || jumpNow);
	}

	boolean fightUsingShield() {
		return shieldTicks > 0;
	}

	void perform(EntityPlayerMPFake p, Type t, boolean continuous) {
		switch (t) {
		case ATTACK:
			attack(p, continuous);
			break;
		case USE:
			use(p);
			break;
		case SWING:
			p.swingArm(EnumHand.MAIN_HAND);
			p.resetCooldown();
			break;
		case DROP:
			p.dropItem(false);
			break;
		case DROP_STACK:
			p.dropItem(true);
			break;
		case SWAP_HANDS:
			ItemStack off = p.getHeldItem(EnumHand.OFF_HAND);
			p.setHeldItem(EnumHand.OFF_HAND, p.getHeldItem(EnumHand.MAIN_HAND));
			p.setHeldItem(EnumHand.MAIN_HAND, off);
			p.resetActiveHand();
			break;
		default:
			break;
		}
	}

	static double reach(EntityPlayer p) {
		return p.capabilities.isCreativeMode ? 5.0D : 4.5D;
	}

	/** What the bot is looking at: an entity within 3 blocks (vanilla attack reach) or a block. */
	public static RayTraceResult trace(EntityPlayer p) {
		double r = reach(p);
		Vec3d eye = p.getPositionEyes(1.0F), look = p.getLook(1.0F), end = eye.addVector(look.xCoord * r, look.yCoord * r, look.zCoord * r);
		RayTraceResult block = p.world.rayTraceBlocks(eye, end, false, false, true);
		double best = block != null ? block.hitVec.distanceTo(eye) : r;
		Entity hit = null;
		Vec3d hitVec = null;
		List<Entity> list = p.world.getEntitiesWithinAABBExcludingEntity(p,
				p.getEntityBoundingBox().addCoord(look.xCoord * r, look.yCoord * r, look.zCoord * r).expand(1.0D, 1.0D, 1.0D));
		for (Entity e : list) {
			if (!e.canBeCollidedWith() || e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()) continue;
			AxisAlignedBB bb = e.getEntityBoundingBox().expandXyz(e.getCollisionBorderSize());
			RayTraceResult in = bb.calculateIntercept(eye, end);
			if (bb.isVecInside(eye)) {
				hit = e;
				hitVec = eye;
				best = 0;
			} else if (in != null) {
				double d = eye.distanceTo(in.hitVec);
				if (d < best) {
					best = d;
					hit = e;
					hitVec = in.hitVec;
				}
			}
		}
		if (hit != null && (best <= 3.0D || p.capabilities.isCreativeMode)) return new RayTraceResult(hit, hitVec);
		return block;
	}

	void attack(EntityPlayerMPFake p, boolean continuous) {
		RayTraceResult hit = trace(p);
		if (hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY) {
			p.attackTargetEntityWithCurrentItem(hit.entityHit);
			p.swingArm(EnumHand.MAIN_HAND);
			digPos = null;
			return;
		}
		if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
			BlockPos pos = hit.getBlockPos();
			EnumFacing side = hit.sideHit;
			if (p.interactionManager.getGameType() == GameType.CREATIVE || !continuous) {
				p.interactionManager.onBlockClicked(pos, side);
				if (p.interactionManager.getGameType() == GameType.CREATIVE) p.world.extinguishFire(p, pos, side);
				p.interactionManager.blockRemoving(pos);
				digPos = null;
			} else {
				if (!pos.equals(digPos)) {
					if (digPos != null) p.interactionManager.cancelDestroyingBlock();
					digPos = pos;
					digProgress = 0;
					p.interactionManager.onBlockClicked(pos, side);
				}
				digProgress += p.world.getBlockState(pos).getPlayerRelativeBlockHardness(p, p.world, pos);
				if (digProgress >= 1.0F) {
					p.interactionManager.blockRemoving(pos);
					digPos = null;
				}
			}
			p.swingArm(EnumHand.MAIN_HAND);
			return;
		}
		p.swingArm(EnumHand.MAIN_HAND);
		p.resetCooldown();
	}

	void use(EntityPlayerMPFake p) {
		if (p.isHandActive()) return; // still eating / blocking / drawing
		for (EnumHand hand : EnumHand.values()) {
			ItemStack s = p.getHeldItem(hand);
			RayTraceResult hit = trace(p);
			if (hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY) {
				if (p.func_190775_a(hit.entityHit, hand) == net.minecraft.util.EnumActionResult.SUCCESS) return;
			} else if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
				Vec3d v = hit.hitVec;
				BlockPos pos = hit.getBlockPos();
				if (p.interactionManager.processRightClickBlock(p, p.world, s, hand, pos, hit.sideHit, (float) (v.xCoord - pos.getX()),
						(float) (v.yCoord - pos.getY()), (float) (v.zCoord - pos.getZ())) == net.minecraft.util.EnumActionResult.SUCCESS) {
					p.swingArm(hand);
					return;
				}
			}
			if (p.interactionManager.processRightClick(p, p.world, s, hand) == net.minecraft.util.EnumActionResult.SUCCESS) return;
		}
	}

	/** Stops using an item (lets go of a bow, lowers a shield). */
	public void stopUse(EntityPlayerMPFake p) {
		interval[Type.USE.ordinal()] = 0;
		once[Type.USE.ordinal()] = false;
		if (p.isHandActive()) p.stopActiveHand();
	}

	static Vec3d aimPoint(EntityPlayer p, Entity e, String part) {
		if ("feet".equals(part)) return new Vec3d(e.posX, e.posY, e.posZ);
		if ("closest".equals(part)) {
			Vec3d eye = p.getPositionEyes(1.0F);
			AxisAlignedBB bb = e.getEntityBoundingBox();
			return new Vec3d(MathHelper.clamp(eye.xCoord, bb.minX, bb.maxX), MathHelper.clamp(eye.yCoord, bb.minY, bb.maxY), MathHelper.clamp(eye.zCoord, bb.minZ, bb.maxZ));
		}
		return new Vec3d(e.posX, e.posY + e.getEyeHeight(), e.posZ);
	}

	/** Turns towards a point, at most maxTurn degrees this tick. */
	static void face(EntityPlayer p, Vec3d to, float maxTurn) {
		Vec3d eye = p.getPositionEyes(1.0F);
		double dx = to.xCoord - eye.xCoord, dy = to.yCoord - eye.yCoord, dz = to.zCoord - eye.zCoord;
		double h = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) (MathHelper.atan2(dz, dx) * (180D / Math.PI)) - 90.0F;
		float pitch = (float) (-(MathHelper.atan2(dy, h) * (180D / Math.PI)));
		p.rotationYaw += MathHelper.clamp(MathHelper.wrapDegrees(yaw - p.rotationYaw), -maxTurn, maxTurn);
		p.rotationPitch += MathHelper.clamp(pitch - p.rotationPitch, -maxTurn, maxTurn);
	}

	// ------------------------------------------------------------------ fight mode (practice opponent)

	EntityLivingBase findTarget(EntityPlayerMPFake p) {
		EntityLivingBase best = null;
		double bd = 48 * 48;
		for (EntityPlayer o : p.world.playerEntities) {
			if (o == p || o.isSpectator() || o.capabilities.isCreativeMode || o.getHealth() <= 0) continue;
			if (!fightTarget.isEmpty() && !fightTarget.equalsIgnoreCase(o.getName())) continue;
			if (fightTarget.isEmpty() && o instanceof EntityPlayerMPFake) continue; // "nearest" means real players
			double d = o.getDistanceSqToEntity(p);
			if (d < bd) {
				bd = d;
				best = o;
			}
		}
		return best;
	}

	int hotbarSlot(EntityPlayer p, net.minecraft.item.Item item) {
		for (int i = 0; i < 9; i++) if (p.inventory.getStackInSlot(i).getItem() == item) return i;
		return -1;
	}

	void fight(EntityPlayerMPFake p) {
		EntityLivingBase t = findTarget(p);
		forward = strafe = 0;
		sprint = false;
		if (t == null) return;
		float aim = fightLevel == 1 ? 12.0F : fightLevel == 2 ? 30.0F : 60.0F;
		double dist = p.getDistanceToEntity(t);
		// eating a golden apple when low
		if (eatTicks > 0) {
			eatTicks--;
			if (!p.isHandActive()) eatTicks = 0;
			face(p, aimPoint(p, t, "eyes"), aim);
			strafe = strafeDir; // back off sideways while eating
			return;
		}
		int gap = hotbarSlot(p, Items.GOLDEN_APPLE);
		if (p.getHealth() < (fightLevel == 3 ? 10 : 7) && gap >= 0 && !p.isHandActive()) {
			p.inventory.currentItem = gap;
			p.interactionManager.processRightClick(p, p.world, p.getHeldItemMainhand(), EnumHand.MAIN_HAND);
			eatTicks = 40;
			return;
		}
		// pick a weapon
		int weapon = -1;
		float bestDmg = 0;
		for (int i = 0; i < 9; i++) {
			ItemStack s = p.inventory.getStackInSlot(i);
			float d = s.getItem() instanceof net.minecraft.item.ItemSword ? 4 + ((net.minecraft.item.ItemSword) s.getItem()).getDamageVsEntity()
					: s.getItem() instanceof net.minecraft.item.ItemAxe ? 3 : 0;
			if (d > bestDmg) {
				bestDmg = d;
				weapon = i;
			}
		}
		if (weapon >= 0) p.inventory.currentItem = weapon;
		face(p, aimPoint(p, t, dist < 2.5 ? "closest" : "eyes"), aim);
		// shield: block when the target is about to swing and we can't hit yet
		boolean hasShield = p.getHeldItemOffhand().getItem() == Items.SHIELD;
		if (shieldTicks > 0) {
			shieldTicks--;
			if (shieldTicks == 0 && p.isHandActive()) p.stopActiveHand();
		} else if (hasShield && fightLevel >= 2 && dist < 4.0 && t.isSwingInProgress && p.getCooledAttackStrength(0.5F) < 0.8F && rand.nextInt(3) == 0) {
			p.setActiveHand(EnumHand.OFF_HAND);
			shieldTicks = 6 + rand.nextInt(6);
		}
		// move: run in, then circle-strafe at sword range
		if (--strafeTimer <= 0) {
			strafeDir = rand.nextBoolean() ? 1 : -1;
			strafeTimer = 15 + rand.nextInt(30);
		}
		if (dist > 2.9) {
			forward = 1;
			sprint = wtap <= 0;
		} else if (dist < 2.2) {
			forward = -0.5F;
		}
		if (dist < 6) strafe = strafeDir * (fightLevel == 1 ? 0.3F : 0.8F);
		if (wtap > 0) wtap--;
		autojump = true;
		// attack: wait for a full charge, jump for crits sometimes
		float charge = p.getCooledAttackStrength(0.5F);
		boolean crit = fightLevel >= 2 && rand.nextInt(fightLevel == 3 ? 2 : 4) == 0;
		if (crit && p.onGround && dist < 3.8 && charge > 0.7F && shieldTicks == 0) p.setJumping(true);
		boolean falling = !p.onGround && p.motionY < 0 && p.fallDistance > 0;
		boolean ready = charge >= (fightLevel == 3 ? 0.95F : 0.9F) && (!crit || falling || p.onGround && dist > 3.4);
		if (ready && dist <= 3.2 && shieldTicks == 0) {
			if (fightLevel == 1 && rand.nextInt(3) == 0) return; // misses sometimes
			RayTraceResult hit = trace(p);
			if (hit != null && hit.entityHit == t) {
				if (p.isHandActive()) p.stopActiveHand();
				p.attackTargetEntityWithCurrentItem(t);
				p.swingArm(EnumHand.MAIN_HAND);
				wtap = 2; // let go of sprint for a moment (resets sprint knockback)
			}
		}
	}
}
