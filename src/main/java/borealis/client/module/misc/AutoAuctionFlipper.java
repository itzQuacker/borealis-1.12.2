package borealis.client.module.misc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.GuiUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Auction-house flipper for servers with a chest-style /ah.
 *
 * Two ways to pick deals (use either or both):
 *  - My list: items you add with a max buy price and a sell price
 *    (.flip add 2k 3.5k diamond sword).
 *  - Auto market: it learns what each item normally sells for from the
 *    listings it sees, and buys anything listed well under that price,
 *    then relists it just under the going rate.
 *
 * Each round it opens the AH, waits for the page to finish loading and
 * reads every listing (price per item, seller). A listing that's a good
 * deal is bought the moment it's read (deals go fast), using prices from
 * this round, the last full scan and what it learned over time. In snipe
 * mode most rounds only check page 1, where new listings appear, with a
 * full scan of every page every few rounds. After buying it presses the
 * confirm button, finds the item in your inventory and relists it.
 *
 * Starts in "Dry run" (alerts only) so it never spends money until you
 * turn that off.
 */
public class AutoAuctionFlipper extends Module implements CommandModule {

	private static final class Flip {
		final String name;
		final double maxBuy, sellPrice;

		Flip(String name, double maxBuy, double sellPrice) {
			this.name = name;
			this.maxBuy = maxBuy;
			this.sellPrice = sellPrice;
		}
	}

	/** A listing worth buying, with what we expect to make. */
	private static final class Deal {
		int slot, count, page;
		String name, key, seller;
		double unitPrice, total, sellUnit, profit;
		net.minecraft.item.Item item;
		int meta;

		/** Same listing as another (seen on a later scan). */
		boolean same(Deal o) {
			return o != null && key.equals(o.key) && Math.abs(total - o.total) < 0.01 && count == o.count && seller.equals(o.seller);
		}
	}

	/** Every listing seen in the current round (all pages). */
	private final List<Deal> round = new ArrayList<Deal>();
	/** A deal found on an earlier page; bought when the next round reaches it. */
	private Deal pending;
	private final List<Long> buyTimes = new ArrayList<Long>();

	private enum State { IDLE, WAIT_AH, SCAN, NEXT_PAGE, WAIT_CONFIRM, WAIT_ITEM, RELIST, COOLDOWN }

	private final Setting mode = addMode("Deals from", "Both", "Both", "My list", "Auto market");
	private final Setting dryRun = addCheck("Dry run", true);
	/** Opens /ah without showing it: you can keep walking, mining and chatting while it works. */
	private final Setting background = addCheck("Work in the background", true);
	private final Setting refresh = addSlider("Refresh seconds", 4, 2, 60, true);
	private final Setting pages = addSlider("Pages to scan", 3, 1, 10, true);
	/** Check only page 1 (new listings) between full scans: far quicker to catch deals. */
	private final Setting snipe = addCheck("Snipe: page 1 between full scans", true);
	private final Setting fullEvery = addSlider("Snipe: full scan every N rounds", 5, 2, 20, true);
	private final Setting minProfit = addSlider("Auto: min profit %", 25, 5, 80, true);
	private final Setting undercut = addSlider("Auto: undercut %", 5, 0, 30, true);
	private final Setting minSamples = addSlider("Auto: min listings seen", 4, 2, 20, true);
	private final Setting maxSpend = addSlider("Max price per buy", 0, 0, 1e9, true).money();
	private final Setting budget = addSlider("Total budget", 0, 0, 1e9, true).money();
	private final Setting perItem = addCheck("Price per item (stacks)", true);
	private final Setting skipOwn = addCheck("Skip my own listings", true);
	private final Setting tax = addSlider("AH tax / fee %", 0, 0, 30, true);
	private final Setting skipDamaged = addCheck("Skip damaged items", true);
	private final Setting exactNames = addCheck("My list: exact names", true);
	private final Setting maxBuysHour = addSlider("Max buys per hour", 20, 1, 200, true);
	// market study: watch the AH while AFK and learn each item's usual price, spikes and drops
	private final Setting studyMode = addCheck("Study market (AFK, no buying)", false);
	private final Setting studyHours = addSlider("Study hours", 2.0, 0.5, 8.0, false);
	private final Setting studyEvery = addSlider("Study scan every (s)", 30, 10, 120, true);
	private final Setting useStudy = addCheck("Use what it learned", true);
	private final Setting minSales = addSlider("Min sales per hour", 1.0, 0.0, 20.0, false);
	private final Setting alerts = addCheck("Spike / drop alerts", true);

	private final MarketStudy study = new MarketStudy();
	/** /shop and /sell prices (".flip prices"). */
	private final PriceBook book = new PriceBook();
	private boolean studyLoaded, wasStudying, priceHint;
	private long studyStarted;
	private final Map<String, Long> alerted = new HashMap<String, Long>();

	private final List<Flip> flips = new ArrayList<Flip>();
	/** Recent per-item prices seen for each item name (the "market"). */
	private final Map<String, List<Double>> market = new HashMap<String, List<Double>>();
	private final Set<String> seenListings = new LinkedHashSet<String>();
	private final Set<String> announced = new HashSet<String>();
	private String openCmd = "/ah", sellCmd = "/ah sell {price}", titleWord = "auction";
	private static final String[] CONFIRM_WORDS = { "confirm", "purchase", "buy", "yes", "accept" };

	private State state = State.IDLE;
	/** Rounds since enabling; which ones scan every page (snipe mode). */
	private int roundNo, maxPagesThisRound = 1;
	private boolean fullRound, haveFullScan;
	/** Listings of the last full scan, per item: { unit price, listing id hash }. */
	private final Map<String, List<double[]>> lastFull = new HashMap<String, List<double[]>>();
	private long stateAt, lastOpen;
	private int page, lastSignature, stableSince;
	private Deal buying;
	private final int[] before = new int[36]; // inventory counts just before buying
	private int flipsDone;
	private double spent; // money spent on purchases since the budget was last reset
	private double profit;

	public static AutoAuctionFlipper INSTANCE;

	public AutoAuctionFlipper() {
		super("AutoAuctionFlipper", "Finds underpriced AH listings, buys and relists them (.flip)", Category.BAGEL);
		INSTANCE = this;
	}

