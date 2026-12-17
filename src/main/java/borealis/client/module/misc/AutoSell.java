package borealis.client.module.misc;

import java.util.ArrayList;
import java.util.List;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.GuiUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemStack;

/**
 * Sells items through the server's /sell menu. Add items with
 * ".autosell add <name>"; every few seconds, if you carry any, it runs the
 * sell command, shift-clicks those items into the menu and closes it (most
 * servers pay out on close). ".autosell cmd <command>" changes the command.
 */
public class AutoSell extends Module implements CommandModule {

	private final Setting interval = addSlider("Interval seconds", 20, 3, 300, true);
	private final Setting hotbar = addCheck("Include hotbar", false);
	private final Setting fullOnly = addCheck("Only when inventory is full", false);
	private final Setting minStacks = addSlider("Wait for this many stacks", 1, 1, 27, true);
	private final Setting clickDelay = addSlider("Click delay ticks", 0, 0, 10, true);
	private final Setting report = addCheck("Report in chat", true);

	private int clickWait, soldThisTime;

	private final List<String> items = new ArrayList<String>();
	private String sellCmd = "/sell", titleWord = "sell";
	private long last, openedAt = -1;
	private int sold;

	public AutoSell() {
		super("AutoSell", "Sells chosen items through /sell automatically", Category.BAGEL);
	}

	public String command() {
		return "autosell";
	}

	public String usage() {
		return ".autosell add <item> | del <item> | list | cmd <command> | title <word>";
	}

	public void onCommand(String[] a) {
		String sub = a.length > 0 ? a[0].toLowerCase() : "list";
		String rest = join(a, 1).toLowerCase();
		if (sub.equals("add") && !rest.isEmpty()) {
			if (!items.contains(rest)) items.add(rest);
			PlayerUtil.chat("AutoSell will sell §f" + rest);
		} else if (sub.equals("del") && !rest.isEmpty()) {
			PlayerUtil.chat(items.remove(rest) ? "Removed " + rest : rest + " is not in the list");
		} else if (sub.equals("cmd") && a.length >= 2) {
			sellCmd = join(a, 1);
			PlayerUtil.chat("Sell command: §f" + sellCmd);
		} else if (sub.equals("title") && !rest.isEmpty()) {
			titleWord = rest;
			PlayerUtil.chat("Sell window title must contain: §f" + titleWord);
		} else {
			PlayerUtil.chat("Selling: §f" + (items.isEmpty() ? "nothing yet (.autosell add bone)" : String.valueOf(items))
					+ "§7 via §f" + sellCmd);
		}
		save();
	}

	private static String join(String[] a, int from) {
		StringBuilder sb = new StringBuilder();
		for (int i = from; i < a.length; i++) sb.append(i > from ? " " : "").append(a[i]);
		return sb.toString();
	}

	private void save() {
		StringBuilder sb = new StringBuilder();
		for (String s : items) sb.append(sb.length() > 0 ? ";" : "").append(s.replace(";", ""));
		Borealis.instance.extra.put("autosell.items", sb.toString());
		Borealis.instance.extra.put("autosell.cmd", sellCmd);
		Borealis.instance.extra.put("autosell.title", titleWord);
	}

	@Override
	public void onConfigLoaded() {
		String v = Borealis.instance.extra.get("autosell.items");
		items.clear();
		if (v != null && !v.isEmpty()) for (String s : v.split(";")) items.add(s);
		if ((v = Borealis.instance.extra.get("autosell.cmd")) != null) sellCmd = v;
		if ((v = Borealis.instance.extra.get("autosell.title")) != null) titleWord = v;
	}

	private boolean sellable(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		String n = GuiUtil.name(s).toLowerCase();
		for (String want : items) if (n.contains(want)) return true;
		return false;
	}

	private boolean carryingSellables() {
		int stacks = 0;
		for (int i = hotbar.getValBoolean() ? 0 : 9; i < 36; i++) {
			if (sellable(mc.player.inventory.getStackInSlot(i))) stacks++;
		}
		if (stacks < (int) minStacks.getValDouble()) return false;
		return !fullOnly.getValBoolean() || mc.player.inventory.getFirstEmptyStack() == -1;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || items.isEmpty()) return;
		ContainerChest chest = GuiUtil.openChest();
		if (openedAt >= 0) {
			if (chest != null && GuiUtil.chestTitle().contains(titleWord)) {
				if (System.currentTimeMillis() - openedAt < 400) return;
				if (clickWait > 0) {
					clickWait--;
					return;
				}
				int chestSize = GuiUtil.chestSize();
				// player inventory follows the chest slots: main inventory first, hotbar last 9
				int end = chest.inventorySlots.size();
				int stop = hotbar.getValBoolean() ? end : end - 9;
				for (int slot = chestSize; slot < stop; slot++) {
					if (sellable(chest.getSlot(slot).getStack())) {
						GuiUtil.click(slot, 0, ClickType.QUICK_MOVE);
						sold++;
						soldThisTime++;
						clickWait = (int) clickDelay.getValDouble();
						return; // one per tick, the server keeps up
					}
				}
				mc.player.closeScreen(); // most /sell menus pay on close
				openedAt = -1;
				if (report.getValBoolean() && soldThisTime > 0) PlayerUtil.chat("§aAutoSell: sold §f" + soldThisTime + "§a stacks");
				soldThisTime = 0;
			} else if (System.currentTimeMillis() - openedAt > 5000) {
				openedAt = -1; // menu never opened
			}
			return;
		}
		if (mc.currentScreen == null && System.currentTimeMillis() - last > interval.getValDouble() * 1000 && carryingSellables()) {
			last = System.currentTimeMillis();
			openedAt = System.currentTimeMillis();
			mc.player.sendChatMessage(sellCmd);
		}
	}

	@Override
	public String getInfo() {
		return sold + " sold";
	}
}
