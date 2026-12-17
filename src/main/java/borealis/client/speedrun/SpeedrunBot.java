package borealis.client.speedrun;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.util.CommandModule;
import borealis.client.util.PlayerUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.block.Block;
import net.minecraft.entity.monster.IMob;
import net.minecraft.block.BlockEndPortalFrame;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Plays survival for you from a fresh world to the ender dragon, as fast as it can: wood,
 * stone, iron, diamonds, a nether portal from a lava pool, blaze rods at a fortress, ender
 * pearls from endermen, eyes of ender, the stronghold, then the dragon.
 *
 * It "knows the seed": the fortress and stronghold come from your world (/speedrun), and with
 * "Knows the world" on it also sees ores and lava in loaded chunks. Singleplayer only.
 */
public class SpeedrunBot extends Module implements CommandModule {

	public static SpeedrunBot INSTANCE;

	public final Setting knows = addCheck("Knows the world", true);
	public final Setting rods = addSlider("Blaze rods", 7, 6, 8, true);
	public final Setting showHud = addCheck("Show HUD", true);
	public final Setting showPath = addCheck("Show path", true);
	public final Setting pauseOnKey = addCheck("Pause when you move", true);
	public final Setting respawn = addCheck("Respawn by itself", true);
	public final Setting beds = addSlider("Beds for the dragon", 6, 0, 10, true);
	public final Setting sprintJump = addCheck("Sprint-jump", true);
	public final Setting newWorlds = addCheck("New world on a bad spawn", true);
	public final Setting maxWorlds = addSlider("Most new worlds", 10, 1, 30, true);
	public final Setting pearlSource = addMode("Nether pearls", "Nearest", "Nearest", "Bastion", "Warped forest");

	/** Folder names of the worlds the bot makes itself (only those are ever deleted). */
	static final String BOT_WORLD = "speedrunbot-";

	private final Bot bot = new Bot();

	// run state
	private int runTicks, deaths, deadTicks, pauseTicks, lastDim = 99, junkTick;
	private boolean finished, usedContainer, dead;
	private String stage = "", lastStage = "";
	private final Map<String, Integer> splits = new LinkedHashMap<String, Integer>();

	// what the server told us
	private List<BlockPos> frames;
	private BlockPos strongholdArea, fortress;
	private boolean fortressExact, strongholdNone, fortressNone;
	private String asking;
	private int askedAt;

	// places
	private BlockPos netherPortal;

	public SpeedrunBot() {
		super("SpeedrunBot", "Beats survival for you, wood to dragon, as fast as it can (singleplayer; .speedrun)", Category.MISC);
		INSTANCE = this;
	}

	// ---- module ---------------------------------------------------------------------------

	@Override
	public void onEnable() {
		if (mc.player != null && !mc.isSingleplayer()) {
			PlayerUtil.chat("\u00a7cSpeedrunBot only plays in singleplayer");
			resetToggleSilently();
			return;
		}
		if (finished) resetRun();
		lastDim = 99;
		if (mc.player != null && mc.playerController.isInCreativeMode()) PlayerUtil.chat("\u00a7eSpeedrunBot is made for survival (you're in creative)");
	}

	@Override
	public void onDisable() {
		if (mc.player != null) {
			bot.reset();
			bot.craft.close();
		}
	}

	@Override
	public void onWorldChange() {
		bot.reset();
		bot.skip.clear();
		bot.skipItems.clear();
		if (isToggled() && mc.player != null && !mc.isSingleplayer()) setToggled(false);
	}

	@Override
	public String getInfo() {
		return finished ? "done " + time(runTicks) : time(runTicks);
	}

	private void resetRun() {
		runTicks = 0;
		deaths = 0;
		finished = false;
		splits.clear();
		frames = null;
		strongholdArea = null;
		fortress = null;
		fortressExact = false;
		strongholdNone = false;
		fortressNone = false;
		asking = null;
		netherPortal = null;
		portalSite = null;
		droppedSites.clear();
		pitG = -1;
		pitTried = false;
		pitStone = false;
		pitResync = -1000;
		bedsGaveUp = false;
		bedsStart = -1;
		bedsBlown = 0;
		route = 0;
		barters = 0;
		owPortal = null;
		shortcutTries = 0;
		obbyRetries = 0;
		shortcutMined = false;
		bastion = null;
		bastionNone = false;
		bastionDone = false;
		bastionTicks = 0;
		bastionTravel = 0;
		bastionStart = 0;
		bastionGold = 0;
		pigWalk = -1;
		warped = null;
		warpedNone = false;
		warpedTicks = 0;
		warpedSpot = null;
		drinkTicks = -1;
		splashThrown = false;
		craftFails = 0;
		craftAwayUntil = 0;
		huntCool = 0;
		foodSearchStart = -1;
		foodSearchCool = 0;
		trapdoorTicks = 0;
		trapdoorsTried = false;
		lostDrop = null;
		spawnChecked = false;
		spawnInfo = null;
		villageDone = false;
		village = null;
		villageStart = -1;
		chest = null;
		looted.clear();
		golemSkip.clear();
		golemId = -1;
		golemBase = null;
		golemLoot = -1;
		emBase = null;
		lastDim = 99;
		bot.skip.clear();
		bot.skipItems.clear();
	}