	/** GuiUtil: should a menu the server opens now be kept in the background (not shown)? */
	public static boolean wantsHiddenWindow() {
		AutoAuctionFlipper f = INSTANCE;
		if (f == null || !f.background.getValBoolean()) return false;
		if (f.book.active()) return true; // reading /shop or /sell
		if (!f.isToggled()) return false;
		switch (f.state) {
		case WAIT_AH:
		case SCAN:
		case NEXT_PAGE:
		case WAIT_CONFIRM:
		case WAIT_ITEM:
			return true;
		default:
			// an AH that opened late (after we gave up on it) is closed again right away
			return System.currentTimeMillis() - f.lastOpen < 10000;
		}
	}

	/**
	 * Can it work right now? Nothing open, or the pause menu (it opens on its own when you
	 * switch to another tab or window), or in background mode also chat.
	 */
	private boolean screenFree() {
		return mc.currentScreen == null || mc.currentScreen instanceof net.minecraft.client.gui.GuiIngameMenu
				|| background.getValBoolean() && mc.currentScreen instanceof net.minecraft.client.gui.GuiChat;
	}

	// ==========================================================================
	// commands
	// ==========================================================================

	public String command() {
		return "flip";
	}

	public String usage() {
		return ".flip prices | price <item> | shopcmd <cmd> | sellcmd <cmd> | add <max> <sell> <item> | ignore <item> | unignore <item> | ignored | max | budget | spent | study [hours] | study stop | report [item] | forget | list | del | clear | cmd | sell | title";
	}

	public void onCommand(String[] a) {
		String sub = a.length > 0 ? a[0].toLowerCase() : "list";
		if (sub.equals("add") && a.length >= 4) {
			double max = GuiUtil.parseAmount(a[1]), sell = GuiUtil.parseAmount(a[2]);
			String name = join(a, 3).toLowerCase();
			removeFlip(name);
			flips.add(new Flip(name, max, sell));
			save();
			PlayerUtil.chat("Flipping §f" + name + "§7: buy at or under §a" + GuiUtil.formatAmount(max)
					+ "§7, sell for §e" + GuiUtil.formatAmount(sell));
		} else if (sub.equals("del") && a.length >= 2) {
			PlayerUtil.chat(removeFlip(join(a, 1).toLowerCase()) ? "Removed" : "Not in the list");
			save();
		} else if (sub.equals("prices")) {
			if (a.length >= 2 && a[1].equalsIgnoreCase("clear")) {
				book.clear();
				PlayerUtil.chat("Forgot the /shop and /sell prices");
			} else if (a.length >= 2 && a[1].equalsIgnoreCase("stop")) {
				book.stop();
				PlayerUtil.chat("Stopped reading prices");
			} else {
				if (state != State.IDLE) closeAndIdle();
				PlayerUtil.chat("Reading §f" + book.shopCmd + "§7 and §f" + book.sellCmd
						+ "§7 prices (every category and page). This takes a little while...");
				book.start();
			}
		} else if (sub.equals("price") && a.length >= 2) {
			String n = PriceBook.key(join(a, 1));
			double sh = book.shop(n), se = book.sell(n);
			PlayerUtil.chat(sh < 0 && se < 0 ? "No /shop or /sell price for §f" + n + "§7 (try §f.flip prices§7)"
					: "§f" + n + "§7: /shop §a" + (sh > 0 ? GuiUtil.formatAmount(sh) : "-") + "§7 each, /sell §e"
							+ (se > 0 ? GuiUtil.formatAmount(se) : "-") + "§7 each");
		} else if (sub.equals("shopcmd") && a.length >= 2) {
			book.shopCmd = join(a, 1);
			book.save();
			PlayerUtil.chat("Shop command: §f" + book.shopCmd);
		} else if (sub.equals("sellcmd") && a.length >= 2) {
			book.sellCmd = join(a, 1);
			book.save();
			PlayerUtil.chat("Sell command: §f" + book.sellCmd);
		} else if (sub.equals("ignore") && a.length >= 2) {
			String w = join(a, 1).toLowerCase().trim();
			if (ignored.add(w)) save();
			PlayerUtil.chat("Ignoring AH listings with §f" + w + "§7 in the name. §f.flip ignored§7 lists them.");
		} else if (sub.equals("unignore") && a.length >= 2) {
			String w = join(a, 1).toLowerCase().trim();
			PlayerUtil.chat(ignored.remove(w) ? "No longer ignoring §f" + w : "§f" + w + "§7 wasn't ignored");
			save();
		} else if (sub.equals("ignored")) {
			PlayerUtil.chat(ignored.isEmpty() ? "Not ignoring anything. §f.flip ignore chainmail" : "Ignoring: §f" + String.join("§7, §f", ignored));
		} else if (sub.equals("clear")) {
			flips.clear();
			save();
			PlayerUtil.chat("Flip list cleared");
		} else if (sub.equals("study")) {
			if (a.length >= 2 && a[1].equalsIgnoreCase("stop")) {
				studyMode.setValBoolean(false);
				PlayerUtil.chat("Market study stopped. §f.flip report§7 shows what it learned.");
			} else {
				if (a.length >= 2) studyHours.setValDouble(Math.max(0.5, Math.min(8, Double.parseDouble(a[1].replace("h", "")))));
				studyMode.setValBoolean(true);
				if (!isToggled()) setToggled(true);
			}
		} else if (sub.equals("report")) {
			report(a.length >= 2 ? join(a, 1).toLowerCase() : null);
		} else if (sub.equals("forget")) {
			study.clear();
			PlayerUtil.chat("Forgot everything the market study learned");
		} else if (sub.equals("market")) {
			if (market.isEmpty()) PlayerUtil.chat("No prices learned yet. Turn the module on and let it scan.");
			int shown = 0;
			for (Map.Entry<String, List<Double>> e : market.entrySet()) {
				if (shown++ >= 10) break;
				PlayerUtil.chat("§f" + e.getKey() + "§7: usually §e" + GuiUtil.formatAmount(median(e.getValue()))
						+ "§7 each (" + e.getValue().size() + " seen)");
			}
		} else if (sub.equals("reset")) {
			market.clear();
			seenListings.clear();
			saveMarket(true);
			PlayerUtil.chat("Learned market prices cleared");
		} else if (sub.equals("cmd") && a.length >= 2) {
			openCmd = join(a, 1);
			save();
			PlayerUtil.chat("AH open command: §f" + openCmd);
		} else if (sub.equals("sell") && a.length >= 2) {
			sellCmd = join(a, 1);
			save();
			PlayerUtil.chat("Relist command: §f" + sellCmd + " §7({price} is replaced)");
		} else if (sub.equals("max") && a.length >= 2) {
			double v = GuiUtil.parseAmount(a[1]);
			maxSpend.setValDouble(Math.max(0, Math.min(maxSpend.getMax(), Math.round(v))));
			PlayerUtil.chat(v <= 0 ? "Max price per buy: §fno limit" : "Max price per buy: §a" + GuiUtil.formatAmount(maxSpend.getValDouble()));
		} else if (sub.equals("budget") && a.length >= 2) {
			double v = GuiUtil.parseAmount(a[1]);
			budget.setValDouble(Math.max(0, Math.min(budget.getMax(), Math.round(v))));
			spent = 0;
			saveMarket(true);
			PlayerUtil.chat(v <= 0 ? "Total budget: §fno limit" : "Total budget: §a" + GuiUtil.formatAmount(budget.getValDouble())
					+ "§7 (spent so far reset to 0)");
		} else if (sub.equals("spent")) {
			PlayerUtil.chat("Spent §e" + GuiUtil.formatAmount(spent) + (budget.getValDouble() > 0 ? "§7 of §a"
					+ GuiUtil.formatAmount(budget.getValDouble()) : "§7 (no budget set)"));
		} else if (sub.equals("title") && a.length >= 2) {
			titleWord = join(a, 1).toLowerCase();
			save();
			PlayerUtil.chat("AH window title must contain: §f" + titleWord);
		} else {
			if (flips.isEmpty()) PlayerUtil.chat("No items in your list. §f.flip add 2k 3.5k diamond sword §7(or use Auto market)");
			for (Flip f : flips) {
				PlayerUtil.chat("§f" + f.name + "§7: max §a" + GuiUtil.formatAmount(f.maxBuy) + "§7, sell §e"
						+ GuiUtil.formatAmount(f.sellPrice));
			}
			PlayerUtil.chat("§7Max price: §f" + (maxSpend.getValDouble() > 0 ? GuiUtil.formatAmount(maxSpend.getValDouble()) : "none")
					+ "§7, budget: §f" + (budget.getValDouble() > 0 ? GuiUtil.formatAmount(spent) + " / " + GuiUtil.formatAmount(budget.getValDouble()) : "none"));
			PlayerUtil.chat("§7Mode: §f" + mode.getValString() + "§7, open: §f" + openCmd + "§7, relist: §f" + sellCmd
					+ "§7, dry run: §f" + dryRun.getValBoolean());
		}
	}

