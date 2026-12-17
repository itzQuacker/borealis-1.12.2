package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CombatUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;

/**
 * Swaps to your mace when you hit someone while falling, so the hit becomes
 * a smash attack, then swaps back to what you were holding.
 *
 * Stun slam: if the target is blocking with a shield, it first hits them
 * with your axe (which knocks the shield down; the shield soaks that hit, so
 * they get no hit invincibility), then swaps to the mace and slams them in
 * the same fall. It waits until the shield is really blocking (a raised
 * shield needs a moment before it blocks; an axe hit before that disables
 * nothing), only starts if you'll still be falling when the slam lands, and
 * can slam in the very same tick as the axe hit.
 *
 * The slam goes out right after the axe hit, before this tick's movement is
 * sent: if the movement went first and it landed you, the server would reset
 * your fall and the mace hit would be an ordinary one. Reach is measured like
 * the game does, from your eyes to their hitbox (hitting from above, your feet
 * can be well over 3.5 blocks from theirs and still be in reach).
 *
 * Silent aim: you don't have to have your crosshair on them. While falling, a click that misses
 * (On click) or the module by itself (Auto hit) slams the best target in reach, inside the FOV and in
 * plain sight; you're turned toward them on the server's side just before the hit (the turn goes
 * out before the hit) while your camera stays where it is.
 *
 * Maces only exist on newer servers. A 1.12.2 client sees them through the
 * server's version translation as a stand-in item named "Mace", so the mace
 * is found by its name.
 */
public class AutoMace extends Module {

	private final Setting mode = addMode("Mode", "On click", "On click", "Auto hit");
	private final Setting minFall = addSlider("Min fall distance", 1.5, 0.5, 10.0, false);
	private final Setting range = addSlider("Reach (eyes to hitbox)", 3.0, 2.5, 4.5, false);
	private final Setting afterHit = addMode("After the hit hold", "What you had", "What you had", "Sword", "Mace");
	private final Setting players = addCheck("Players only", true);
	private final Setting stunSlam = addCheck("Stun slam: axe first if they block", true);
	private final Setting stunDelay = addSlider("Stun slam: ticks before slam (0 = instant)", 0, 0, 4, true);
	private final Setting realBlock = addCheck("Stun slam: wait until the shield really blocks", true);
	private final Setting fallCheck = addCheck("Stun slam: only if you'll still be falling", true);
	private final Setting stunOnly = addCheck("Stun slam: axe them even without a mace", false);
	private final Setting unsure = addCheck("Stun slam: also when unsure", true);
	private final Setting breakSlam = addCheck("Slam whenever a shield breaks", true);
	private final Setting turn = addCheck("Turn toward them (server-side)", true);
	private final Setting windFirst = addCheck("Use the Wind Burst mace first", true);
	private final Setting breachSwap = addCheck("Breach swap on armoured players", true);
	private final Setting breachArmour = addSlider("Breach swap: min armour", 10, 0, 20, true);
	private final Setting slamChance = addSlider("Slam chance %", 100, 0, 100, true);
	private final Setting report = addCheck("Stun slam: say what happened in chat", false);
	private final Setting silentAim = addCheck("Silent aim (no crosshair needed)", true);
	private final Setting silentFov = addSlider("Silent aim FOV", 120, 30, 360, true);

	private Entity slamTarget;
	private int slamIn;
	/** The axe hit is on its way: slam straight after it (same moment, same fall). */
	private boolean slamAfterAxe;

	// what happened on the last stun slam, for the chat report
	private Entity watchTarget;
	private long watchSince;
	private int watchTicks;
	private boolean watchSlammed;

	private int restoreSlot = -1, restoreIn;
	private boolean breachRestore; // a breach swap goes straight back to what you had
	private boolean hitThisFall, swapping;
	private long lastStunCheck = System.currentTimeMillis();


	public static AutoMace INSTANCE;