	@Override
	public void onUpdate() {
		Dig.newTick();
		if (mc.player == null || mc.world == null) return;
		if (!mc.isSingleplayer()) {
			setToggled(false);
			return;
		}
		if (mc.currentScreen instanceof GuiGameOver) {
			bot.reset();
			stage = "dead";
			if (!dead) {
				dead = true;
				diedHere = true;
				deaths++;
				System.out.println("[Speedrun] died " + time(runTicks));
			}
			if (respawn.getValBoolean() && ++deadTicks > 20) {
				mc.player.respawnPlayer();
				mc.displayGuiScreen(null);
				deadTicks = 0;
			}
			return;
		}
		deadTicks = 0;
		if (mc.player.getHealth() > 0) dead = false;
		if (finished) {
			bot.keys.releaseAll();
			return;
		}
		if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiContainer)) {
			bot.keys.release();
			bot.dig.stop();
			return;
		}
		if (pauseOnKey.getValBoolean() && youMove()) {
			if (pauseTicks == 0) {
				bot.reset();
				bot.craft.close();
			}
			pauseTicks = 60;
		}
		if (pauseTicks > 0) {
			pauseTicks--;
			bot.action = "paused (you moved)";
			return;
		}
		if (newRunPending) { // a new world the bot made: a fresh run in it
			newRunPending = false;
			resetRun();
		}
		runTicks++;
		if (runTicks == 1) System.out.println("[Speedrun] world type " + mc.world.getWorldType().getWorldTypeName() + ", sea level " + seaLevel());
		bot.seenOnly = !knows.getValBoolean();
		usedContainer = false;
		tick();
		if (mc.player == null) return; // left the world for a new one
		if (!usedContainer && mc.player.openContainer != mc.player.inventoryContainer) bot.craft.close();
		stallCheck();
		windowCheck();
		if (runTicks % 200 == 0) {
			System.out.println("[Speedrun] status " + time(runTicks) + " dim " + mc.player.dimension + " at " + (int) Math.floor(mc.player.posX) + " "
					+ (int) Math.floor(mc.player.posY) + " " + (int) Math.floor(mc.player.posZ) + " hp " + (int) mc.player.getHealth() + " food "
					+ mc.player.getFoodStats().getFoodLevel() + " | " + stage + ": " + bot.action + " [" + bot.nav.debug() + "] {" + bot.craft.debug() + bot.dig.debug() + " v" + bot.veinBlocks + "}"
					+ " | " + invSummary());
		}
		if (!stage.equals(lastStage)) {
			System.out.println("[Speedrun] stage " + stage + " " + time(runTicks));
			lastStage = stage;
		}
	}

	private boolean windowWasOpen;
	private final java.util.ArrayDeque<Integer> windowOpens = new java.util.ArrayDeque<Integer>();
	private int windowWarnAt = -10000;

	/** A crafting table or furnace window opened over and over (the open-close loop): say so in the log. */
	private void windowCheck() {
		boolean open = mc.player.openContainer != mc.player.inventoryContainer;
		if (open && !windowWasOpen) windowOpens.addLast(runTicks);
		windowWasOpen = open;
		while (!windowOpens.isEmpty() && runTicks - windowOpens.peekFirst().intValue() > 1200) windowOpens.removeFirst();
		if (windowOpens.size() > 8 && runTicks - windowWarnAt > 1200) {
			windowWarnAt = runTicks;
			System.out.println("[Speedrun] a window opened " + windowOpens.size() + " times in a minute (" + stage + ": " + bot.action + ", "
					+ mc.player.openContainer.getClass().getSimpleName() + ", food " + mc.player.getFoodStats().getFoodLevel() + ", hp " + (int) mc.player.getHealth() + ")");
		}
	}

	private BlockPos stallPos;
	private String stallAction;
	private int stallTicks, stallDig;

	/**
	 * Standing in one spot with the same thing on the status line for 30 seconds: print what each
	 * check that can hold the bot still says, once, so a stall can be found from the log.
	 */
	private void stallCheck() {
		BlockPos f = Nav.feet();
		String a = stage + ": " + bot.action;
		int dt = bot.dig.ticks(); // still rising: mining something (a frozen count is part of the stall)
		if (!f.equals(stallPos) || !a.equals(stallAction) || bot.craft.smelting() || dt != stallDig) {
			stallPos = f;
			stallAction = a;
			stallDig = dt;
			stallTicks = 0;
			return;
		}
		if (++stallTicks != 600) return;
		System.out.println("[Speedrun] stalled 30s at " + f.getX() + " " + f.getY() + " " + f.getZ() + " on \"" + a + "\": " + bot.why() + ", water " + mc.player.isInWater()
				+ ", in a block " + mc.player.isEntityInsideOpaqueBlock() + ", threat " + bot.fight.threat() + ", eating " + bot.fight.eating() + ", lagPause " + lagPause
				+ ", lostDrop " + (lostDrop != null) + ", clutch " + (clutchWater != null) + ", drink " + drinkTicks + ", hurtTime " + mc.player.hurtTime
				+ ", container " + mc.player.openContainer.getClass().getSimpleName() + ", screen " + (mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName()));
	}

	private String invSummary() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 36; i++) {
			net.minecraft.item.ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (s == null || s.func_190926_b()) continue;
			if (sb.length() > 0) sb.append(", ");
			String n = Item.REGISTRY.getNameForObject(s.getItem()) == null ? "?" : Item.REGISTRY.getNameForObject(s.getItem()).getResourcePath();
			sb.append(s.func_190916_E()).append(' ').append(n);
		}
		return sb.toString();
	}

	private static boolean youMove() {
		KeyBinding[] ks = { mc.gameSettings.keyBindForward, mc.gameSettings.keyBindBack, mc.gameSettings.keyBindLeft, mc.gameSettings.keyBindRight,
				mc.gameSettings.keyBindJump };
		for (KeyBinding k : ks) {
			int c = k.getKeyCode();
			if (c > 0 && Keyboard.isKeyDown(c)) return true;
		}
		return false;
	}

	private void split(String name) {
		if (splits.containsKey(name)) return;
		splits.put(name, Integer.valueOf(runTicks));
		System.out.println("[Speedrun] split " + name + " " + time(runTicks));
		PlayerUtil.chat("\u00a7b" + name + " \u00a7f" + time(runTicks));
	}

	static String time(int ticks) {
		int tenths = ticks / 2;
		int s = tenths / 10, m = s / 60, h = m / 60;
		String ss = (s % 60 < 10 ? "0" : "") + (s % 60);
		if (h > 0) return h + ":" + (m % 60 < 10 ? "0" : "") + (m % 60) + ":" + ss;
		return m + ":" + ss + "." + (tenths % 10);
	}

	// ---- the brain --------------------------------------------------------------------------

	private void tick() {
		bot.sprintJump = sprintJump.getValBoolean();
		int dim = mc.player.dimension;
		if (dim != lastDim) {
			changedDimension(lastDim, dim);
			lastDim = dim;
		}
		if (asking != null && runTicks - askedAt > 100) asking = null; // no answer: ask again later

		// emergencies first
		if (clutch()) return;
		if (mc.player.isInLava()) {
			bot.action = "getting out of lava";
			bot.dig.stop();
			fireRes(true); // drink while swimming out, if you have one
			// head for the closest spot you can stand on that isn't lava
			BlockPos f = Nav.feet(), best = null;
			double bd = Double.MAX_VALUE;
			for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -1; dy <= 2; dy++) {
				BlockPos c = f.add(dx, dy, dz);
				if (!Nav.solid(c.down()) || Nav.liquid(c) || Nav.liquid(c.up()) || !Nav.passable(c) || !Nav.passable(c.up())) continue;
				double d = dx * dx + dz * dz + dy * dy * 0.5;
				if (d < bd) {
					bd = d;
					best = c;
				}
			}
			if (best != null) Nav.face(best.getX() + 0.5, best.getY() + 1.0, best.getZ() + 0.5);
			bot.keys.forward(true);
			bot.keys.sprint(true);
			bot.keys.jump(true);
			return;
		}
		if (drinkTicks >= 0 && fireRes(false)) return;
		// burning badly in the nether (a ghast's fire, a lava splash): fire resistance if you have it
		if (dim == -1 && mc.player.isBurning() && mc.player.getHealth() < 12 && fireRes(false)) return;
		if (mc.player.isInWater() && !bot.fight.eating() && !bot.nav.crawlWater()) { // (not its own water, swimming into a crawl)
			swimToLand();
			return;
		}
		dryLand = null;
		if (mc.player.isEntityInsideOpaqueBlock()) {
			// the same 8 points the game checks for suffocation: mine whichever block one is in
			BlockPos head = null;
			for (int i = 0; i < 8 && head == null; i++) {
				double x = mc.player.posX + ((i >> 1) % 2 - 0.5F) * mc.player.width * 0.8F;
				double y = mc.player.posY + ((i >> 0) % 2 - 0.5F) * 0.1F + mc.player.getEyeHeight();
				double z = mc.player.posZ + ((i >> 2) % 2 - 0.5F) * mc.player.width * 0.8F;
				BlockPos p = new BlockPos(x, y, z);
				if (mc.world.getBlockState(p).func_191058_s()) head = p;
			}
			if (head != null) {
				bot.keys.release();
				bot.action = "digging out";
				bot.dig.mine(head);
				return;
			}
		}
		if (runTicks % 60 == 1 && mc.player.posY < 64) { // the deep dark: find the sculk to keep away from
			Nav.sculk.clear();
			int y = (int) mc.player.posY;
			Nav.sculk.addAll(Scan.all(new Scan.Want() {
				public boolean is(IBlockState s, BlockPos p) {
					return Nav.isSculk(s.getBlock());
				}
			}, 32, y - 16, y + 16, 200));
		} else if (mc.player.posY >= 64 && !Nav.sculk.isEmpty()) {
			Nav.sculk.clear();
		}
		if (mc.player.dimension == 1 && dodgeBreath()) return;
		if (fleeWarden()) return;
		// a mob on you comes before eating: fight it, or run when too hurt (or it's a creeper about to blow)
		Entity t = bot.fight.threat();
		if (t instanceof EntityEnderman && endermanPillar((EntityEnderman) t, false)) {
			bot.dig.stop();
			return;
		}
		if (t == null && emBase != null && !(stage.equals("Pearls") && endermanNear(32))) leavePillar();
		if (t != null) {
			bot.dig.stop();
			if (bot.fight.shouldRun(t)) {
				bot.fight.stopEating();
				runFrom(t);
				return;
			}
			bot.fight.stopEating();
			bot.action = "fighting " + t.getName();
			bot.fight.attack(t, null);
			return;
		}
		// hurt by nothing you can see (the server lagging behind your digging, so it thinks you're in a wall): let it catch up
		// (magma hurts the same way, but standing still on it is the worst thing to do)
		boolean onMagma = mc.world.getBlockState(new BlockPos(mc.player.posX, mc.player.posY - 0.2, mc.player.posZ)).getBlock() == Blocks.MAGMA;
		if (onMagma) lagPause = 0;
		else if (mc.player.hurtTime == 9 && !mc.player.isBurning() && mc.player.fallDistance < 1 && mc.player.onGround && mc.player.dimension != 1 && !mobClose()) lagPause = 30;
		if (lagPause > 0) {
			lagPause--;
			bot.keys.release();
			bot.dig.stop();
			bot.action = "hurt by nothing: waiting for the server";
			return;
		}
		// a meal the server threw away leaves the client showing more food than there is, and the
		// body then never heals (that needs 18): if health is stuck, believe the server and eat again
		float hpNow = mc.player.getHealth();
		if (hpNow < 20 && hpNow >= lastHp && mc.player.getFoodStats().getFoodLevel() >= 18 && !bot.fight.eating()) {
			if (hpNow > lastHp) healStall = 0;
			else if (++healStall > 400 && bot.inv.count(Inv.FOOD) > 0) {
				healStall = 0;
				System.out.println("[Speedrun] not healing at " + (int) hpNow + " HP: the server must have less food than shown, eating again");
				mc.player.getFoodStats().setFoodLevel(17);
			}
		} else healStall = 0;
		lastHp = hpNow;
		if (bot.fight.eating() ? bot.fight.eat() : (needEat() && bot.fight.eat())) {
			bot.action = "eating";
			return;
		}
		if (++junkTick % 40 == 0 && mc.player.openContainer == mc.player.inventoryContainer) {
			if (!bot.inv.wearArmor()) bot.inv.dropJunk();
		}

		watchLosses();
		if (recoverLost()) return;
		if (dim == -1) nether();
		else if (dim == 1) end();
		else overworld();
	}

	private net.minecraft.entity.item.EntityItem lostDrop;
	private int lostTicks;

	/** Walks back to a tool that got dropped (see watchLosses), for up to 15 seconds. */
	private boolean recoverLost() {
		if (lostDrop == null) return false;
		if (lostDrop.isDead || ++lostTicks > 300 || lostDrop.getDistanceSqToEntity(mc.player) > 400) {
			lostDrop = null;
			return false;
		}
		bot.goNear(new BlockPos(lostDrop.posX, lostDrop.posY, lostDrop.posZ), 1.2, "picking up the dropped " + lostDrop.getEntityItem().getDisplayName());
		return true;
	}

	private static final Item[] TOOLS = { Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE, Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.FLINT_AND_STEEL };
	private final int[] toolsHad = new int[TOOLS.length], toolsWear = new int[TOOLS.length];

	/** Prints when a tool goes missing, with what the bot was doing (a broken tool shows its wear). */
	private void watchLosses() {
		for (int k = 0; k < TOOLS.length; k++) {
			int have = 0, wear = 0;
			for (int i = 0; i < 36; i++) {
				net.minecraft.item.ItemStack s = mc.player.inventory.getStackInSlot(i);
				if (s == null || s.func_190926_b() || s.getItem() != TOOLS[k]) continue;
				have++;
				wear = Math.max(wear, s.getItemDamage());
			}
			if (have < toolsHad[k] && mc.player.getHealth() > 0) {
				// dropped (not worn out)? then it's lying next to you: go back for it
				net.minecraft.entity.item.EntityItem drop = null;
				if (toolsWear[k] < TOOLS[k].getMaxDamage() - 2) {
					for (net.minecraft.entity.Entity e : mc.world.loadedEntityList) {
						if (e instanceof net.minecraft.entity.item.EntityItem && e.getDistanceSqToEntity(mc.player) < 100
								&& ((net.minecraft.entity.item.EntityItem) e).getEntityItem().getItem() == TOOLS[k]) drop = (net.minecraft.entity.item.EntityItem) e;
					}
				}
				System.out.println("[Speedrun] lost " + Item.REGISTRY.getNameForObject(TOOLS[k]) + " (wear " + toolsWear[k] + "/" + TOOLS[k].getMaxDamage()
						+ ") while " + stage + ": " + bot.action + " in " + mc.player.openContainer.getClass().getSimpleName()
						+ (drop != null ? ": it's on the ground, picking it back up" : ""));
				if (drop != null) {
					lostDrop = drop;
					lostTicks = 0;
				}
			}
			toolsHad[k] = have;
			toolsWear[k] = wear;
		}
	}

	private BlockPos dryLand;
	private int dryTicks, wallTicks;
	private final java.util.Set<BlockPos> badLand = new java.util.HashSet<BlockPos>();

	/** In water (the pathfinder only walks on land): swim up and to the nearest dry ground. */
	private void swimToLand() {
		stage = stage.length() == 0 ? "Wood" : stage;
		// running out of air with a roof or a wall in the way: dig up, or through, to get out
		if (mc.player.getAir() < 160) {
			BlockPos head = new BlockPos(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ);
			BlockPos dig = null;
			if (Nav.solid(head.up()) && Nav.breakable(head.up())) dig = head.up();
			else if (mc.player.isCollidedHorizontally) {
				BlockPos front = head.offset(mc.player.getHorizontalFacing());
				if (Nav.solid(front) && Nav.breakable(front)) dig = front;
				else if (Nav.solid(front.down()) && Nav.breakable(front.down())) dig = front.down();
			}
			if (dig != null) {
				bot.keys.release();
				bot.keys.jump(true);
				bot.action = "digging out of the water (air " + mc.player.getAir() / 30 + ")";
				bot.dig.mine(dig);
				return;
			}
			if (dryLand == null || mc.player.getAir() < 100) { // nowhere to swim to: straight up for air
				bot.dig.stop();
				bot.keys.release();
				bot.keys.jump(true);
				mc.player.rotationPitch = -60;
				bot.action = "swimming up for air";
				return;
			}
		}
		// pressed against a bank too high to climb out of: cut a step into it
		if (mc.player.isCollidedHorizontally) wallTicks++;
		else wallTicks = 0;
		if (wallTicks > 60) {
			BlockPos front = new BlockPos(mc.player.posX, mc.player.posY + 0.5, mc.player.posZ).offset(mc.player.getHorizontalFacing());
			for (BlockPos c : new BlockPos[] { front.up(), front.up(2) }) {
				if (Nav.solid(c) && Nav.breakable(c) && !Nav.liquid(c.up())) {
					bot.keys.release();
					bot.action = "cutting a step out of the water";
					bot.dig.mine(c);
					return;
				}
			}
		}
		if (wallTicks <= 60 && swimOn()) return;
		bot.dig.stop();
		if (dryLand == null || ++dryTicks > 300) {
			if (dryLand != null) badLand.add(dryLand);
			int y = (int) mc.player.posY;
			dryLand = Scan.nearest(new Scan.Want() {
				public boolean is(IBlockState s, BlockPos p) {
					if (!Nav.solid(p)) return false;
					BlockPos a = p.up(), b = p.up(2);
					return Nav.passable(a) && Nav.passable(b) && !Nav.liquid(a) && !Nav.liquid(b);
				}
			}, 40, y - 4, y + 5, false, badLand);
			dryTicks = 0;
		}
		bot.keys.jump(true);
		bot.action = "swimming to land";
		if (dryLand == null) {
			bot.keys.forward(true);
			return;
		}
		Nav.face(dryLand.getX() + 0.5, dryLand.getY() + 1.6, dryLand.getZ() + 0.5);
		mc.player.rotationPitch = 0;
		bot.keys.forward(true);
		bot.keys.sprint(false);
	}

	/** A warden nearby: get far away and up, never fight it. */
	private boolean fleeWarden() {
		Entity w = null;
		double bd = 40 * 40;
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof net.minecraft.backport.v1_19.mob.EntityWarden && !e.isDead) {
				double d = mc.player.getDistanceSqToEntity(e);
				if (d < bd) {
					bd = d;
					w = e;
				}
			}
		}
		if (w == null) return false;
		stage = stage.length() == 0 ? "Wood" : stage;
		bot.dig.stop();
		final double wx = w.posX, wz = w.posZ;
		double dx = mc.player.posX - wx, dz = mc.player.posZ - wz, len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
		final BlockPos away = new BlockPos(mc.player.posX + dx / len * 48, mc.player.posY + 24, mc.player.posZ + dz / len * 48);
		bot.action = "running from a warden";
		int g = bot.nav.go("flee" + (away.getX() >> 3) + "," + (away.getZ() >> 3), new Nav.Goal() {
			public boolean reached(BlockPos f) {
				double ax = f.getX() - wx, az = f.getZ() - wz;
				return ax * ax + az * az > 48 * 48;
			}
		}, away);
		if (g == Nav.FAILED) bot.nav.reset();
		return true;
	}

	/** Sprints straight away from a mob until it's well behind you. */
	private void runFrom(Entity e) {
		final double ex = e.posX, ez = e.posZ;
		double dx = mc.player.posX - ex, dz = mc.player.posZ - ez, len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
		final BlockPos away = new BlockPos(mc.player.posX + dx / len * 16, mc.player.posY, mc.player.posZ + dz / len * 16);
		bot.action = "getting away from " + e.getName();
		int g = bot.nav.go("run" + (away.getX() >> 2) + "," + (away.getZ() >> 2), new Nav.Goal() {
			public boolean reached(BlockPos f) {
				double ax = f.getX() - ex, az = f.getZ() - ez;
				return ax * ax + az * az > 14 * 14;
			}
		}, away);
		if (g == Nav.FAILED || bot.nav.gaveUp()) bot.nav.reset();
		if (bot.nav.problem.length() > 0) { // nowhere to go: back off by hand
			Nav.face(mc.player.posX + dx, mc.player.posY + 1.6, mc.player.posZ + dz);
			bot.keys.forward(true);
			bot.keys.sprint(true);
		}
	}

	private boolean needEat() {
		// not going to eat after all (no food, or not hungry by eat()'s measure): leave the crafting
		// table or furnace open. Closing it anyway, with nothing eaten, had the stage open it again the
		// same tick and this close it the next: the window opened and shut over and over
		if (!bot.fight.wantsFood()) return false;
		if (mc.player.openContainer != mc.player.inventoryContainer) {
			int food = mc.player.getFoodStats().getFoodLevel();
			if (food > 10 && mc.player.getHealth() > 10) return false; // finish the crafting first
			bot.craft.close();
		}
		return true;
	}

	private boolean diedHere;
	private int lagPause;
	private int healStall;
	private float lastHp;

	/** A mob (or the dragon) near enough to have hit you, so the hurt wasn't the server lagging. */
	private static boolean mobClose() {
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof IMob && mc.player.getDistanceSqToEntity(e) < 49) return true;
		}
		return false;
	}

	private void changedDimension(int from, int to) {
		bot.reset();
		bot.skip.clear();
		bot.skipItems.clear();
		portalSite = null;
		boolean died = diedHere;
		diedHere = false;
		if (from == 99) return;
		if (to == -1) {
			split("Nether");
			netherPortal = null;
			shortcutMined = false;
		} else if (to == 0 && from == -1 && !died) { // a respawn isn't a way back
			split("Back");
			if (route == 1) {
				route = 3;
				split("Shortcut");
			}
		} else if (to == 1) {
			split("End");
		}
	}

	private void ask(String what) {
		if (asking != null) return;
		asking = what;
		askedAt = runTicks;
		mc.player.sendChatMessage("/speedrun " + what);
	}

	@Override
	public void onChatReceived(String text) {
		String s = text.replaceAll("\u00a7.", "");
		int i = s.indexOf("[Speedrun] ");
		if (i < 0) return;
		String[] w = s.substring(i + 11).trim().split(" ");
		try {
			if (w[0].equals("fortress")) {
				asking = null;
				if (w.length >= 2 && w[1].equals("none")) {
					fortressNone = true;
				} else if (w.length >= 5 && w[1].equals("area")) {
					fortress = new BlockPos(Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]));
					fortressExact = false;
				} else if (w.length >= 4) {
					fortress = new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]));
					fortressExact = true;
				}
			} else if (w[0].equals("bastion")) {
				asking = null;
				if (w.length >= 2 && w[1].equals("none")) bastionNone = true;
				else if (w.length >= 4) bastion = new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]));
			} else if (w[0].equals("warped")) {
				asking = null;
				if (w.length >= 2 && w[1].equals("none")) warpedNone = true;
				else if (w.length >= 3) warped = new BlockPos(Integer.parseInt(w[1]), 64, Integer.parseInt(w[2]));
			} else if (w[0].equals("spawn")) {
				asking = null;
				spawnAnswer(w);
			} else if (w[0].equals("stronghold")) {
				asking = null;
				if (w.length >= 2 && w[1].equals("none")) {
					strongholdNone = true;
				} else if (w.length >= 5 && w[1].equals("area")) {
					strongholdArea = new BlockPos(Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]));
				} else if (w.length >= 3) {
					List<BlockPos> l = new ArrayList<BlockPos>();
					int filled = 0;
					for (String f : w[2].split(";")) {
						String[] c = f.split(",");
						l.add(new BlockPos(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2])));
						if (c.length > 3 && c[3].equals("1")) filled++;
					}
					frames = l;
					framesFilledAtAsk = filled;
					strongholdArea = l.get(0);
				}
			}
		} catch (RuntimeException e) {
			asking = null;
		}
	}

	private int framesFilledAtAsk;

	// ---- what you carry ------------------------------------------------------------------

	private int n(Item i) {
		return bot.inv.count(i);
	}

	private int n(Block b) {
		return bot.inv.count(Inv.block(b));
	}

	/** 0 none, 1 wood, 2 stone, 3 iron, 4 diamond. */
	private int pickTier() {
		if (usable(Items.DIAMOND_PICKAXE)) return 4;
		if (usable(Items.IRON_PICKAXE)) return 3;
		if (usable(Items.STONE_PICKAXE)) return 2;
		if (usable(Items.WOODEN_PICKAXE)) return 1;
		return 0;
	}

	/** Has one of these that isn't about to break (worn-out tools count as gone, so a new one gets made). */
	private boolean usable(Item i) {
		for (int k = 0; k < 36; k++) {
			net.minecraft.item.ItemStack s = mc.player.inventory.getStackInSlot(k);
			if (s == null || s.func_190926_b() || s.getItem() != i) continue;
			if (!s.isItemStackDamageable() || s.getMaxDamage() - s.getItemDamage() > 8) return true;
		}
		return false;
	}

	private boolean hasSword() {
		return usable(Items.STONE_SWORD) || usable(Items.IRON_SWORD) || usable(Items.DIAMOND_SWORD);
	}

	private boolean hasGoodSword() {
		return usable(Items.IRON_SWORD) || usable(Items.DIAMOND_SWORD);
	}

	private boolean hasBucket() {
		return bot.inv.has(Items.BUCKET) || bot.inv.has(Items.WATER_BUCKET) || bot.inv.has(Items.LAVA_BUCKET);
	}

	/** Eyes the portal room still needs (12 until the server has told us). */
	private int eyesNeeded() {
		if (frames == null) return 12;
		int missing = 0;
		boolean any = false;
		for (BlockPos f : frames) {
			if (!mc.world.isBlockLoaded(f, false)) continue;
			IBlockState s = mc.world.getBlockState(f);
			if (s.getBlock() != Blocks.END_PORTAL_FRAME) continue;
			any = true;
			if (!s.getValue(BlockEndPortalFrame.EYE).booleanValue()) missing++;
		}
		return any ? missing : frames.size() - framesFilledAtAsk;
	}

	private boolean rodsDone() {
		if (n(Items.ENDER_EYE) >= eyesNeeded()) return true; // the eyes are made already: no more rods needed
		int have = n(Items.BLAZE_ROD) * 2 + n(Items.BLAZE_POWDER) + n(Items.ENDER_EYE);
		return have >= Math.max(eyesNeeded(), (int) rods.getValDouble() * 2);
	}

	private boolean pearlsDone() {
		return n(Items.ENDER_PEARL) + n(Items.ENDER_EYE) >= eyesNeeded();
	}

	// ---- small jobs that return true while busy ------------------------------------------

	private int craftFails, craftAwayUntil, huntCool, foodSearchStart = -1, foodSearchCool, trapdoorTicks;
	private boolean trapdoorsTried;

	private boolean craft(Craft.Recipe r) {
		if (r.big && !(mc.player.openContainer instanceof net.minecraft.inventory.ContainerWorkbench) && !tableNear()
				&& !bot.inv.has(Item.getItemFromBlock(Blocks.CRAFTING_TABLE)) && planks(4))
			return true;
		if (runTicks < craftAwayUntil) { // couldn't craft here (no room for a table...): move on for a bit first
			bot.explore(-1, "room to craft " + r.name);
			return true;
		}
		usedContainer = true;
		bot.action = "crafting " + r.name;
		int s = bot.craft.make(r, 1);
		if (s == Craft.FAILED) {
			if (++craftFails > 40) {
				craftFails = 0;
				if (bot.craft.canMake(r)) craftAwayUntil = runTicks + 100; // stuck near here: try somewhere else
				else System.out.println("[Speedrun] can't craft " + r.name + ": something's missing");
			}
		} else if (s == Craft.DONE) {
			craftFails = 0;
		}
		return true;
	}

	private boolean planks(int want) {
		if (bot.inv.count(Inv.PLANKS) >= want) return false;
		if (bot.inv.count(Inv.LOG) > 0) return craft(Craft.PLANKS);
		return logs();
	}

	private boolean sticks(int want) {
		if (n(Items.STICK) >= want) return false;
		if (planks(2)) return true;
		return craft(Craft.STICKS);
	}

	private boolean logs() {
		bot.action = "looking for trees";
		if (bot.gather(Scan.LOGS, 64, 45, 255) == Bot.NONE) {
			bot.action = "looking for trees";
			bot.explore(Bot.SURFACE, "trees");
		}
		return true;
	}

	private boolean stone(int want) {
		if (n(Blocks.COBBLESTONE) >= want) return false;
		int y = (int) mc.player.posY;
		if (bot.gather(STONE, 32, y - 24, y + 6) == Bot.NONE) bot.explore(-1, "stone");
		return true;
	}

	/** Plain stone (granite and the rest don't drop cobblestone) or cobblestone. */
	private static final Scan.Want STONE = new Scan.Want() {
		public boolean is(IBlockState s, BlockPos p) {
			Block b = s.getBlock();
			return b == Blocks.COBBLESTONE || b == Blocks.STONE && b.getMetaFromState(s) == 0;
		}
	};

	/** Ore blocks, with the deepslate kind too (modern terrain). */
	private static Scan.Want ore(Block plain, int deepslate) {
		Block[] d = net.minecraft.backport.v1_17.Backport117.DEEPSLATE_ORES;
		Block ds = d != null && d.length > deepslate ? d[deepslate] : null;
		return ds == null ? Scan.blocks(plain) : Scan.blocks(plain, ds);
	}

	/** Iron to smelt: ore blocks (1.12) or raw iron (what ores drop in this client). */
	private static final Inv.Match IRON = new Inv.Match() {
		public boolean is(net.minecraft.item.ItemStack s) {
			Item i = s.getItem();
			if (i == Item.getItemFromBlock(Blocks.IRON_ORE)) return true;
			if (i != null && i == net.minecraft.backport.v1_17.Backport117.RAW_IRON) return true;
			Block[] d = net.minecraft.backport.v1_17.Backport117.DEEPSLATE_ORES;
			return d != null && d[1] != null && i == Item.getItemFromBlock(d[1]);
		}
	};

	private boolean tableNear() {
		int y = (int) mc.player.posY;
		return Scan.nearest(Scan.blocks(Blocks.CRAFTING_TABLE), 6, y - 3, y + 3, false, null) != null;
	}

	private boolean furnaceNear() {
		int y = (int) mc.player.posY;
		return Scan.nearest(Scan.blocks(Blocks.FURNACE, Blocks.LIT_FURNACE), 6, y - 3, y + 3, false, null) != null;
	}

	/** Fuel for n smelts: coal, else wood. */
	private boolean fuel(int items) {
		double have = n(Items.COAL) * 8 + bot.inv.count(Inv.PLANKS) * 1.5 + bot.inv.count(Inv.LOG) * 1.5;
		if (have >= items) return false;
		int y = (int) mc.player.posY;
		if (bot.gather(ore(Blocks.COAL_ORE, 0), 32, y - 30, y + 30) != Bot.NONE) {
			bot.action = "getting coal";
			return true;
		}
		return logs();
	}

	private boolean huntAnimal(double range) {
		Entity best = null;
		double bd = range * range;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityCow || e instanceof EntityPig || e instanceof EntitySheep || e instanceof EntityRabbit
					|| e instanceof net.minecraft.backport.v1_16.mob.EntityHoglin)) continue; // hoglins: the nether's pork
			if (e.isDead || ((EntityLivingBase) e).getHealth() <= 0 || e.isInWater()) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			if (d < bd && Math.abs(e.posY - mc.player.posY) < (range > 20 ? 16 : 10)
					&& !(mc.player.dimension == 0 && Scan.underground(new BlockPos(e)))) { // not one in a cave: no digging after it
				bd = d;
				best = e;
			}
		}
		if (best == null) return bot.pickUpDrops();
		bot.action = "hunting " + best.getName();
		bot.fight.attack(best, null);
		return true;
	}

	// ---- overworld --------------------------------------------------------------------------

	private void overworld() {
		if (mc.world.getBlockState(Nav.feet()).getBlock() == Blocks.PORTAL) owPortal = Nav.feet();
		if (stepOutOfPortal()) return;
		if (spawnCheck()) return;
		if (village()) return;
		if (pickTier() >= 1 && golem(24)) return; // one wandering near: the same 3 to 5 iron
		if (bot.finishVein()) return; // the rest of the ore vein just mined, not only the few the stage wanted
		if (strongholdArea == null && !strongholdNone && asking == null) ask("stronghold");
		int tier = pickTier();
		int logs = bot.inv.count(Inv.LOG), planks = bot.inv.count(Inv.PLANKS), sticks = n(Items.STICK);

		// 0. food, before anything else: none left and getting hungry (an empty bar drains health
		// down to 1 heart, and it used to only check after the stone pickaxe)
		int foodLeft = bot.inv.count(Inv.FOOD), hungerNow = mc.player.getFoodStats().getFoodLevel();
		// none left and getting hungry: go and find some. Animals in sight first (out to 64 blocks),
		// else explore for them, a minute at a time with a minute of the run in between, so a place
		// with no animals at all doesn't hold the run up for good
		if (foodLeft == 0 && hungerNow <= 14 && runTicks >= foodSearchCool) {
			stage = "Food";
			if (huntAnimal(64)) {
				foodSearchStart = -1;
				return;
			}
			if (foodSearchStart < 0) {
				foodSearchStart = runTicks;
				System.out.println("[Speedrun] food: none left (hunger " + hungerNow + "), looking for animals");
			}
			if (runTicks - foodSearchStart < 1200) {
				bot.explore(Bot.SURFACE, "animals to eat");
				return;
			}
			System.out.println("[Speedrun] food: no animals found in a minute of looking, on with the run for a minute");
			foodSearchStart = -1;
			foodSearchCool = runTicks + 1200;
		}
		// 1. wood and a wooden pickaxe
		if (tier == 0 && n(Blocks.COBBLESTONE) < 3) {
			stage = "Wood";
			if (logs * 4 + planks + sticks / 2 < 24 && !woodEnough) {
				logs();
				return;
			}
			woodEnough = true;
			if (planks(3 + (tableNear() || bot.inv.has(Item.getItemFromBlock(Blocks.CRAFTING_TABLE)) ? 0 : 4) + (sticks < 2 ? 2 : 0))) return;
			if (sticks(2)) return;
			craft(Craft.WOOD_PICK);
			return;
		}
		split("Wood");
		// 2. stone tools (also when the old pickaxe wore out)
		if (tier <= 1) {
			stage = "Stone";
			if (stone(3) || sticks(2)) return;
			craft(Craft.STONE_PICK);
			return;
		}
		split("Stone");
		if (!hasSword()) {
			stage = "Stone";
			if (stone(2) || sticks(1)) return;
			craft(Craft.STONE_SWORD);
			return;
		}
		// 2b. two trapdoors (6 planks) while the table is still here, to crawl long tunnels with: only from
		// wood already in hand, keeping 4 planks' worth for sticks later
		if (!trapdoorsTried && bot.inv.has(Nav.trapdoor())) {
			trapdoorsTried = true;
			System.out.println("[Speedrun] made " + bot.inv.count(Nav.trapdoor()) + " trapdoors to crawl tunnels with");
		}
		if (!trapdoorsTried && tableNear()) {
			// not enough wood, or ten seconds and it won't craft: on without them
			if (bot.inv.count(Inv.LOG) * 4 + bot.inv.count(Inv.PLANKS) < 10 || ++trapdoorTicks > 200) trapdoorsTried = true;
			else {
				stage = "Stone";
				if (planks(6)) return;
				craft(Craft.TRAPDOOR);
				return;
			}
		}
		// 3. food when there's little
		int food = bot.inv.count(Inv.FOOD), hunger = mc.player.getFoodStats().getFoodLevel();
		if (food < 4 && runTicks >= huntCool && near(animalNear(14))) { // little left: an animal close by
			stage = "Food";
			if (huntAnimal(14)) return;
			// nothing it can hunt after all: get on with the stage for a while (it flipped between the two every few ticks)
			huntCool = runTicks + 200;
		}
		// 4. iron
		boolean needPortal = !rodsDone(); // a bucket and flint and steel only matter for the nether portal
		int ironNeed = (tier < 3 ? 3 : 0) + (needPortal && !hasBucket() ? 3 : 0) + (needPortal && !bot.inv.has(Items.FLINT_AND_STEEL) ? 1 : 0)
				+ (hasGoodSword() ? 0 : 2) + (!bedsDone() && !bot.inv.has(Items.SHEARS) ? 2 : 0);
		int ingots = n(Items.IRON_INGOT), ore = bot.inv.count(IRON);
		if (ingots + ore < ironNeed) {
			stage = "Iron";
			int y = (int) mc.player.posY;
			if (n(Items.COAL) < 2 && bot.gather(ore(Blocks.COAL_ORE, 0), 10, y - 6, y + 6) != Bot.NONE) {
				bot.action = "getting coal";
				return;
			}
			if (goldOre(y)) return;
			if (bot.gather(ore(Blocks.IRON_ORE, 1), 64, 1, 255) == Bot.NONE) bot.explore(-1, "iron ore");
			return;
		}
		if (bot.craft.smelting() || (ore > 0 && ingots < ironNeed)) {
			stage = "Iron";
			// only what's needed: a whole vein is 20 raw iron, 10 seconds each in the furnace
			int smeltN = Math.max(1, Math.min(ore, ironNeed - ingots));
			if (!bot.craft.smelting() && fuel(smeltN)) return;
			if (!bot.craft.smelting() && !furnaceNear() && !bot.inv.has(Item.getItemFromBlock(Blocks.FURNACE))) {
				if (!stone(8)) craft(Craft.FURNACE);
				return;
			}
			usedContainer = true;
			bot.action = "smelting iron";
			bot.craft.smelt(IRON, Items.IRON_INGOT, smeltN);
			return;
		}
		if (tier < 3) {
			stage = "Iron";
			if (sticks(2)) return;
			craft(Craft.IRON_PICK);
			return;
		}
		// gold boots (piglins leave you alone) from gold found on the way, smelted while the furnace is here
		if (wantGold() && bot.inv.count(GOLD) >= 4 && n(Items.GOLD_INGOT) < 4 && (furnaceNear() || bot.craft.smelting())) {
			if (!bot.craft.smelting() && fuel(4)) return;
			usedContainer = true;
			bot.action = "smelting gold";
			bot.craft.smelt(GOLD, Items.GOLD_INGOT, Math.max(1, 4 - n(Items.GOLD_INGOT)));
			return;
		}
		if (wantGold() && n(Items.GOLD_INGOT) >= 4) {
			craft(Craft.GOLD_BOOTS);
			return;
		}
		split("Iron");
		if (needPortal && !hasBucket()) {
			stage = "Iron";
			craft(Craft.BUCKET);
			return;
		}
		if (!hasGoodSword()) {
			stage = "Iron";
			if (sticks(1)) return;
			craft(Craft.IRON_SWORD);
			return;
		}
		if (needPortal && !bot.inv.has(Items.FLINT_AND_STEEL)) {
			stage = "Flint";
			if (!bot.inv.has(Items.FLINT)) {
				if (bot.gather(Scan.blocks(Blocks.GRAVEL), 64, 1, 255) == Bot.NONE) bot.explore(-1, "gravel (for flint)");
				return;
			}
			craft(Craft.FLINT_STEEL);
			return;
		}
		// 4b. beds to blow the dragon up with: wool from sheep (shears get 1-3 a sheep), planks
		if (!bedsDone()) {
			stage = "Beds";
			if (bedsStart < 0) bedsStart = runTicks;
			if (runTicks - bedsStart > 20 * 60 * 5) {
				bedsGaveUp = true;
				System.out.println("[Speedrun] beds: gave up looking for sheep with " + n(Items.BED) + " beds");
			} else if (bedsStage()) return;
		}
		if (bedsStart >= 0) split("Beds");
		// 5. diamonds (a diamond pickaxe mines obsidian)
		if (needPortal && tier < 4 && obsidianHave() < obsidianNeed()) {
			stage = "Diamonds";
			if (goldOre((int) mc.player.posY)) return;
			// the portal needs a water bucket: fill it up here, before digging down, rather than climb back up for it
			int fy = Nav.feet().getY();
			if (n(Items.DIAMOND) == 0 && fy > 45 && bot.inv.has(Items.BUCKET) && !bot.inv.has(Items.WATER_BUCKET)
					&& fillWater(40, fy - 12, fy + 12)) {
				if ("going to water".equals(bot.action)) bot.action = "getting water before digging down";
				return;
			}
			if (n(Items.DIAMOND) < 3) {
				if (bot.gather(ore(Blocks.DIAMOND_ORE, 7), 64, 1, 80) == Bot.NONE) bot.explore(11, "diamonds");
				return;
			}
			if (sticks(2)) return;
			craft(Craft.DIAMOND_PICK);
			return;
		}
		if (tier >= 4) split("Diamonds");
		// 6. nether portal, then the nether
		if (needPortal) {
			stage = "Portal";
			if (portalSite == null && stone(48)) return; // frame corners, and blocks to bridge with in the nether
			if (enterPortal(Blocks.PORTAL, 20)) return;
			if (obsidianHave() < obsidianNeed()) {
				// placements the server refused under lag still look used up here: ask it before making more
				if (n(Blocks.OBSIDIAN) > 0 && runTicks - resyncAt > 400) {
					resyncAt = runTicks;
					bot.inv.resync(Item.getItemFromBlock(Blocks.OBSIDIAN));
				}
				if (runTicks - resyncAt < 40) {
					bot.keys.release();
					bot.action = "checking the obsidian count";
					return;
				}
				obsidian();
				return;
			}
			buildPortal();
			return;
		}
		// 7. ender pearls
		if (!pearlsDone()) {
			stage = "Pearls";
			pearls();
			return;
		}
		split("Pearls");
		// 8. eyes of ender
		int eyes = n(Items.ENDER_EYE), need = eyesNeeded();
		if (eyes < need) {
			stage = "Eyes";
			if (n(Items.BLAZE_POWDER) == 0 || (n(Items.BLAZE_POWDER) < need - eyes && n(Items.BLAZE_ROD) > 0)) {
				craft(Craft.POWDER);
				return;
			}
			craft(Craft.EYE);
			return;
		}
		split("Eyes");
		// 9. blocks for the End, then the stronghold
		if (n(Blocks.COBBLESTONE) < 64 && !endStock) {
			stage = "Blocks";
			stone(80);
			return;
		}
		endStock = true;
		// 10. the nether is 8 times smaller: often the faster way to a far stronghold
		if (route == 0 && strongholdArea != null) decideRoute();
		if (route == 1) {
			stage = "Nether shortcut";
			if (enterPortal(Blocks.PORTAL, 12)) return;
			if (owPortal == null || mc.world.isBlockLoaded(owPortal) && mc.world.getBlockState(owPortal).getBlock() != Blocks.PORTAL) {
				System.out.println("[Speedrun] route: the portal is gone, going over land");
				route = 2;
				return;
			}
			if (++shortcutTries > 1200) { // a minute at it: something's in the way
				System.out.println("[Speedrun] route: can't get through the portal, going over land");
				route = 2;
				return;
			}
			bot.goNear(owPortal, 2.0, "going back to the portal for the nether shortcut");
			if (bot.nav.gaveUp()) {
				bot.nav.reset();
				System.out.println("[Speedrun] route: can't get back to the portal, going over land");
				route = 2;
			}
			return;
		}
		stage = "Stronghold";
		stronghold();
	}

	private BlockPos clutchWater;
	private int clutchTicks;

	/**
	 * Water bucket clutch: falling far, water goes down on the block you're about to hit, which
	 * cancels the fall damage; then the water goes back in the bucket. Water boils away in the nether.
	 */
	private boolean clutch() {
		if (clutchWater != null) {
			if (++clutchTicks > 60 || bot.inv.has(Items.WATER_BUCKET)) {
				clutchWater = null;
				return false;
			}
			if (!mc.player.onGround && !mc.player.isInWater()) return true;
			if (mc.world.getBlockState(clutchWater).getMaterial() != net.minecraft.block.material.Material.WATER) {
				clutchWater = null;
				return false;
			}
			bot.keys.release();
			bot.action = "picking the clutch water back up";
			Nav.face(clutchWater.getX() + 0.5, clutchWater.getY() + 0.3, clutchWater.getZ() + 0.5);
			if (bot.inv.hold(Items.BUCKET) && clutchTicks % 4 == 0) mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
			return true;
		}
		if (mc.player.isBurning() && mc.player.onGround && !mc.player.isInWater() && !mc.player.isInLava() && mc.player.dimension != -1
				&& bot.inv.has(Items.WATER_BUCKET) && Nav.solid(Nav.feet().down())) {
			// on fire (a bed blast's fire, a lava splash): water at your feet puts it out
			bot.dig.stop();
			bot.keys.release();
			bot.action = "putting myself out";
			mc.player.rotationPitch = 90;
			if (!bot.inv.hold(Items.WATER_BUCKET)) return false;
			mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
			if (!bot.inv.has(Items.WATER_BUCKET)) {
				clutchWater = Nav.feet();
				clutchTicks = 0;
				System.out.println("[Speedrun] on fire: water at my feet");
			}
			return true;
		}
		if (mc.player.dimension == -1 || mc.player.onGround || mc.player.isInWater() || mc.player.motionY > -0.5 || mc.player.fallDistance < 5
				|| !bot.inv.has(Items.WATER_BUCKET) || mc.player.isElytraFlying())
			return false;
		// the block you'll land on, and how far down it is
		BlockPos at = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
		for (int k = 0; k < 6; k++) {
			BlockPos c = at.down(k);
			if (!Nav.solid(c)) continue;
			double gap = mc.player.posY - (c.getY() + 1);
			if (gap > 3.5 || mc.player.fallDistance + gap < 4) return false;
			bot.dig.stop();
			bot.keys.release();
			bot.action = "water bucket clutch";
			mc.player.rotationPitch = 90;
			if (!bot.inv.hold(Items.WATER_BUCKET)) return false;
			mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
			if (!bot.inv.has(Items.WATER_BUCKET)) {
				clutchWater = c.up();
				clutchTicks = 0;
				System.out.println("[Speedrun] water bucket clutch after falling " + (int) (mc.player.fallDistance + gap) + " blocks");
			}
			return true;
		}
		return false;
	}

	/** Gold ore (1.12) and raw gold (newer ores in this client). */
	private static final Inv.Match GOLD = new Inv.Match() {
		public boolean is(net.minecraft.item.ItemStack s) {
			Item i = s.getItem();
			if (i == Item.getItemFromBlock(Blocks.GOLD_ORE)) return true;
			if (i != null && i == net.minecraft.backport.v1_17.Backport117.RAW_GOLD) return true;
			Block[] d = net.minecraft.backport.v1_17.Backport117.DEEPSLATE_ORES;
			return d != null && d[3] != null && i == Item.getItemFromBlock(d[3]);
		}
	};

	private boolean wantGold() {
		return !bot.inv.has(Items.GOLDEN_BOOTS) && mc.player.getItemStackFromSlot(net.minecraft.inventory.EntityEquipmentSlot.FEET).getItem() != Items.GOLDEN_BOOTS;
	}

	/** Gold ore right next to you (a few seconds) while it's wanted: boots, and gold to trade. */
	private boolean goldOre(int y) {
		if (pickTier() < 3 || bot.inv.count(GOLD) + n(Items.GOLD_INGOT) >= (wantGold() ? 8 : 4) || n(Items.GOLD_INGOT) >= 4 && !wantGold()) return false;
		if (bot.gather(ore(Blocks.GOLD_ORE, 3), 6, y - 4, y + 4) == Bot.NONE) return false;
		bot.action = "mining gold (boots for the piglins)";
		return true;
	}

	private int barterId = -1, barterAt = -1000, barters;

	/**
	 * Piglins trade for gold: throw a spare ingot to one close by (pearls, obsidian, fire
	 * resistance...). Like a runner, to every piglin around at once, not one at a time: two ingots
	 * on the ground for each piglin near, which picks up the next when it's done with the last.
	 */
	private boolean barter() {
		if (!bot.inv.has(Items.GOLD_INGOT) || wantGold() && n(Items.GOLD_INGOT) <= 4) return false;
		if (runTicks - barterAt < 10) return runTicks - barterAt < 4;
		// gold already lying about for them, and piglins close by: keep two ingots waiting for each
		// (one picks up the next as soon as it's done looking at the last)
		Entity best = null;
		double bd = 7 * 7;
		int pigs = 0, lying = 0;
		for (Entity e : mc.world.loadedEntityList) {
			if (e.isDead) continue;
			if (e instanceof net.minecraft.entity.item.EntityItem && ((net.minecraft.entity.item.EntityItem) e).getEntityItem().getItem() == Items.GOLD_INGOT
					&& mc.player.getDistanceSqToEntity(e) < 10 * 10) {
				lying += ((net.minecraft.entity.item.EntityItem) e).getEntityItem().func_190916_E();
				continue;
			}
			if (!(e instanceof net.minecraft.backport.v1_16.mob.EntityPiglin) || ((EntityLivingBase) e).isChild()) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			if (d > 9 * 9 || !mc.player.canEntityBeSeen(e)) continue;
			pigs++;
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		if (best != null && lying >= pigs * 2) return false; // enough waiting for them
		if (best == null) return false;
		bot.keys.release();
		bot.dig.stop();
		Nav.face(best.posX, best.posY + 0.5, best.posZ);
		net.minecraft.item.ItemStack held = mc.player.getHeldItemMainhand();
		if (held.getItem() != Items.GOLD_INGOT) {
			// take the gold in hand this tick and throw next tick: the server must know the slot first,
			// or it throws whatever was held before (it once threw the pickaxe)
			bot.inv.hold(Items.GOLD_INGOT);
			bot.action = "taking out gold for a piglin";
			return true;
		}
		mc.player.dropItem(false);
		bot.goldThrownAt = mc.player.ticksExisted;
		barterAt = runTicks;
		barterId = best.getEntityId();
		barters++;
		bot.action = "trading gold with piglins (" + barters + ")";
		System.out.println("[Speedrun] threw gold to a piglin (" + barters + ")");
		return true;
	}

	private boolean woodEnough, endStock, bedsGaveUp;
	/** 0 not worked out yet, 1 through the nether, 2 over land, 3 came out of the nether near the stronghold. */
	private int route;
	private BlockPos owPortal;
	private int shortcutTries;

	private static String mins(double s) {
		int t = (int) s;
		return t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60;
	}

	/**
	 * Over land at about 0.6 s a block (sprinting, with the pathfinder's detours) against back to the
	 * portal, an eighth of the way in the nether at about 1 s a block (it bridges and tunnels), and
	 * about two and a half minutes to mine the obsidian there and build and light a new portal.
	 */
	private void decideRoute() {
		BlockPos f = Nav.feet();
		double ow = Math.sqrt(sq(f.getX() - strongholdArea.getX()) + sq(f.getZ() - strongholdArea.getZ()));
		double owTime = ow * 0.6;
		if (owPortal == null) { // after a respawn, or a portal you didn't come through: one close by
			for (int dx = -8; dx <= 8 && owPortal == null; dx++)
				for (int dz = -8; dz <= 8 && owPortal == null; dz++)
					for (int dy = -4; dy <= 4 && owPortal == null; dy++) {
						BlockPos c = f.add(dx, dy, dz);
						if (mc.world.getBlockState(c).getBlock() == Blocks.PORTAL) owPortal = c;
					}
		}
		if (owPortal == null || !bot.inv.has(Items.FLINT_AND_STEEL) && !(bot.inv.has(Items.FLINT) && bot.inv.has(Items.IRON_INGOT))
				|| pickTier() < 4) {
			route = 2;
			System.out.println("[Speedrun] route: overworld " + (int) ow + " blocks (~" + mins(owTime) + "), no way to make a second portal");
			return;
		}
		double walk = Math.sqrt(sq(f.getX() - owPortal.getX()) + sq(f.getZ() - owPortal.getZ()));
		double nd = Math.sqrt(sq(owPortal.getX() / 8.0 - strongholdArea.getX() / 8.0) + sq(owPortal.getZ() / 8.0 - strongholdArea.getZ() / 8.0));
		double nTime = walk * 0.6 + nd * 1.0 + 150;
		route = nTime < owTime ? 1 : 2;
		System.out.println("[Speedrun] route: overworld " + (int) ow + " blocks (~" + mins(owTime) + ") vs nether " + (int) nd + " blocks (~"
				+ mins(nTime) + "): " + (route == 1 ? "nether" : "overworld"));
	}

	private static double sq(double d) {
		return d * d;
	}

	/** In the nether on the shortcut: the portal you came through gives the obsidian, then on to the stronghold's spot / 8. */
	private void netherShortcut() {
		stage = "Nether shortcut";
		// out of the one you came through (not the one you're building to leave by)
		if (netherPortal != null && Nav.feet().distanceSq(netherPortal) < 6 * 6 && stepOutOfPortal()) return;
		if (n(Blocks.OBSIDIAN) < obsidianNeed() && !shortcutMined) {
			if (bot.pickUpDrops()) return;
			int y = netherPortal.getY();
			Scan.Want obby = Scan.blocks(Blocks.OBSIDIAN);
			if (Nav.feet().distanceSq(netherPortal) > 12 * 12) {
				bot.goNear(netherPortal, 2.5, "going back to the portal for its obsidian");
				return;
			}
			if (bot.gather(obby, 8, y - 4, y + 6) != Bot.NONE) {
				bot.action = "mining the portal's obsidian (" + n(Blocks.OBSIDIAN) + "/" + obsidianNeed() + ")";
				return;
			}
			shortcutMined = true;
		}
		shortcutMined = true;
		if (n(Blocks.OBSIDIAN) < 10 && portalSite == null && obbyRetries < 3) {
			// some of the portal's obsidian was given up on (a dig the server undid, one out of reach): try those again
			obbyRetries++;
			for (java.util.Iterator<BlockPos> it = bot.skip.iterator(); it.hasNext();) {
				if (mc.world.getBlockState(it.next()).getBlock() == Blocks.OBSIDIAN) it.remove();
			}
			shortcutMined = false;
			System.out.println("[Speedrun] nether shortcut: " + n(Blocks.OBSIDIAN) + " obsidian, going back for the rest of the portal");
			return;
		}
		if (n(Blocks.OBSIDIAN) < 10 && portalSite == null) {
			bot.action = "not enough obsidian for a portal (" + n(Blocks.OBSIDIAN) + ")";
			Scan.Want obby = Scan.blocks(Blocks.OBSIDIAN);
			int y = (int) mc.player.posY;
			if (bot.gather(obby, 24, y - 10, y + 10) == Bot.NONE) bot.explore(-1, "obsidian");
			return;
		}
		BlockPos f = Nav.feet();
		int tx = strongholdArea.getX() >> 3, tz = strongholdArea.getZ() >> 3;
		double d = Math.sqrt(sq(f.getX() - tx) + sq(f.getZ() - tz));
		// 16 here is about 130 over there: close enough (the stronghold stage walks the rest)
		if (!f.equals(shortcutAt)) {
			shortcutAt = f;
			shortcutStill = 0;
		}
		if (portalSite == null && d > 16 && ++shortcutStill < 600) {
			travel(new BlockPos(tx, f.getY(), tz), 6, "nether shortcut to the stronghold (" + (int) d + " blocks)");
			return;
		}
		// lit: in you go (buildPortal would walk you back to where you built it from)
		if (portalSite != null && mc.world.getBlockState(cell(1, 1)).getBlock() == Blocks.PORTAL && enterPortal(Blocks.PORTAL, 8)) return;
		buildPortal();
	}

	private boolean shortcutMined;
	private int obbyRetries;
	private BlockPos shortcutAt;
	private int shortcutStill;
	private int bedsStart = -1;

	/** Ten for the portal, and two to sit the beds on in the End (obsidian outlasts the blasts). */
	private int obsidianNeed() {
		return 10 + (beds.getValDouble() > 0 ? 2 : 0);
	}

	private boolean bedsDone() {
		return bedsGaveUp || n(Items.BED) >= (int) beds.getValDouble();
	}

	private boolean bedsStage() {
		Craft.Recipe r = bot.craft.bed();
		if (r != null) {
			if (planks(3)) return true;
			return craft(r);
		}
		if (!bot.inv.has(Items.SHEARS)) {
			if (n(Items.IRON_INGOT) >= 2) return craft(Craft.SHEARS);
			return false;
		}
		if (bot.pickUpDrops()) return true;
		EntitySheep best = null;
		double bd = 64 * 64;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntitySheep)) continue;
			EntitySheep sh = (EntitySheep) e;
			if (sh.isDead || sh.getSheared() || sh.isChild() || sh.isInWater() || Math.abs(sh.posY - mc.player.posY) > 12
					|| Scan.underground(new BlockPos(sh))) continue;
			double d = mc.player.getDistanceSqToEntity(sh);
			if (d < bd) {
				bd = d;
				best = sh;
			}
		}
		if (best == null) {
			bot.action = "looking for sheep (" + bot.inv.count(Inv.WOOL) + " wool, " + n(Items.BED) + " beds)";
			bot.explore(Bot.SURFACE, "sheep");
			return true;
		}
		bot.action = "shearing a sheep (" + bot.inv.count(Inv.WOOL) + " wool, " + n(Items.BED) + " beds)";
		bot.fight.useOn(best, Items.SHEARS);
		return true;
	}

	private Entity animalNear(double r) {
		for (Entity e : mc.world.loadedEntityList) {
			if ((e instanceof EntityCow || e instanceof EntityPig || e instanceof EntitySheep) && mc.player.getDistanceSqToEntity(e) < r * r
					&& Math.abs(e.posY - mc.player.posY) < 4 && !e.isDead && !e.isInWater()) // (the ones huntAnimal would go for)
				return e;
		}
		return null;
	}

	private static boolean near(Entity e) {
		return e != null;
	}

	// ---- obsidian ---------------------------------------------------------------------------

	/** Grass or a block between your eyes and a liquid stops a bucket: break it. @return true while doing that */
	private boolean clearSight(BlockPos liquid) {
		Vec3d to = new Vec3d(liquid.getX() + 0.5, liquid.getY() + 0.8, liquid.getZ() + 0.5);
		Vec3d eyes = new Vec3d(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ);
		RayTraceResult r = mc.world.rayTraceBlocks(eyes, to, false, false, false);
		if (r == null || r.typeOfHit != RayTraceResult.Type.BLOCK || r.getBlockPos() == null || r.getBlockPos().equals(liquid)) return false;
		BlockPos o = r.getBlockPos();
		if (!Nav.breakable(o) && !mc.world.getBlockState(o).getMaterial().isReplaceable()) {
			bot.skip.add(liquid);
			return true;
		}
		bot.action = "clearing the way";
		bot.dig.mine(o);
		return true;
	}

	private BlockPos pouredAt, waterAt, lavaAt;
	private int pourTicks, waterScan = -1000, lavaScan = -1000;
	/** Sea level: 127 in the Modern world type (its heights are the modern game's moved up by 64), else 63. */
	private int seaLevel() {
		return mc.world != null && mc.world.getWorldType() == net.minecraft.world.WorldType.MODERN ? 127 : 63;
	}

	/**
	 * Goes to a water source within radius (sideways) and minY..maxY and fills the empty bucket.
	 * False when there's none in range (nothing done).
	 */
	private boolean fillWater(int radius, int minY, int maxY) {
		BlockPos me = Nav.feet();
		if (waterAt != null && (bot.skip.contains(waterAt) || !Scan.source(false).is(mc.world.getBlockState(waterAt), waterAt)
				|| waterAt.getY() < minY || waterAt.getY() > maxY
				|| Math.hypot(waterAt.getX() - me.getX(), waterAt.getZ() - me.getZ()) > radius)) waterAt = null;
		if (waterAt == null && runTicks - waterScan > 40) { // a big scan: not every tick
			waterScan = runTicks;
			waterAt = Scan.nearest(new Scan.Want() {
				public boolean is(IBlockState s, BlockPos p) {
					return Scan.source(false).is(s, p) && mc.world.isAirBlock(p.up());
				}
			}, radius, minY, maxY, bot.seenOnly, bot.skip);
		}
		BlockPos w = waterAt;
		if (w == null) return false;
		if (bot.eyeDist(w) > 3.8) {
			if (bot.goNear(w, 3.6, "going to water") == Nav.FAILED) bot.skip.add(w);
			return true;
		}
		bot.keys.release();
		if (clearSight(w)) return true;
		bot.action = "filling a bucket";
		bot.inv.hold(Items.BUCKET);
		if (runTicks % 5 == 0) bot.useLooking(w.getX() + 0.5, w.getY() + 0.8, w.getZ() + 0.5);
		return true;
	}

	/** Mines obsidian, making it first by pouring water on a lava pool. */
	private void obsidian() {
		// water already poured: give it a moment, then take it back
		if (pouredAt != null) {
			pourTicks++;
			bot.keys.release();
			if (pourTicks < 30) {
				bot.action = "letting the water turn lava to obsidian";
				return;
			}
			if (bot.inv.has(Items.BUCKET) && pourTicks < 100 && mc.world.getBlockState(pouredAt).getMaterial() == net.minecraft.block.material.Material.WATER) {
				bot.action = "picking the water back up";
				if (pourTicks % 6 == 0) {
					bot.inv.hold(Items.BUCKET);
					bot.useLooking(pouredAt.getX() + 0.5, pouredAt.getY() + 0.9, pouredAt.getZ() + 0.5);
				}
				return;
			}
			pouredAt = null;
		}
		int got = bot.gather(new Scan.Want() { // any obsidian but the frame you're building
			public boolean is(IBlockState st, BlockPos p) {
				return st.getBlock() == Blocks.OBSIDIAN && !inFrame(p);
			}
		}, 40, 1, 250);
		if (got != Bot.NONE) {
			bot.action = "mining obsidian";
			return;
		}
		if (!bot.inv.has(Items.WATER_BUCKET)) {
			if (!bot.inv.has(Items.BUCKET)) {
				craft(Craft.BUCKET);
				return;
			}
			if (fillWater(64, 1, 255)) return;
			bot.explore(seaLevel(), "water"); // seas and rivers
			return;
		}
		if (lavaAt != null && (bot.skip.contains(lavaAt) || !Scan.source(true).is(mc.world.getBlockState(lavaAt), lavaAt))) lavaAt = null;
		if (lavaAt == null && runTicks - lavaScan > 40) {
			lavaScan = runTicks;
			// lava with a floor under it: the obsidian it makes can be mined without the drop burning
			lavaAt = Scan.nearest(new Scan.Want() {
				public boolean is(IBlockState s, BlockPos p) {
					if (!Scan.source(true).is(s, p) || !mc.world.isAirBlock(p.up()) || !Nav.solid(p.down())) return false;
					for (EnumFacing f : EnumFacing.HORIZONTALS) if (Nav.solid(p.up().offset(f))) return true; // a wall to pour against
					return false;
				}
			}, 64, 1, 255, bot.seenOnly, bot.skip);
		}
		BlockPos l = lavaAt;
		if (l == null) {
			bot.explore(11, "lava"); // cave lava sits at the bottom of the world (y 9 and under)
			return;
		}
		if (bot.eyeDist(l) > 4.0) {
			if (bot.goNear(l, 3.8, "going to lava") == Nav.FAILED) bot.skip.add(l);
			return;
		}
		bot.keys.release();
		// the water has to go in the air above the lava (so it flows down onto it and makes obsidian):
		// a full bucket ignores liquids, so aim at the side of a wall block next to that air
		BlockPos above = l.up();
		Vec3d eyes = new Vec3d(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(), mc.player.posZ);
		Vec3d aim = null;
		for (EnumFacing f : EnumFacing.HORIZONTALS) {
			BlockPos wall = above.offset(f);
			if (!Nav.solid(wall)) continue;
			Vec3d pt = new Vec3d(wall.getX() + 0.5 - f.getFrontOffsetX() * 0.5, wall.getY() + 0.5, wall.getZ() + 0.5 - f.getFrontOffsetZ() * 0.5);
			RayTraceResult r = mc.world.rayTraceBlocks(eyes, pt.add(new Vec3d(f.getFrontOffsetX() * 0.1, 0, f.getFrontOffsetZ() * 0.1)), false, false, false);
			if (r != null && r.typeOfHit == RayTraceResult.Type.BLOCK && wall.equals(r.getBlockPos()) && r.sideHit == f.getOpposite()
					&& eyes.distanceTo(pt) < 4.4) {
				aim = pt;
				break;
			}
		}
		if (aim == null) { // can't see a wall face from here: try another spot of lava
			if (++pourMiss > 60) {
				bot.skip.add(l);
				pourMiss = 0;
			} else {
				bot.goNear(above, 2.5, "getting a better angle on the lava");
			}
			return;
		}
		pourMiss = 0;
		bot.action = "pouring water on lava";
		bot.inv.hold(Items.WATER_BUCKET);
		bot.useLooking(aim.xCoord, aim.yCoord, aim.zCoord);
		pouredAt = above;
		pourTicks = 0;
	}

	private int pourMiss;

	// ---- building the portal ------------------------------------------------------------------

	private BlockPos portalSite, standAt;
	private EnumFacing portalAlong;
	private int lightTries, buildWait, siteTicks;

	private static final int AIR = 0, OBBY = 1, COBBLE = 2;

	/** The 4x5 frame cells (i across, j up) and what goes in each, in the order to do them. */
	private List<int[]> plan() {
		List<int[]> l = new ArrayList<int[]>();
		for (int j = 1; j <= 3; j++) for (int i = 1; i <= 2; i++) l.add(new int[] { i, j, AIR });
		l.add(new int[] { 0, 0, COBBLE });
		l.add(new int[] { 1, 0, OBBY });
		l.add(new int[] { 2, 0, OBBY });
		l.add(new int[] { 3, 0, COBBLE });
		for (int j = 1; j <= 3; j++) {
			l.add(new int[] { 0, j, OBBY });
			l.add(new int[] { 3, j, OBBY });
		}
		l.add(new int[] { 0, 4, COBBLE });
		l.add(new int[] { 3, 4, COBBLE });
		l.add(new int[] { 1, 4, OBBY });
		l.add(new int[] { 2, 4, OBBY });
		return l;
	}

	/** Gives up on this portal spot; the obsidian already placed gets mined back (it's within reach). */
	private void dropSite(String why) {
		System.out.println("[Speedrun] portal spot dropped: " + why);
		if (standAt != null) droppedSites.add(standAt);
		portalSite = null;
	}

	private final List<BlockPos> droppedSites = new ArrayList<BlockPos>();
	private int placeFails, resyncAt = -1000;

	/** Don't pick a spot right next to one that already failed. */
	private boolean nearDropped(BlockPos f) {
		for (BlockPos d : droppedSites) {
			if (d.distanceSq(f) < 6 * 6) return true;
		}
		return false;
	}

	private boolean inFrame(BlockPos p) {
		if (portalSite == null) return false;
		for (int[] c : plan()) {
			if (c[2] == OBBY && cell(c[0], c[1]).equals(p)) return true;
		}
		return false;
	}

	/** Obsidian you carry plus what's already in the frame you're building. */
	private int obsidianHave() {
		int n = n(Blocks.OBSIDIAN);
		if (portalSite != null) {
			for (int[] c : plan()) {
				if (c[2] == OBBY && mc.world.getBlockState(cell(c[0], c[1])).getBlock() == Blocks.OBSIDIAN) n++;
			}
		}
		return n;
	}

	private BlockPos cell(int i, int j) {
		return portalSite.offset(portalAlong, i).up(j);
	}

	private boolean siteOk(BlockPos o, EnumFacing along) {
		for (int i = 0; i <= 3; i++) {
			if (!Nav.solid(o.offset(along, i).down())) return false;
			for (int j = 0; j <= 4; j++) {
				BlockPos c = o.offset(along, i).up(j);
				if (!mc.world.isBlockLoaded(c, false) || Nav.liquid(c) || Bot.safeToMine(c) == false) return false;
				if (!Nav.passable(c) && !Nav.breakable(c) && mc.world.getBlockState(c).getBlock() != Blocks.OBSIDIAN) return false;
			}
		}
		return true;
	}

	private void buildPortal() {
		BlockPos feet = Nav.feet();
		if (portalSite == null) {
			for (EnumFacing d : EnumFacing.HORIZONTALS) {
				EnumFacing along = d.rotateY();
				BlockPos o = feet.offset(d, 2).offset(along.getOpposite(), 1);
				if (Nav.solid(feet.down()) && !nearDropped(feet) && siteOk(o, along)) {
					portalSite = o;
					portalAlong = along;
					standAt = feet;
					lightTries = 0;
					siteTicks = 0;
					placeFails = 0;
					break;
				}
			}
			if (portalSite == null) {
				bot.action = "looking for a flat spot for the portal";
				bot.explore(Bot.SURFACE, "a flat spot for the portal");
				return;
			}
		}
		if (++siteTicks > 2400) { // two minutes and still no portal: somewhere else
			dropSite("took too long");
			return;
		}
		if (!feet.equals(standAt)) {
			final BlockPos s = standAt;
			int g = bot.nav.go("portalstand" + s, new Nav.Goal() {
				public boolean reached(BlockPos f) {
					return f.equals(s);
				}
			}, s);
			bot.action = "going back to the portal spot";
			if (g == Nav.FAILED) dropSite("can't get back to the spot");
			return;
		}
		bot.keys.release();
		if (buildWait > 0) {
			buildWait--;
			return;
		}
		for (int[] c : plan()) {
			BlockPos p = cell(c[0], c[1]);
			Block b = mc.world.getBlockState(p).getBlock();
			if (c[2] == AIR) {
				if (b == Blocks.AIR || b == Blocks.FIRE || b == Blocks.PORTAL) continue;
				bot.action = "clearing the portal frame";
				if (Nav.passable(p)) { // grass, flowers: one click
					mc.playerController.clickBlock(p, EnumFacing.UP);
					buildWait = 2;
					return;
				}
				if (!Nav.breakable(p)) {
					dropSite("something unbreakable inside");
					return;
				}
				bot.dig.mine(p);
				return;
			}
			if (c[2] == COBBLE && Nav.solid(p)) continue; // any solid block makes a corner
			if (c[2] == OBBY && b == Blocks.OBSIDIAN) continue;
			if (!Nav.passable(p)) {
				bot.action = "clearing the portal frame";
				if (!Nav.breakable(p)) {
					dropSite("something unbreakable in the frame");
					return;
				}
				bot.dig.mine(p);
				return;
			}
			bot.dig.stop();
			if (b != Blocks.AIR && !mc.world.getBlockState(p).getMaterial().isReplaceable()) { // a flower or sapling: one click
				bot.action = "clearing the portal frame";
				mc.playerController.clickBlock(p, EnumFacing.UP);
				buildWait = 2;
				return;
			}
			for (Entity e : mc.world.getEntitiesWithinAABBExcludingEntity(mc.player, new AxisAlignedBB(p))) {
				if (!(e instanceof EntityLivingBase)) continue;
				bot.action = "pushing a mob out of the portal frame";
				Nav.face(e.posX, e.posY + e.height / 2, e.posZ);
				mc.playerController.attackEntity(mc.player, e);
				mc.player.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
				buildWait = 10;
				return;
			}
			bot.action = "building the portal";
			boolean held = c[2] == OBBY ? bot.inv.hold(Item.getItemFromBlock(Blocks.OBSIDIAN)) : bot.inv.holdBlocks();
			if (!held) return;
			if (!bot.place(p) && ++placeFails > 40) {
				net.minecraft.util.math.Vec3d eye = borealis.client.util.BlockUtil.eyes();
				dropSite("can't place at " + p.getX() + "," + p.getY() + "," + p.getZ() + " (" + mc.world.getBlockState(p).getBlock().getLocalizedName()
						+ ", below " + mc.world.getBlockState(p.down()).getBlock().getLocalizedName() + ", "
						+ (int) (Math.sqrt(eye.squareDistanceTo(new net.minecraft.util.math.Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5))) * 10) / 10.0
						+ " away, holding " + mc.player.getHeldItemMainhand().getDisplayName() + ")");
				return;
			}
			buildWait = 2;
			return;
		}
		// frame done: light it, then walk in
		BlockPos inside = cell(1, 1);
		if (mc.world.getBlockState(inside).getBlock() == Blocks.PORTAL) {
			enterPortal(Blocks.PORTAL, 8);
			return;
		}
		if (++lightTries > 30) { // the server may be busy (lagging): give it plenty of tries first
			dropSite("it wouldn't light");
			return;
		}
		bot.action = "lighting the portal";
		if (!bot.inv.hold(Items.FLINT_AND_STEEL)) {
			if (bot.inv.has(Items.IRON_INGOT) && bot.inv.has(Items.FLINT)) craft(Craft.FLINT_STEEL);
			else dropSite("no flint and steel");
			return;
		}
		bot.useOn(cell(1, 0), EnumFacing.UP);
		buildWait = 20;
	}

	/** Walks into the nearest portal of this kind within range. @return true while doing that. */
	private BlockPos intoAt;
	private int intoStill;

	private boolean enterPortal(final Block type, int range) {
		BlockPos feet = Nav.feet();
		if (mc.world.getBlockState(feet).getBlock() == type || mc.world.getBlockState(feet.up()).getBlock() == type) {
			bot.keys.release();
			bot.action = "waiting in the portal";
			return true;
		}
		BlockPos p = Scan.nearest(Scan.blocks(type), range, feet.getY() - 8, feet.getY() + 8, false, null);
		if (p == null) return false;
		double dx = p.getX() + 0.5 - mc.player.posX, dz = p.getZ() + 0.5 - mc.player.posZ;
		if (dx * dx + dz * dz > 2.5 * 2.5 || Math.abs(p.getY() - feet.getY()) > 2) {
			final BlockPos t = p;
			int g = bot.nav.go("portal" + t, new Nav.Goal() {
				public boolean reached(BlockPos f) {
					double ax = t.getX() - f.getX(), az = t.getZ() - f.getZ();
					return ax * ax + az * az <= 4 && Math.abs(t.getY() - f.getY()) <= 1;
				}
			}, t);
			bot.action = "going to the portal";
			return g != Nav.FAILED;
		}
		if (intoAt != null && feet.getX() == intoAt.getX() && feet.getZ() == intoAt.getZ()) intoStill++; // (jumping at it changes y)
		else {
			intoAt = feet;
			intoStill = 0;
		}
		if (intoStill > 60) { // walking straight at it isn't working (a block in the way): path into it
			final BlockPos t = p;
			final Block ty = type;
			int g = bot.nav.go("intoportal" + t, new Nav.Goal() {
				public boolean reached(BlockPos f) {
					return mc.world.getBlockState(f).getBlock() == ty;
				}
			}, t);
			bot.action = "finding a way into the portal";
			if (g == Nav.FAILED || bot.nav.gaveUp()) {
				bot.nav.reset();
				intoStill = 0;
			}
			return true;
		}
		bot.action = "walking into the portal";
		Nav.face(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
		mc.player.rotationPitch = 10;
		bot.keys.forward(true);
		bot.keys.jump(mc.player.isCollidedHorizontally && mc.player.onGround);
		return true;
	}

	/** Steps out of a nether portal you came through, so it doesn't send you back. */
	private boolean stepOutOfPortal() {
		BlockPos feet = Nav.feet();
		if (mc.world.getBlockState(feet).getBlock() != Blocks.PORTAL) return false;
		for (EnumFacing d : EnumFacing.HORIZONTALS) {
			BlockPos n = feet.offset(d);
			if (Nav.passable(n) && Nav.passable(n.up()) && Nav.solid(n.down()) && mc.world.getBlockState(n).getBlock() != Blocks.PORTAL) {
				bot.action = "stepping out of the portal";
				Nav.face(n.getX() + 0.5, n.getY() + 1.6, n.getZ() + 0.5);
				bot.keys.forward(true);
				return true;
			}
		}
		// boxed in: walk on through it the long way
		BlockPos n = feet.offset(mc.player.getHorizontalFacing(), 2);
		Nav.face(n.getX() + 0.5, n.getY() + 1.6, n.getZ() + 0.5);
		bot.keys.forward(true);
		return true;
	}

	// ---- nether -------------------------------------------------------------------------------

	private int blazeId = -1, blazeTicks;
	private boolean restocking;

	private int drinkTicks = -1;

	/**
	 * Drinks a fire resistance potion (piglins trade them) when lava is close: bridging out over it,
	 * in it, or burning. @return true while drinking and standing still for it
	 */
	private boolean fireRes(boolean moving) {
		if (mc.player.isPotionActive(net.minecraft.init.MobEffects.FIRE_RESISTANCE)) {
			if (drinkTicks >= 0) {
				bot.keys.use(false);
				drinkTicks = -1;
				splashThrown = false;
			}
			return false;
		}
		if (drinkTicks >= 0) {
			if (++drinkTicks > 60 || bot.inv.count(Inv.FIRE_RES) == 0 && !splashThrown) {
				bot.keys.use(false);
				drinkTicks = -1;
				splashThrown = false;
				return false;
			}
			if (splashThrown) { // thrown straight up: it lands on you in a moment. One is enough
				if (!moving) bot.keys.release();
				bot.action = "waiting for the splash potion";
				return !moving;
			}
			if (!moving) {
				bot.keys.forward(false);
				mc.player.rotationPitch = -90;
			}
			if (bot.inv.count(Inv.FIRE_RES_DRINK) > 0) {
				bot.inv.hold(Inv.FIRE_RES_DRINK);
				bot.keys.use(true);
				bot.action = "drinking fire resistance";
				return !moving;
			}
			// only splash ones: once, straight up, after the server knows it's in hand (holding the use
			// key threw them all, one after another)
			bot.keys.use(false);
			bot.inv.hold(Inv.FIRE_RES);
			mc.player.rotationPitch = -90;
			if (drinkTicks >= 2 && Inv.FIRE_RES.is(mc.player.getHeldItemMainhand())) {
				mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
				splashThrown = true;
				System.out.println("[Speedrun] threw a splash fire resistance potion up");
			}
			bot.action = "throwing fire resistance";
			return !moving;
		}
		if (bot.inv.count(Inv.FIRE_RES) == 0) return false;
		drinkTicks = 0;
		splashThrown = false;
		if (!moving) {
			bot.keys.release();
			mc.player.rotationPitch = -90; // at the sky: nothing to open by mistake
		}
		if (bot.inv.count(Inv.FIRE_RES_DRINK) > 0) {
			bot.inv.hold(Inv.FIRE_RES_DRINK);
			bot.keys.use(true);
		} else bot.inv.hold(Inv.FIRE_RES);
		System.out.println("[Speedrun] drinking fire resistance");
		bot.action = "drinking fire resistance";
		return !moving;
	}

	private boolean splashThrown;

	private void nether() {
		if (netherPortal == null) netherPortal = Nav.feet();
		if (bot.nav.onLavaBridge() && fireRes(false)) return; // before walking out over lava
		if (!rodsDone() && stepOutOfPortal()) return;
		// bridging over lava eats blocks: top up from the netherrack all around (it mines in a blink)
		if (bot.inv.blockCount() < 24 || (restocking && bot.inv.blockCount() < 64)) {
			restocking = true;
			int y = (int) mc.player.posY;
			if (bot.gather(Scan.blocks(Blocks.NETHERRACK), 10, y - 2, y + 3) != Bot.NONE) {
				bot.action = "getting netherrack to bridge with (" + bot.inv.blockCount() + ")";
				return;
			}
		}
		restocking = false;
		if (barter()) return;
		if (barters > 0 && runTicks - barterAt < 400 && bot.pickUpDrops()) return; // what they gave back
		if (bot.inv.count(Inv.FOOD) == 0 && mc.player.getFoodStats().getFoodLevel() <= 14 && huntAnimal(24)) {
			stage = stage.length() == 0 ? "Food" : stage;
			return;
		}
		if (bastionLoot()) return;
		if (warpedPearls()) return;
		if (!rodsDone()) {
			stage = "Blaze rods";
			if (fortress == null) {
				if (fortressNone) {
					bot.action = "this nether has no fortress near";
					bot.explore(-1, "a fortress (none near)");
					return;
				}
				ask("fortress");
				bot.action = "asking where the fortress is";
				if (!stepOutOfPortal()) bot.keys.release();
				return;
			}
			if (stepOutOfPortal()) return;
			EntityBlaze b = blaze(fortressNear() ? 20 : 8);
			if (b != null) {
				if (b.getEntityId() != blazeId) {
					blazeId = b.getEntityId();
					blazeTicks = 0;
				}
				if (++blazeTicks > 500) {
					bot.skipItems.add(Integer.valueOf(-b.getEntityId())); // leave this one
					blazeId = -1;
				} else if (mc.player.getHealth() < 16) { // heal up out of its reach first
					runFrom(b);
					bot.action = "healing up away from the blazes (" + (int) mc.player.getHealth() + " HP)";
					return;
				} else {
					bot.action = "fighting a blaze (" + n(Items.BLAZE_ROD) + " rods)";
					bot.fight.attack(b, null);
					return;
				}
			}
			if (bot.pickUpDrops()) return;
			if (!fortressNear()) {
				final BlockPos ft = fortress;
				final int r2 = fortressExact ? 49 : 300;
				bot.nav.go("fortress" + ft, new Nav.Goal() { // close enough to the spawner, at about its height
					public boolean reached(BlockPos f) {
						double dx = f.getX() - ft.getX(), dz = f.getZ() - ft.getZ();
						return dx * dx + dz * dz <= r2 && Math.abs(f.getY() - ft.getY()) <= 6;
					}
				}, ft);
				bot.action = "going to the fortress";
				if (bot.nav.gaveUp()) bot.nav.reset();
				return;
			}
			split("Fortress");
			if (!fortressExact && asking == null && runTicks % 200 == 0) ask("fortress");
			bot.keys.release();
			bot.action = "waiting for blazes (" + n(Items.BLAZE_ROD) + " rods)";
			return;
		}
		split("Rods");
		if (route == 1) {
			netherShortcut();
			return;
		}
		stage = "Back to portal";
		if (enterPortal(Blocks.PORTAL, 16)) return;
		bot.goNear(netherPortal, 2.5, "going back to the portal");
	}

	private boolean fortressNear() {
		if (fortress == null) return false;
		BlockPos f = Nav.feet();
		double dx = f.getX() - fortress.getX(), dz = f.getZ() - fortress.getZ();
		return dx * dx + dz * dz <= (fortressExact ? 64 : 400) && Math.abs(f.getY() - fortress.getY()) <= 8;
	}

	private EntityBlaze blaze(double r) {
		EntityBlaze best = null;
		double bd = r * r;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityBlaze) || e.isDead || ((EntityBlaze) e).getHealth() <= 0) continue;
			if (bot.skipItems.contains(Integer.valueOf(-e.getEntityId()))) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			if (d < bd) {
				bd = d;
				best = (EntityBlaze) e;
			}
		}
		return best;
	}

	// ---- pearls ---------------------------------------------------------------------------------

	private int endermanId = -1, endermanTicks, endermanPearls = -1;

	private void pearls() {
		if (fightEnderman(64)) return;
		if (bot.pickUpDrops()) return;
		// none around: stock up while you wait for night
		if (n(Blocks.COBBLESTONE) < 64) {
			bot.action = "getting blocks while waiting for endermen";
			stone(80);
			return;
		}
		if (bot.inv.count(Inv.FOOD) < 6 && huntAnimal(32)) return;
		long t = mc.world.getWorldTime() % 24000;
		bot.action = t > 12500 && t < 23500 ? "looking for endermen" : "waiting for night (endermen)";
		bot.explore(Bot.SURFACE, t > 12500 && t < 23500 ? "endermen" : "endermen (waiting for night)");
	}

	/** Fights the nearest enderman within r (giving up on one after 45 s). @return true while at it */
	// ---- endermen from a 2-block pillar -----------------------------------------------------------

	private BlockPos emBase;
	private int emOut, emStare, emCool, emBuild;

	/**
	 * An enderman hits for 7 but only reaches about 1.4 blocks from its feet, and a sword hit
	 * doesn't make it teleport: on a 2-block pillar you are out of its reach and it is in yours.
	 * Build the pillar where you stand, stare at it to make it come (provoke), hit it from the top.
	 * @return true while doing that, false to fight it on the ground (no blocks, the End, no luck)
	 */
	private boolean endermanPillar(EntityEnderman e, boolean provoke) {
		if (mc.player.dimension == 1 || mc.player.isInWater() || mc.player.isInLava()) return false;
		if (emBase == null && runTicks < emCool) return false; // just came off one: fight it on the ground for now
		final int top = emBase == null ? (int) Math.floor(mc.player.posY) + 2 : emBase.getY() + 2;
		if (emBase != null && onPillar(emBase, top)) {
			if (mc.player.getHealth() < 14 && bot.fight.eat()) { // nothing reaches you up here
				bot.action = "eating on the pillar";
				return true;
			}
			if (!e.isScreaming()) {
				if (!provoke) return true;
				if (++emStare > 300) { // it never looked our way (out of sight behind the fungus): try another
					emStare = 0;
					bot.skipItems.add(Integer.valueOf(-e.getEntityId()));
					leavePillar();
					return false;
				}
				bot.nav.reset();
				bot.keys.release();
				bot.keys.sneak(true);
				Nav.face(e.posX, e.posY + e.getEyeHeight(), e.posZ); // looking it in the eyes makes it come for you
				bot.action = "staring at an enderman from a pillar (" + n(Items.ENDER_PEARL) + "/" + eyesNeeded() + " pearls)";
				return true;
			}
			emStare = 0;
			if (hitFromPillar(e)) {
				emOut = 0;
				bot.action = "hitting an enderman from a pillar (" + (int) e.getHealth() + " hp left)";
			} else {
				double hx = e.posX - mc.player.posX, hz = e.posZ - mc.player.posZ;
				bot.action = "waiting on the pillar for the enderman (" + (int) Math.sqrt(hx * hx + hz * hz) + " away, " + (int) Math.floor(e.posY - mc.player.posY) + " below)";
				if (++emOut > 200 && !angryEndermanNear(6)) { // it can't get to the pillar: fight it on the ground (never with one right there)
					emOut = 0;
					leavePillar();
					return false;
				}
			}
			return true;
		}
		if (bot.inv.blockCount() < 3) return false;
		if (emBase == null) {
			if (!mc.player.onGround || Nav.liquid(Nav.feet().down())) return false;
			BlockPos f = Nav.feet();
			if (mc.world.getBlockState(f.down()).getBlock() == Blocks.COBBLESTONE && mc.world.getBlockState(f.down(2)).getBlock() == Blocks.COBBLESTONE)
				return false; // on top of an old pillar already: not another one on it
			emBase = Nav.feet();
			emOut = 0;
			emBuild = 0;
		}
		if (++emBuild > 120) { // 6 seconds and still not up (pushed about, something in the way)
			System.out.println("[Speedrun] couldn't pillar up at " + emBase.getX() + " " + emBase.getY() + " " + emBase.getZ() + ", fighting on the ground");
			leavePillar();
			return false;
		}
		final BlockPos base = emBase;
		bot.keys.sneak(false);
		bot.action = "pillaring up away from an enderman";
		int g = bot.nav.go("empillar" + base, new Nav.Goal() {
			public boolean reached(BlockPos f) {
				return f.getX() == base.getX() && f.getZ() == base.getZ() && f.getY() >= base.getY() + 2;
			}
		}, base.up(2));
		if (g == Nav.FAILED || bot.nav.gaveUp()) {
			bot.nav.reset();
			emBase = null;
			return false;
		}
		return true;
	}

	private void leavePillar() {
		if (emBase != null) emCool = runTicks + 300;
		emBase = null;
		bot.keys.sneak(false);
	}

	private boolean angryEndermanNear(double r) {
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof EntityEnderman && !e.isDead && ((EntityEnderman) e).isScreaming() && mc.player.getDistanceSqToEntity(e) < r * r) return true;
		}
		return false;
	}

	private boolean endermanNear(double r) {
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof EntityEnderman && !e.isDead && mc.player.getDistanceSqToEntity(e) < r * r) return true;
		}
		return false;
	}

	/** On the top block of the pillar at base, standing. */
	private static boolean onPillar(BlockPos base, int top) {
		return base != null && mc.player.onGround && mc.player.posY >= top - 0.01 && Nav.feet().getX() == base.getX() && Nav.feet().getZ() == base.getZ();
	}

	/** Sneaks on the pillar top, faces the mob and hits it at full swing in vanilla reach (3 blocks). @return true if in reach */
	private boolean hitFromPillar(EntityLivingBase g) {
		bot.nav.reset();
		bot.keys.release();
		bot.keys.sneak(true); // never off the edge
		AxisAlignedBB b = g.getEntityBoundingBox();
		Nav.face(g.posX, Math.min(b.maxY - 0.3, mc.player.posY + mc.player.getEyeHeight() - 0.5), g.posZ);
		bot.fight.holdWeapon();
		if (Math.sqrt(Fight.distToBox(b)) > 3.0) return false;
		if (mc.player.getCooledAttackStrength(0.5F) >= 0.95F) {
			mc.playerController.attackEntity(mc.player, g);
			mc.player.swingArm(EnumHand.MAIN_HAND);
		}
		return true;
	}

	private boolean fightEnderman(double r) {
		EntityEnderman best = null;
		double bd = r * r;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityEnderman) || e.isDead || ((EntityEnderman) e).getHealth() <= 0 || e.isInWater()) continue;
			if (bot.skipItems.contains(Integer.valueOf(-e.getEntityId()))) continue;
			double d = mc.player.getDistanceSqToEntity(e);
			if (d < bd) {
				bd = d;
				best = (EntityEnderman) e;
			}
		}
		if (best != null) {
			// the clock runs until a pearl comes, not per enderman: the nearest one changing every few
			// seconds kept it at 0 while it got nowhere
			if (n(Items.ENDER_PEARL) != endermanPearls) {
				endermanPearls = n(Items.ENDER_PEARL);
				endermanTicks = 0;
			}
			endermanId = best.getEntityId();
			if (++endermanTicks < 900) {
				boolean see = best.isScreaming() || emBase != null || bd < 16 * 16 || bd < 24 * 24 && mc.player.canEntityBeSeen(best);
				if (see && endermanPillar(best, true)) return true;
				bot.action = "fighting an enderman (" + n(Items.ENDER_PEARL) + "/" + eyesNeeded() + " pearls)";
				bot.fight.attack(best, null);
				return true;
			}
			bot.skipItems.add(Integer.valueOf(-best.getEntityId()));
			endermanTicks = 600; // 15 seconds for the next one
		}
		return false;
	}

	// ---- the spawn: run it, or make a new world -----------------------------------------------------

	private static int worldsMade;
	private static boolean newRunPending;
	private boolean spawnChecked, villageDone;
	private int[] spawnInfo;
	private String spawnBiome = "";
	private BlockPos village;
	private int villageStart = -1, chestOpenAt = -1, chestTries;
	private BlockPos chest;
	private final java.util.Set<BlockPos> looted = new java.util.HashSet<BlockPos>();

	/** "spawn village D X Z temple D X Z fortress D lava D X Y Z biome NAME" */
	private void spawnAnswer(String[] w) {
		if (w.length < 18) return;
		spawnInfo = new int[] { Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]), Integer.parseInt(w[6]), Integer.parseInt(w[10]),
				Integer.parseInt(w[12]) };
		spawnBiome = w[17];
	}

	private boolean emptyHanded() {
		for (int i = 0; i < 36; i++) {
			if (!borealis.client.util.InvUtil.isEmpty(mc.player.inventory.getStackInSlot(i)))
				return false;
		}
		return true;
	}

	/**
	 * Like a runner on random seeds: look at what's near the spawn first. A fortress far off in the
	 * nether, or neither a village nor lava for a portal near, or an ocean spawn, is a bad seed: a
	 * new world is quicker than playing it (only at the start of a run, with nothing in your bag).
	 * @return true while looking, or when it left for a new world
	 */
	private boolean spawnCheck() {
		if (spawnChecked) return false;
		if (runTicks > 1200 || mc.player.dimension != 0) {
			spawnChecked = true;
			return false;
		}
		if (spawnInfo == null) {
			stage = "Spawn";
			bot.keys.release();
			bot.action = "looking around the spawn";
			if (runTicks > 300) { // no answer
				spawnChecked = true;
				return false;
			}
			ask("spawn");
			return true;
		}
		spawnChecked = true;
		int vd = spawnInfo[0], td = spawnInfo[3], fd = spawnInfo[4], ld = spawnInfo[5];
		List<String> bad = new ArrayList<String>();
		if (fd == -1 || fd > 220) bad.add(fd < 0 ? "no fortress in the nether" : "the fortress is " + fd + " blocks away in the nether");
		boolean villageNear = vd >= 0 && vd <= 250, lavaNear = ld >= 0 && ld <= 96;
		if (!villageNear && !lavaNear) bad.add("no village or lava near");
		if (spawnBiome.toLowerCase().contains("ocean")) bad.add("an ocean spawn");
		String seen = "village " + (vd < 0 ? "none" : vd + " blocks") + ", temple " + (td < 0 ? "none" : td + " blocks") + ", lava "
				+ (ld < 0 ? "none" : ld + " blocks") + ", fortress " + (fd == -2 ? "unknown" : fd < 0 ? "none" : fd + " nether blocks") + ", " + spawnBiome.replace('_', ' ');
		if (bad.isEmpty()) {
			System.out.println("[Speedrun] spawn: " + seen + ": good, running it");
			if (villageNear) village = new BlockPos(spawnInfo[1], 0, spawnInfo[2]);
			return false;
		}
		String why = bad.get(0);
		for (int i = 1; i < bad.size(); i++) why += ", " + bad.get(i);
		if (!newWorlds.getValBoolean() || worldsMade >= (int) maxWorlds.getValDouble() || !emptyHanded()) {
			System.out.println("[Speedrun] spawn: " + seen + ": not great (" + why + "), running it anyway");
			if (villageNear) village = new BlockPos(spawnInfo[1], 0, spawnInfo[2]);
			return false;
		}
		worldsMade++;
		System.out.println("[Speedrun] spawn: " + seen + ": bad (" + why + "), new world " + worldsMade + "/" + (int) maxWorlds.getValDouble());
		PlayerUtil.chat("\u00a7eSpeedrunBot: bad spawn (" + why + "), making a new world");
		String cur = net.lax1dude.eaglercraft.sp.SingleplayerServerController.bcWorldFolder;
		String del = cur != null && cur.startsWith(BOT_WORLD) ? cur : null;
		newRunPending = true;
		net.minecraft.world.WorldType type = mc.world.getWorldType(); // the new world is the same kind (Modern stays Modern)
		bot.reset();
		bot.keys.releaseAll();
		mc.world.sendQuittingDisconnectingPacket();
		mc.loadWorld((net.minecraft.client.multiplayer.WorldClient) null);
		mc.shutdownIntegratedServer(new GuiNewRunWorld(del, worldsMade, type));
		return true;
	}

	private static boolean wanted(net.minecraft.item.ItemStack s) {
		Item i = s.getItem();
		return i == Items.IRON_INGOT || i == Items.GOLD_INGOT || i == Items.DIAMOND || i == Items.BREAD || i == Items.APPLE || i == Items.GOLDEN_APPLE
				|| i == Items.WHEAT || i == Items.ENDER_PEARL || i == Items.FLINT || i == Items.IRON_PICKAXE || i == Items.IRON_SWORD
				|| i == Items.IRON_HELMET || i == Items.IRON_CHESTPLATE || i == Items.IRON_LEGGINGS || i == Items.IRON_BOOTS || i == Items.DIAMOND_PICKAXE
				|| i == Items.DIAMOND_SWORD || i == Items.BUCKET || i == Items.POTATO || i == Items.CARROT || i == Items.COOKED_BEEF
				|| i == Items.COOKED_PORKCHOP || i == Items.GOLDEN_BOOTS || i == Items.FLINT_AND_STEEL || i == Items.SHEARS
				|| i == Item.getItemFromBlock(Blocks.OBSIDIAN) || i == Item.getItemFromBlock(Blocks.WOOL) || i == Item.getItemFromBlock(Blocks.BED)
				|| i == Items.BED || i == Items.GOLDEN_CARROT || i == Item.getItemFromBlock(Blocks.GOLD_BLOCK);
	}

	/**
	 * A village near the spawn: its chests (the blacksmith's has iron, sometimes obsidian and
	 * diamonds), and ripe crops for bread. At most 3 minutes there, then on with the run.
	 * @return true while busy there
	 */
	private boolean village() {
		if (village == null || villageDone) return false;
		if (pickTier() >= 3 && bot.inv.count(Inv.FOOD) >= 8) {
			villageDone = true;
			return false;
		}
		stage = "Village";
		BlockPos vc = new BlockPos(village.getX(), (int) mc.player.posY, village.getZ());
		if (villageStart < 0) {
			if (flat(vc) > 32) {
				final BlockPos v = vc;
				bot.action = "going to the village (" + (int) flat(vc) + " blocks)";
				int g = bot.nav.go("village" + v.getX() + "," + v.getZ(), new Nav.Goal() {
					public boolean reached(BlockPos f) {
						double dx = f.getX() - v.getX(), dz = f.getZ() - v.getZ();
						return dx * dx + dz * dz <= 28 * 28;
					}
				}, v);
				if (g == Nav.FAILED || bot.nav.gaveUp() || runTicks > 4800) {
					System.out.println("[Speedrun] couldn't get to the village, going on without it");
					bot.nav.reset();
					villageDone = true;
				}
				return true;
			}
			villageStart = runTicks;
			split("Village");
		}
		if (runTicks - villageStart > 3600) {
			finishVillage("3 minutes there");
			return false;
		}
		if (golem(40)) return true;
		if (bot.pickUpDrops()) return true;
		// chests first
		if (chest == null) {
			int y = (int) mc.player.posY;
			chest = Scan.nearest(Scan.blocks(Blocks.CHEST), 48, y - 12, y + 12, false, looted);
			chestOpenAt = -1;
		}
		if (chest != null) {
			lootChest();
			return true;
		}
		// ripe crops for food
		if (bot.inv.count(Inv.FOOD) + n(Items.WHEAT) / 3 < 10) {
			int y = (int) mc.player.posY;
			int g = bot.gather(new Scan.Want() {
				public boolean is(IBlockState s, BlockPos p) {
					return s.getBlock() instanceof net.minecraft.block.BlockCrops && ((net.minecraft.block.BlockCrops) s.getBlock()).isMaxAge(s);
				}
			}, 40, y - 6, y + 6);
			if (g != Bot.NONE) {
				bot.action = "harvesting the village crops";
				return true;
			}
		}
		if (n(Items.WHEAT) >= 3) {
			craft(Craft.BREAD);
			return true;
		}
		finishVillage("done");
		return false;
	}

	// ---- the village's iron golem: 3 to 5 iron, hit from a pillar it can't reach ----------------------

	private int golemId = -1, golemTicks, golemOutOfReach, golemsKilled, golemLoot = -1, golemIronBefore;
	private BlockPos golemBase;
	private final java.util.Set<Integer> golemSkip = new java.util.HashSet<Integer>();

	/**
	 * An iron golem hits for 7 to 21 and throws you in the air, so runners don't fight it on the
	 * ground: pillar up 3 blocks next to it, out of its reach (about 3 blocks from its feet), and hit
	 * it from the top. Only with blocks to pillar with and while iron is short.
	 * @return true while fighting it
	 */
	private boolean golem(double range) {
		if (golemLoot >= 0) { // its iron drops where it fell: pick it up before anything else
			bot.action = "picking up the iron golem's iron";
			if (++golemLoot < 20) { // the drops take a moment to show up
				bot.keys.release();
				return true;
			}
			if (golemLoot < 400 && bot.pickUpDrops()) return true;
			int left = 0;
			Entity nearest = null;
			for (Entity e : mc.world.loadedEntityList) {
				if (e instanceof net.minecraft.entity.item.EntityItem && !e.isDead && mc.player.getDistanceSqToEntity(e) < 16 * 16
						&& ((net.minecraft.entity.item.EntityItem) e).getEntityItem().getItem() == Items.IRON_INGOT) {
					left++;
					if (nearest == null || mc.player.getDistanceSqToEntity(e) < mc.player.getDistanceSqToEntity(nearest)) nearest = e;
				}
			}
			if (nearest != null && golemLoot < 400) { // further than the usual item search (it walked off before it died)
				int g = bot.goNear(new BlockPos(nearest.posX, nearest.posY + 0.3, nearest.posZ), 1.2, "picking up the iron golem's iron");
				if (g != Nav.FAILED && !bot.nav.gaveUp()) return true;
				bot.nav.reset();
			}
			System.out.println("[Speedrun] got " + (n(Items.IRON_INGOT) - golemIronBefore) + " iron from the iron golem"
					+ (left > 0 ? " (" + left + " iron left on the ground)" : ""));
			golemLoot = -1;
		}
		net.minecraft.entity.monster.EntityIronGolem g = null;
		if (golemId >= 0) {
			Entity e = mc.world.getEntityByID(golemId);
			if (e instanceof net.minecraft.entity.monster.EntityIronGolem && !e.isDead && ((EntityLivingBase) e).getHealth() > 0) {
				g = (net.minecraft.entity.monster.EntityIronGolem) e;
			} else {
				if (e == null || ((EntityLivingBase) e).getHealth() <= 0) {
					golemsKilled++;
					golemLoot = 0;
					System.out.println("[Speedrun] killed the iron golem (" + golemTicks / 20 + " s)");
				}
				golemSkip.add(Integer.valueOf(golemId)); // it lies there a second while it dies
				golemDone();
				return false;
			}
		} else {
			if (n(Items.IRON_INGOT) >= 10 || bot.inv.blockCount() < 4) return false;
			double bd = range * range;
			for (Entity e : mc.world.loadedEntityList) {
				if (!(e instanceof net.minecraft.entity.monster.EntityIronGolem) || e.isDead || ((EntityLivingBase) e).getHealth() <= 0
						|| golemSkip.contains(Integer.valueOf(e.getEntityId())))
					continue;
				double d = mc.player.getDistanceSqToEntity(e);
				if (d < bd) {
					bd = d;
					g = (net.minecraft.entity.monster.EntityIronGolem) e;
				}
			}
			if (g == null) return false;
			golemId = g.getEntityId();
			golemTicks = 0;
			golemOutOfReach = 0;
			golemBase = null;
			golemIronBefore = n(Items.IRON_INGOT);
			System.out.println("[Speedrun] an iron golem at " + (int) g.posX + " " + (int) g.posY + " " + (int) g.posZ + ": going to pillar up next to it");
		}
		if (++golemTicks > 2400 || bot.inv.blockCount() == 0 && golemBase != null && mc.player.posY < golemBase.getY() + 2.5) {
			System.out.println("[Speedrun] gave up on the iron golem (" + (golemTicks > 2400 ? "2 minutes" : "out of blocks") + ")");
			golemSkip.add(Integer.valueOf(golemId));
			golemDone();
			return false;
		}
		if (mc.player.getHealth() < 8) { // it got a hit in: get away, come back healed
			bot.keys.sneak(false);
			golemBase = null;
			runFrom(g);
			return true;
		}
		final int top = (int) Math.floor(g.posY) + 3;
		double dx = g.posX - mc.player.posX, dz = g.posZ - mc.player.posZ, flat = Math.sqrt(dx * dx + dz * dz);
		if (onPillar(golemBase, top)) {
			if (hitFromPillar(g)) {
				golemOutOfReach = 0;
				bot.action = "hitting the iron golem from a pillar (" + (int) g.getHealth() + " hp left)";
			} else {
				bot.action = "waiting on the pillar for the iron golem";
				if (++golemOutOfReach > 200) { // it walked off: down, and a new pillar by it
					System.out.println("[Speedrun] the iron golem walked away from the pillar, following it");
					bot.keys.sneak(false);
					golemBase = null;
					golemOutOfReach = 0;
				}
			}
			return true;
		}
		bot.keys.sneak(false);
		if (golemBase == null) {
			if (flat > 3.0 || flat < 1.6 || !mc.player.onGround) {
				final Entity ge = g;
				bot.action = "going to the iron golem (" + (int) flat + " blocks)";
				int r = bot.nav.go("golem" + ((int) g.posX >> 1) + "," + ((int) g.posZ >> 1), new Nav.Goal() {
					public boolean reached(BlockPos f) {
						double ax = f.getX() + 0.5 - ge.posX, az = f.getZ() + 0.5 - ge.posZ, d = ax * ax + az * az;
						return d >= 1.8 * 1.8 && d <= 2.8 * 2.8;
					}
				}, new BlockPos(g.posX, g.posY, g.posZ));
				if (r == Nav.FAILED || bot.nav.gaveUp()) {
					bot.nav.reset();
					if (golemTicks > 600) {
						System.out.println("[Speedrun] couldn't get next to the iron golem, leaving it");
						golemSkip.add(Integer.valueOf(golemId));
						golemDone();
						return false;
					}
				}
				return true;
			}
			golemBase = Nav.feet();
			bot.nav.reset();
		}
		final BlockPos base = golemBase;
		bot.action = "pillaring up by the iron golem";
		int r = bot.nav.go("golempillar" + base.getX() + "," + base.getZ() + "," + top, new Nav.Goal() {
			public boolean reached(BlockPos f) {
				return f.getX() == base.getX() && f.getZ() == base.getZ() && f.getY() >= top;
			}
		}, new BlockPos(base.getX(), top, base.getZ()));
		if (r == Nav.FAILED || bot.nav.gaveUp()) {
			bot.nav.reset();
			golemBase = null;
		}
		return true;
	}

	private void golemDone() {
		golemId = -1;
		golemBase = null;
		bot.keys.sneak(false);
		bot.nav.reset();
	}

	private void finishVillage(String why) {
		villageDone = true;
		if (mc.player.openContainer != mc.player.inventoryContainer) mc.player.closeScreen();
		System.out.println("[Speedrun] village " + why + ": " + looted.size() + " chests, " + n(Items.IRON_INGOT) + " iron, " + bot.inv.count(Inv.FOOD) + " food, "
				+ n(Blocks.OBSIDIAN) + " obsidian" + (golemsKilled > 0 ? ", " + golemsKilled + " iron golem" : ""));
	}

	/** Walks to the chest, opens it, shift-clicks out what helps the run, one item a tick. */
	private void lootChest() {
		usedContainer = true;
		if (mc.player.openContainer instanceof net.minecraft.inventory.ContainerChest) {
			net.minecraft.inventory.ContainerChest cc = (net.minecraft.inventory.ContainerChest) mc.player.openContainer;
			if (runTicks - chestOpenAt < 6) return; // the server fills it on opening
			int size = cc.getLowerChestInventory().getSizeInventory();
			for (int i = 0; i < size; i++) {
				net.minecraft.item.ItemStack s = cc.getSlot(i).getStack();
				if (borealis.client.util.InvUtil.isEmpty(s) || !wanted(s)) continue;
				bot.action = "taking " + s.getDisplayName() + " from a chest";
				mc.playerController.windowClick(cc.windowId, i, 0, net.minecraft.inventory.ClickType.QUICK_MOVE, mc.player);
				return;
			}
			System.out.println("[Speedrun] looted a chest at " + chest.getX() + " " + chest.getY() + " " + chest.getZ());
			chestTries = 0;
			looted.add(chest);
			chest = null;
			mc.player.closeScreen();
			return;
		}
		double reach = chestTries == 0 ? 4.0 : 2.6; // closer after a try that didn't open
		if (bot.eyeDist(chest) > reach) {
			int g = bot.goNear(chest, reach - 0.5, "going to a chest");
			if (g == Nav.FAILED || bot.nav.gaveUp()) {
				bot.nav.reset();
				System.out.println("[Speedrun] can't get to the chest at " + chest.getX() + " " + chest.getY() + " " + chest.getZ());
				looted.add(chest);
				chest = null;
				chestTries = 0;
			}
			return;
		}
		bot.keys.release();
		if (chestOpenAt < 0 || runTicks - chestOpenAt > 40) {
			if (chestOpenAt >= 0 && runTicks - chestOpenAt > 40) { // it didn't open: closer and again, 3 tries
				if (++chestTries >= 3) {
					System.out.println("[Speedrun] the chest at " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " won't open, leaving it");
					looted.add(chest);
					chest = null;
					chestTries = 0;
					return;
				}
				chestOpenAt = -1;
				return;
			}
			bot.action = "opening a chest";
			bot.useOn(chest, EnumFacing.UP);
			chestOpenAt = runTicks;
		}
	}

	// ---- a bastion remnant -------------------------------------------------------------------------

	private BlockPos bastion;
	private boolean bastionNone, bastionDone;
	private int bastionTicks, bastionStart, bastionGold, pigWalk, bastionTravel;

	/**
	 * Speedrunners take their pearls from a bastion (its chests' gold and obsidian, its gold blocks,
	 * then gold thrown to the piglins living there) or from the endermen of a warped forest. The
	 * "Nether pearls" setting picks one, or the nearer of the two. When one runs dry the other is
	 * still there. @return true while busy at the bastion
	 */
	private boolean bastionLoot() {
		if (bastionNone || bastionDone || pearlsDone()) return false;
		String mode = pearlSource.getValString();
		if (mode.equals("Warped forest") && !warpedNone) return false;
		if (bastion == null) {
			ask("bastion");
			if (asking == null || !asking.equals("bastion")) return false;
			bot.action = "asking where a bastion is";
			if (!stepOutOfPortal()) bot.keys.release();
			return true;
		}
		double db = flat(bastion);
		if (bastionTicks == 0) {
			if (db > 400) {
				bastionNone = true;
				System.out.println("[Speedrun] bastion " + (int) db + " blocks away: too far");
				return false;
			}
			if (mode.equals("Nearest") && !warpedNone) {
				if (warped == null) { // both answers first, then the nearer
					ask("warped");
					if (asking != null && asking.equals("warped")) {
						bot.action = "asking where a warped forest is";
						if (!stepOutOfPortal()) bot.keys.release();
						return true;
					}
				}
				if (warped != null && flat(warped) + 16 < db) return false; // the forest is nearer: endermen it is
			}
			// the nearer of the fortress and the bastion first
			if (!rodsDone() && fortress != null && db > flat(fortress) + 20) return false;
		}
		if (stepOutOfPortal()) return true;
		stage = "Pearls";
		boolean there = db < 9 && Math.abs(mc.player.posY - bastion.getY()) < 10 || bastionTicks > 0;
		if (!there) {
			final BlockPos b = bastion;
			bot.action = "going to the bastion (" + (int) db + " blocks)";
			int g = bot.nav.go("bastion" + b, new Nav.Goal() {
				public boolean reached(BlockPos f) {
					double dx = f.getX() - b.getX(), dz = f.getZ() - b.getZ();
					return dx * dx + dz * dz <= 64 && Math.abs(f.getY() - b.getY()) <= 8;
				}
			}, b);
			if (g == Nav.FAILED || bot.nav.gaveUp()) bot.nav.reset();
			if (++bastionTravel > 3600) { // 3 minutes and not there: the other way to pearls
				finishBastion("out of reach after 3 minutes");
				return false;
			}
			return true;
		}
		if (bastionTicks == 0) {
			split("Bastion");
			bastionStart = n(Items.ENDER_PEARL);
			bastionGold = 0;
			chest = null;
			System.out.println("[Speedrun] at the bastion with " + bastionStart + " pearls, " + eyesNeeded() + " needed");
		}
		if (++bastionTicks > 6000) { // 5 minutes
			finishBastion("5 minutes there");
			return false;
		}
		// low: eat here (healing comes from a full food bar), not wander off to the fortress or the forest meanwhile
		if (mc.player.getHealth() < 10 && bot.inv.count(Inv.FOOD) > 0 && mc.player.getFoodStats().getFoodLevel() < 20 && bot.fight.eat()) {
			bot.action = "eating at the bastion";
			return true;
		}
		if (bot.pickUpDrops()) return true;
		int y = bastion.getY();
		// 1. the chests
		if (chest == null) {
			chest = Scan.nearest(Scan.blocks(Blocks.CHEST), 24, y - 2, y + 12, false, looted);
			chestOpenAt = -1;
		}
		if (chest != null) {
			lootChest();
			if (bot.action.startsWith("going") || bot.action.startsWith("opening") || bot.action.startsWith("taking"))
				bot.action = bot.action.replace("a chest", "a bastion chest") + " (" + n(Items.GOLD_INGOT) + " gold)";
			return true;
		}
		if (mc.player.openContainer != mc.player.inventoryContainer && mc.player.openContainer instanceof net.minecraft.inventory.ContainerChest) mc.player.closeScreen();
		// 2. the gold blocks of the treasure pedestal (an iron pickaxe breaks them; 9 ingots each)
		if (pickTier() >= 3 && n(Blocks.GOLD_BLOCK) < 4) {
			int g = bot.gather(Scan.blocks(Blocks.GOLD_BLOCK), 16, y - 2, y + 10);
			if (g != Bot.NONE) {
				bot.action = "mining the bastion's gold blocks";
				return true;
			}
		}
		if (n(Blocks.GOLD_BLOCK) > 0) {
			bot.action = "gold blocks to ingots";
			craft(Craft.GOLD_INGOTS);
			return true;
		}
		// 3. gold boots so the piglins trade instead of fight, if there's a table to make them on
		if (wantGold() && n(Items.GOLD_INGOT) >= 4 && (tableNear() || bot.inv.has(Item.getItemFromBlock(Blocks.CRAFTING_TABLE)))) {
			craft(Craft.GOLD_BOOTS);
			return true;
		}
		// 4. trade the gold with the piglins (barter() throws it once one is close)
		if (n(Items.GOLD_INGOT) > (wantGold() ? 4 : 0)) {
			Entity pig = null;
			double bd = 32 * 32;
			for (Entity e : mc.world.loadedEntityList) {
				if (e.isDead || !(e instanceof net.minecraft.backport.v1_16.mob.EntityPiglin) || ((EntityLivingBase) e).isChild()) continue;
				double d = mc.player.getDistanceSqToEntity(e);
				if (d < bd) {
					bd = d;
					pig = e;
				}
			}
			if (pig != null) {
				pigWalk = runTicks;
				final Entity p = pig;
				bot.action = "taking gold to a piglin (" + n(Items.GOLD_INGOT) + " gold, " + n(Items.ENDER_PEARL) + "/" + eyesNeeded() + " pearls)";
				if (bd > 5 * 5 || !mc.player.canEntityBeSeen(pig)) {
					bot.goNear(new BlockPos(p), 3.5, bot.action);
					if (bot.nav.gaveUp()) bot.nav.reset();
				} else {
					bot.keys.release();
					Nav.face(p.posX, p.posY + 1, p.posZ);
				}
				return true;
			}
			if (runTicks - pigWalk < 600) { // none in sight: they wander, wait a little
				bot.action = "waiting for a piglin to trade with";
				bot.keys.release();
				return true;
			}
		}
		if (barters > 0 && runTicks - barterAt < 200) return true; // the last trade's items
		finishBastion("done");
		return false;
	}

	private void finishBastion(String why) {
		bastionDone = true;
		chest = null;
		if (mc.player.openContainer != mc.player.inventoryContainer) mc.player.closeScreen();
		System.out.println("[Speedrun] bastion " + why + ": " + (n(Items.ENDER_PEARL) - bastionStart) + " pearls, " + barters + " trades, "
				+ n(Items.GOLD_INGOT) + " gold left, " + n(Blocks.OBSIDIAN) + " obsidian");
	}

	// ---- pearls in a warped forest ----------------------------------------------------------------

	private BlockPos warped;
	private boolean warpedNone;
	private int warpedTicks, warpedPearlsAt, warpedRoam;
	private BlockPos warpedSpot;

	private static double flat(BlockPos a) {
		double dx = a.getX() - mc.player.posX, dz = a.getZ() - mc.player.posZ;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private boolean onWarped() {
		BlockPos below = new BlockPos(mc.player.posX, mc.player.posY - 0.5, mc.player.posZ);
		return mc.world.getBlockState(below).getBlock() == net.minecraft.backport.v1_16.Backport116.WARPED_NYLIUM;
	}

	/**
	 * Endermen crowd warped forests in the nether (1.16 speedruns get their pearls there or from
	 * piglins). Goes to the nearest one and hunts them, before the fortress when it is nearer. Gives up
	 * (pearls in the overworld at night instead) when it's far, or after 4 minutes there.
	 * @return true while busy with it
	 */
	private boolean warpedPearls() {
		if (warpedNone || pearlsDone()) return false;
		if (pearlSource.getValString().equals("Bastion") && !bastionNone && !bastionDone) return false;
		if (bastionTicks > 0 && !bastionDone) return false; // at the bastion (healing a moment): not off to the forest
		if (warped == null) {
			ask("warped");
			if (asking == null || !asking.equals("warped")) return false;
			bot.action = "asking where a warped forest is";
			if (!stepOutOfPortal()) bot.keys.release();
			return true;
		}
		double dw = flat(warped);
		if (warpedTicks == 0 && dw > 400) {
			warpedNone = true;
			System.out.println("[Speedrun] warped forest " + (int) dw + " blocks away: too far, pearls from the overworld");
			return false;
		}
		// the nearer of the fortress and the forest first
		if (!rodsDone() && warpedTicks == 0 && (fortress == null || dw > flat(fortress) + 20)) return false;
		if (stepOutOfPortal()) return true;
		stage = "Pearls";
		boolean there = dw < 40 || onWarped() || warpedTicks > 0;
		if (!there) {
			final BlockPos w = warped;
			bot.action = "going to the warped forest (" + (int) dw + " blocks)";
			bot.nav.go("warped" + w, new Nav.Goal() {
				public boolean reached(BlockPos f) {
					double dx = f.getX() - w.getX(), dz = f.getZ() - w.getZ();
					return dx * dx + dz * dz <= 36 * 36;
				}
			}, new BlockPos(w.getX(), (int) mc.player.posY, w.getZ()));
			if (bot.nav.gaveUp()) bot.nav.reset();
			return true;
		}
		if (warpedTicks == 0) {
			split("Warped forest");
			warpedPearlsAt = n(Items.ENDER_PEARL);
			System.out.println("[Speedrun] in the warped forest with " + warpedPearlsAt + " pearls, " + eyesNeeded() + " needed");
		}
		if (++warpedTicks > 4800) { // 4 minutes: the overworld at night will do the rest
			warpedNone = true;
			System.out.println("[Speedrun] warped forest: " + (n(Items.ENDER_PEARL) - warpedPearlsAt) + " pearls in 4 minutes, going on");
			return false;
		}
		if (mc.player.getHealth() < 10 && bot.inv.count(Inv.FOOD) > 0) return false; // let it eat and heal (needEat)
		if (!angryEndermanNear(12) && bot.pickUpDrops()) { // the pearls first, while none is after you
			emBase = null; // a new pillar wherever it ends up (no wait: it left on purpose)
			return true;
		}
		if (fightEnderman(32)) return true;
		if (bot.pickUpDrops()) return true;
		// none in sight: walk about the forest (they spawn 12-40 blocks around you)
		if (warpedSpot == null || ++warpedRoam > 400 || flat(warpedSpot) < 4) {
			double a = Math.random() * Math.PI * 2;
			warpedSpot = new BlockPos(warped.getX() + Math.cos(a) * 24, mc.player.posY, warped.getZ() + Math.sin(a) * 24);
			warpedRoam = 0;
			bot.nav.reset();
		}
		final BlockPos t = warpedSpot;
		bot.action = "looking for endermen in the warped forest (" + n(Items.ENDER_PEARL) + "/" + eyesNeeded() + " pearls)";
		bot.nav.go("roam" + t, new Nav.Goal() {
			public boolean reached(BlockPos f) {
				return Math.abs(f.getX() - t.getX()) + Math.abs(f.getZ() - t.getZ()) < 4;
			}
		}, t);
		if (bot.nav.gaveUp()) {
			bot.nav.reset();
			warpedSpot = null;
		}
		return true;
	}

	// ---- long trips ------------------------------------------------------------------------------

	private BlockPos travelTo;
	private int travelAt = -1000, straightTicks;

	/**
	 * A long trip: the pathfinder over land, and where it finds no way (a sea in between) straight
	 * at it for a while (in water, swimToLand then swims on toward it instead of back to shore).
	 */
	private void travel(BlockPos to, double dist, String why) {
		travelTo = to;
		travelAt = runTicks;
		if (straightTicks > 0) {
			straightTicks--;
			bot.action = why + " - straight on";
			Nav.face(to.getX() + 0.5, mc.player.posY + mc.player.getEyeHeight(), to.getZ() + 0.5);
			double yaw = Math.toRadians(mc.player.rotationYaw);
			BlockPos ahead = new BlockPos(mc.player.posX - Math.sin(yaw) * 1.2, mc.player.posY + 0.5, mc.player.posZ + Math.cos(yaw) * 1.2);
			boolean ok = Nav.liquid(ahead) && !Nav.lava(ahead);
			for (int k = 0; k <= 4 && !ok; k++) {
				if (Nav.lava(ahead.down(k))) break;
				ok = Nav.solid(ahead.down(k)) || (Nav.liquid(ahead.down(k)) && !Nav.lava(ahead.down(k)));
			}
			if (!ok) { // a cliff or lava: back to the pathfinder
				straightTicks = 0;
				bot.keys.release();
				return;
			}
			bot.keys.forward(true);
			bot.keys.sprint(true);
			// sprint-jump where the ground ahead is flat
			boolean flat = Nav.solid(ahead.down()) && Nav.passable(ahead) && Nav.passable(ahead.up()) && Nav.passable(Nav.feet().up(2));
			bot.keys.jump(mc.player.onGround && (mc.player.isCollidedHorizontally || flat && mc.player.isSprinting() && !mc.player.isInWater()));
			return;
		}
		bot.goNear(to, dist, why);
		if (bot.nav.gaveUp() || bot.nav.problem.length() > 0) {
			bot.nav.reset();
			straightTicks = 200;
		}
	}

	/** Swimming on a long trip: keep going toward where you're headed. */
	private boolean swimOn() {
		if (travelTo == null || runTicks - travelAt > 40) return false;
		double dx = travelTo.getX() - mc.player.posX, dz = travelTo.getZ() - mc.player.posZ;
		if (dx * dx + dz * dz < 8 * 8) return false;
		if ("Stronghold".equals(stage) && frames == null && runTicks % 100 == 0) ask("stronghold"); // the exact room, once it's generated
		bot.dig.stop();
		bot.action = "swimming on (" + (int) Math.sqrt(dx * dx + dz * dz) + " blocks)";
		Nav.face(travelTo.getX() + 0.5, mc.player.posY + mc.player.getEyeHeight(), travelTo.getZ() + 0.5);
		mc.player.rotationPitch = 0;
		bot.keys.forward(true);
		bot.keys.jump(true); // stays at the surface
		travelAt = runTicks; // still on the trip
		return true;
	}

	// ---- stronghold ------------------------------------------------------------------------------

	private void stronghold() {
		if (strongholdNone) {
			bot.action = "this world has no stronghold";
			bot.keys.release();
			return;
		}
		if (strongholdArea == null) {
			ask("stronghold");
			bot.action = "asking where the stronghold is";
			bot.keys.release();
			return;
		}
		if (enterPortal(Blocks.END_PORTAL, 8)) return;
		if (frames == null) {
			BlockPos f = Nav.feet();
			double dx = f.getX() - strongholdArea.getX(), dz = f.getZ() - strongholdArea.getZ();
			if (dx * dx + dz * dz < 96 * 96 && runTicks % 100 == 0) {
				// the portal room's chunks are loaded by now: look for the frames ourselves too
				java.util.Set<BlockPos> found = new java.util.HashSet<BlockPos>();
				for (int k = 0; k < 12; k++) {
					BlockPos p = Scan.nearest(Scan.blocks(Blocks.END_PORTAL_FRAME), 112, 0, 90, false, found);
					if (p == null) break;
					found.add(p);
				}
				if (found.size() >= 12) {
					frames = new ArrayList<BlockPos>(found);
					framesFilledAtAsk = 0;
					strongholdArea = frames.get(0);
					return;
				}
				ask("stronghold");
			}
			travel(strongholdArea, 8, "going to the stronghold (" + (int) Math.sqrt(dx * dx + dz * dz) + " blocks)");
			return;
		}
		// fill each empty frame
		for (BlockPos f : frames) {
			if (!mc.world.isBlockLoaded(f, false)) { // far away still: travel there first
				BlockPos me = Nav.feet();
				double dx = me.getX() - f.getX(), dz = me.getZ() - f.getZ();
				travel(f, 4.0, "going to the stronghold (" + (int) Math.sqrt(dx * dx + dz * dz) + " blocks)");
				return;
			}
			IBlockState s = mc.world.getBlockState(f);
			if (s.getBlock() != Blocks.END_PORTAL_FRAME || s.getValue(BlockEndPortalFrame.EYE).booleanValue()) continue;
			if (bot.eyeDist(f) > 4.2) {
				BlockPos me = Nav.feet();
				double dx = me.getX() - f.getX(), dz = me.getZ() - f.getZ();
				bot.goNear(f, 4.0, "going to the portal room (" + (int) Math.sqrt(dx * dx + dz * dz) + " blocks)");
				if (bot.nav.gaveUp()) bot.nav.reset();
				return;
			}
			split("Stronghold");
			bot.keys.release();
			bot.action = "putting in eyes of ender";
			if (!bot.inv.hold(Items.ENDER_EYE)) return;
			if (runTicks % 4 == 0) bot.useOn(f, EnumFacing.UP);
			return;
		}
		bot.action = "waiting for the end portal";
		bot.keys.release();
	}

	// ---- the End -------------------------------------------------------------------------------

	private int pillarTop = -1, noDragon;

	private int breathFlee;
	private boolean endHeal;

	/** The breath cloud (or a fireball's) whose ground layer you're in or about to step into, or null. */
	private Entity cloudAt(double x, double y, double z, double margin) {
		Entity best = null;
		double bd = Double.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof net.minecraft.entity.EntityAreaEffectCloud)) continue;
			double keep = ((net.minecraft.entity.EntityAreaEffectCloud) e).getRadius() + margin;
			double dx = x - e.posX, dz = z - e.posZ, d = dx * dx + dz * dz;
			if (d < keep * keep && Math.abs(y - e.posY) < 2.5 && d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/**
	 * In the End the dragon's breath comes before anything else (eating, running from a mob): it kills
	 * in seconds. Step out of it and keep hitting the head while you do if it's in reach.
	 */
	private boolean dodgeBreath() {
		if (pitSafe()) return false;
		Entity cloud = cloudAt(mc.player.posX, mc.player.posY, mc.player.posZ, breathFlee > 0 ? 1.8 : 1.0);
		if (cloud == null) {
			breathFlee = 0;
			return false;
		}
		breathFlee = 1;
		bot.fight.stopEating();
		bot.dig.stop();
		bot.nav.reset();
		double ax = mc.player.posX - cloud.posX, az = mc.player.posZ - cloud.posZ;
		if (ax * ax + az * az < 0.01) ax = 1;
		// away from it, but never into the exit portal (back home) or off the island
		double base = Math.atan2(az, ax);
		double[] turn = { 0, 0.8, -0.8, 1.6, -1.6, 2.4, -2.4 };
		boolean ok = false;
		for (int i = 0; i < turn.length && !ok; i++) {
			double vx = Math.cos(base + turn[i]), vz = Math.sin(base + turn[i]);
			BlockPos c = new BlockPos(mc.player.posX + vx * 1.2, mc.player.posY + 0.5, mc.player.posZ + vz * 1.2);
			Block cb = mc.world.getBlockState(c).getBlock(), db = mc.world.getBlockState(c.down()).getBlock();
			if (cb == Blocks.END_PORTAL || db == Blocks.END_PORTAL) continue;
			if (!(Nav.solid(c.down()) || Nav.solid(c.down(2)) || Nav.solid(c))) continue;
			ax = vx;
			az = vz;
			ok = true;
		}
		EntityDragon dragon = null;
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof EntityDragon) dragon = (EntityDragon) e;
		}
		if (ok && dragon != null && mc.player.getDistanceSqToEntity(dragon.dragonPartHead) < 5.4 * 5.4) {
			// face the head and swing, and side-step out with the movement keys
			bot.fight.attack(dragon, dragon.dragonPartHead);
			double yaw = Math.toRadians(mc.player.rotationYaw);
			double fx = -Math.sin(yaw), fz = Math.cos(yaw), lx = Math.cos(yaw), lz = Math.sin(yaw);
			double df = ax * fx + az * fz, dl = ax * lx + az * lz;
			bot.keys.forward(df > 0.35);
			bot.keys.back(df < -0.35);
			bot.keys.left(dl > 0.35);
			bot.keys.right(dl < -0.35);
			bot.action = "hitting the dragon out of its breath (" + (int) dragon.getHealth() + " HP)";
			return true;
		}
		Nav.face(mc.player.posX + ax, mc.player.posY + 1.6, mc.player.posZ + az);
		bot.keys.release();
		bot.keys.forward(ok);
		bot.keys.sprint(true);
		bot.keys.jump(mc.player.isCollidedHorizontally && mc.player.onGround);
		bot.action = "getting out of the dragon's breath";
		return true;
	}

	private void end() {
		stage = "Dragon";
		EntityDragon dragon = null;
		for (Entity e : mc.world.loadedEntityList) {
			if (e instanceof EntityDragon) dragon = (EntityDragon) e;
		}
		if (dragon != null && (dragon.getHealth() <= 0 || dragon.deathTicks > 0)) {
			win();
			return;
		}
		if (dragon == null && splits.containsKey("End") && ++noDragon > 400 && pillarTop > 0 && near(0, 0, 12)) {
			win(); // it's gone: it was killed
			return;
		}
		if (dragon != null) noDragon = 0;
		if (pillarTop < 0 && mc.world.isBlockLoaded(new BlockPos(0, 64, 0), false)) {
			for (int y = 120; y > 10; y--) {
				if (mc.world.getBlockState(new BlockPos(0, y, 0)).getBlock() == Blocks.BEDROCK) {
					pillarTop = y;
					System.out.println("[Speedrun] exit portal pillar top at y " + y);
					break;
				}
			}
		}
		boolean homeBad = false;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof net.minecraft.entity.EntityAreaEffectCloud)) continue;
			double r = ((net.minecraft.entity.EntityAreaEffectCloud) e).getRadius();
			if (e.posX * e.posX + e.posZ * e.posZ < (r + 4.5) * (r + 4.5)) homeBad = true;
		}
		if (pillarTop < 0) {
			bot.goNear(new BlockPos(0, 64, 0), 10, "heading to the island's centre");
			if (bot.nav.gaveUp()) bot.nav.reset();
			return;
		}
		final int top = pillarTop;
		if (dragon != null && runTicks % 20 == 0 && dragon.posX * dragon.posX + dragon.posZ * dragon.posZ < 25 * 25 && dragon.posY < top + 10)
			System.out.println("[Speedrun] dragon low at " + (int) dragon.posX + " " + (int) dragon.posY + " " + (int) dragon.posZ + ", head "
					+ (int) dragon.dragonPartHead.posX + " " + (int) dragon.dragonPartHead.posY + " " + (int) dragon.dragonPartHead.posZ + ", me "
					+ (int) mc.player.posX + " " + (int) mc.player.posY + " " + (int) mc.player.posZ);
		if (beds.getValDouble() > 0 && bedFight(dragon, top)) return;
		// low on health: get away from where the dragon dives and heal up before going back
		if (mc.player.getHealth() < 10) endHeal = true;
		if (mc.player.getHealth() >= 18) endHeal = false;
		if (endHeal) {
			if (near(0, 0, 14)) {
				bot.goNear(new BlockPos(18, top - 3, 0), 6, "healing away from the dragon");
				if (bot.nav.gaveUp()) bot.nav.reset();
			} else {
				bot.nav.reset();
				bot.keys.release();
				bot.action = "healing away from the dragon (" + (int) mc.player.getHealth() + " HP)";
			}
			return;
		}
		if (dragon != null) {
			Entity head = dragon.dragonPartHead;
			double hd = mc.player.getDistanceSqToEntity(head);
			if (hd < 5.4 * 5.4 && mc.player.canEntityBeSeen(head)) {
				bot.action = "hitting the dragon (" + (int) dragon.getHealth() + " HP)";
				bot.fight.attack(dragon, head);
				// right by the head it bites for 10: keep a step or two back (never into the portal)
				if (hd < 2.8 * 2.8) {
					double yaw = Math.toRadians(mc.player.rotationYaw);
					BlockPos c = new BlockPos(mc.player.posX + Math.sin(yaw) * 1.0, mc.player.posY + 0.5, mc.player.posZ - Math.cos(yaw) * 1.0);
					boolean safe = mc.world.getBlockState(c).getBlock() != Blocks.END_PORTAL && mc.world.getBlockState(c.down()).getBlock() != Blocks.END_PORTAL
							&& (Nav.solid(c.down()) || Nav.solid(c.down(2)));
					bot.keys.back(safe);
				}
				return;
			}
		}
		// landed on the portal (its wings shove anything up to two blocks below its body, so stand low)
		boolean perched = dragon != null && dragon.posX * dragon.posX + dragon.posZ * dragon.posZ < 4 && dragon.posY < top + 3;
		if (perched) {
			Entity h = dragon.dragonPartHead;
			Nav.face(h.posX, h.posY, h.posZ);
			if (homeBad) {
				// it's breathing on the portal: creep up beside its head, keeping out of the breath
				bot.nav.reset();
				bot.keys.release();
				bot.action = "waiting for the breath to clear";
				double vx = h.posX - mc.player.posX, vz = h.posZ - mc.player.posZ, l = Math.sqrt(vx * vx + vz * vz);
				if (l > 4.2 && Math.abs(h.posY - mc.player.posY) < 4) {
					vx /= l;
					vz /= l;
					double nx = mc.player.posX + vx * 0.8, nz = mc.player.posZ + vz * 0.8;
					BlockPos c = new BlockPos(nx, mc.player.posY + 0.5, nz);
					boolean safe = cloudAt(nx, mc.player.posY, nz, 1.3) == null && mc.world.getBlockState(c).getBlock() != Blocks.END_PORTAL
							&& mc.world.getBlockState(c.down()).getBlock() != Blocks.END_PORTAL && (Nav.solid(c.down()) || Nav.solid(c));
					bot.keys.forward(safe);
					bot.keys.jump(safe && mc.player.isCollidedHorizontally && mc.player.onGround);
					if (safe) bot.action = "getting beside the dragon's head";
				}
				return;
			}
			// between its body and its head: in reach of the head, behind where its breath lands
			double vx = h.posX - dragon.posX, vz = h.posZ - dragon.posZ, l = Math.sqrt(vx * vx + vz * vz);
			if (l < 0.5) {
				vx = 1;
				l = 1;
			}
			final int sx = (int) Math.floor(vx / l * 3.6), sz = (int) Math.floor(vz / l * 3.6);
			int g = bot.nav.go("perch" + sx + "," + sz, new Nav.Goal() {
				public boolean reached(BlockPos f) {
					double dx = f.getX() + 0.5 - sx - 0.5, dz = f.getZ() + 0.5 - sz - 0.5;
					return dx * dx + dz * dz <= 2.3 && f.getY() <= top - 3 && f.getY() >= top - 7;
				}
			}, new BlockPos(sx, top - 3, sz));
			bot.action = "going in under the dragon's head (" + (int) dragon.getHealth() + " HP)";
			if (g == Nav.FAILED || bot.nav.gaveUp()) bot.nav.reset();
			return;
		}
		// it's flying: wait off to the side, out of its landing path
		if (near(0, 0, 7.5) || !near(0, 0, 13)) {
			bot.goNear(new BlockPos(10, top - 3, 0), 3, "moving out of the dragon's path");
			if (bot.nav.gaveUp()) bot.nav.reset();
			return;
		}
		bot.nav.reset();
		bot.keys.release();
		bot.action = dragon == null ? "waiting for the dragon" : "waiting for the dragon to land (" + (int) dragon.getHealth() + " HP)";
		if (dragon != null) Nav.face(dragon.posX, dragon.posY, dragon.posZ);
	}

	// ---- bed one-cycle -----------------------------------------------------------------------------
	//
	// Beds blow up in the End (power 5, where the bed's head half is). The bot stands in a two-deep
	// pit with the bed's foot on obsidian right next to it: every line from the blast to the bot goes
	// through that obsidian, so it takes 1 damage while the dragon's head, hanging over the bed, takes
	// up to ~60. Laid out in a line from the portal outward:
	//   X bed head (blast)  F bed foot  P pit, 2 deep  S step, 1 deep  T wait spot
	// both on obsidian         (roofed)        (roofed once in)
	// A perched dragon turns its head to the nearest player, so it ends up right over X. Past a
	// quarter of its health in one sitting it takes off, so the beds go off one after another,
	// half a second apart (it shrugs off hits faster than that).

	private BlockPos pitX, pitF, pitP, pitS, pitT, pitSide;
	private EnumFacing pitOut;
	private int pitG = -1, pitFails, bedPlacedAt = -100, bedBoomAt = -100, bedsBlown, lastBedHp;
	private boolean pitTried, pitStone;
	private int pitResync = -1000;

	private int beds() {
		return n(Items.BED);
	}

	/** The highest solid block of a column near the island's surface (below the portal's top). */
	private int surface(int x, int z, int top) {
		for (int y = top; y > top - 30; y--) {
			if (Nav.solid(new BlockPos(x, y, z))) return y;
		}
		return -1;
	}

	private static boolean diggable(BlockPos p) {
		Block b = mc.world.getBlockState(p).getBlock();
		return b != Blocks.BEDROCK && b != Blocks.END_PORTAL && b != Blocks.END_PORTAL_FRAME && b != Blocks.OBSIDIAN && Nav.breakable(p);
	}

	/** Picks a side of the portal with flat end stone for the pit. */
	private boolean choosePit(int top) {
		EnumFacing[] order = EnumFacing.HORIZONTALS.clone();
		// start with the side you're on
		EnumFacing mine = Math.abs(mc.player.posX) > Math.abs(mc.player.posZ) ? (mc.player.posX > 0 ? EnumFacing.EAST : EnumFacing.WEST)
				: (mc.player.posZ > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
		for (int i = 0; i < order.length; i++) if (order[i] == mine) {
			order[i] = order[0];
			order[0] = mine;
		}
		for (int base = 6; base <= 8; base++) {
			for (EnumFacing d : order) {
				BlockPos o = BlockPos.ORIGIN;
				int g = surface(o.offset(d, base).getX(), o.offset(d, base).getZ(), top);
				if (g < 0) continue;
				boolean ok = true;
				for (int k = 0; k <= 4 && ok; k++) {
					BlockPos c = o.offset(d, base + k);
					if (surface(c.getX(), c.getZ(), top) != g) ok = false;
					else if (!Nav.passable(new BlockPos(c.getX(), g + 1, c.getZ())) || !Nav.passable(new BlockPos(c.getX(), g + 2, c.getZ()))) ok = false;
				}
				if (!ok) continue;
				BlockPos x = new BlockPos(o.offset(d, base).getX(), g, o.offset(d, base).getZ());
				BlockPos f = x.offset(d), p = f.offset(d), s = p.offset(d), side = p.offset(d.rotateY()).up();
				if (!diggable(p) || !diggable(p.down()) || !Nav.solid(p.down(2)) || !diggable(s) || !Nav.solid(s.down())) continue;
				if (!(diggable(f) || mc.world.getBlockState(f).getBlock() == Blocks.OBSIDIAN)) continue;
				if (!(diggable(x) || mc.world.getBlockState(x).getBlock() == Blocks.OBSIDIAN)) continue;
				if (!Nav.passable(side) || !Nav.solid(side.down())) continue;
				pitX = x;
				pitF = f;
				pitP = p;
				pitS = s;
				pitT = s.offset(d);
				pitSide = side;
				pitOut = d;
				pitG = g;
				System.out.println("[Speedrun] bed pit on the " + d.getName() + " side, " + base + " out, ground y " + g);
				return true;
			}
		}
		return false;
	}

	private boolean standAt(final BlockPos feet, String why) {
		if (Nav.feet().equals(feet) && mc.player.onGround) return false;
		bot.action = why;
		int g = bot.nav.go("bedpit" + feet, new Nav.Goal() {
			public boolean reached(BlockPos f) {
				return f.equals(feet);
			}
		}, feet);
		if (g == Nav.FAILED || bot.nav.gaveUp()) {
			bot.nav.reset();
			if (++pitFails > 6) {
				System.out.println("[Speedrun] bed pit: can't get to " + feet + ", trying another side");
				pitG = -1;
				pitFails = 0;
			}
		}
		return true;
	}

	/** Mines p if it isn't air. @return true while busy. */
	private boolean clear(BlockPos p, String why) {
		if (Dig.gone(p)) return false;
		bot.keys.release();
		bot.action = why;
		bot.dig.mine(p);
		return true;
	}

	/** Makes p this block (mines what's there first). @return true while busy. */
	private boolean put(BlockPos p, Block want, String why) {
		Block b = mc.world.getBlockState(p).getBlock();
		if (want == null ? Nav.solid(p) : b == want) return false;
		if (!Dig.gone(p)) return clear(p, why);
		bot.dig.stop();
		bot.keys.release();
		bot.action = why;
		boolean held = want == null ? bot.inv.holdBlocks() : bot.inv.hold(Item.getItemFromBlock(want));
		if (!held) return false;
		if (mc.player.getEntityBoundingBox().intersectsWith(new AxisAlignedBB(p))) { // standing over its edge: to the middle of your block
			BlockPos f = Nav.feet();
			Nav.face(f.getX() + 0.5, mc.player.posY + mc.player.getEyeHeight(), f.getZ() + 0.5);
			bot.keys.sneak(true);
			bot.keys.forward(true);
			return true;
		}
		bot.keys.sneak(false);
		if (runTicks % 3 == 0) bot.place(p);
		return true;
	}

	/** A roof block: end stone if you have it (the dragon flies through anything else, breaking it). */
	private boolean roof(BlockPos p, String why) {
		Block b = mc.world.getBlockState(p).getBlock();
		if (b == Blocks.END_STONE || b == Blocks.OBSIDIAN || Nav.solid(p) && n(Blocks.END_STONE) == 0) return false;
		return put(p, n(Blocks.END_STONE) > 0 ? Blocks.END_STONE : null, why);
	}

	private boolean inPit() {
		return pitP != null && Nav.feet().equals(pitP.down());
	}

	/** In the pit with its roof on: the breath can't reach you there. */
	boolean pitSafe() {
		return inPit() && Nav.solid(pitP.up());
	}

	private int lastPerch = -1000;

	/** @return true when the bed plan has the bot this tick. */
	private boolean bedFight(EntityDragon dragon, int top) {
		int beds = beds();
		if (pitF != null && bedBoomAt > bedPlacedAt && runTicks - bedBoomAt == 6 && mc.world.getBlockState(pitF.up()).getBlock() != Blocks.BED) {
			bedsBlown++;
			System.out.println("[Speedrun] bed " + bedsBlown + ": dragon " + lastBedHp + " -> " + (dragon == null ? "?" : "" + (int) dragon.getHealth()) + " HP, me "
					+ (int) mc.player.getHealth() + " HP");
		}
		if (beds == 0) {
			if (pitG >= 0 && (inPit() || Nav.feet().equals(pitS))) return leavePit("out of beds: climbing out");
			return false;
		}
		if (pitG < 0) {
			if (pitTried && runTicks % 600 != 0) return false;
			pitTried = true;
			if (!choosePit(top)) {
				bot.action = "no flat ground for a bed pit";
				return false;
			}
		}
		if (!pitDug() && !inPit()) { // in the pit, a blast-damaged edge gets patched from inside (bedCycle)
			if (!pitStone && n(Blocks.OBSIDIAN) + obsidianAtPit() < 2) {
				// a placement the server took somewhere else, or one it undid while lagging
				if (pitResync < 0) {
					pitResync = runTicks;
					bot.inv.resync(Item.getItemFromBlock(Blocks.OBSIDIAN));
				}
				if (runTicks - pitResync < 40) {
					bot.keys.release();
					bot.action = "checking the obsidian count";
					return true;
				}
				System.out.println("[Speedrun] bed pit: only " + (n(Blocks.OBSIDIAN) + obsidianAtPit()) + " obsidian, using end stone under the beds");
				pitStone = true;
			}
			// only out there while the dragon is far off: its wings throw you off the island
			// sitting still its wings don't hurt: only keep clear of its head
			if (dragon != null && !inPit() && !Nav.feet().equals(pitS) && dragonOverPit(dragon)) {
				Entity h = dragon.dragonPartHead;
				double hx = h.posX - (pitP.getX() + 0.5), hz = h.posZ - (pitP.getZ() + 0.5);
				if (!perched(dragon, top) || hx * hx + hz * hz < 5 * 5) return false;
			}
			return buildPit();
		}
		// only in there while it sits on the portal: coming down and taking off it flies right through the pit
		boolean perched = perched(dragon, top);
		if (perched) lastPerch = runTicks;
		if (!perched && runTicks - lastPerch > 60) {
			if (inPit() || Nav.feet().equals(pitS)) {
				if (dragon != null && dragonOverPit(dragon)) { // still close: stay down
					bot.keys.release();
					bot.action = "keeping down in the bed pit";
					return true;
				}
				return leavePit("climbing out of the bed pit");
			}
			return false;
		}
		double fx = mc.player.posX - (pitP.getX() + 0.5), fz = mc.player.posZ - (pitP.getZ() + 0.5);
		if (fx * fx + fz * fz < 4 * 4 && douse()) return true;
		if (!inPit()) {
			if (Nav.feet().equals(pitS) || Nav.feet().equals(pitP)) { // one step down, straight in
				bot.nav.reset();
				bot.dig.stop();
				bot.keys.release();
				bot.keys.sneak(false);
				Nav.face(pitP.getX() + 0.5, pitP.getY() + 0.2, pitP.getZ() + 0.5);
				bot.keys.forward(true);
				bot.action = "dropping into the bed pit";
				return true;
			}
			if (!perched) return false;
			standAt(pitS, "going into the bed pit (it landed)");
			return true;
		}
		return bedCycle(dragon, top);
	}

	/** Its wings reach about 10 blocks out and 6 down: close and low enough to throw you. */
	private boolean dragonOverPit(EntityDragon dragon) {
		double dx = dragon.posX - (pitP.getX() + 0.5), dz = dragon.posZ - (pitP.getZ() + 0.5);
		return dx * dx + dz * dz < 14 * 14 && dragon.posY < pitG + 10;
	}

	/** Sitting on the exit portal (it stays there a while, breathing fire, unless hurt a lot). */
	private static boolean perched(EntityDragon dragon, int top) {
		if (dragon == null) return false;
		return dragon.posX * dragon.posX + dragon.posZ * dragon.posZ < 3 * 3 && dragon.posY < top + 5
				&& Math.abs(dragon.posX - dragon.prevPosX) + Math.abs(dragon.posZ - dragon.prevPosZ) + Math.abs(dragon.posY - dragon.prevPosY) < 0.3;
	}

	private int obsidianAtPit() {
		if (pitF == null) return 0;
		return (mc.world.getBlockState(pitF).getBlock() == Blocks.OBSIDIAN ? 1 : 0) + (mc.world.getBlockState(pitX).getBlock() == Blocks.OBSIDIAN ? 1 : 0);
	}

	/** Obsidian down and the pit and step dug (the roof goes on from inside). */
	private boolean pitDug() {
		return pitG >= 0 && supportOk(pitF) && supportOk(pitX) && Dig.gone(pitP) && Dig.gone(pitP.down()) && Dig.gone(pitS) && Nav.solid(pitSide);
	}

	/** What the bed sits on: obsidian (the blasts don't break it), or end stone put back after each one. */
	private boolean supportOk(BlockPos p) {
		Block b = mc.world.getBlockState(p).getBlock();
		return b == Blocks.OBSIDIAN || pitStone && Nav.solid(p);
	}

	private Block supportBlock() {
		return n(Blocks.OBSIDIAN) > 0 ? Blocks.OBSIDIAN : Blocks.END_STONE;
	}

	private static String name(BlockPos p) {
		return mc.world.getBlockState(p).getBlock().getLocalizedName();
	}

	private boolean buildPit() {
		BlockPos aboveP = pitP.up(), aboveS = pitS.up();
		if (runTicks % 100 == 0)
			System.out.println("[Speedrun] bed pit build: X " + name(pitX) + ", F " + name(pitF) + ", side " + name(pitSide) + ", P " + name(pitP) + "/"
					+ name(pitP.down()) + ", S " + name(pitS) + ", feet " + Nav.feet() + (mc.player.onGround ? " on ground" : " in the air") + ", "
					+ n(Blocks.OBSIDIAN) + " obsidian, " + n(Blocks.END_STONE) + " end stone, holding " + mc.player.getHeldItemMainhand().getDisplayName());
		// from on top of P: the two obsidian blocks and the roof's prop
		if (!supportOk(pitF) || !supportOk(pitX) || !Nav.solid(pitSide)) {
			if (!Dig.gone(pitP)) {
				if (standAt(aboveP, "going to dig the bed pit")) return true;
			} else if (standAt(Dig.gone(pitS) ? pitS : aboveS, "going to fix the bed pit")) return true; // from the step, not on a pillar
			if (!supportOk(pitF) && put(pitF, supportBlock(), "putting obsidian down for the beds")) return true;
			if (!supportOk(pitX) && put(pitX, supportBlock(), "putting obsidian down for the beds")) return true;
			if (fixSide("building the bed pit")) return true;
			return true;
		}
		// from on top of S: dig P two deep, then the step you stand on
		if (Nav.feet().equals(pitS)) return false;
		if (standAt(aboveS, "digging the bed pit")) return true;
		if (clear(pitP, "digging the bed pit")) return true;
		if (clear(pitP.down(), "digging the bed pit")) return true;
		return clear(pitS, "digging the step into the bed pit");
	}

	/** Puts out fire in the pit and the step (the beds' blasts set fire around them). @return true while busy. */
	private boolean douse() {
		for (BlockPos c : new BlockPos[] { pitP.down(), pitP, pitS, pitS.up(), pitP.up() }) {
			if (mc.world.getBlockState(c).getBlock() != Blocks.FIRE) continue;
			bot.nav.reset();
			bot.keys.release();
			Nav.face(c.getX() + 0.5, c.getY() + 0.05, c.getZ() + 0.5);
			if (runTicks % 4 == 0) mc.playerController.clickBlock(c.down(), EnumFacing.UP);
			bot.action = "putting out the fire in the bed pit";
			return true;
		}
		return false;
	}

	/** The block the pit's roof is put against (and the one under it), which a blast can take. */
	private boolean fixSide(String why) {
		if (!Nav.solid(pitSide.down()) && put(pitSide.down(), null, why)) return true;
		return roof(pitSide, why);
	}

	private boolean leavePit(String why) {
		if (inPit()) {
			if (clear(pitS.up(), why)) return true;
			if (clear(pitP.up(), why)) return true;
			return standAt(pitS, why);
		}
		if (Nav.feet().equals(pitS)) return standAt(pitT.up(pitG + 1 - pitT.getY()), why);
		return false;
	}

	private boolean bedCycle(EntityDragon dragon, int top) {
		bot.nav.reset();
		bot.keys.release();
		boolean perched = perched(dragon, top);
		BlockPos foot = pitF.up();
		boolean bedThere = mc.world.getBlockState(foot).getBlock() == Blocks.BED;
		double hx = 0, hz = 0, hy = 0;
		boolean headNear = false;
		String hp = dragon == null ? "?" : "" + (int) dragon.getHealth();
		if (dragon != null) {
			Entity h = dragon.dragonPartHead;
			hx = h.posX - (pitX.getX() + 0.5);
			hz = h.posZ - (pitX.getZ() + 0.5);
			hy = h.posY - (pitG + 1.5);
			headNear = hx * hx + hz * hz < 3.5 * 3.5 && hy > -3 && hy < 4;
			if (runTicks - lastPerch < 200 && runTicks % 10 == 0)
				System.out.println("[Speedrun] bed pit: dragon " + hp + " HP, head off the bed spot by " + (int) (hx * 10) / 10.0 + " "
						+ (int) (hy * 10) / 10.0 + " " + (int) (hz * 10) / 10.0 + (perched ? " (perched)" : ""));
		}
		boolean sat = runTicks - lastPerch < 30; // the chain goes on while it lifts off
		if (bedThere && runTicks - bedPlacedAt > 1 && headNear && sat) {
			if (runTicks % 2 == 0) {
				lastBedHp = (int) dragon.getHealth();
				bot.useOn(foot, pitOut);
				bedBoomAt = runTicks;
			}
			bot.action = "blowing up a bed by the dragon's head (" + hp + " HP)";
			return true;
		}
		if (!bedThere && (!supportOk(pitF) || !supportOk(pitX)) && runTicks - bedBoomAt > 2) { // a blast took the end stone
			if (!supportOk(pitF) && put(pitF, supportBlock(), "putting the bed's block back")) return true;
			if (!supportOk(pitX) && put(pitX, supportBlock(), "putting the bed's block back")) return true;
		}
		// a blast leaves fire on the blocks, and a bed can't go down into fire
		if (!bedThere) for (BlockPos f : new BlockPos[] { foot, pitX.up() }) {
			Block fb = mc.world.getBlockState(f).getBlock();
			if (fb == Blocks.FIRE) {
				Nav.face(f.getX() + 0.5, f.getY() + 0.05, f.getZ() + 0.5);
				if (runTicks % 4 == 0) mc.playerController.clickBlock(f.down(), EnumFacing.UP);
				bot.action = "putting out the fire where the bed goes";
				return true;
			}
			if (fb != Blocks.AIR && fb != Blocks.BED && clear(f, "clearing the spot for the bed")) return true;
		}
		if (!bedThere && headNear && sat && runTicks - bedBoomAt >= 10 && runTicks - bedPlacedAt > 8) {
			if (!bot.inv.hold(Items.BED)) return false;
			bot.useOn(pitF, EnumFacing.UP); // you face inward, so the bed's head goes over X
			bedPlacedAt = runTicks;
			bot.action = "placing a bed by the dragon's head";
			return true;
		}
		if (!Nav.solid(pitSide) && fixSide("patching the bed pit")) return true;
		// the roof keeps its breath out (it lands where its head points: right here)
		if (roof(pitP.up(), "roofing the bed pit")) return true;
		if (roof(pitS.up(), "roofing the bed pit")) return true;
		bot.action = perched ? "in the bed pit, waiting for its head (" + hp + " HP, " + beds() + " beds)"
				: "in the bed pit, waiting for it to land (" + hp + " HP, " + beds() + " beds)";
		if (dragon != null) Nav.face(dragon.dragonPartHead.posX, dragon.dragonPartHead.posY, dragon.dragonPartHead.posZ);
		return true;
	}

	private static boolean near(double x, double z, double r) {
		double dx = mc.player.posX - x, dz = mc.player.posZ - z;
		return dx * dx + dz * dz <= r * r;
	}

	private void win() {
		split("Dragon");
		finished = true;
		stage = "Done";
		bot.reset();
		bot.action = "the dragon is dead";
		System.out.println("[Speedrun] done " + time(runTicks) + " deaths " + deaths);
		PlayerUtil.chat("\u00a7bSpeedrun done in \u00a7f" + time(runTicks) + (deaths > 0 ? " \u00a77(" + deaths + " deaths)" : ""));
	}

	// ---- HUD -------------------------------------------------------------------------------------

	@Override
	public void onRender2D() {
		if (!showHud.getValBoolean() || mc.player == null || mc.gameSettings.showDebugInfo) return;
		float w = 130, x = 6, y = 172;
		List<Map.Entry<String, Integer>> l = new ArrayList<Map.Entry<String, Integer>>(splits.entrySet());
		int from = Math.max(0, l.size() - 4);
		float h = 42 + (l.size() - from) * 9 + (headedTo() != null ? 8 : 0);
		Render2D.roundedRect(x, y, w, h, 5, 0xA0101418);
		Render2D.textScaled(time(runTicks), x + 6, y + 5, 1.3F, finished ? 0xFF6CF0A0 : 0xFFFFFFFF);
		if (deaths > 0) {
			String d = deaths + (deaths == 1 ? " death" : " deaths");
			Render2D.textScaled(d, x + w - 6 - Render2D.widthF(d) * 0.7F, y + 8, 0.7F, 0xFFFF8080);
		}
		Render2D.textScaled(stage.length() == 0 ? "Starting" : stage, x + 6, y + 21, 0.8F, 0xFF7FD4FF);
		String a = bot.action;
		if (a.length() > 30) a = a.substring(0, 29) + "...";
		Render2D.textScaled(a, x + 6, y + 30, 0.7F, 0xFFC8C8C8);
		float ly = y + 40;
		String to = headedTo();
		if (to != null) {
			Render2D.textScaled(to, x + 6, ly - 1, 0.65F, 0xFF8FE3A8);
			ly += 8;
		}
		for (int i = from; i < l.size(); i++) {
			String t = time(l.get(i).getValue().intValue());
			Render2D.textScaled(l.get(i).getKey(), x + 6, ly, 0.7F, 0xFFE0E0E0);
			Render2D.textScaled(t, x + w - 6 - Render2D.widthF(t) * 0.7F, ly, 0.7F, 0xFFE0E0E0);
			ly += 9;
		}
	}

	/** "to x y z (N blocks)" while the bot is on its way somewhere, else null. */
	private String headedTo() {
		BlockPos g = bot.nav.goalHint;
		if (g == null || bot.nav.route() == null || !isToggled()) return null;
		double dx = g.getX() + 0.5 - mc.player.posX, dy = g.getY() - mc.player.posY, dz = g.getZ() + 0.5 - mc.player.posZ;
		return "to " + g.getX() + " " + g.getY() + " " + g.getZ() + " (" + (int) Math.sqrt(dx * dx + dy * dy + dz * dz) + " blocks)";
	}

	/**
	 * The route the bot means to take, as a line along the ground: green to walk, yellow where it
	 * digs through, blue where it bridges or pillars, red for a drop. A box and the job at the end.
	 */
	@Override
	public void onRender3D(float pt) {
		if (!showPath.getValBoolean() || mc.player == null || !isToggled()) return;
		List<Nav.Step> r = bot.nav.route();
		if (r == null) return;
		int from = Math.min(bot.nav.routeIndex(), r.size());
		borealis.client.util.RenderUtil.begin3D(2.5F, pt);
		double[] me = borealis.client.util.RenderUtil.interp(mc.player, pt);
		double px = me[0], py = me[1] + 0.1, pz = me[2];
		for (int i = from; i < r.size() && i < from + 200; i++) {
			Nav.Step s = r.get(i);
			int c = s.type == Nav.DROP ? 0xFFFF5A5A : s.type == Nav.BRIDGE || s.type == Nav.PILLAR ? 0xFF5AA8FF : bot.nav.digs(s) ? 0xFFFFD84A : 0xFF5AF08A;
			double x = s.to.getX() + 0.5, y = s.to.getY() + 0.1, z = s.to.getZ() + 0.5;
			borealis.client.util.RenderUtil.line(px, py, pz, x, y, z, c);
			px = x;
			py = y;
			pz = z;
		}
		BlockPos g = bot.nav.goalHint;
		if (g != null) {
			borealis.client.util.RenderUtil.box(new AxisAlignedBB(g.getX() + 0.2, g.getY() + 0.2, g.getZ() + 0.2, g.getX() + 0.8, g.getY() + 0.8,
					g.getZ() + 0.8), 0x805AF08A, true);
			String what = bot.action.length() > 40 ? bot.action.substring(0, 39) + "..." : bot.action;
			borealis.client.util.RenderUtil.label(what, g.getX() + 0.5, g.getY() + 1.3, g.getZ() + 0.5);
		}
		borealis.client.util.RenderUtil.end3D();
	}

	// ---- .speedrun ---------------------------------------------------------------------------------

	public String command() {
		return "speedrun";
	}

	public String usage() {
		return "speedrun <start|stop|status|reset|pearls nearest|bastion|warped> - the speedrun bot (singleplayer)";
	}

	public void onCommand(String[] args) {
		String a = args.length == 0 ? "status" : args[0].toLowerCase();
		if (a.equals("start")) {
			if (finished) resetRun();
			if (!isToggled()) setToggled(true);
		} else if (a.equals("stop")) {
			if (isToggled()) setToggled(false);
		} else if (a.equals("pearls") && args.length >= 2) {
			String m = args[1].toLowerCase();
			pearlSource.setValString(m.startsWith("b") ? "Bastion" : m.startsWith("w") ? "Warped forest" : "Nearest");
			PlayerUtil.chat("Nether pearls: " + pearlSource.getValString());
		} else if (a.equals("reset")) {
			resetRun();
			PlayerUtil.chat("Speedrun timer and splits cleared");
		} else {
			PlayerUtil.chat((isToggled() ? "\u00a7aRunning" : "\u00a77Stopped") + " \u00a7f" + time(runTicks) + " \u00a77- " + stage + ": " + bot.action);
			for (Map.Entry<String, Integer> e : splits.entrySet()) PlayerUtil.chat("  " + e.getKey() + " " + time(e.getValue().intValue()));
		}
	}
}