	private static String join(String[] a, int from) {
		StringBuilder sb = new StringBuilder();
		for (int i = from; i < a.length; i++) sb.append(i > from ? " " : "").append(a[i]);
		return sb.toString();
	}

	private boolean removeFlip(String name) {
		for (int i = 0; i < flips.size(); i++) {
			if (flips.get(i).name.equals(name)) {
				flips.remove(i);
				return true;
			}
		}
		return false;
	}

	private void save() {
		StringBuilder sb = new StringBuilder();
		for (Flip f : flips) sb.append(sb.length() > 0 ? ";" : "").append(f.maxBuy).append(",").append(f.sellPrice).append(",").append(f.name.replace(";", ""));
		Borealis.instance.extra.put("flip.items", sb.toString());
		Borealis.instance.extra.put("flip.cmd", openCmd);
		Borealis.instance.extra.put("flip.sell", sellCmd);
		Borealis.instance.extra.put("flip.title", titleWord);
		Borealis.instance.extra.put("flip.ignore", String.join(";", ignored));
		Borealis.instance.extra.put("flip.ignoreInit", "1");
	}

	/** Words: a listing whose name contains one is never bought or learned from (".flip ignore"). */
	private final Set<String> ignored = new LinkedHashSet<String>(java.util.Arrays.asList("chainmail")); // chain armour: hard to resell

	private boolean isIgnored(String name) {
		for (String w : ignored) if (name.contains(w)) return true;
		return false;
	}

	@Override
	public void onTickAlways() {
		book.tick(); // ".flip prices" also works while the flipper is off
	}

	@Override
	public void onConfigLoaded() {
		book.load();
		ignored.clear();
		String ign = Borealis.instance.extra.get("flip.ignore");
		if (ign != null && Borealis.instance.extra.get("flip.ignoreInit") != null) {
			for (String w : ign.split(";")) if (!w.trim().isEmpty()) ignored.add(w.trim());
		} else {
			ignored.add("chainmail"); // default (".flip unignore chainmail" undoes it)
		}
		flips.clear();
		String items = Borealis.instance.extra.get("flip.items");
		if (items != null && !items.isEmpty()) {
			for (String part : items.split(";")) {
				String[] p = part.split(",", 3);
				try {
					flips.add(new Flip(p[2], Double.parseDouble(p[0]), Double.parseDouble(p[1])));
				} catch (RuntimeException ignored) {
				}
			}
		}
		String v;
		if ((v = Borealis.instance.extra.get("flip.cmd")) != null) openCmd = v;
		if ((v = Borealis.instance.extra.get("flip.sell")) != null) sellCmd = v;
		if ((v = Borealis.instance.extra.get("flip.title")) != null) titleWord = v;
		if ((v = Borealis.instance.extra.get("flip.spent")) != null) {
			try {
				spent = Double.parseDouble(v);
			} catch (RuntimeException ignored) {
			}
		}
		market.clear();
		if ((v = Borealis.instance.extra.get("flip.market")) != null && !v.isEmpty()) {
			for (String entry : v.split(";")) { // name=price,price,...
				int eq = entry.lastIndexOf('=');
				if (eq <= 0) continue;
				List<Double> prices = new ArrayList<Double>();
				for (String n : entry.substring(eq + 1).split(",")) {
					try {
						prices.add(Double.parseDouble(n));
					} catch (RuntimeException ignored) {
					}
				}
				if (!prices.isEmpty()) market.put(entry.substring(0, eq), prices);
			}
		}
	}

