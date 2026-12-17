package borealis.client.module.combat;

import java.util.HashSet;
import java.util.Set;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Sword PvP that plays for you, against the practice bots in your own singleplayer world
 * (Bot menu: .bots). It aims, runs in, circle-strafes, W-taps, times hits to a full swing,
 * jumps for crits, blocks with a shield and eats golden apples when low, and keeps score.
 *
 * Singleplayer only: in a server world it switches itself off.
 */
public class AutoPlay extends Module {

	public static AutoPlay INSTANCE;

	public final Setting reach = addSlider("Reach", 2.9, 2.5, 3.0, false);
	public final Setting aimSpeed = addSlider("Aim speed (degrees per tick)", 30, 4, 45, true);
	public final Setting charge = addSlider("Hit at swing charge %", 92, 70, 100, true);
	public final Setting crits = addMode("Crit hits", "Always", "Off", "Sometimes", "Always");
	public final Setting strafe = addCheck("Strafe around them", true);
	public final Setting wtap = addCheck("W-tap after hits", true);
	public final Setting shield = addCheck("Block with a shield", true);
	public final Setting eatBelow = addSlider("Eat golden apple below HP", 10, 0, 20, true);
	public final Setting respawn = addCheck("Respawn by itself", true);
	public final Setting nextRound = addCheck("Next round by itself", true);

	private final Set<KeyBinding> held = new HashSet<KeyBinding>();
	/** About how long a sword swing takes to charge (diamond sword 12.5 ticks). */
	private static final int THEIR_SWING = 13;
	private int theirSwingTick = -100, shieldHeld;
	private boolean theirSwingSeen;
	private int strafeDir = 1, strafeTimer, wtapLeft, eatLeft, eatSlot = -1, weaponSlot = -1;
	private float aimJitterYaw, aimJitterPitch;
	private int deadTicks;

	public AutoPlay() {
		super("AutoPlay", "Plays sword PvP for you against the practice bots (singleplayer; menu: .bots)", Category.COMBAT);
		INSTANCE = this;
	}

	public static boolean allowedHere() {
		return mc.player != null && mc.isSingleplayer();
	}

	@Override
	public void onEnable() {
		if (mc.player != null && !mc.isSingleplayer()) {
			PlayerUtil.chat("§cAutoPlay only plays in singleplayer, against the practice bots (.bots)");
			resetToggleSilently();
		}
	}

	@Override
	public void onDisable() {
		releaseAll();
		if (mc.player != null && eatSlot >= 0 && weaponSlot >= 0) mc.player.inventory.currentItem = weaponSlot;
		eatLeft = 0;
		eatSlot = -1;
	}

	@Override
	public void onWorldChange() {
		releaseAll();
		if (isToggled() && !mc.isSingleplayer()) {
			setToggled(false);
		}
	}

	private void press(KeyBinding k, boolean down) {
		KeyBinding.setKeyBindState(k.getKeyCode(), down);
		if (down) held.add(k);
		else held.remove(k);
	}

	private void releaseAll() {
		for (KeyBinding k : held) KeyBinding.setKeyBindState(k.getKeyCode(), false);
		held.clear();
	}

