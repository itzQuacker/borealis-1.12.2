package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.network.play.client.CPacketTabComplete;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * Modern chat box extras:
 *  - command suggestions: while typing a /command a list of matching commands and
 *    arguments pops up above the chat box (asked from the server like vanilla Tab,
 *    at most twice a second). Up/Down pick one, Tab puts it in, Esc hides the list.
 *  - a preview of colour codes (&a, &l...) as the message will look.
 * Turned off with ClickGUI's "Chat suggestions".
 */
public final class ChatSuggest {

	private final GuiTextField field;
	private final List<String> shown = new ArrayList<String>();
	private int selected, scroll;
	private String asked = null, lastText = "";
	private int changedAt, lastAskAt = -100, ticks;
	private boolean hidden;
	/** Requests in the order sent; the server answers them in that order. TAB marks vanilla's own Tab request. */
	private final java.util.LinkedList<String> queue = new java.util.LinkedList<String>();
	static final String TAB = "\u0000tab";

	public ChatSuggest(GuiTextField field) {
		this.field = field;
	}

	public static boolean on() {
		if (borealis.client.Variant.vanilla()) return false;
		if (!net.minecraft.client.gui.BPOptions.get(net.minecraft.client.gui.BPOptions.COMMAND_SUGGESTIONS).on()) return false; // Chat Settings: Command Suggestions
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		return g == null || g.chatSuggestions.getValBoolean();
	}

	private String beforeCursor() {
		String t = field.getText();
		return t.substring(0, Math.min(t.length(), field.getCursorPosition()));
	}

	private int wordStart() {
		String s = beforeCursor();
		int i = s.lastIndexOf(' ');
		return i + 1;
	}

	private String word() {
		return beforeCursor().substring(wordStart());
	}

	/** GuiChat.updateScreen: ask the server once typing pauses. */
	public void tick() {
		ticks++;
		if (!on()) return;
		String t = beforeCursor();
		if (!t.equals(lastText)) {
			lastText = t;
			changedAt = ticks;
			hidden = false;
			refilter();
		}
		// one request at a time; if the server is slow, ask again after 5 seconds (answers still come back in order)
		if (!t.startsWith("/") || t.equals(asked) || !queue.isEmpty() && ticks - lastAskAt < 100) return;
		while (queue.size() > 8) queue.removeLast(); // keep the oldest: answers pop from the front
		if (ticks - changedAt < 3 || ticks - lastAskAt < 10) return; // pause in typing; at most twice a second
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null) return;
		BlockPos target = mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK ? mc.objectMouseOver.getBlockPos() : null;
		mc.player.connection.sendPacket(new CPacketTabComplete(t, target, false));
		asked = t;
		lastAskAt = ticks;
		queue.add(t);
	}

	private final List<String> all = new ArrayList<String>();

	/** The server's answer. Returns false if it wasn't for us. */
	public boolean receive(String[] list) {
		if (queue.isEmpty()) return false;
		String forText = queue.removeFirst();
		if (TAB.equals(forText)) return false; // vanilla's Tab completion
		if (!forText.equals(asked)) return true; // an old answer: drop it
		all.clear();
		for (String s : list) if (s != null && !s.isEmpty()) all.add(s);
		refilter();
		return true;
	}

	private void refilter() {
		String w = word().toLowerCase();
		String before = beforeCursor();
		shown.clear();
		int ws = wordStart();
		if (asked != null && asked.lastIndexOf(' ') + 1 == ws && before.startsWith(asked.substring(0, ws))) { // same word as the answer was for
			for (String s : all) {
				String c = strip(s, before);
				if (ws > 0 && c.startsWith("/")) continue; // a command name, not an argument
				if (c.toLowerCase().startsWith(w) && !c.equalsIgnoreCase(w)) shown.add(c);
			}
		}
		if (selected >= shown.size()) selected = 0;
		scroll = Math.max(0, Math.min(scroll, shown.size() - 10));
	}

	/** Suggestions for the first word come back as "/name"; keep them matched to what's typed. */
	private String strip(String s, String before) {
		if (wordStart() == 0 && !s.startsWith("/") && before.startsWith("/")) return "/" + s;
		return s;
	}

	/** GuiChat: vanilla Tab completion asked the server too. */
	public void vanillaAsked() {
		if (!queue.isEmpty()) queue.add(TAB);
	}

	public boolean visible() {
		return on() && !hidden && !shown.isEmpty() && field.getText().startsWith("/");
	}

	/** Keys while the list is open. Returns true if used. */
	public boolean key(int keyCode) {
		if (!visible()) return false;
		if (keyCode == 200) { // up
			selected = (selected - 1 + shown.size()) % shown.size();
		} else if (keyCode == 208) { // down
			selected = (selected + 1) % shown.size();
		} else if (keyCode == 15) { // tab
			accept();
		} else if (keyCode == 1) { // esc
			hidden = true;
		} else return false;
		if (selected < scroll) scroll = selected;
		if (selected >= scroll + 10) scroll = selected - 9;
		return true;
	}

	private void accept() {
		String s = shown.get(selected);
		int start = wordStart(), cur = field.getCursorPosition();
		String t = field.getText();
		field.setText(t.substring(0, start) + s + t.substring(cur));
		field.setCursorPosition(start + s.length());
		hidden = true;
		lastText = beforeCursor();
		shown.clear();
	}

	public void draw(FontRenderer fr, int screenHeight, int mouseX, int mouseY) {
		if (!on()) return;
		if (visible()) {
			int x = 4 + fr.getStringWidth(field.getText().substring(0, Math.min(wordStart(), field.getText().length())));
			int n = Math.min(10, shown.size()), w = 0;
			for (int i = 0; i < n; i++) w = Math.max(w, fr.getStringWidth(shown.get(scroll + i)));
			int y = screenHeight - 14 - n * 12;
			Gui.drawRect(x - 1, y - 1, x + w + 2, y + n * 12, 0xD0000000);
			for (int i = 0; i < n; i++) {
				int idx = scroll + i;
				fr.drawStringWithShadow(shown.get(idx), x, y + i * 12 + 2, idx == selected ? 0xFFFF55 : 0xAAAAAA);
			}
			if (scroll > 0) Gui.drawRect(x - 1, y - 2, x + w + 2, y - 1, 0xFFFFFFFF);
			if (scroll + n < shown.size()) Gui.drawRect(x - 1, y + n * 12, x + w + 2, y + n * 12 + 1, 0xFFFFFFFF);
			return;
		}
		// colour code preview
		String t = field.getText();
		if (t.startsWith("/") || !hasCodes(t)) return;
		String p = t.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
		int w = fr.getStringWidth(p);
		int y = screenHeight - 27;
		Gui.drawRect(2, y - 1, 8 + w, y + 10, 0xC0000000);
		fr.drawStringWithShadow(p, 4, y + 1, 0xFFFFFF);
	}

	static boolean hasCodes(String t) {
		for (int i = 0; i + 1 < t.length(); i++)
			if (t.charAt(i) == '&' && "0123456789abcdefklmnorABCDEFKLMNOR".indexOf(t.charAt(i + 1)) >= 0) return true;
		return false;
	}
}