	private long lastMarketSave;
	private boolean marketDirty;

	/** Keeps learned prices and spending across restarts (written at most every 10s). */
	private void saveMarket(boolean force) {
		if (!force && (!marketDirty || System.currentTimeMillis() - lastMarketSave < 10000)) return;
		lastMarketSave = System.currentTimeMillis();
		marketDirty = false;
		StringBuilder sb = new StringBuilder();
		int items = 0;
		for (Map.Entry<String, List<Double>> e : market.entrySet()) {
			if (items++ >= 300) break;
			if (sb.length() > 0) sb.append(';');
			sb.append(e.getKey().replace(";", "").replace("=", "").replace("|", ""));
			sb.append('=');
			List<Double> p = e.getValue();
			for (int i = Math.max(0, p.size() - 20); i < p.size(); i++) {
				if (i > Math.max(0, p.size() - 20)) sb.append(',');
				sb.append(Math.round(p.get(i) * 100) / 100.0);
			}
		}
		Borealis.instance.extra.put("flip.market", sb.toString());
		Borealis.instance.extra.put("flip.spent", String.valueOf(spent));
	}

	// ==========================================================================
	// main loop
	// ==========================================================================

	@Override
	public void onEnable() {
		setState(State.IDLE);
		announced.clear();
		roundNo = 0;
		haveFullScan = false;
		lastFull.clear();
		if (useList() && !useAuto() && flips.isEmpty()) PlayerUtil.chat("§eAdd items first: §f.flip add <max> <sell> <item>");
		if (useAuto()) PlayerUtil.chat("§7Auto market: learning prices from the listings it sees...");
		if (dryRun.getValBoolean()) PlayerUtil.chat("§eDry run is on: it will only tell you about deals.");
	}

	private boolean useList() {
		return !mode.getValString().equals("Auto market");
	}

	private boolean useAuto() {
		return !mode.getValString().equals("My list");
	}

	private void setState(State s) {
		state = s;
		stateAt = System.currentTimeMillis();
	}

	private long inState() {
		return System.currentTimeMillis() - stateAt;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		saveMarket(false);
		if (!studyLoaded) {
			studyLoaded = true;
			study.load();
		}
		boolean studying = studyMode.getValBoolean();
		if (studying && !wasStudying) {
			studyStarted = System.currentTimeMillis();
			PlayerUtil.chat("§bStudying the market for " + hoursText(studyHours.getValDouble())
					+ "§7. It only watches (never buys). You can go AFK; stay on the server.");
		}
		if (studying && System.currentTimeMillis() - studyStarted > studyHours.getValDouble() * 3600000L) {
			studyMode.setValBoolean(false);
			studying = false;
			study.save(true);
			PlayerUtil.chat("§aMarket study finished!§7 Learned " + study.itemsTracked() + " items. Top picks:");
			report(null);
		}
		if (!studying && wasStudying) study.save(true);
		wasStudying = studying;
		study.save(false);
		if (!studying && useList() && !useAuto() && flips.isEmpty()) return;
		if (book.active()) return; // reading /shop and /sell prices first
		if (book.size() == 0 && !priceHint && useAuto()) {
			priceHint = true;
			PlayerUtil.chat("§7Tip: §f.flip prices§7 reads /shop and /sell prices so it knows what items are worth.");
		}
		double every = studying ? studyEvery.getValDouble() : refresh.getValDouble();
		if (state != State.IDLE && state != State.COOLDOWN && state != State.RELIST && GuiUtil.hiddenOpen() && !screenFree()) {
			GuiUtil.closeChest(); // you opened your inventory (or another screen): give the AH up for now
			buying = null;
			setState(State.IDLE);
			return;
		}
		switch (state) {
		case IDLE:
			if (GuiUtil.openChest() != null && System.currentTimeMillis() - lastOpen < 10000 && (GuiUtil.hiddenOpen() || ahOpen())) {
				GuiUtil.closeChest(); // the AH opened after we'd given up on it: don't leave it open
				break;
			}
			if (screenFree() && System.currentTimeMillis() - lastOpen > every * 1000) {
				if (!studying && !dryRun.getValBoolean() && mc.player.inventory.getFirstEmptyStack() < 0) {
					if (inState() > 10000) {
						PlayerUtil.chat("§eInventory full: flipper paused until you make space");
						setState(State.IDLE);
					}
					return;
				}
				lastOpen = System.currentTimeMillis();
				page = 1;
				// snipe mode: page 1 only, except a full scan every few rounds (and the first one)
				fullRound = studying || !snipe.getValBoolean() || !haveFullScan || roundNo % (int) fullEvery.getValDouble() == 0;
				maxPagesThisRound = fullRound ? (int) pages.getValDouble() : 1;
				roundNo++;
				mc.player.sendChatMessage(openCmd);
				setState(State.WAIT_AH);
			}
			break;
		case WAIT_AH:
			if (GuiUtil.openChest() != null) {
				// whatever menu opened right after /ah is the AH, even if its title doesn't
				// say "auction" (that used to leave it stuck open)
				ahTitle = GuiUtil.chestTitle();
				resetStable();
				setState(State.SCAN);
			} else if (inState() > 6000) {
				closeAndIdle();
			}
			break;
		case SCAN:
			if (!ahOpen()) {
				closeAndIdle();
			} else if (pageLoaded()) {
				scanPage();
			}
			break;
		case NEXT_PAGE: // wait for the page contents to change, then scan again
			if (!ahOpen()) {
				closeAndIdle();
			} else if (signature() != lastSignature && inState() > 150) {
				resetStable();
				setState(State.SCAN);
			} else if (inState() > 3000) {
				closeAndIdle();
			}
			break;
		case WAIT_CONFIRM:
			if (inState() > 250 && clickConfirm()) {
				setState(State.WAIT_ITEM);
			} else if (buying == null) {
				break; // cancelled on the confirm screen
			} else if (inState() > 2500) {
				// some servers buy instantly without a confirm screen
				setState(State.WAIT_ITEM);
			}
			break;
		case WAIT_ITEM:
			if (newSlot() >= 0) {
				spent += buying.total;
			marketDirty = true;
				if (budget.getValDouble() > 0 && spent >= budget.getValDouble() * 0.98) {
					PlayerUtil.chat("§eBudget used up (§f" + GuiUtil.formatAmount(spent) + "§e). Set a new one with §f.flip budget <amount>");
				}
				GuiUtil.closeChest();
				setState(State.RELIST);
			} else if (inState() > 4000) {
				PlayerUtil.chat("§cDidn't get §f" + buying.name + "§c (someone was faster or it failed)");
				buying = null;
				closeAndIdle();
			}
			break;
		case RELIST:
			if (inState() > 500) {
				GuiUtil.closeChest();
				relist();
				setState(State.COOLDOWN);
			}
			break;
		case COOLDOWN:
			if (inState() > 1200) setState(State.IDLE);
			break;
		default:
			break;
		}
	}