	/** The nearest living bot: in singleplayer every other player is one. */
	private EntityPlayer target() {
		EntityPlayer best = null;
		double bd = 40 * 40;
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || p.isDead || p.getHealth() <= 0 || p.isSpectator() || p.isInvisible()) continue;
			double d = mc.player.getDistanceSqToEntity(p);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	@Override
	public void onUpdate() {
		if (mc.player == null) return;
		if (!mc.isSingleplayer()) {
			setToggled(false);
			return;
		}
		// dead: respawn, the round's over
		if (mc.player.getHealth() <= 0 || mc.player.isDead) {
			releaseAll();
			if (respawn.getValBoolean() && mc.currentScreen instanceof GuiGameOver && ++deadTicks > 20) {
				deadTicks = 0;
				mc.player.respawnPlayer();
				mc.displayGuiScreen(null);
			}
			return;
		}
		deadTicks = 0;
		if (mc.currentScreen != null) {
			releaseAll();
			return;
		}
		EntityPlayer t = target();
		if (t == null) {
			releaseAll();
			return;
		}
		double dist = mc.player.getDistanceToEntity(t);

		// eating a golden apple
		if (eatLeft > 0) {
			eatLeft--;
			aim(t, dist);
			press(mc.gameSettings.keyBindForward, false);
			press(mc.gameSettings.keyBindBack, dist < 4.5);
			press(mc.gameSettings.keyBindUseItem, true);
			if (eatLeft == 0 || (eatLeft < 34 && !mc.player.isHandActive())) {
				eatLeft = 0;
				press(mc.gameSettings.keyBindUseItem, false);
				if (weaponSlot >= 0) mc.player.inventory.currentItem = weaponSlot;
				eatSlot = -1;
			}
			return;
		}
		float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
		int gap = slotOf(Items.GOLDEN_APPLE);
		boolean safeToEat = dist > 4.0 || hp < eatBelow.getValDouble() * 0.6;
		if (hp < eatBelow.getValDouble() && gap >= 0 && safeToEat && !mc.player.isPotionActive(net.minecraft.init.MobEffects.REGENERATION)) {
			weaponSlot = weapon();
			eatSlot = gap;
			mc.player.inventory.currentItem = gap;
			press(mc.gameSettings.keyBindUseItem, false);
			eatLeft = 40;
			return;
		}

		int w = weapon();
		if (w >= 0) mc.player.inventory.currentItem = w;
		aim(t, dist);

		// timing: how long until our swing is charged, and whether this hit should be a crit
		float ready = mc.player.getCooledAttackStrength(0.5F);
		double need = charge.getValDouble() / 100.0;
		int chargeIn = ready >= need ? 0 : (int) Math.ceil((need - ready) * mc.player.getCooldownPeriod());
		String c = crits.getValString();
		boolean wantCrit = c.equals("Always") || (c.equals("Sometimes") && (mc.player.ticksExisted / 40) % 2 == 0);
		boolean canJump = mc.player.onGround && !mc.player.isInWater() && roomToJump();
		int fallIn = ticksToFall();
		// their shield is up and facing us: a hit now does nothing and wastes our swing
		boolean theyBlock = t.isActiveItemStackBlocking() && facingMe(t);
		if (t.isSwingInProgress && !theirSwingSeen) theirSwingTick = mc.player.ticksExisted; // they just swung
		theirSwingSeen = t.isSwingInProgress;
		int sinceTheirSwing = mc.player.ticksExisted - theirSwingTick;
		// their swing is charged again after about this long (a sword's 12-13 ticks)
		boolean theyReady = sinceTheirSwing >= THEIR_SWING - 1;
		boolean theyCloseToReady = sinceTheirSwing >= THEIR_SWING - 6; // a shield needs 5 ticks up to block
		boolean inTheirReach = dist < 3.7;

		// shield between hits: up while our swing recharges, down just in time for the hit (or the
		// crit jump before it). The bots don't carry axes, so it stops nearly all of their hits.
		boolean hasShield = mc.player.getHeldItemOffhand().getItem() == Items.SHIELD;
		// a 1.12 shield only blocks after it's been up 5 ticks: when a crit jump would cut it short,
		// this hit goes in from the ground (still sprinting for extra knockback) and the shield stays up
		boolean useShield = shield.getValBoolean() && hasShield && dist < 5.0;
		int swing = (int) Math.ceil(mc.player.getCooldownPeriod());
		if (useShield && wantCrit && swing - (fallIn + 1) < 8) wantCrit = false;
		int lead = wantCrit && canJump ? fallIn + 1 : 1;
		// block first, hit back: shield up just before their next swing (early enough to block), down
		// right after they've swung into it, when they can't hit again for a while; our own hit also
		// waits for a moment they can't answer unless it's a free one (they're far, or not ready)
		boolean counterWindow = sinceTheirSwing < THEIR_SWING - 6; // they just swung: safe to hit
		boolean threat = inTheirReach && theyCloseToReady;
		boolean shieldUp = useShield && (theyBlock || (threat && !(chargeIn == 0 && counterWindow)) || (chargeIn > lead && inTheirReach));
		press(mc.gameSettings.keyBindUseItem, shieldUp);
		shieldHeld = shieldUp ? shieldHeld + 1 : 0;
		if (!shieldUp && mc.player.isHandActive() && mc.player.getActiveHand() == EnumHand.OFF_HAND) {
			mc.playerController.onStoppedUsingItem(mc.player);
		}

		// movement: run in, keep at sword range, circle-strafe (round their shield too)
		if (--strafeTimer <= 0) {
			strafeDir = Math.random() < 0.5 ? 1 : -1;
			strafeTimer = 15 + (int) (Math.random() * 30);
		}
		if (mc.player.isCollidedHorizontally) strafeDir = -strafeDir;
		// never into water, lava or off a drop (where you'd step this way)
		float yr = mc.player.rotationYaw * 0.017453292F;
		double fx = -MathHelper.sin(yr), fz = MathHelper.cos(yr), lx = MathHelper.cos(yr), lz = MathHelper.sin(yr);
		boolean in = dist > reach.getValDouble() - 0.25 && safe(fx, fz);
		boolean out = dist < 2.2 && safe(-fx, -fz);
		if (wtapLeft > 0) wtapLeft--;
		press(mc.gameSettings.keyBindForward, in && wtapLeft == 0);
		press(mc.gameSettings.keyBindBack, out);
		boolean side = (strafe.getValBoolean() || theyBlock) && dist < 6;
		if (side && !safe(lx * strafeDir, lz * strafeDir)) {
			strafeDir = -strafeDir;
			if (!safe(lx * strafeDir, lz * strafeDir)) side = false;
		}
		press(mc.gameSettings.keyBindLeft, side && strafeDir > 0);
		press(mc.gameSettings.keyBindRight, side && strafeDir < 0);
		if (in && wtapLeft == 0 && !shieldUp && mc.player.getFoodStats().getFoodLevel() > 6) mc.player.setSprinting(true);

		// crit jump: timed so we start falling as the swing finishes charging
		boolean jump = mc.player.isInWater() || mc.player.isInLava() || mc.player.onGround && mc.player.isCollidedHorizontally
				|| (wantCrit && canJump && !theyBlock && dist < 3.8 && chargeIn <= fallIn);
		press(mc.gameSettings.keyBindJump, jump);

		// the hit
		boolean falling = !mc.player.onGround && mc.player.motionY < 0 && mc.player.fallDistance > 0;
		boolean timedOk = !wantCrit || falling || (mc.player.onGround && (!canJump || dist > 3.4));
		// don't waste the swing while they're still invulnerable from the last hit (hurt time)
		boolean hurtOk = t.hurtTime <= 1;
		boolean freeHit = !useShield || counterWindow || !theyReady;
		if (chargeIn == 0 && timedOk && !theyBlock && hurtOk && (freeHit || shieldHeld > 30) && dist <= reach.getValDouble() + 0.3) {
			if (lookingAt(t) && reachTo(t) <= reach.getValDouble()) {
				if (mc.player.isHandActive()) {
					press(mc.gameSettings.keyBindUseItem, false);
					mc.playerController.onStoppedUsingItem(mc.player);
				}
				mc.playerController.attackEntity(mc.player, t);
				mc.player.swingArm(EnumHand.MAIN_HAND);
				BotArena.hit(t);
				if (wtap.getValBoolean() && mc.player.isSprinting()) {
					wtapLeft = 2;
					mc.player.setSprinting(false);
				}
				aimJitterYaw = (float) (Math.random() - 0.5) * 6;
				aimJitterPitch = (float) (Math.random() - 0.5) * 4;
			}
		}
	}

