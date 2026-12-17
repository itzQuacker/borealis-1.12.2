package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumHand;

/**
 * Makes it obvious when someone is blocking (holding right click with a
 * shield, or with a sword on older-style servers): the shield is held fully
 * raised in front of them, they get an outline and a "Blocking" tag.
 *
 * Works even when the server's "using item" info arrives before (or
 * without) the item info, which made the vanilla pose miss it.
 */
public class ShieldView extends Module implements borealis.client.util.CommandModule {

	public static ShieldView INSTANCE;

	private final Setting raise = addCheck("Raise shields", true);
	private final Setting outline = addCheck("Outline blockers", true);
	private final Setting tag = addCheck("Blocking tag", true);
	private final Setting swords = addCheck("Count sword blocking", true);
	private final Setting range = addSlider("Range", 48, 8, 128, true);
	private final Setting stunTag = addCheck("Show shield stuns", true);

	private static final int COLOR = 0xFF60A5FA;

	public ShieldView() {
		super("ShieldView", "Shows clearly when someone is blocking (shield up)", Category.RENDER);
		INSTANCE = this;
		setToggled(true);
	}

	private static boolean isShield(ItemStack s) {
		return !InvUtil.isEmpty(s) && s.getItem() instanceof ItemShield;
	}

	private static boolean isSword(ItemStack s) {
		return !InvUtil.isEmpty(s) && s.getItem() instanceof ItemSword;
	}

	// ---- extra evidence, for servers whose "using item" info is missing or late ----------------

	/** Entity id -> when a hit on them was last blocked (status, sound or a hit that didn't hurt). */
	private static final java.util.HashMap<Integer, Long> blockedAt = new java.util.HashMap<Integer, Long>();
	/** Entity id -> when their shield broke (start of the stun). */
	private static final java.util.HashMap<Integer, Long> stunStart = new java.util.HashMap<Integer, Long>();
	/** Entity id -> until when their shield is disabled (an axe broke it: 5 seconds). */
	private static final java.util.HashMap<Integer, Long> disabledUntil = new java.util.HashMap<Integer, Long>();
	/** Entity id -> tick the server's "using item" info first said they're blocking. */
	private static final java.util.HashMap<Integer, Integer> blockingSinceTick = new java.util.HashMap<Integer, Integer>();
	private static final long EVIDENCE_MS = 1200;
	private static int clientTicks;

	/** Your hits waiting to see if they hurt: {entity id, hurt time before, tick}. */
	private static final java.util.ArrayList<int[]> pendingHits = new java.util.ArrayList<int[]>();

	/** NetHandlerPlayClient: entity status 29 = shield blocked a hit, 30 = shield broke (disabled). */
	public static void onStatus(net.minecraft.entity.Entity e, int op) {
		if (op == 29) blockedAt.put(e.getEntityId(), System.currentTimeMillis());
		else if (op == 30) {
			long now = System.currentTimeMillis();
			Long until = disabledUntil.get(e.getEntityId());
			if (until == null || now >= until) stunStart.put(e.getEntityId(), now); // a new stun (not the sound echoing the status)
			disabledUntil.put(e.getEntityId(), now + 5000);
			blockedAt.remove(e.getEntityId());
		}
	}