	/** Title of the AH as it opened this round (servers don't always call it "auction"). */
	private String ahTitle = "";

	private boolean ahOpen() {
		if (GuiUtil.openChest() == null) return false;
		String t = GuiUtil.chestTitle();
		return t.contains(titleWord) || !ahTitle.isEmpty() && (t.equals(ahTitle) || pageTitle(t).equals(pageTitle(ahTitle)));
	}

	/** Title without a page number ("auction house (2/5)" -> "auction house"). */
	private static String pageTitle(String t) {
		return t.replaceAll("[\\[(]?\\s*\\d+\\s*/\\s*\\d+\\s*[\\])]?", "").replaceAll("page\\s*\\d+", "").trim();
	}

	// ---- page loading: wait until the chest stops changing --------------------------

	private int signature() {
		ContainerChest c = GuiUtil.openChest();
		if (c == null) return 0;
		int h = 1;
		for (int i = 0; i < GuiUtil.chestSize(); i++) {
			ItemStack s = c.getSlot(i).getStack();
			h = h * 31 + (InvUtil.isEmpty(s) ? 0 : Item.getIdFromItem(s.getItem()) * 97 + s.func_190916_E() + GuiUtil.name(s).hashCode());
		}
		return h;
	}

	private void resetStable() {
		lastSignature = signature();
		stableSince = 0;
	}

	private boolean pageLoaded() {
		int sig = signature();
		if (sig != lastSignature) {
			lastSignature = sig;
			stableSince = 0;
			return false;
		}
		return ++stableSince >= 6 || inState() > 2500; // 6 quiet ticks (~0.3s)
	}

	// ---- reading listings -----------------------------------------------------------

	/** Price info read from a listing: total for the listing and per-item price. */
	private double[] readPrice(ItemStack s, int count) {
		for (String line : GuiUtil.lore(s)) {
			String l = line.toLowerCase();
			if (!(l.contains("price") || l.contains("cost") || l.contains("$") || l.contains("bid") || l.contains("buy"))) continue;
			double v = GuiUtil.price(singleLine(s, line));
			if (v <= 0) continue;
			boolean each = l.contains("each") || l.contains("per item") || l.contains("/ea") || l.contains("per unit") || l.contains("/item");
			double total = each ? v * count : v, unit = total / count;
			return new double[] { total, perItem.getValBoolean() ? unit : total };
		}
		return null;
	}

	/** A copy of the stack whose only lore line is {@code line}, so GuiUtil.price reads just that line. */
	private static ItemStack singleLine(ItemStack s, String line) {
		ItemStack c = s.copy();
		net.minecraft.nbt.NBTTagCompound tag = c.getTagCompound() == null ? new net.minecraft.nbt.NBTTagCompound() : c.getTagCompound();
		net.minecraft.nbt.NBTTagCompound display = tag.getCompoundTag("display");
		net.minecraft.nbt.NBTTagList lore = new net.minecraft.nbt.NBTTagList();
		lore.appendTag(new net.minecraft.nbt.NBTTagString(line));
		display.setTag("Lore", lore);
		tag.setTag("display", display);
		c.setTagCompound(tag);
		return c;
	}

	/** Groups identical items: same name, same enchantments. */
	private static String keyFor(ItemStack s, String name) {
		String k = baseName(name);
		net.minecraft.nbt.NBTTagList ench = s.getEnchantmentTagList();
		if (ench != null && ench.tagCount() > 0) {
			List<String> parts = new ArrayList<String>();
			for (int i = 0; i < ench.tagCount(); i++) {
				net.minecraft.nbt.NBTTagCompound e = ench.getCompoundTagAt(i);
				parts.add(e.getShort("id") + ":" + e.getShort("lvl"));
			}
			Collections.sort(parts);
			StringBuilder sb = new StringBuilder(k).append(" [");
			for (String p : parts) sb.append(p).append(' ');
			k = sb.append(']').toString();
		}
		return k;
	}