	/**
	 * Our look line goes through their hitbox, worked out this tick (the crosshair target is only
	 * updated once a frame, so at low frame rates it's several ticks old and most hits never went).
	 */
	private boolean lookingAt(EntityPlayer t) {
		Vec3d eye = mc.player.getPositionEyes(1.0F), look = mc.player.getLook(1.0F);
		double r = reach.getValDouble() + 0.5;
		Vec3d end = eye.addVector(look.xCoord * r, look.yCoord * r, look.zCoord * r);
		AxisAlignedBB bb = t.getEntityBoundingBox().expandXyz(t.getCollisionBorderSize());
		if (bb.isVecInside(eye)) return true;
		RayTraceResult in = bb.calculateIntercept(eye, end);
		if (in == null) return false;
		// a wall in between stops it
		RayTraceResult block = mc.world.rayTraceBlocks(eye, in.hitVec, false, true, false);
		return block == null || block.typeOfHit != RayTraceResult.Type.BLOCK;
	}

	/** Ticks from a jump until falling (when a hit crits). */
	private int ticksToFall() {
		double vy = 0.42;
		net.minecraft.potion.PotionEffect jb = mc.player.getActivePotionEffect(net.minecraft.init.MobEffects.JUMP_BOOST);
		if (jb != null) vy += 0.1 * (jb.getAmplifier() + 1);
		int n = 0;
		while (vy >= 0 && n < 40) {
			n++;
			vy = (vy - 0.08) * 0.98;
		}
		return n;
	}