	/** NetHandlerPlayClient: a shield block / break sound somewhere. */
	public static void onSound(String name, double x, double y, double z) {
		if (name == null || mc.world == null) return;
		boolean block = name.contains("shield.block"), broke = name.contains("shield.break");
		if (!block && !broke) return;
		EntityPlayer best = null;
		double bestD = 2.5 * 2.5;
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player) continue;
			double d = p.getDistanceSq(x, y, z);
			if (d < bestD) {
				bestD = d;
				best = p;
			}
		}
		if (best != null) onStatus(best, block ? 29 : 30);
	}

	/** Borealis.onAttack: if they hold a shield, watch whether the hit hurts them. */
	public static void noteAttack(net.minecraft.entity.Entity t) {
		if (!(t instanceof EntityPlayer)) return;
		EntityPlayer p = (EntityPlayer) t;
		if (p.hurtTime > 0) return; // still in hurt time: no damage anyway, proves nothing
		if (!isShield(p.getHeldItemOffhand()) && !isShield(p.getHeldItemMainhand())) return;
		pendingHits.add(new int[] { p.getEntityId(), p.hurtTime, clientTicks });
	}

	/** Every tick, even when ShieldView is off (the stun modules use this too). */
	public static void tick() {
		clientTicks++;
		if (mc.world == null) {
			blockedAt.clear();
			disabledUntil.clear();
			blockingSinceTick.clear();
			pendingHits.clear();
			return;
		}
		// hits that didn't make a shield holder flinch: they blocked it
		for (int i = pendingHits.size() - 1; i >= 0; i--) {
			int[] h = pendingHits.get(i);
			net.minecraft.entity.Entity e = mc.world.getEntityByID(h[0]);
			if (!(e instanceof EntityLivingBase)) {
				pendingHits.remove(i);
				continue;
			}
			if (((EntityLivingBase) e).hurtTime > 0) { // it hurt: not blocking
				pendingHits.remove(i);
			} else if (clientTicks - h[2] >= 4) { // a ping later and still no flinch
				if (!blockedAt.containsKey(h[0])) blockedAt.put(h[0], System.currentTimeMillis());
				pendingHits.remove(i);
			}
		}
		// how long the server's "using item" info has said each player is blocking
		java.util.HashMap<Integer, Integer> next = new java.util.HashMap<Integer, Integer>();
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || metaHand(p) == null) continue;
			Integer since = blockingSinceTick.get(p.getEntityId());
			next.put(p.getEntityId(), since == null ? clientTicks : since);
		}
		blockingSinceTick.clear();
		blockingSinceTick.putAll(next);
		if (blockedAt.size() > 200) blockedAt.clear();
		if (stunStart.size() > 200) stunStart.clear();
		if (disabledUntil.size() > 200) disabledUntil.clear();
	}

	/** Milliseconds left on their shield stun, or 0. */
	public static long stunLeftMs(net.minecraft.entity.Entity e) {
		Long u = disabledUntil.get(e.getEntityId());
		return u == null ? 0 : Math.max(0, u - System.currentTimeMillis());
	}

	/** Entities whose shield broke after {@code since} (ms), for modules that act on every stun. */
	public static java.util.List<net.minecraft.entity.Entity> stunsSince(long since) {
		java.util.List<net.minecraft.entity.Entity> out = new java.util.ArrayList<net.minecraft.entity.Entity>();
		if (mc.world == null) return out;
		for (java.util.Map.Entry<Integer, Long> en : stunStart.entrySet()) {
			if (en.getValue() <= since) continue;
			net.minecraft.entity.Entity e = mc.world.getEntityByID(en.getKey());
			if (e != null && e.isEntityAlive()) out.add(e);
		}
		return out;
	}

	private static boolean disabled(EntityLivingBase e) {
		Long u = disabledUntil.get(e.getEntityId());
		return u != null && System.currentTimeMillis() < u;
	}

	private static boolean recentlyBlocked(EntityLivingBase e) {
		Long t = blockedAt.get(e.getEntityId());
		return t != null && System.currentTimeMillis() - t < EVIDENCE_MS;
	}

	/**
	 * Blocking for real, so an axe hit now disables the shield: either a hit
	 * on them was just blocked, or the server has said they're blocking for 5+ ticks.
	 */
	public static boolean readyToStun(EntityLivingBase e) {
		if (blockingHand(e) == null) return false;
		if (recentlyBlocked(e)) return true;
		Integer since = blockingSinceTick.get(e.getEntityId());
		return since != null && clientTicks - since >= 5;
	}

	/**
	 * The hand someone is blocking with (right-clicking a shield, or a sword
	 * if "Count sword blocking" is on), or null when they aren't blocking.
	 * Uses the server's "using item" info, plus hits on them that were just
	 * blocked; nothing while their shield is disabled by an axe.
	 */
	public static EnumHand blockingHand(EntityLivingBase e) {
		if (disabled(e)) return null;
		EnumHand h = metaHand(e);
		if (h != null) return h;
		if (!recentlyBlocked(e)) return null;
		if (isShield(e.getHeldItemOffhand())) return EnumHand.OFF_HAND;
		if (isShield(e.getHeldItemMainhand())) return EnumHand.MAIN_HAND;
		ShieldView v = INSTANCE;
		if ((v == null || v.swords.getValBoolean()) && isSword(e.getHeldItemMainhand())) return EnumHand.MAIN_HAND;
		return null;
	}

	/** What the server's "using item" info says. */
	private static EnumHand metaHand(EntityLivingBase e) {
		ShieldView v = INSTANCE;
		boolean sw = v == null || v.swords.getValBoolean();
		ItemStack main = e.getHeldItemMainhand(), off = e.getHeldItemOffhand();
		if (e.isHandActive()) {
			EnumHand h = e.getActiveHand();
			ItemStack used = e.getHeldItem(h);
			if (isShield(used)) return h;
			if (sw && isSword(used)) return h;
			if (!InvUtil.isEmpty(used)) return null; // eating, drinking, drawing a bow...
			// the server said "using" but the hand looks empty here: guess from what they hold
			if (isShield(off)) return EnumHand.OFF_HAND;
			if (isShield(main)) return EnumHand.MAIN_HAND;
			return null;
		}
		// older (1.8 style) servers only set the "using an item" entity flag
		if (e instanceof EntityPlayer && e.bcGetFlag(4)) {
			if (isShield(off)) return EnumHand.OFF_HAND;
			if (isShield(main)) return EnumHand.MAIN_HAND;
			if (sw && isSword(main)) return EnumHand.MAIN_HAND;
		}
		return null;
	}

	public static boolean blocking(EntityLivingBase e) {
		return blockingHand(e) != null;
	}

	@Override
	public String command() {
		return "shieldinfo";
	}

	@Override
	public String usage() {
		return ".shieldinfo  (what the client sees about shields of players near you)";
	}

	@Override
	public void onCommand(String[] args) {
		if (!PlayerUtil.inGame()) return;
		int n = 0;
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || mc.player.getDistanceToEntity(p) > 12) continue;
			n++;
			Long b = blockedAt.get(p.getEntityId());
			PlayerUtil.chat("\u00a7b" + p.getName() + "\u00a77: using=" + p.isHandActive() + " hand=" + (p.isHandActive() ? p.getActiveHand() : "-")
					+ " raw=" + p.bcHandStates() + " flag4=" + p.bcGetFlag(4) + " main=" + p.getHeldItemMainhand().getDisplayName()
					+ " off=" + p.getHeldItemOffhand().getDisplayName() + " lastBlockedHit="
					+ (b == null ? "never" : (System.currentTimeMillis() - b) + "ms ago") + " disabled=" + disabled(p)
					+ " \u00a7f=> " + (blockingHand(p) != null ? "\u00a7aBLOCKING" : "\u00a7cnot blocking"));
		}
		if (n == 0) PlayerUtil.chat("No players within 12 blocks");
	}

	/** Which arm the player model should hold up, or null (used by the player renderer). */
	public static EnumHand poseHand(EntityLivingBase e) {
		if (INSTANCE == null || !INSTANCE.isToggled()) return null;
		return blockingHand(e);
	}

	/** Used by the player model to hold blocking shields fully up. */
	public static boolean raised() {
		return INSTANCE != null && INSTANCE.isToggled() && INSTANCE.raise.getValBoolean();
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		// fix stale "item in use" so the shield also switches to its blocking model
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p != mc.player) p.bcRefreshActiveItem();
		}
	}

	@Override
	public void onRender3D(float pt) {
		if (!PlayerUtil.inGame() || !outline.getValBoolean() && !tag.getValBoolean() && !stunTag.getValBoolean()) return;
		double r2 = range.getValDouble() * range.getValDouble();
		RenderUtil.begin3D(2.0F, pt);
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || mc.player.getDistanceSqToEntity(p) > r2) continue;
			long stun = stunLeftMs(p);
			if (stun > 0 && stunTag.getValBoolean()) { // shield broken: a red countdown, the window to hit them
				if (outline.getValBoolean()) RenderUtil.box(RenderUtil.interpBox(p, pt), 0xFFEF4444, true, true);
				double[] pos = RenderUtil.interp(p, pt);
				RenderUtil.label("\u00a7cStunned \u00a7f" + (stun / 100) / 10.0 + "s", pos[0], pos[1] + p.height + 0.75, pos[2]);
				continue;
			}
			if (!blocking(p)) continue;
			if (outline.getValBoolean()) RenderUtil.box(RenderUtil.interpBox(p, pt), COLOR, true, true);
			if (tag.getValBoolean() && !(Nametags.INSTANCE != null && Nametags.INSTANCE.isToggled())) {
				double[] pos = RenderUtil.interp(p, pt);
				RenderUtil.label("§bBlocking", pos[0], pos[1] + p.height + 0.75, pos[2]);
			}
		}
		RenderUtil.end3D();
	}
}
