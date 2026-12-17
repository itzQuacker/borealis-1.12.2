package borealis.client.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** Helpers for automating server "chest menu" GUIs (auction house, /sell, spawners). */
public final class GuiUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static final Pattern PRICE = Pattern.compile("([0-9][0-9,]*(?:\\.[0-9]+)?)(?:\\s*([kKmMbBtT])(?![a-zA-Z]))?");

	private GuiUtil() {
	}

	/**
	 * A chest menu the server opened while an automation (the AH flipper) was waiting for
	 * it, kept open without showing it, so you can keep playing while it works.
	 */
	private static ContainerChest hidden;

	/** Open chest-style container (shown, or opened in the background), or null. */
	public static ContainerChest openChest() {
		if (mc.player == null) return null;
		Container c = mc.player.openContainer;
		if (hidden != null && c == hidden) return hidden;
		if (!(mc.currentScreen instanceof GuiChest)) return null;
		return c instanceof ContainerChest ? (ContainerChest) c : null;
	}

	/** True while a background (hidden) chest menu is open. */
	public static boolean hiddenOpen() {
		return hidden != null && mc.player != null && mc.player.openContainer == hidden;
	}

	/**
	 * NetHandlerPlayClient: the server opens a window. If the AH flipper is waiting for one
	 * and works in the background, open it without a screen. Returns true when handled.
	 */
	public static boolean openHidden(net.minecraft.network.play.server.SPacketOpenWindow p) {
		if (mc.player == null || !p.hasSlots()) return false;
		String id = p.getGuiId();
		if (!"minecraft:container".equals(id) && !"minecraft:chest".equals(id)) return false;
		if (!borealis.client.module.misc.AutoAuctionFlipper.wantsHiddenWindow()) return false;
		// a screen you have open yourself (inventory, a chest...) would fight over the container
		if (mc.currentScreen != null && !(mc.currentScreen instanceof net.minecraft.client.gui.GuiChat)
				&& !(mc.currentScreen instanceof net.minecraft.client.gui.GuiIngameMenu) && !hiddenOpen()) return false;
		net.minecraft.inventory.IInventory inv = "minecraft:container".equals(id)
				? new net.minecraft.inventory.InventoryBasic(p.getWindowTitle(), p.getSlotCount())
				: new net.minecraft.client.player.inventory.ContainerLocalMenu(id, p.getWindowTitle(), p.getSlotCount());
		ContainerChest c = new ContainerChest(mc.player.inventory, inv, mc.player);
		c.windowId = p.getWindowId();
		mc.player.openContainer = c;
		hidden = c;
		return true;
	}

	/** NetHandlerPlayClient: the server closes a window. True when it was our hidden one. */
	public static boolean closedByServer(int windowId) {
		if (hidden == null || hidden.windowId != windowId) return false;
		if (mc.player.openContainer == hidden) mc.player.openContainer = mc.player.inventoryContainer;
		hidden = null;
		return true;
	}

	/** Closes the chest menu, shown or hidden, without touching any screen you opened yourself. */
	public static void closeChest() {
		if (mc.player == null) return;
		if (hidden != null) {
			mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketCloseWindow(hidden.windowId));
			if (mc.player.openContainer == hidden) mc.player.openContainer = mc.player.inventoryContainer;
			hidden = null;
			return;
		}
		if (mc.currentScreen instanceof GuiChest) mc.player.closeScreen();
	}

	/** Lower-case title of the open chest GUI without colour codes, or "". */
	public static String chestTitle() {
		ContainerChest c = openChest();
		if (c == null) return "";
		return strip(c.getLowerChestInventory().getDisplayName().getUnformattedText()).toLowerCase();
	}

	/** Number of slots that belong to the chest (not the player's inventory). */
	public static int chestSize() {
		ContainerChest c = openChest();
		return c == null ? 0 : c.getLowerChestInventory().getSizeInventory();
	}

	public static void click(int slot, int button, ClickType type) {
		Container c = mc.player.openContainer;
		mc.playerController.windowClick(c.windowId, slot, button, type, mc.player);
	}

	/** Display name without colour codes. */
	public static String name(ItemStack s) {
		return InvUtil.isEmpty(s) ? "" : strip(s.getDisplayName());
	}

	/** Lore lines without colour codes. */
	public static List<String> lore(ItemStack s) {
		List<String> out = new ArrayList<String>();
		if (InvUtil.isEmpty(s) || s.getTagCompound() == null) return out;
		NBTTagCompound display = s.getTagCompound().getCompoundTag("display");
		NBTTagList lines = display.getTagList("Lore", 8);
		for (int i = 0; i < lines.tagCount(); i++) out.add(strip(lines.getStringTagAt(i)));
		return out;
	}

	/**
	 * Finds a price in an item's lore: the first number on a line mentioning
	 * price/cost/$/bid. Understands "1,250", "2.5k", "3m", "1b". Returns -1 if none.
	 */
	public static double price(ItemStack s) {
		for (String line : lore(s)) {
			String l = line.toLowerCase();
			if (!(l.contains("price") || l.contains("cost") || l.contains("$") || l.contains("bid") || l.contains("buy"))) continue;
			Matcher m = PRICE.matcher(line);
			if (m.find()) return parseAmount(m.group(1), m.group(2));
		}
		return -1;
	}

	/** Seller name from a "Seller: name" lore line, lower-case, or "". */
	public static String seller(ItemStack s) {
		for (String line : lore(s)) {
			String l = line.toLowerCase();
			int i = l.indexOf("seller");
			if (i < 0) i = l.indexOf("listed by");
			if (i < 0) continue;
			int c = l.indexOf(':', i);
			String rest = (c >= 0 ? l.substring(c + 1) : l.substring(i + 6)).trim();
			int sp = rest.indexOf(' ');
			return sp > 0 ? rest.substring(0, sp) : rest;
		}
		return "";
	}

	public static double parseAmount(String number, String suffix) {
		double v = Double.parseDouble(number.replace(",", ""));
		if (suffix != null) {
			switch (Character.toLowerCase(suffix.charAt(0))) {
			case 'k': v *= 1e3; break;
			case 'm': v *= 1e6; break;
			case 'b': v *= 1e9; break;
			case 't': v *= 1e12; break;
			default: break;
			}
		}
		return v;
	}

	/** Parses "1500", "2.5k", "3m" typed by the user. */
	public static double parseAmount(String text) {
		Matcher m = PRICE.matcher(text.trim());
		if (!m.matches()) throw new NumberFormatException(text);
		return parseAmount(m.group(1), m.group(2));
	}

	public static String formatAmount(double v) {
		if (v >= 1e9) return trimNum(v / 1e9) + "b";
		if (v >= 1e6) return trimNum(v / 1e6) + "m";
		if (v >= 1e3) return trimNum(v / 1e3) + "k";
		return trimNum(v);
	}

	private static String trimNum(double v) {
		long r = Math.round(v * 100);
		return r % 100 == 0 ? String.valueOf(r / 100) : String.valueOf(r / 100.0);
	}

	public static String strip(String s) {
		if (s == null) return "";
		StringBuilder sb = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§' && i + 1 < s.length()) {
				i++;
				continue;
			}
			sb.append(c);
		}
		return sb.toString();
	}
}
