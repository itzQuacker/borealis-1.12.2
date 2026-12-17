package borealis.client.module.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import borealis.client.util.BlockUtil;
import borealis.client.util.CombatUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.ModernItems;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketEntityAction;
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Respawn anchor macro for crystal PvP: places an anchor, charges it with
 * glowstone and blows it up, then switches back.
 *
 * Trigger:
 *  - On place: place an anchor like normal and the macro takes over.
 *  - Hotkey: press the hotkey and it places the anchor for you (where you look,
 *    or at the best spot next to the nearest enemy) and runs the whole macro.
 *  - Both.
 *  - Auto: does it by itself whenever an enemy is close enough to be hurt.
 *
 * Steps with a delay of 0 ticks run in the same tick, so with everything at 0
 * the whole place / charge / blow up sequence happens at once. If the anchor
 * is still there a moment later (the server missed a click), it charges and
 * sets it off again. "Anchors per press" repeats the whole thing in the same
 * spot for double or triple anchors.
 *
 * Safe mode puts a block (glowstone, obsidian, or whatever you choose) on
 * the side of the anchor facing you before the blast, so the explosion hits
 * that instead of you: on its side when it's level with you (then it's set off
 * through the top), on its top when it's below you (then set off from the far side).
 *
 * Charging and setting off go straight to the server as one packet each (no
 * client-side guessing, so no ghost glowstone blocks), standing you up for
 * that click if you're crouching (crouched, the server would place the
 * glowstone instead of charging the anchor).
 *
 * Silent: every item swap happens and is undone within the same tick, so
 * your hotbar never visibly changes, and look-ats only go to the server.
 *
 * Anchors don't exist in 1.12: through the server's version translation they
 * arrive as obsidian named "1.16 Respawn Anchor", and once placed look like
 * obsidian, so the macro remembers where it put them rather than recognising them.
 *
 * On place catches every anchor you place (the moment the click goes to the
 * server), so holding right-click, or placing your last anchor, works too.
 * While the macro runs your own right-clicks are held back: a held right-click
 * would otherwise click glowstone or your totem on the anchor out of order.
 * Glowstone in your offhand stops anchors from being set off (the server lets
 * the offhand charge it instead), so the macro tells you rather than failing.
 */
public class AnchorMacro extends Module {

	private final Setting mode = addMode("Mode", "Safe", "Safe", "Normal");
	private final Setting trigger = addMode("Trigger", "On place", "On place", "Hotkey", "Both", "Auto");
	private final Setting hotkey = addBind("Hotkey", net.lax1dude.eaglercraft.KeyboardConstants.KEY_R);
	private final Setting holdRepeat = addCheck("Hotkey: repeat while held", false);
	private final Setting hotkeySpot = addMode("Hotkey: place at", "Where I look", "Where I look", "Best spot near enemy");
	private final Setting perPress = addSlider("Anchors per press", 1, 1, 3, true);
	private final Setting placeDelay = addSlider("Delay: place -> charge (ticks)", 0, 0, 10, true);
	private final Setting chargeDelay = addSlider("Delay: charge -> next (ticks)", 0, 0, 10, true);
	private final Setting shieldDelay = addSlider("Delay: wall -> blow up (ticks)", 0, 0, 10, true);
	private final Setting switchDelay = addSlider("Switch back ticks", 0, 0, 10, true);
	private final Setting retryAfter = addSlider("Retry after ticks (0 = off)", 8, 0, 20, true);
	private final Setting shieldBlock = addMode("Safe: shield block", "Glowstone", "Glowstone", "Obsidian", "Any block");
	private final Setting detonator = addMode("Blow up with", "Auto", "Auto", "Totem", "Sword", "Empty hand", "Any non-block");
	private final Setting needTarget = addCheck("Only with a player nearby", false);
	private final Setting targetRange = addSlider("Nearby range", 8, 3, 16, false);
	private final Setting minHealth = addSlider("Don't blow up below health", 0, 0, 20, true);
	private final Setting noSuicide = addCheck("Don't blow up if it would kill me", true);
	private final Setting autoRange = addSlider("Auto: enemy within blocks", 6, 3, 10, false);
	private final Setting autoDelay = addSlider("Auto: ticks between anchors", 10, 2, 60, true);
	private final Setting autoMinDamage = addSlider("Auto: min damage to them", 6, 1, 20, true);
	private final Setting autoMaxSelf = addSlider("Auto: max damage to me", 8, 0, 20, true);
	private final Setting autoHolding = addCheck("Auto: only holding anchor / glowstone", true);
	private final Setting refill = addCheck("Refill hotbar from inventory", true);
	private final Setting switchBack = addCheck("Switch back", true);
	private final Setting silent = addCheck("Silent (no visible switching)", false);
	private final Setting rotate = addCheck("Look at the anchor (server-side)", true);
	private final Setting swing = addCheck("Swing arm", true);
	private final Setting showSpot = addCheck("Show the anchor spot", true);
	private final Setting warn = addCheck("Tell me when items are missing", true);
	private final Setting report = addCheck("Say what happened in chat", false);