	private void scanPage() {
		ContainerChest c = GuiUtil.openChest();
		int size = GuiUtil.chestSize();
		String me = mc.player.getName().toLowerCase();
		int nextSlot = -1;
		if (page == 1) round.clear();

		for (int slot = 0; slot < size; slot++) {
			ItemStack s = c.getSlot(slot).getStack();
			if (InvUtil.isEmpty(s)) continue;
			String name = GuiUtil.name(s).toLowerCase();
			if (isNextButton(s, name)) {
				nextSlot = slot;
				continue;
			}
			int count = Math.max(1, s.func_190916_E());
			double[] pr = readPrice(s, count);
			if (pr == null) continue;
			Deal l = new Deal();
			l.slot = slot;
			l.page = page;
			l.count = count;
			l.name = name;
			l.key = keyFor(s, name);
			l.seller = GuiUtil.seller(s);
			l.total = pr[0];
			l.unitPrice = pr[1];
			l.item = s.getItem();
			l.meta = s.getMetadata();
			if (skipOwn.getValBoolean() && l.seller.equals(me)) continue;
			if (isIgnored(name)) continue; // ".flip ignore": never buy these
			if (skipDamaged.getValBoolean() && s.isItemStackDamageable() && s.getItemDamage() > 0) continue;
			round.add(l);
			learn(l.key, l.unitPrice, l.key + "|" + l.total + "|" + l.seller + "|" + l.count);

			// a deal we picked last round: buy it as soon as we see it again
			if (pending != null && pending.same(l) && affordable(l)) {
				l.sellUnit = pending.sellUnit;
				l.profit = pending.profit;
				pending = null;
				buy(l);
				return;
			}
			// judge it right away: good deals are gone within seconds
			if (!studyMode.getValBoolean() && affordable(l)) {
				Deal d = evaluate(l);
				if (d != null) {
					if (!dryRun.getValBoolean()) {
						buy(d);
						return;
					}
					announce(d);
				}
			}
		}

		if (page < maxPagesThisRound && nextSlot >= 0) {
			page++;
			lastSignature = signature();
			GuiUtil.click(nextSlot, 0, ClickType.PICKUP);
			setState(State.NEXT_PAGE);
			return;
		}

		// all pages read: teach the market study what this scan saw (only full scans: a page-1
		// snipe would look like everything on later pages had sold)
		if (fullRound) {
			recordRound();
			rememberFullScan();
		}
		if (studyMode.getValBoolean()) { // studying only watches
			closeAndIdle();
			return;
		}

		// now judge every listing against the others
		pending = null;
		Deal best = null;
		for (Deal l : round) {
			if (!affordable(l)) continue;
			Deal d = evaluate(l);
			if (d != null && (best == null || d.profit > best.profit)) best = d;
		}
		if (best != null) {
			String id = best.key + "@" + best.total + "@" + best.seller;
			if (dryRun.getValBoolean()) {
				announce(best);
			} else if (best.page == page) {
				buy(best);
				return;
			} else {
				pending = best; // it's on an earlier page: grab it next round
				lastOpen = 0;
			}
		}
		closeAndIdle();
	}

	private void announce(Deal d) {
		if (announced.add(d.key + "@" + d.total + "@" + d.seller)) {
			PlayerUtil.chat("§aDeal: §f" + d.name + " §7x" + d.count + " for §a" + GuiUtil.formatAmount(d.total)
					+ "§7, resell §e" + GuiUtil.formatAmount(sellTotal(d)) + "§7 (+" + GuiUtil.formatAmount(d.profit) + " after fees)");
		}
	}

	private static double idHash(Deal l) {
		return (l.key + "|" + l.total + "|" + l.seller + "|" + l.count).hashCode();
	}

	/** Keeps the last full scan's listings to compare against in quick (page 1) rounds. */
	private void rememberFullScan() {
		lastFull.clear();
		for (Deal l : round) {
			List<double[]> list = lastFull.get(l.key);
			if (list == null) {
				list = new ArrayList<double[]>();
				lastFull.put(l.key, list);
			}
			list.add(new double[] { l.unitPrice, idHash(l) });
		}
		haveFullScan = true;
	}

	private boolean affordable(Deal l) {
		if (maxSpend.getValDouble() > 0 && l.total > maxSpend.getValDouble()) return false;
		if (budget.getValDouble() > 0 && spent + l.total > budget.getValDouble()) return false;
		return true;
	}

	private boolean underHourlyLimit() {
		long now = System.currentTimeMillis();
		while (!buyTimes.isEmpty() && now - buyTimes.get(0) > 3600000L) buyTimes.remove(0);
		return buyTimes.size() < maxBuysHour.getValDouble();
	}

	private void buy(Deal d) {
		if (!underHourlyLimit()) {
			PlayerUtil.chat("§eHit the max buys per hour; waiting.");
			closeAndIdle();
			return;
		}
		PlayerUtil.chat("§aBuying §f" + d.name + " §7x" + d.count + " for §a" + GuiUtil.formatAmount(d.total)
				+ "§7 (resell " + GuiUtil.formatAmount(sellTotal(d)) + ")");
		buying = d;
		buyTimes.add(System.currentTimeMillis());
		snapshot();
		GuiUtil.click(d.slot, 0, ClickType.PICKUP);
		setState(State.WAIT_CONFIRM);
	}

	/** What we'll relist the whole listing for. */
	private double sellTotal(Deal d) {
		return perItem.getValBoolean() ? d.sellUnit * d.count : d.sellUnit;
	}

	private static boolean isNextButton(ItemStack s, String name) {
		if (name.contains("next") || name.contains("→") || name.contains(">>")) return true;
		return s.getItem() == Item.getItemFromBlock(Blocks.STAINED_GLASS_PANE) && name.contains("page") && !name.contains("prev");
	}

	/** Name without counts like "x16" or "(64)" so the same item groups together. */
	private static String baseName(String name) {
		String n = name.replaceAll("\\s*[x×]\\s*\\d+\\s*$", "").replaceAll("\\s*\\(\\d+\\)\\s*$", "");
		return n.replaceAll("^\\d+\\s*[x×]\\s*", "").trim();
	}

	private void learn(String key, double unit, String listingId) {
		if (!seenListings.add(listingId)) return; // same listing as last scan
		if (seenListings.size() > 2000) {
			java.util.Iterator<String> it = seenListings.iterator();
			for (int i = 0; i < 500 && it.hasNext(); i++) {
				it.next();
				it.remove();
			}
		}
		List<Double> prices = market.get(key);
		if (prices == null) {
			prices = new ArrayList<Double>();
			market.put(key, prices);
		}
		prices.add(unit);
		if (prices.size() > 40) prices.remove(0);
		marketDirty = true;
	}