	/**
	 * Minecraft.clickMouse, on every left click before the game handles it. On click + silent aim:
	 * you clicked while falling and your crosshair isn't on anyone: slam who's in reach instead.
	 * @return true if it did (the click is used up, no swing at the air).
	 */
	public static boolean onClick() {
		AutoMace m = INSTANCE;
		if (m == null || !m.isToggled() || !PlayerUtil.inGame() || mc.currentScreen != null) return false;
		if (!m.mode.getValString().equals("On click") || m.hitThisFall || !m.falling() || m.crosshairTarget() != null) return false;
		Entity t = m.silentTarget();
		if (t == null) return false;
		m.slamNow(t);
		return true;
	}

	public AutoMace() {
		super("AutoMace", "Swaps to your mace for smash hits while falling", Category.COMBAT);
		INSTANCE = this;
	}

	private static boolean isMace(ItemStack s) {
		return !InvUtil.isEmpty(s) && (borealis.client.util.Maces.isMace(s) || s.getDisplayName().toLowerCase().contains("mace"));
	}

	/**
	 * The mace to slam with: one with Wind Burst first (it throws you back up for
	 * the next slam), then Density (more damage per block fallen), then any. -1 if none.
	 */
	private int maceSlot() {
		int best = -1, bestScore = -1;
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!isMace(s)) continue;
			int score = 0;
			if (windFirst.getValBoolean() && borealis.client.util.Maces.hasEnchant(s, "wind_burst")) score += 10;
			if (borealis.client.util.Maces.hasEnchant(s, "density")) score += 2;
			if (score > bestScore) {
				bestScore = score;
				best = i;
			}
		}
		return best;
	}

	/** A mace with Breach (ignores part of their armour), or -1. */
	private int breachSlot() {
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (isMace(s) && borealis.client.util.Maces.hasEnchant(s, "breach")) return i;
		}
		return -1;
	}

	/** Server-side turn toward them for the hit; your camera stays where it is. */
	private void face(Entity t) {
		if (!turn.getValBoolean() && !silentAim.getValBoolean()) return;
		float[] r = PlayerUtil.rotationsTo(aimPoint(t));
		// straight to the server before the hit (the movement packet with the turn only goes later this
		// tick), and kept for that movement packet; your camera doesn't move
		PlayerUtil.sendRotation(r[0], r[1]);
		borealis.client.util.RotationManager.set(r[0], r[1], 6);
	}

	/** The point of their hitbox nearest your eyes (what the server's reach check measures to). */
	private static net.minecraft.util.math.Vec3d aimPoint(Entity t) {
		net.minecraft.util.math.AxisAlignedBB b = t.getEntityBoundingBox();
		double ex = mc.player.posX, ey = mc.player.posY + mc.player.getEyeHeight(), ez = mc.player.posZ;
		return new net.minecraft.util.math.Vec3d(net.minecraft.util.math.MathHelper.clamp(ex, b.minX + 0.1, b.maxX - 0.1),
				net.minecraft.util.math.MathHelper.clamp(ey, b.minY + 0.2, b.maxY - 0.2), net.minecraft.util.math.MathHelper.clamp(ez, b.minZ + 0.1, b.maxZ - 0.1));
	}

	/**
	 * Silent aim: who to slam when your crosshair isn't on anyone. The best target in reach, inside the
	 * FOV and in plain sight (not through walls), or null.
	 */
	private Entity silentTarget() {
		if (!silentAim.getValBoolean()) return null;
		net.minecraft.util.math.Vec3d eye = mc.player.getPositionEyes(1.0F), look = mc.player.getLook(1.0F);
		double half = silentFov.getValDouble() / 2.0;
		Entity best = null;
		double bestScore = Double.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityLivingBase) || !CombatUtil.validTarget(e, players.getValBoolean(), false) || !inReach(e)) continue;
			if (!mc.player.canEntityBeSeen(e)) continue; // not through walls
			// the real angle between where you look and them (up/down included); someone right under
			// you (the usual slam) always counts, wherever you're looking
			net.minecraft.util.math.Vec3d to = aimPoint(e).subtract(eye).normalize();
			double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, to.dotProduct(look)))));
			double dx = e.posX - mc.player.posX, dz = e.posZ - mc.player.posZ;
			boolean below = dx * dx + dz * dz <= 1.2 * 1.2 && e.posY < mc.player.posY;
			if (angle > half && !below) continue;
			double score = (below ? 0 : angle) + reachTo(e) * 10;
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	/** Whoever your crosshair is on, if it's someone to slam. */
	private Entity crosshairTarget() {
		RayTraceResult hit = mc.objectMouseOver;
		if (hit == null || hit.typeOfHit != RayTraceResult.Type.ENTITY || !(hit.entityHit instanceof EntityLivingBase)) return null;
		Entity t = hit.entityHit;
		return CombatUtil.validTarget(t, players.getValBoolean(), false) && inReach(t) ? t : null;
	}

	/** Slams t now: stun slam (axe first) if they block, else the mace; the server sees you facing them. */
	private void slamNow(Entity t) {
		boolean stun = startStunSlam(t);
		slamAfterAxe = false; // here the slam is done right below, in the same moment
		if (!stun && !swapToMace()) return;
		face(t);
		swapping = true;
		try {
			mc.playerController.attackEntity(mc.player, t);
			mc.player.swingArm(EnumHand.MAIN_HAND);
		} finally {
			swapping = false;
		}
		if (stun && slamTarget != null && slamIn <= 0) { // instant: axe and mace in the same tick
			Entity s2 = slamTarget;
			slamTarget = null;
			slam(s2, false);
		}
		hitThisFall = true;
	}

	/** Hotbar slot with a real axe (maces arrive as stand-in axes, so not those), or -1. */
	private int axeSlot() {
		int best = -1;
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(s) || !(s.getItem() instanceof net.minecraft.item.ItemAxe)) continue;
			if (borealis.client.util.Maces.isMace(s) || s.getDisplayName().toLowerCase().contains("mace")) continue;
			best = i;
		}
		return best;
	}

	/** Is the target holding a shield up? */
	private static boolean shieldUp(Entity t) {
		if (!(t instanceof EntityLivingBase)) return false;
		EntityLivingBase e = (EntityLivingBase) t;
		EnumHand h = borealis.client.module.render.ShieldView.blockingHand(e);
		return h != null && e.getHeldItem(h).getItem() instanceof net.minecraft.item.ItemShield;
	}

	/** The shield is up and has been long enough to block, so an axe hit really stuns it. */
	private boolean blocking(Entity t) {
		if (!shieldUp(t)) return false;
		return !realBlock.getValBoolean() || borealis.client.module.render.ShieldView.readyToStun((EntityLivingBase) t);
	}

	/** Distance from your eyes to their hitbox, the way the game measures attack reach. */
	private static double reachTo(Entity t) {
		net.minecraft.util.math.AxisAlignedBB b = t.getEntityBoundingBox();
		double ex = mc.player.posX, ey = mc.player.posY + mc.player.getEyeHeight(), ez = mc.player.posZ;
		double dx = Math.max(Math.max(b.minX - ex, 0), ex - b.maxX);
		double dy = Math.max(Math.max(b.minY - ey, 0), ey - b.maxY);
		double dz = Math.max(Math.max(b.minZ - ez, 0), ez - b.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private boolean inReach(Entity t) {
		return reachTo(t) <= range.getValDouble();
	}

	/** Ticks until you land if nothing changes (gravity and drag like the game), up to 40. */
	private int ticksToLanding() {
		double y = 0, my = mc.player.motionY;
		for (int t = 1; t <= 40; t++) {
			my = (my - 0.08) * 0.98;
			y += my;
			if (!mc.world.getCollisionBoxes(mc.player, mc.player.getEntityBoundingBox().offset(0, y, 0)).isEmpty()) return t;
		}
		return 40;
	}

	/**
	 * They hold a shield and face you, so they're probably blocking even though
	 * the server hasn't said so (many servers don't send it). An axe hit costs
	 * almost nothing if they weren't: the smash right after is far bigger.
	 */
	private boolean probablyBlocking(Entity t) {
		if (!unsure.getValBoolean() || !(t instanceof net.minecraft.entity.player.EntityPlayer)) return false;
		net.minecraft.entity.player.EntityPlayer p = (net.minecraft.entity.player.EntityPlayer) t;
		if (borealis.client.module.render.ShieldView.stunLeftMs(p) > 0) return false; // already broken
		boolean shield = p.getHeldItemOffhand().getItem() instanceof net.minecraft.item.ItemShield
				|| p.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemShield;
		if (!shield) return false;
		// a shield only blocks hits from in front of them
		double dx = mc.player.posX - p.posX, dz = mc.player.posZ - p.posZ;
		float toMe = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		return Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(toMe - p.rotationYawHead)) <= 100;
	}

	/** Stun slam: hold the axe for this hit and queue the mace slam right after. True if started. */
	private boolean startStunSlam(Entity target) {
		if (!stunSlam.getValBoolean() || !(blocking(target) || probablyBlocking(target))) return false;
		boolean haveMace = maceSlot() >= 0;
		if (!haveMace && !stunOnly.getValBoolean()) return false;
		int delay = (int) stunDelay.getValDouble();
		// a delayed slam goes after this tick's movement and then one more per tick of delay: you
		// mustn't land before it (the instant one goes straight after the axe hit, before moving)
		if (haveMace && delay > 0 && fallCheck.getValBoolean() && ticksToLanding() <= delay + 1) return false;
		int axe = axeSlot();
		if (axe < 0) return false;
		if (restoreSlot < 0) restoreSlot = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = axe;
		slamTarget = haveMace ? target : null;
		slamIn = delay;
		slamAfterAxe = haveMace && delay == 0;
		restoreIn = delay + 3;
		if (report.getValBoolean()) {
			watchTarget = target;
			watchSince = System.currentTimeMillis();
			watchTicks = 0;
			watchSlammed = false;
		}
		return true;
	}

	/** Mace hit on t right now (the slam). {@code checkReach} false: you just hit them, so they're in reach. */
	private void slam(Entity t, boolean checkReach) {
		if (!t.isEntityAlive() || (checkReach && reachTo(t) > range.getValDouble() + 0.5) || !swapToMace()) return;
		if (t == watchTarget) watchSlammed = true;
		face(t);
		swapping = true;
		try {
			mc.playerController.attackEntity(mc.player, t);
			mc.player.swingArm(EnumHand.MAIN_HAND);
		} finally {
			swapping = false;
		}
	}

	/** Where to go after the hit: the item you had, your best sword, or stay on the mace. */
	private void afterHit() {
		String a = afterHit.getValString();
		if (a.equals("Mace")) return;
		if (a.equals("Sword")) {
			int sw = CombatUtil.bestSwordSlot();
			if (sw >= 0) {
				mc.player.inventory.currentItem = sw;
				return;
			}
		}
		mc.player.inventory.currentItem = restoreSlot;
	}

	private boolean falling() {
		return !mc.player.onGround && mc.player.motionY < 0 && mc.player.fallDistance >= minFall.getValDouble()
				&& !mc.player.isInWater() && !mc.player.isOnLadder() && !mc.player.capabilities.isFlying;
	}

	/** Holds the mace for this attack; the server sees the slot change just before the hit. */
	private boolean swapToMace() {
		int slot = maceSlot();
		if (slot < 0) return false;
		if (mc.player.inventory.currentItem != slot) {
			if (restoreSlot < 0) restoreSlot = mc.player.inventory.currentItem;
			mc.player.inventory.currentItem = slot;
		}
		restoreIn = 3;
		return true;
	}

	/** The axe hit just went out: slam now, before this tick's movement can land you. */
	@Override
	public void onAttackSent(Entity target) {
		if (swapping || !slamAfterAxe || target != slamTarget) return;
		slamAfterAxe = false;
		slamTarget = null;
		slam(target, false);
	}

	@Override
	public void onAttack(Entity target) {
		if (swapping || !PlayerUtil.inGame() || !(target instanceof EntityLivingBase)) return;
		if (falling()) {
			if (mode.getValString().equals("On click") && !startStunSlam(target)) swapToMace();
			return;
		}
		// not a smash: an ordinary hit on an armoured player is made with the Breach mace
		if (breachSwap.getValBoolean() && target instanceof net.minecraft.entity.player.EntityPlayer
				&& ((EntityLivingBase) target).getTotalArmorValue() >= breachArmour.getValDouble()) {
			int b = breachSlot();
			if (b >= 0 && b != mc.player.inventory.currentItem) {
				if (restoreSlot < 0) restoreSlot = mc.player.inventory.currentItem;
				mc.player.inventory.currentItem = b; // the attack sends the slot change right before the hit
				restoreIn = 2;
				breachRestore = true;
			}
		}
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (mc.player.onGround) hitThisFall = false;

		// stun slam, second hit: the shield is down, slam with the mace
		if (slamTarget != null && --slamIn <= 0) {
			Entity t = slamTarget;
			slamTarget = null;
			slamAfterAxe = false;
			slam(t, true);
			return;
		}
		watchReport();

		// a shield just broke (anyone's axe): if you're falling, slam them while they're stunned
		if (breakSlam.getValBoolean()) {
			long now = System.currentTimeMillis();
			if (slamTarget == null && !hitThisFall && falling() && maceSlot() >= 0) {
				for (Entity s : borealis.client.module.render.ShieldView.stunsSince(lastStunCheck)) {
					if (!CombatUtil.validTarget(s, players.getValBoolean(), false) || !inReach(s) || !mc.player.canEntityBeSeen(s)) continue;
					if (Math.random() * 100 >= slamChance.getValDouble()) continue;
					slam(s, true);
					hitThisFall = true;
					break;
				}
			}
			lastStunCheck = now;
		}

		if (restoreSlot >= 0 && slamTarget == null && --restoreIn <= 0) { // a few ticks after the smash
			if (breachRestore) mc.player.inventory.currentItem = restoreSlot;
			else afterHit();
			restoreSlot = -1;
			breachRestore = false;
		}

		if (mc.currentScreen != null || hitThisFall || !falling()) return;
		// Auto hit: whoever your crosshair is on, or (silent aim) the best target in reach
		if (!mode.getValString().equals("Auto hit")) return;
		Entity t = crosshairTarget();
		if (t == null) t = silentTarget();
		if (t != null) slamNow(t);
	}

	/**
	 * Stun slam report: a few ticks after the attempt, says whether the shield broke and the
	 * slam landed, so you can tell which part failed on a server.
	 */
	private void watchReport() {
		if (watchTarget == null || ++watchTicks < 8) return;
		Entity t = watchTarget;
		watchTarget = null;
		boolean broke = false;
		for (Entity s : borealis.client.module.render.ShieldView.stunsSince(watchSince - 1)) if (s == t) broke = true;
		String who = t.getName();
		if (!watchSlammed) PlayerUtil.chat("\u00a7eStun slam on " + who + ": axe hit" + (broke ? " broke the shield" : "") + ", no slam (out of reach, no mace, or they died)");
		else if (broke) PlayerUtil.chat("\u00a7aStun slam on " + who + ": shield broke, slam sent");
		else PlayerUtil.chat("\u00a7eStun slam on " + who + ": the shield didn't break (it wasn't blocking yet on the server, or the hit came from behind it)");
	}

	@Override
	public void onWorldChange() {
		breachRestore = false;
		slamAfterAxe = false;
		watchTarget = null;
		slamTarget = null;
		restoreSlot = -1;
	}

	@Override
	public void onDisable() {
		slamTarget = null;
		slamAfterAxe = false;
		if (restoreSlot >= 0 && mc.player != null) mc.player.inventory.currentItem = restoreSlot;
		restoreSlot = -1;
	}

	@Override
	public String getInfo() {
		return mode.getValString();
	}
}