	/** A place an anchor can go: the block it's placed against, and the face clicked. */
	private static final class Spot {
		BlockPos pos, support;
		EnumFacing face;
		float score;
	}

	private static final EnumFacing[] SUPPORT_ORDER = { EnumFacing.DOWN, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST,
			EnumFacing.EAST, EnumFacing.UP };

	private BlockPos anchor;
	private int stage, wait, restoreSlot = -1, timeout;
	private int left, retries, confirmTicks, autoCooldown, refillWait;
	private boolean useWasDown, hotkeyWasDown, shieldPlaced, netherWarned;
	/** Our own clicks are going out (not yours). */
	private boolean sending;
	/** Where an anchor you just placed goes (seen as the click left for the server). */
	private BlockPos placedByYou;
	/** Anchors you placed while it was busy with another: done next, in order. */
	private final java.util.ArrayDeque<BlockPos> queued = new java.util.ArrayDeque<BlockPos>();

	/** An anchor that's been set off: checked until it's gone, clicked again if the server missed it. */
	private static final class Watch {
		BlockPos pos;
		int age, retries;
		String trace;
		EnumFacing face;
	}

	private final List<Watch> watching = new ArrayList<Watch>();
	/** What this run did, for the chat report. */
	private final StringBuilder trace = new StringBuilder();
	/** Anchors this macro has placed that are (as far as we know) still standing. */
	private final Set<BlockPos> mine = new LinkedHashSet<BlockPos>();

	public AnchorMacro() {
		super("AnchorMacro", "Places, charges and blows up respawn anchors: on place, on a hotkey or automatically", Category.COMBAT);
	}

	// ---- items ---------------------------------------------------------------------------

	private static boolean isAnchor(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		if ("respawn_anchor".equals(ModernItems.idOf(s))) return true;
		return s.hasDisplayName() && s.getDisplayName().toLowerCase().contains("respawn anchor");
	}

	private static boolean isGlowstone(ItemStack s) {
		if (InvUtil.isEmpty(s) || s.getItem() != Item.getItemFromBlock(Blocks.GLOWSTONE) || isAnchor(s)) return false;
		// newer blocks shown as glowstone (Shroomlight arrives as "1.16 Shroomlight") don't charge anchors
		String id = ModernItems.idOf(s);
		if (id != null && !id.equals("glowstone")) return false;
		return !(s.hasDisplayName() && net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(s.getDisplayName()).matches("^1\\.\\d+.*"));
	}

	private static boolean isTotem(ItemStack s) {
		return !InvUtil.isEmpty(s) && s.getItem() == Items.TOTEM_OF_UNDYING;
	}

	private int slot(java.util.function.Predicate<ItemStack> p) {
		for (int i = 0; i < 9; i++) if (p.test(mc.player.inventory.getStackInSlot(i))) return i;
		return -1;
	}

	/**
	 * Like {@link #slot}, but when the hotbar has none and the inventory does, moves a stack
	 * into a free hotbar slot (it's usable a couple of ticks later).
	 */
	private int slotOrRefill(java.util.function.Predicate<ItemStack> p) {
		int s = slot(p);
		if (s >= 0 || !refill.getValBoolean() || refillWait > 0) return s;
		int free = slot(InvUtil::isEmpty);
		if (free < 0) return -1;
		for (int i = 9; i < 36; i++) {
			if (p.test(mc.player.inventory.getStackInSlot(i))) {
				InvUtil.swapSlots(i, 36 + free);
				refillWait = 3;
				return -2; // on its way
			}
		}
		return -1;
	}

	private int shieldSlot() {
		String m = shieldBlock.getValString();
		if (m.equals("Obsidian")) {
			int o = slot(s -> !InvUtil.isEmpty(s) && s.getItem() == Item.getItemFromBlock(Blocks.OBSIDIAN));
			return o >= 0 ? o : slot(AnchorMacro::isGlowstone);
		}
		if (m.equals("Any block")) {
			int o = slot(s -> !InvUtil.isEmpty(s) && s.getItem() instanceof ItemBlock && !isAnchor(s)
					&& ((ItemBlock) s.getItem()).getBlock().getDefaultState().isFullCube());
			return o >= 0 ? o : slot(AnchorMacro::isGlowstone);
		}
		return slot(AnchorMacro::isGlowstone);
	}

