package borealis.client.module.misc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.util.GuiUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * What the server itself pays and charges: /shop prices (what you'd pay the
 * server) and /sell prices (what the server pays you). Learned by opening
 * /shop, going through every category and page and reading each item's price
 * lines ("Buy: $10", "Sell: $5", "Price: ..."), then /sell the same way.
 *
 * The flipper uses it as hard limits: nobody pays more on the AH than the
 * shop price, and items don't go for less than /sell pays.
 */
final class PriceBook {

	private static final Minecraft mc = Minecraft.getMinecraft();

	/** item name -> { shop buy price each, /sell price each } (-1 = unknown). */
	private final Map<String, double[]> prices = new HashMap<String, double[]>();

	// ---- scanning state
	private final List<String> cmds = new ArrayList<String>();
	private int stage; // 0 idle, 1 waiting for menu, 2 reading the main menu, 3 reopening for a category,
						// 4 waiting for a category page, 5 reading a category page
	private long stageAt;
	private String cmd;
	private boolean selling;
	private final List<Integer> categories = new ArrayList<Integer>();
	private int catIdx, pagesRead, lastSig, stable, learned;

	String shopCmd = "/shop", sellCmd = "/sell";

	boolean active() {
		return stage != 0;
	}

	double shop(String name) {
		double[] p = prices.get(name);
		return p == null ? -1 : p[0];
	}

	double sell(String name) {
		double[] p = prices.get(name);
		return p == null ? -1 : p[1];
	}

	int size() {
		return prices.size();
	}

	void clear() {
		prices.clear();
		save();
	}

	void start() {
		cmds.clear();
		cmds.add(shopCmd);
		cmds.add(sellCmd);
		learned = 0;
		next();
	}

	void stop() {
		if (stage != 0) GuiUtil.closeChest();
		stage = 0;
	}

	private void next() {
		GuiUtil.closeChest();
		if (cmds.isEmpty()) {
			stage = 0;
			save();
			PlayerUtil.chat("§aLearned server prices: §f" + learned + "§a prices for §f" + prices.size()
					+ "§a items. The flipper now uses them. §f.flip price <item>§7 shows one.");
			return;
		}
		cmd = cmds.remove(0);
		selling = cmd.equals(sellCmd);
		categories.clear();
		catIdx = 0;
		mc.player.sendChatMessage(cmd);
		set(1);
	}

	private void set(int s) {
		stage = s;
		stageAt = System.currentTimeMillis();
		stable = 0;
		lastSig = sig();
	}

	private long in() {
		return System.currentTimeMillis() - stageAt;
	}

	/** Called every tick (also while the flipper is off). */
	void tick() {
		if (stage == 0 || mc.player == null) return;
		ContainerChest c = GuiUtil.openChest();
		switch (stage) {
		case 1: // menu requested
			if (c != null) set(2);
			else if (in() > 6000) {
				PlayerUtil.chat("§e" + cmd + " didn't open a menu; skipping it");
				next();
			}
			break;
		case 2: // main menu: read prices, find the categories
			if (c == null) {
				next();
			} else if (settled()) {
				readPage(c);
				if (!selling) findCategories(c);
				if (categories.isEmpty()) {
					next();
				} else {
					GuiUtil.click(categories.get(0), 0, ClickType.PICKUP);
					pagesRead = 0;
					set(4);
				}
			}
			break;
		case 3: // reopened the main menu for the next category
			if (c != null && settled()) {
				GuiUtil.click(categories.get(catIdx), 0, ClickType.PICKUP);
				pagesRead = 0;
				set(4);
			} else if (in() > 6000) {
				nextCategory();
			}
			break;
		case 4: // waiting for a category page to show up
			if (c != null && sig() != lastSig) set(5);
			else if (in() > 4000) nextCategory();
			break;
		case 5:
			if (c == null) {
				nextCategory();
			} else if (settled()) {
				readPage(c);
				int nextBtn = nextButton(c);
				if (nextBtn >= 0 && ++pagesRead < 12) {
					GuiUtil.click(nextBtn, 0, ClickType.PICKUP);
					set(4);
				} else {
					nextCategory();
				}
			}
			break;
		default:
			break;
		}
	}

	private void nextCategory() {
		if (++catIdx >= categories.size()) {
			next();
			return;
		}
		GuiUtil.closeChest();
		mc.player.sendChatMessage(cmd);
		set(3);
	}

	/** The menu stopped changing for a few ticks. */
	private boolean settled() {
		int s = sig();
		if (s != lastSig) {
			lastSig = s;
			stable = 0;
			return false;
		}
		return ++stable >= 6 || in() > 3000;
	}

	private int sig() {
		ContainerChest c = GuiUtil.openChest();
		if (c == null) return 0;
		int h = 1;
		for (int i = 0; i < GuiUtil.chestSize(); i++) {
			ItemStack s = c.getSlot(i).getStack();
			h = h * 31 + (InvUtil.isEmpty(s) ? 0 : Item.getIdFromItem(s.getItem()) * 97 + GuiUtil.name(s).hashCode());
		}
		return h;
	}