	/**
	 * Is this listing worth flipping? Compares it with the cheapest OTHER
	 * listing of the same item right now (what a buyer would otherwise pay),
	 * capped by the usual price seen over time, and only says yes if the
	 * resale still makes your minimum profit after the AH fee.
	 */
	private Deal evaluate(Deal l) {
		int qty = perItem.getValBoolean() ? l.count : 1;
		double fee = tax.getValDouble() / 100.0;
		double minGain = minProfit.getValDouble() / 100.0;
		double sell = -1;

		if (useList()) {
			for (Flip f : flips) {
				boolean match = exactNames.getValBoolean() ? baseName(l.name).equals(f.name) : l.name.contains(f.name);
				if (!match || l.unitPrice > f.maxBuy) continue;
				sell = Math.max(sell, f.sellPrice);
			}
		}
		if (sell < 0 && useAuto()) {
			double cheapestOther = Double.MAX_VALUE;
			int others = 0;
			Set<Double> counted = new HashSet<Double>();
			for (Deal o : round) {
				if (o == l || !o.key.equals(l.key)) continue;
				if (!counted.add(idHash(o)) || idHash(o) == idHash(l)) continue;
				others++;
				cheapestOther = Math.min(cheapestOther, o.unitPrice);
			}
			// listings from the last full scan that aren't this one (and weren't counted already)
			List<double[]> prev = lastFull.get(l.key);
			if (prev != null) {
				for (double[] o : prev) {
					if (o[1] == idHash(l) || !counted.add(o[1])) continue;
					others++;
					cheapestOther = Math.min(cheapestOther, o[0]);
				}
			}
			MarketStudy.Stats st = useStudy.getValBoolean() ? study.stats(l.key) : null;
			if (st != null) {
				// what the study learned decides: skip items that rarely sell or are crashing
				if (st.salesPerHour < minSales.getValDouble()) return null;
				if (st.trendPct < -15) return null;
				double ref = st.fair;
				// price is spiking or climbing: you can sell a bit higher, but never above the usual high
				if (st.trendPct > 10 || others > 0 && cheapestOther > st.high) ref = st.high;
				if (others > 0) ref = Math.min(ref, cheapestOther); // still have to beat the cheapest listing
				sell = ref * (1 - undercut.getValDouble() / 100.0);
			} else {
				List<Double> hist = market.get(l.key);
				int seen = others + 1 + (hist == null ? 0 : hist.size());
				double shopEach = book.shop(baseName(l.name));
				if (others == 0 || seen < minSamples.getValDouble()) {
					// nothing on the AH to compare with yet: the /shop price still says what it's worth
					if (shopEach <= 0) return null;
					sell = shopEach * (1 - undercut.getValDouble() / 100.0);
				} else {
					double ref = cheapestOther;
					if (hist != null && hist.size() >= 4) ref = Math.min(ref, median(hist)); // never assume more than usual
					sell = ref * (1 - undercut.getValDouble() / 100.0);
				}
			}
		}
		if (sell <= 0) return null;
		// what the server charges / pays bounds every AH price: nobody pays more than /shop,
		// and nobody sells for less than /sell gives them
		double shopEach = book.shop(baseName(l.name)), sellEach = book.sell(baseName(l.name));
		if (shopEach > 0) sell = Math.min(sell, shopEach * 0.98);
		if (sellEach > 0) sell = Math.max(sell, sellEach);
		// never resell for less than you paid plus your minimum profit (after fees)
		double floor = l.unitPrice * (1 + minGain) / (1 - fee);
		if (sell < floor) return null;
		double gain = (sell * (1 - fee) - l.unitPrice) * qty;
		if (gain <= 0) return null;
		l.sellUnit = sell;
		l.profit = gain;
		return l;
	}

	private static double median(List<Double> values) {
		List<Double> sorted = new ArrayList<Double>(values);
		Collections.sort(sorted);
		int n = sorted.size();
		return n == 0 ? 0 : n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
	}

	// ---- buying ---------------------------------------------------------------------

	/** Clicks a confirm button: an item named Confirm/Buy/Yes..., or a lime/green glass pane. */
	private boolean clickConfirm() {
		ContainerChest c = GuiUtil.openChest();
		if (c == null) return false;
		// make sure the confirm screen is for the listing we picked, at the price we expect
		for (int slot = 0; slot < GuiUtil.chestSize(); slot++) {
			ItemStack s = c.getSlot(slot).getStack();
			if (InvUtil.isEmpty(s) || s.getItem() != buying.item) continue;
			double[] pr = readPrice(s, Math.max(1, s.func_190916_E()));
			if (pr != null && pr[0] > buying.total * 1.01 + 0.5) {
				PlayerUtil.chat("§cPrice changed to " + GuiUtil.formatAmount(pr[0]) + ", not buying.");
				cancelPurchase();
				return false;
			}
			if (!GuiUtil.name(s).toLowerCase().equals(buying.name)) {
				PlayerUtil.chat("§cConfirm screen shows a different item, not buying.");
				cancelPurchase();
				return false;
			}
		}
		int glass = -1;
		for (int slot = 0; slot < GuiUtil.chestSize(); slot++) {
			ItemStack s = c.getSlot(slot).getStack();
			if (InvUtil.isEmpty(s)) continue;
			String n = GuiUtil.name(s).toLowerCase();
			if (n.contains("cancel") || n.contains("back") || n.contains("deny")) continue;
			for (String w : CONFIRM_WORDS) {
				if (n.contains(w)) {
					GuiUtil.click(slot, 0, ClickType.PICKUP);
					return true;
				}
			}
			// lime (5) or green (13) stained glass / wool / clay
			int meta = s.getMetadata();
			Item it = s.getItem();
			if ((meta == 5 || meta == 13) && (it == Item.getItemFromBlock(Blocks.STAINED_GLASS_PANE)
					|| it == Item.getItemFromBlock(Blocks.WOOL) || it == Item.getItemFromBlock(Blocks.STAINED_HARDENED_CLAY))) {
				glass = slot;
			}
		}
		if (glass >= 0) {
			GuiUtil.click(glass, 0, ClickType.PICKUP);
			return true;
		}
		return false;
	}

	private void cancelPurchase() {
		buying = null;
		closeAndIdle();
	}