	/** Something to blow it up with: not glowstone (that would just charge it again), not an anchor. */
	private int detonatorSlot() {
		String m = detonator.getValString();
		java.util.function.Predicate<ItemStack> sword = s -> !InvUtil.isEmpty(s) && s.getItem() instanceof net.minecraft.item.ItemSword;
		java.util.function.Predicate<ItemStack> nonBlock = s -> !isGlowstone(s) && !isAnchor(s)
				&& !(!InvUtil.isEmpty(s) && s.getItem() instanceof ItemBlock);
		int r = -1;
		if (m.equals("Totem")) r = slot(AnchorMacro::isTotem);
		else if (m.equals("Sword")) r = slot(sword);
		else if (m.equals("Empty hand")) r = slot(InvUtil::isEmpty);
		if (r >= 0) return r;
		if (!m.equals("Any non-block")) { // Auto, or the chosen one isn't there
			r = slot(AnchorMacro::isTotem);
			if (r < 0) r = slot(sword);
		}
		return r >= 0 ? r : slot(nonBlock);
	}

	private int ticks(Setting s) {
		return (int) s.getValDouble();
	}

	private boolean hotkeyDown() {
		return Setting.isDown(hotkey.getKey());
	}

	private void say(String what) {
		if (report.getValBoolean()) PlayerUtil.chat(what);
	}

	private void missing(String what) {
		if (warn.getValBoolean()) PlayerUtil.chat("§cAnchorMacro: " + what);
	}

	// ---- damage estimate --------------------------------------------------------------------