	private static boolean isFiller(ItemStack s, String name) {
		Item it = s.getItem();
		return it == Item.getItemFromBlock(Blocks.STAINED_GLASS_PANE) || it == Item.getItemFromBlock(Blocks.GLASS_PANE)
				|| name.isEmpty() || name.equals(" ");
	}

	private static boolean isNav(String name) {
		return name.contains("close") || name.contains("back") || name.contains("exit") || name.contains("next")
				|| name.contains("previous") || name.contains("page") || name.contains("info") || name.contains("search")
				|| name.contains("sort") || name.contains("balance");
	}

	/** Items on the main /shop menu with no price of their own are categories to open. */
	private void findCategories(ContainerChest c) {
		for (int slot = 0; slot < GuiUtil.chestSize(); slot++) {
			ItemStack s = c.getSlot(slot).getStack();
			if (InvUtil.isEmpty(s)) continue;
			String name = GuiUtil.name(s).toLowerCase();
			if (isFiller(s, name) || isNav(name)) continue;
			double[] p = linePrices(s);
			if (p[0] < 0 && p[1] < 0) categories.add(slot);
		}
	}

	private int nextButton(ContainerChest c) {
		for (int slot = 0; slot < GuiUtil.chestSize(); slot++) {
			ItemStack s = c.getSlot(slot).getStack();
			if (InvUtil.isEmpty(s)) continue;
			String n = GuiUtil.name(s).toLowerCase();
			if ((n.contains("next") || n.contains("→") || n.contains(">>")) && !n.contains("prev")) return slot;
		}
		return -1;
	}

	private void readPage(ContainerChest c) {
		for (int slot = 0; slot < GuiUtil.chestSize(); slot++) {
			ItemStack s = c.getSlot(slot).getStack();
			if (InvUtil.isEmpty(s)) continue;
			String name = GuiUtil.name(s).toLowerCase();
			if (isFiller(s, name) || isNav(name)) continue;
			double[] p = linePrices(s);
			if (p[0] < 0 && p[1] < 0) continue;
			int count = Math.max(1, s.func_190916_E());
			String key = key(name);
			double[] have = prices.get(key);
			if (have == null) {
				have = new double[] { -1, -1 };
				prices.put(key, have);
			}
			if (selling) { // on the /sell screen any price shown is what the server pays you
				have[1] = (p[1] > 0 ? p[1] : p[0]) / count;
				learned++;
				continue;
			}
			if (p[0] > 0) {
				have[0] = p[0] / count;
				learned++;
			}
			if (p[1] > 0) {
				have[1] = p[1] / count;
				learned++;
			}
		}
	}

	/** { buy price, sell price } from an item's lore, -1 when not shown. */
	private static double[] linePrices(ItemStack s) {
		double buy = -1, sell = -1;
		for (String line : GuiUtil.lore(s)) {
			String l = line.toLowerCase();
			double v = amount(line);
			if (v <= 0) continue;
			if (l.contains("sell")) sell = v;
			else if (l.contains("buy") || l.contains("price") || l.contains("cost") || l.contains("$")) buy = v;
		}
		return new double[] { buy, sell };
	}

	private static double amount(String line) {
		java.util.regex.Matcher m = java.util.regex.Pattern
				.compile("([0-9][0-9,]*(?:\\.[0-9]+)?)(?:\\s*([kKmMbBtT])(?![a-zA-Z]))?").matcher(line);
		return m.find() ? GuiUtil.parseAmount(m.group(1), m.group(2)) : -1;
	}

	/** Same grouping as the flipper: name without counts or colour, lower case. */
	static String key(String name) {
		String n = name.toLowerCase().replaceAll("\\s*[x×]\\s*\\d+\\s*$", "").replaceAll("\\s*\\(\\d+\\)\\s*$", "");
		return n.replaceAll("^\\d+\\s*[x×]\\s*", "").trim();
	}

	// ---- saving

	void save() {
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, double[]> e : prices.entrySet()) {
			if (sb.length() > 0) sb.append(';');
			sb.append(e.getKey().replace(";", "").replace("=", "")).append('=').append(e.getValue()[0]).append(',').append(e.getValue()[1]);
		}
		Borealis.instance.extra.put("flip.prices", sb.toString());
		Borealis.instance.extra.put("flip.shopcmd", shopCmd);
		Borealis.instance.extra.put("flip.sellcmd", sellCmd);
	}

	void load() {
		prices.clear();
		String v = Borealis.instance.extra.get("flip.prices");
		if (v != null && !v.isEmpty()) {
			for (String part : v.split(";")) {
				int eq = part.lastIndexOf('=');
				if (eq <= 0) continue;
				String[] p = part.substring(eq + 1).split(",");
				try {
					prices.put(part.substring(0, eq), new double[] { Double.parseDouble(p[0]), Double.parseDouble(p[1]) });
				} catch (RuntimeException ignored) {
				}
			}
		}
		String sc = Borealis.instance.extra.get("flip.shopcmd"), sl = Borealis.instance.extra.get("flip.sellcmd");
		if (sc != null && !sc.isEmpty()) shopCmd = sc;
		if (sl != null && !sl.isEmpty()) sellCmd = sl;
	}
}