	private void snapshot() {
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			before[i] = InvUtil.isEmpty(s) ? 0 : s.func_190916_E();
		}
	}

	/** Inventory slot that gained items since the snapshot (the purchase), or -1. */
	private int newSlot() {
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (InvUtil.isEmpty(s) || s.func_190916_E() <= before[i]) continue;
			if (s.getItem() == buying.item && GuiUtil.name(s).toLowerCase().equals(buying.name)) return i;
		}
		return -1;
	}

	// ---- relisting ------------------------------------------------------------------

	private void relist() {
		if (buying == null) return;
		int slot = newSlot();
		if (slot < 0) {
			PlayerUtil.chat("§cBought item not found to relist");
			buying = null;
			return;
		}
		if (slot >= 9) { // move it into the current hotbar slot
			int hotbar = mc.player.inventory.currentItem;
			mc.playerController.windowClick(mc.player.inventoryContainer.windowId, slot, hotbar, ClickType.SWAP, mc.player);
		} else {
			mc.player.inventory.currentItem = slot;
		}
		ItemStack held = mc.player.inventory.getCurrentItem();
		if (InvUtil.isEmpty(held) || held.func_190916_E() != buying.count || held.getItem() != buying.item) {
			// it merged with items you already had (or something changed): don't sell your own stuff
			PlayerUtil.chat("§eBought §f" + buying.name + "§e but it joined another stack, so relist it yourself for about §f"
					+ GuiUtil.formatAmount(sellTotal(buying)));
			buying = null;
			return;
		}
		double total = sellTotal(buying);
		double paid = buying.total;
		if (total < paid) { // last safety net: never list below what you paid
			PlayerUtil.chat("§cWon't relist below what you paid; relist it yourself.");
			buying = null;
			return;
		}
		mc.player.sendChatMessage(sellCmd.replace("{price}", String.valueOf((long) Math.ceil(total))));
		double gained = total * (1 - tax.getValDouble() / 100.0) - paid;
		flipsDone++;
		profit += gained;
		PlayerUtil.chat("§eRelisted §f" + buying.name + "§e for " + GuiUtil.formatAmount(total) + " §7(+~" + GuiUtil.formatAmount(gained) + ")");
		buying = null;
	}

	/** Feeds one full scan into the market study and raises spike / drop alerts. */
	private void recordRound() {
		Map<String, Double> lows = new HashMap<String, Double>();
		Map<String, String> lowIds = new HashMap<String, String>();
		Map<String, Integer> counts = new HashMap<String, Integer>();
		Set<String> ids = new HashSet<String>();
		for (Deal l : round) {
			String id = l.key + "|" + l.total + "|" + l.seller + "|" + l.count;
			ids.add(id);
			Integer c = counts.get(l.key);
			counts.put(l.key, c == null ? 1 : c + 1);
			Double low = lows.get(l.key);
			if (low == null || l.unitPrice < low) {
				lows.put(l.key, l.unitPrice);
				lowIds.put(l.key, id);
			}
		}
		if (lows.isEmpty()) return;
		study.record(lows, lowIds, counts, ids);
		if (!alerts.getValBoolean()) return;
		long now = System.currentTimeMillis();
		for (Map.Entry<String, Double> e : lows.entrySet()) {
			MarketStudy.Stats st = study.stats(e.getKey());
			if (st == null || st.fair <= 0) continue;
			Long last = alerted.get(e.getKey());
			if (last != null && now - last < 30 * 60 * 1000L) continue;
			double v = e.getValue();
			if (v >= st.high * 1.2 && v >= st.fair * 1.3) {
				alerted.put(e.getKey(), now);
				PlayerUtil.chat("§6Spike: §f" + e.getKey() + "§7 is §6" + GuiUtil.formatAmount(v) + "§7 (usually "
						+ GuiUtil.formatAmount(st.fair) + "). Good time to sell.");
			} else if (v <= st.low * 0.8 && v <= st.fair * 0.7) {
				alerted.put(e.getKey(), now);
				PlayerUtil.chat("§bDrop: §f" + e.getKey() + "§7 is §b" + GuiUtil.formatAmount(v) + "§7 (usually "
						+ GuiUtil.formatAmount(st.fair) + ")" + (st.trendPct < -15 ? ", and still falling." : ". Could be a buy."));
			}
		}
	}

	private void report(String item) {
		if (item != null) {
			String key = null;
			for (String k : study.ranked()) if (k.contains(item)) { key = k; break; }
			MarketStudy.Stats st = key == null ? null : study.stats(key);
			if (st == null) {
				PlayerUtil.chat("§cNot enough data on §f" + item + "§c yet (needs about 30 min of watching)");
				return;
			}
			PlayerUtil.chat(line(key, st));
			return;
		}
		List<String> top = study.ranked();
		if (top.isEmpty()) {
			PlayerUtil.chat("Nothing learned yet. Start with §f.flip study 2§7 and stay AFK on the server.");
			return;
		}
		for (int i = 0; i < Math.min(8, top.size()); i++) PlayerUtil.chat(line(top.get(i), study.stats(top.get(i))));
	}

	private static String line(String key, MarketStudy.Stats st) {
		String trend = st.trendPct > 3 ? "§a+" + Math.round(st.trendPct) + "%" : st.trendPct < -3 ? "§c" + Math.round(st.trendPct) + "%" : "§7flat";
		return "§f" + key + "§7: usually §e" + GuiUtil.formatAmount(st.fair) + "§7 (" + GuiUtil.formatAmount(st.low) + " to "
				+ GuiUtil.formatAmount(st.high) + "), " + trend + "§7, " + (Math.round(st.salesPerHour * 10) / 10.0)
				+ " sales/h, now §f" + GuiUtil.formatAmount(st.current);
	}

	private static String hoursText(double h) {
		int mins = (int) Math.round(h * 60);
		return mins >= 60 ? mins / 60 + "h" + (mins % 60 > 0 ? " " + mins % 60 + "m" : "") : mins + "m";
	}

	/** Leaves the AH (shown or hidden) and waits for the next round. Every give-up path ends here. */
	private void closeAndIdle() {
		if (GuiUtil.openChest() != null) GuiUtil.closeChest();
		setState(State.IDLE);
	}

	@Override
	public void onDisable() {
		study.save(true);
		if (GuiUtil.hiddenOpen() || GuiUtil.openChest() != null && ahOpen()) GuiUtil.closeChest();
		setState(State.IDLE);
	}

	@Override
	public String getInfo() {
		if (studyMode.getValBoolean()) {
			long left = (long) (studyHours.getValDouble() * 3600000L) - (System.currentTimeMillis() - studyStarted);
			return "studying, " + hoursText(Math.max(0, left) / 3600000.0) + " left";
		}
		if (dryRun.getValBoolean()) return "dry run";
		if (budget.getValDouble() > 0) return flipsDone + " flips, " + GuiUtil.formatAmount(spent) + "/" + GuiUtil.formatAmount(budget.getValDouble());
		return flipsDone + " flips, ~" + GuiUtil.formatAmount(profit);
	}
}