	private boolean roomToJump() {
		return mc.world.getCollisionBoxes(mc.player, mc.player.getEntityBoundingBox().offset(0, 1.2, 0)).isEmpty();
	}

	/** They're looking our way (a raised shield only blocks hits from the front). */
	private boolean facingMe(EntityPlayer t) {
		double dx = mc.player.posX - t.posX, dz = mc.player.posZ - t.posZ;
		float toMe = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		return Math.abs(MathHelper.wrapDegrees(toMe - t.rotationYawHead)) < 90;
	}

	/** Stepping this way keeps you on solid ground (no liquid, no drop of more than 3 blocks). */
	private boolean safe(double dx, double dz) {
		net.minecraft.util.math.BlockPos feet = new net.minecraft.util.math.BlockPos(mc.player.posX + dx * 0.9, mc.player.posY + 0.1, mc.player.posZ + dz * 0.9);
		if (mc.world.getBlockState(feet).getMaterial().isLiquid()) return false;
		for (int d = 1; d <= 3; d++) {
			net.minecraft.block.state.IBlockState st = mc.world.getBlockState(feet.down(d));
			if (st.getMaterial().isLiquid()) return false;
			if (st.getMaterial().blocksMovement()) return true;
		}
		return false;
	}

	/** Turns toward them at the aim speed (a little off-centre, like a person). */
	private void aim(EntityPlayer t, double dist) {
		AxisAlignedBB bb = t.getEntityBoundingBox();
		Vec3d eye = mc.player.getPositionEyes(1.0F);
		double ty = MathHelper.clamp(eye.yCoord, bb.minY + 0.3, bb.maxY - 0.2);
		Vec3d to = new Vec3d(t.posX, dist < 2.5 ? ty : t.posY + t.getEyeHeight() * 0.85, t.posZ);
		double dx = to.xCoord - eye.xCoord, dy = to.yCoord - eye.yCoord, dz = to.zCoord - eye.zCoord;
		float yaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F + aimJitterYaw;
		float pitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI) + aimJitterPitch;
		float max = (float) aimSpeed.getValDouble();
		mc.player.rotationYaw += MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.rotationYaw), -max, max);
		mc.player.rotationPitch = MathHelper.clamp(mc.player.rotationPitch + MathHelper.clamp(pitch - mc.player.rotationPitch, -max, max), -90, 90);
		aimJitterYaw *= 0.9F;
		aimJitterPitch *= 0.9F;
	}

	private double reachTo(EntityPlayer t) {
		AxisAlignedBB b = t.getEntityBoundingBox();
		Vec3d e = mc.player.getPositionEyes(1.0F);
		double dx = Math.max(Math.max(b.minX - e.xCoord, 0), e.xCoord - b.maxX);
		double dy = Math.max(Math.max(b.minY - e.yCoord, 0), e.yCoord - b.maxY);
		double dz = Math.max(Math.max(b.minZ - e.zCoord, 0), e.zCoord - b.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private int slotOf(net.minecraft.item.Item item) {
		for (int i = 0; i < 9; i++) if (mc.player.inventory.getStackInSlot(i).getItem() == item) return i;
		return -1;
	}

	/** Best sword (or axe) in the hotbar. */
	private int weapon() {
		int best = -1;
		float bd = 0;
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			float d = s.getItem() instanceof net.minecraft.item.ItemSword ? 4 + ((net.minecraft.item.ItemSword) s.getItem()).getDamageVsEntity()
					: s.getItem() instanceof net.minecraft.item.ItemAxe ? 3 : 0;
			if (d > bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	@Override
	public String getInfo() {
		return BotArena.wins + "-" + BotArena.losses;
	}
}