	/**
	 * Roughly how much an anchor blowing up at {@code p} would hurt {@code e} (in half hearts,
	 * Normal difficulty), after armour, Protection / Blast Protection and Resistance.
	 * {@code exposure} below 0 means "work out how much of them is behind cover".
	 */
	private static float anchorDamage(BlockPos p, EntityLivingBase e, float exposure) {
		Vec3d c = new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
		double dist = Math.sqrt(e.getDistanceSq(c.xCoord, c.yCoord, c.zCoord)) / 10.0; // power 5: reaches 10 blocks
		if (dist > 1) return 0;
		double seen = exposure >= 0 ? exposure : mc.world.getBlockDensity(c, e.getEntityBoundingBox());
		double impact = (1 - dist) * seen;
		float dmg = (float) ((impact * impact + impact) / 2 * 7 * 10 + 1);
		float tough = 0;
		try {
			tough = (float) e.getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS).getAttributeValue();
		} catch (RuntimeException ex) {
			// not known for this entity
		}
		dmg = CombatRules.getDamageAfterAbsorb(dmg, e.getTotalArmorValue(), tough);
		if (e.isPotionActive(MobEffects.RESISTANCE)) {
			dmg *= Math.max(0, 1 - (e.getActivePotionEffect(MobEffects.RESISTANCE).getAmplifier() + 1) * 0.2F);
		}
		int epf = EnchantmentHelper.getEnchantmentModifierDamage(e.getArmorInventoryList(),
				DamageSource.causeExplosionDamage((EntityLivingBase) null));
		if (epf > 0) dmg = CombatRules.getDamageAfterMagicAbsorb(dmg, epf);
		return Math.max(0, dmg);
	}

	private float myHealth() {
		return mc.player.getHealth() + mc.player.getAbsorptionAmount();
	}

	// ---- where to put it ----------------------------------------------------------------------

	/** A solid block next to {@code p} that an anchor can be placed against, within reach. */
	private Spot support(BlockPos p) {
		Vec3d eyes = BlockUtil.eyes();
		for (EnumFacing f : SUPPORT_ORDER) {
			BlockPos n = p.offset(f);
			IBlockState s = mc.world.getBlockState(n);
			if (s.getMaterial().isReplaceable() || BlockUtil.isInteractive(s.getBlock())) continue;
			EnumFacing side = f.getOpposite();
			double hx = n.getX() + 0.5 + side.getFrontOffsetX() * 0.5, hy = n.getY() + 0.5 + side.getFrontOffsetY() * 0.5,
					hz = n.getZ() + 0.5 + side.getFrontOffsetZ() * 0.5;
			if (eyes.squareDistanceTo(hx, hy, hz) > BlockUtil.REACH * BlockUtil.REACH) continue;
			Spot sp = new Spot();
			sp.pos = p;
			sp.support = n;
			sp.face = side;
			return sp;
		}
		return null;
	}

	private boolean free(BlockPos p) {
		return mc.world.getBlockState(p).getMaterial().isReplaceable() && mc.world.checkNoEntityCollision(new AxisAlignedBB(p));
	}

	/**
	 * The best place for an anchor against {@code t}: next to them, in your reach, hurting them
	 * as much and you as little as possible. Null if nowhere is worth it.
	 */
	private Spot bestSpot(final EntityLivingBase t, float minDamage, float maxSelf) {
		BlockPos c = new BlockPos(t.posX, t.posY, t.posZ);
		List<BlockPos> near = new ArrayList<BlockPos>();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos p = c.add(dx, dy, dz);
					if (!BlockUtil.inReach(p) || !free(p)) continue;
					if (anchorDamage(p, t, 1) < minDamage) continue; // too far even with a clear line
					near.add(p);
				}
			}
		}
		// the real damage needs ray traces, so only do it for the dozen closest to them
		Collections.sort(near, new Comparator<BlockPos>() {
			public int compare(BlockPos a, BlockPos b) {
				return Double.compare(t.getDistanceSqToCenter(a), t.getDistanceSqToCenter(b));
			}
		});
		boolean safe = mode.getValString().equals("Safe");
		boolean totem = isTotem(mc.player.getHeldItemOffhand()) || slot(AnchorMacro::isTotem) >= 0;
		Spot best = null;
		for (int i = 0; i < near.size() && i < 12; i++) {
			BlockPos p = near.get(i);
			Spot sp = support(p);
			if (sp == null) continue;
			float them = anchorDamage(p, t, -1);
			if (them < minDamage) continue;
			float me = anchorDamage(p, mc.player, -1) * (safe ? 0.4F : 1F); // the shield takes most of it
			if (me > maxSelf) continue;
			if (noSuicide.getValBoolean() && !totem && me >= myHealth()) continue;
			sp.score = them - me * 0.8F;
			if (best == null || sp.score > best.score) best = sp;
		}
		return best;
	}

	// ---- triggers -----------------------------------------------------------------------------

	/** Safety checks before starting. */
	private boolean allowed() {
		if (mc.player.dimension == -1) { // anchors work as respawn points in the Nether: they don't blow up
			if (!netherWarned) missing("anchors don't blow up in the Nether");
			netherWarned = true;
			return false;
		}
		netherWarned = false;
		if (needTarget.getValBoolean() && CombatUtil.target(targetRange.getValDouble(), 360, true, true) == null) return false;
		return true;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) {
			useWasDown = hotkeyWasDown = false;
			return;
		}
		if (refillWait > 0) refillWait--;
		if (autoCooldown > 0) autoCooldown--;
		forget();
		boolean use = mc.gameSettings.keyBindUseItem.isKeyDown();
		String trig = trigger.getValString();
		boolean auto = trig.equals("Auto");
		boolean onPlace = !trig.equals("Hotkey"), onKey = !trig.equals("On place");
		boolean key = onKey && hotkeyDown();
		if (placedByYou != null) {
			if (onPlace) queued.add(placedByYou);
			placedByYou = null;
		}
		watch();
		if (stage == 0) {
			// placed by you (seen when the click went to the server)
			if (onPlace && !queued.isEmpty() && allowed()) {
				start(queued.poll());
			}
			// hotkey: place one from the hotbar
			else if (key && (!hotkeyWasDown || holdRepeat.getValBoolean()) && allowed()) {
				hotkeyPressed();
			}
			// auto: an enemy is close enough
			else if (auto && autoCooldown == 0 && allowed()) {
				autoPlace();
			}
		}
		useWasDown = use;
		hotkeyWasDown = key;
		if (stage == 0) return;
		// a held right-click on the anchor it's working on would click glowstone or your totem on it
		// client-side (ghost blocks, or real glowstone out of order): held off for just that
		RayTraceResult over = mc.objectMouseOver;
		if (stage < 5 && over != null && over.typeOfHit == RayTraceResult.Type.BLOCK && over.getBlockPos().equals(anchor)
				&& mc.rightClickDelayTimer < 1) mc.rightClickDelayTimer = 1;
		if (wait > 0 && --wait > 0) return;
		// steps with no delay between them run in the same tick, and so does the next anchor you placed
		for (int guard = 0; guard < 24; guard++) {
			if (stage == 0) {
				if (queued.isEmpty() || !onPlace || !allowed()) break;
				start(queued.poll());
			}
			if (!step()) {
				if (stage == 0) continue; // finished: the next queued anchor, if any
				break;
			}
			if (wait > 0) break;
		}
	}

	/** Anchors already set off: gone = it worked; still there after a moment = click it again. */
	private void watch() {
		for (Iterator<Watch> it = watching.iterator(); it.hasNext();) {
			Watch w = it.next();
			if (mc.world.getBlockState(w.pos).getMaterial().isReplaceable()) {
				mine.remove(w.pos);
				say("\u00a7aAnchorMacro: " + w.trace + " > it went off" + (w.retries > 0 ? " (after " + w.retries + " retr" + (w.retries == 1 ? "y" : "ies") + ")" : ""));
				it.remove();
				continue;
			}
			int ra = ticks(retryAfter);
			if (++w.age <= (ra > 0 ? ra : 10)) continue;
			if (ra > 0 && w.retries < 2 && !w.pos.equals(anchor) && retry(w)) {
				w.retries++;
				w.age = 0;
				continue;
			}
			say("\u00a7eAnchorMacro: " + w.trace + " > still there: it didn't go off"
					+ " (is this a 1.16+ server? are you in the Nether? a plugin may block it)");
			it.remove();
		}
	}

	/** The server missed a click: charge it and set it off again (your held item is put back). */
	private boolean retry(Watch w) {
		if (mc.player.getDistanceSqToCenter(w.pos) > 36 || isGlowstone(mc.player.getHeldItemOffhand())) return false;
		int g = slot(AnchorMacro::isGlowstone), d = detonatorSlot();
		if (g < 0 || d < 0) return false;
		int prev = mc.player.inventory.currentItem;
		interact(g, w.pos, facingToMe(w.pos));
		interact(d, w.pos, w.face);
		mc.player.inventory.currentItem = prev;
		mc.playerController.bcSyncHeldItem();
		w.trace += " > again";
		return true;
	}

	@Override
	public boolean onSendPacket(net.minecraft.network.Packet<?> packet) {
		if (sending || !PlayerUtil.inGame()) return false;
		boolean use = packet instanceof net.minecraft.network.play.client.CPacketPlayerTryUseItemOnBlock;
		if (!use) return false;
		net.minecraft.network.play.client.CPacketPlayerTryUseItemOnBlock u = (net.minecraft.network.play.client.CPacketPlayerTryUseItemOnBlock) packet;
		// your click on the anchor it's working on would land out of order
		if (stage != 0 && stage < 5 && u.getPos().equals(anchor)) return true;
		ItemStack held = u.getHand() == EnumHand.MAIN_HAND ? mc.player.getHeldItemMainhand() : mc.player.getHeldItemOffhand();
		if (!isAnchor(held)) return false;
		IBlockState s = mc.world.getBlockState(u.getPos());
		if (!mc.player.isSneaking() && BlockUtil.isInteractive(s.getBlock()) && !mine.contains(u.getPos())) return false; // opens it instead
		// the client hasn't placed it yet: the anchor goes in the clicked block if that's grass/snow, else next to it
		placedByYou = s.getMaterial().isReplaceable() ? u.getPos() : u.getPos().offset(u.getDirection());
		return false;
	}

	/** Drops remembered anchors that are gone or far away. */
	private void forget() {
		if (mine.isEmpty()) return;
		for (Iterator<BlockPos> it = mine.iterator(); it.hasNext();) {
			BlockPos p = it.next();
			if (p.equals(anchor)) continue;
			if (mc.player.getDistanceSqToCenter(p) > 64 * 64 || (mc.world.isBlockLoaded(p) && mc.world.getBlockState(p).getMaterial().isReplaceable())) {
				it.remove();
			}
		}
		while (mine.size() > 12) {
			Iterator<BlockPos> it = mine.iterator();
			it.next();
			it.remove();
		}
	}

	private void hotkeyPressed() {
		RayTraceResult hit = mc.objectMouseOver;
		boolean block = hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK;
		// looking at one of your own unfinished anchors: finish that one
		if (block && mine.contains(hit.getBlockPos())) {
			begin(hit.getBlockPos(), 0);
			stage = 2;
			return;
		}
		if (hotkeySpot.getValString().equals("Best spot near enemy")) {
			EntityLivingBase t = CombatUtil.target(targetRange.getValDouble() + 2, 360, true, false);
			if (t != null) {
				Spot sp = bestSpot(t, 1, 100);
				if (sp != null) {
					placeAt(sp, ticks(perPress) - 1);
					return;
				}
			}
			// nobody close (or no spot): fall back to where you look
		}
		if (!block) return;
		BlockPos p = hit.getBlockPos();
		Spot sp = new Spot();
		if (mc.world.getBlockState(p).getMaterial().isReplaceable()) { // grass, snow layer...: goes in its place
			sp.pos = p;
			sp.support = p.down();
			sp.face = EnumFacing.UP;
		} else {
			sp.pos = p.offset(hit.sideHit);
			sp.support = p;
			sp.face = hit.sideHit;
		}
		if (!mc.world.getBlockState(sp.pos).getMaterial().isReplaceable()
				|| mc.player.getEntityBoundingBox().intersectsWith(new AxisAlignedBB(sp.pos))) {
			return; // no room there
		}
		placeAt(sp, ticks(perPress) - 1);
	}

	private void autoPlace() {
		if (mc.player.isHandActive()) return; // eating, drinking, blocking
		if (autoHolding.getValBoolean()) {
			ItemStack h = mc.player.getHeldItemMainhand();
			if (!isAnchor(h) && !isGlowstone(h)) return;
		}
		EntityLivingBase t = CombatUtil.target(autoRange.getValDouble(), 360, true, false);
		autoCooldown = 2; // looking for a spot costs ray traces: not every tick
		if (t == null) return;
		if (slot(AnchorMacro::isAnchor) < 0 || slot(AnchorMacro::isGlowstone) < 0) {
			// top the hotbar up quietly; no chat spam while idle
			if (slot(AnchorMacro::isAnchor) < 0) slotOrRefill(AnchorMacro::isAnchor);
			else slotOrRefill(AnchorMacro::isGlowstone);
			return;
		}
		Spot sp = bestSpot(t, (float) autoMinDamage.getValDouble(), (float) autoMaxSelf.getValDouble());
		if (sp == null) return;
		if (placeAt(sp, ticks(perPress) - 1)) autoCooldown = ticks(autoDelay);
	}

	/** Places an anchor from the hotbar at the spot and starts the macro on it. */
	private boolean placeAt(Spot sp, int more) {
		int a = slotOrRefill(AnchorMacro::isAnchor);
		if (a < 0) {
			if (a == -1) missing("no respawn anchor in your hotbar");
			return false;
		}
		begin(sp.pos, more);
		boolean sneak = BlockUtil.isInteractive(mc.world.getBlockState(sp.support).getBlock());
		clickWith(a, sp.support, sp.face, sneak);
		return true;
	}

	private void start(BlockPos p) {
		begin(p, ticks(perPress) - 1);
	}

	private void begin(BlockPos p, int more) {
		anchor = p;
		mine.add(p);
		if (restoreSlot < 0) restoreSlot = mc.player.inventory.currentItem;
		stage = 1;
		timeout = 20;
		wait = 0;
		left = Math.max(0, more);
		retries = 0;
		shieldPlaced = false;
		blowFace = EnumFacing.UP;
		trace.setLength(0);
		trace.append("placed");
	}

	// ---- the sequence ---------------------------------------------------------------------------

	/**
	 * Runs the current stage. True = it's done, and the next stage may run in this same tick
	 * (if its delay is 0). False = waiting for something.
	 */
	private boolean step() {
		switch (stage) {
		case 1: // wait until the anchor is placed
			if (mc.world.getBlockState(anchor).getMaterial().isReplaceable()) {
				if (--timeout < 0) { // never showed up (couldn't place there): give up
					say("\u00a7eAnchorMacro: no anchor appeared there (no room, or the server refused it)");
					finish();
				}
				return false;
			}
			stage = 2;
			wait = ticks(placeDelay);
			return true;
		case 2: { // charge it
			int g = slotOrRefill(AnchorMacro::isGlowstone);
			if (g == -2) return false; // coming from the inventory
			if (g < 0) {
				missing("no glowstone in your hotbar");
				finish();
				return false;
			}
			interact(g, anchor, facingToMe(anchor));
			trace.append(" > charged");
			stage = mode.getValString().equals("Safe") ? 3 : 4;
			wait = ticks(chargeDelay);
			return true;
		}
		case 3: { // safe: a wall on the anchor's side facing you (on top of it when it's below you)
			EnumFacing toMe = facingToMe(anchor);
			BlockPos shield = anchor.offset(toMe);
			// it's set off through a side the wall isn't on
			blowFace = toMe == EnumFacing.UP || toMe == EnumFacing.DOWN ? horizontalToMe(anchor).getOpposite() : EnumFacing.UP;
			boolean there = !mc.world.getBlockState(shield).getMaterial().isReplaceable() && !mine.contains(shield);
			boolean canPlace = !there && !mc.player.getEntityBoundingBox().intersectsWith(new AxisAlignedBB(shield));
			int b = shieldSlot();
			if (there) {
				shieldPlaced = true; // something's already in the way
				trace.append(" > already walled");
			} else if (canPlace && b >= 0) {
				clickWith(b, anchor, toMe, true); // sneaking: places against it instead of charging
				shieldPlaced = true;
				trace.append(" > wall");
			} else if (b < 0) {
				missing("no shield block in your hotbar (blowing it up anyway)");
				trace.append(" > no wall (no block)");
			} else {
				trace.append(" > no room for a wall (you're right next to it)");
			}
			stage = 4;
			wait = ticks(shieldDelay);
			return true;
		}
		case 4: { // blow it up (through the top: the side facing you may be walled off now)
			if (myHealth() < minHealth.getValDouble()) {
				missing("health too low, not blowing it up");
				finish();
				return false;
			}
			if (isGlowstone(mc.player.getHeldItemOffhand())) {
				// the server hands the click to your offhand, which charges it instead of setting it off
				missing("glowstone in your offhand stops anchors going off: hold it in the hotbar instead");
				finish();
				return false;
			}
			int d = detonatorSlot();
			if (d < 0) {
				missing("need a non-block item (totem, sword...) or an empty slot in your hotbar to set it off");
				finish();
				return false;
			}
			boolean totem = isTotem(mc.player.getHeldItemOffhand()) || isTotem(mc.player.inventory.getStackInSlot(d));
			if (noSuicide.getValBoolean() && !totem && anchorDamage(anchor, mc.player, shieldPlaced ? 0.25F : 1F) >= myHealth()) {
				missing("that blast would kill you (no totem in hand), not blowing it up");
				finish();
				return false;
			}
			interact(d, anchor, mode.getValString().equals("Safe") ? blowFace : facingToMe(anchor));
			trace.append(" > clicked with ").append(InvUtil.isEmpty(mc.player.inventory.getStackInSlot(d)) ? "empty hand"
					: mc.player.inventory.getStackInSlot(d).getDisplayName());
			if (left > 0) { // the next one goes in the same spot: wait until this one's gone
				stage = 5;
				confirmTicks = 0;
				wait = 0;
				return true;
			}
			// done from your side straight away; whether it went off is checked in the background
			Watch w = new Watch();
			w.pos = anchor;
			w.trace = trace.toString();
			w.face = mode.getValString().equals("Safe") ? blowFace : facingToMe(anchor);
			watching.add(w);
			done();
			return true;
		}
		case 5: { // did it go off?
			boolean gone = mc.world.getBlockState(anchor).getMaterial().isReplaceable();
			int ra = ticks(retryAfter);
			if (gone) {
				say("\u00a7aAnchorMacro: " + trace + " > it went off" + (retries > 0 ? " (after " + retries + " retr" + (retries == 1 ? "y" : "ies") + ")" : ""));
				mine.remove(anchor);
				if (left > 0 && again()) return true;
				done();
				return true;
			}
			if (ra == 0 && left == 0) { // not checking: assume it worked
				done();
				return true;
			}
			if (++confirmTicks > (ra > 0 ? ra : 10)) {
				if (ra > 0 && retries < 2) { // the server missed a click: charge and set it off again
					retries++;
					stage = 2;
					wait = 0;
					return true;
				}
				say("\u00a7eAnchorMacro: " + trace + " > still there: it didn't go off"
						+ " (is this a 1.16+ server? are you in the Nether? a plugin may block it)");
				done();
				return true;
			}
			return false;
		}
		default:
			finish();
			return false;
		}
	}

	private void done() {
		stage = 6;
		wait = ticks(switchDelay);
	}

	/** Double / triple anchor: put the next one where the last one was. */
	private boolean again() {
		Spot sp = support(anchor);
		if (sp == null || !free(anchor)) return false;
		int a = slotOrRefill(AnchorMacro::isAnchor);
		if (a < 0) return false;
		int more = left - 1, keep = restoreSlot;
		begin(anchor, more);
		restoreSlot = keep;
		clickWith(a, sp.support, sp.face, BlockUtil.isInteractive(mc.world.getBlockState(sp.support).getBlock()));
		return true;
	}

	/** Where Safe mode sets it off from (the wall's on another side). */
	private EnumFacing blowFace = EnumFacing.UP;

	/** The side of the block facing you, ignoring height. */
	private EnumFacing horizontalToMe(BlockPos p) {
		double dx = mc.player.posX - (p.getX() + 0.5), dz = mc.player.posZ - (p.getZ() + 0.5);
		return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? EnumFacing.EAST : EnumFacing.WEST) : (dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
	}

	/** The side of the block that faces you (horizontal if you're about level with it). */
	private EnumFacing facingToMe(BlockPos p) {
		double dx = mc.player.posX - (p.getX() + 0.5), dz = mc.player.posZ - (p.getZ() + 0.5);
		double dy = mc.player.posY + mc.player.getEyeHeight() - (p.getY() + 0.5);
		if (Math.abs(dy) > Math.max(Math.abs(dx), Math.abs(dz)) * 1.5) return dy > 0 ? EnumFacing.UP : EnumFacing.DOWN;
		return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? EnumFacing.EAST : EnumFacing.WEST) : (dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
	}

	/**
	 * Right-clicks the anchor with the item in a hotbar slot (charging or setting it off).
	 *
	 * The packet goes straight to the server: the normal right-click would let this
	 * 1.12 client "predict" what happens, and since it doesn't know anchors it predicts
	 * glowstone being placed next to it, leaving ghost blocks (which also fooled Safe
	 * mode into thinking a wall was already there). And if you're crouching the server
	 * treats the click as "place a block" instead of using the anchor, so for this one
	 * click you're stood up, then crouched again.
	 */
	private void interact(int slot, BlockPos p, EnumFacing face) {
		sending = true;
		try {
			interact0(slot, p, face);
		} finally {
			sending = false;
		}
	}

	private void interact0(int slot, BlockPos p, EnumFacing face) {
		int prev = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = slot;
		mc.playerController.bcSyncHeldItem();
		float hx = 0.5F + face.getFrontOffsetX() * 0.5F, hy = 0.5F + face.getFrontOffsetY() * 0.5F, hz = 0.5F + face.getFrontOffsetZ() * 0.5F;
		if (rotate.getValBoolean()) {
			float[] rot = PlayerUtil.rotationsTo(new Vec3d(p.getX() + hx, p.getY() + hy, p.getZ() + hz));
			PlayerUtil.sendRotation(rot[0], rot[1]);
		}
		boolean crouching = mc.player.isSneaking();
		if (crouching) mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.STOP_SNEAKING));
		mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketPlayerTryUseItemOnBlock(p, face, EnumHand.MAIN_HAND, hx, hy, hz));
		if (crouching) mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.START_SNEAKING));
		if (swing.getValBoolean()) {
			if (!silent.getValBoolean()) mc.player.swingArm(EnumHand.MAIN_HAND);
			else mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketAnimation(EnumHand.MAIN_HAND));
		}
		if (rotate.getValBoolean()) PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
		if (silent.getValBoolean()) {
			mc.player.inventory.currentItem = prev;
			mc.playerController.bcSyncHeldItem();
		}
	}

	/** Uses the item in a hotbar slot on the block (silently: swapped back before the frame is drawn). */
	private void clickWith(int slot, BlockPos p, EnumFacing face, boolean sneak) {
		int prev = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = slot;
		sending = true;
		try {
			click(p, face, sneak);
		} finally {
			sending = false;
		}
		if (silent.getValBoolean()) mc.player.inventory.currentItem = prev;
	}

	/** Right-clicks a face of the block. */
	private void click(BlockPos p, EnumFacing face, boolean sneak) {
		Vec3d hit = new Vec3d(p.getX() + 0.5 + face.getFrontOffsetX() * 0.5, p.getY() + 0.5 + face.getFrontOffsetY() * 0.5,
				p.getZ() + 0.5 + face.getFrontOffsetZ() * 0.5);
		if (rotate.getValBoolean()) {
			float[] rot = PlayerUtil.rotationsTo(hit);
			PlayerUtil.sendRotation(rot[0], rot[1]);
		}
		boolean wasSneaking = mc.player.isSneaking();
		if (sneak && !wasSneaking) mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.START_SNEAKING));
		mc.playerController.processRightClickBlock(mc.player, mc.world, p, face, hit, EnumHand.MAIN_HAND);
		if (sneak && !wasSneaking) mc.player.connection.sendPacket(new CPacketEntityAction(mc.player, CPacketEntityAction.Action.STOP_SNEAKING));
		if (swing.getValBoolean()) {
			if (!silent.getValBoolean()) mc.player.swingArm(EnumHand.MAIN_HAND);
			else mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketAnimation(EnumHand.MAIN_HAND)); // server-side swing only
		}
		if (rotate.getValBoolean()) PlayerUtil.sendRotation(mc.player.rotationYaw, mc.player.rotationPitch);
	}

	private void finish() {
		if (switchBack.getValBoolean() && restoreSlot >= 0 && !silent.getValBoolean()) mc.player.inventory.currentItem = restoreSlot;
		restoreSlot = -1;
		stage = 0;
		anchor = null;
		left = 0;
	}

	@Override
	public void onDisable() {
		if (mc.player != null && stage != 0) finish();
		mine.clear();
		queued.clear();
		watching.clear();
	}

	@Override
	public void onWorldChange() {
		placedByYou = null;
		queued.clear();
		watching.clear();
		mine.clear();
		stage = 0;
		anchor = null;
		restoreSlot = -1;
	}

	@Override
	public void onRender3D(float pt) {
		if (!showSpot.getValBoolean() || (anchor == null && mine.isEmpty())) return;
		RenderUtil.begin3D(2F, pt);
		for (BlockPos p : mine) {
			if (!p.equals(anchor)) RenderUtil.box(new AxisAlignedBB(p).expandXyz(0.003), 0x90FFFFFF, false);
		}
		if (anchor != null) RenderUtil.box(new AxisAlignedBB(anchor).expandXyz(0.004), 0xFF000000 | (Theme.accent() & 0xFFFFFF), true);
		RenderUtil.end3D();
	}

	@Override
	public String getInfo() {
		String t = trigger.getValString();
		String extra = t.equals("On place") ? "" : t.equals("Auto") ? " Auto" : " " + (t.equals("Hotkey") ? "" : "+") + Setting.keyName(hotkey.getKey());
		return (silent.getValBoolean() ? "Silent " : "") + mode.getValString() + extra
				+ (ticks(perPress) > 1 ? " x" + ticks(perPress) : "");
	}
}
