package borealis.client.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import borealis.client.module.misc.Friends;
import borealis.client.module.misc.Friends.Chat;
import borealis.client.module.misc.Friends.Friend;
import borealis.client.module.misc.Friends.Group;
import borealis.client.module.misc.Friends.Msg;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * The Friends screen, laid out like a chat app: a sidebar with the Friends home,
 * the feed, groups and direct messages (with faces) and your profile card at the
 * bottom; on the right either the Friends home (Online / All / Pending / Add Friend,
 * where you add people by typing their name) or a chat with pictures, emoji,
 * reactions (right-click a message), server invites and a typing indicator.
 */
public class GuiFriends extends GuiScreen {

	private static final float S = 0.8F; // text scale
	private static final float LINE = 8.5F;
	private static final String[] STATUS_PRESETS = { "AFK", "Grinding", "Looking for a team", "PvP", "Building", "Busy" };

	private final GuiScreen parent;
	private final Anim slide = new Anim(0, 0.22F);
	private final TextField addField = new TextField(null, "", false);
	private final TextField msgField = new TextField(null, "", false);
	private final TextField popField = new TextField(null, "", false);
	private final TextField searchField = new TextField(null, "", false);
	/** Friends home tab: 0 Online, 1 All, 2 Pending, 3 Add Friend. */
	private int homeTab;
	private String addResult = "";
	private boolean addOk;
	/** Friend whose Remove was clicked once (click again to remove). */
	private String removeArm;
	private String selected;
	private float listScroll, chatScroll;
	private String status = "";
	private long statusAt;
	private boolean confirmRemove, pickingPicture, showNotes, emojiOpen;
	private int newAtOpen; // how many notifications were new when the list was opened
	private Msg zoom;
	/** Message whose reaction bar is open, and where. */
	private Msg reactFor;
	private float reactX, reactY;
	/** Popup over the chat: "newgroup", "addgroup", "rename" or "status". */
	private String popup;
	private final Set<String> picks = new LinkedHashSet<String>();

	// layout (set each frame)
	private float px, py, pw, ph, lw, cx, cw;

	/** Clickable areas drawn this frame; checked last-drawn first. */
	private static final class Hit {
		final String id;
		final float x, y, w, h;
		final Object data;

		Hit(String id, float x, float y, float w, float h, Object data) {
			this.id = id;
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.data = data;
		}
	}

	private final List<Hit> hits = new ArrayList<Hit>();

	private void hit(String id, float x, float y, float w, float h, Object data) {
		hits.add(new Hit(id, x, y, w, h, data));
	}

	public GuiFriends(GuiScreen parent) {
		this.parent = parent;
		addField.placeholder = "Type their name";
		addField.maxLength = 40;
		searchField.placeholder = "Search";
		searchField.maxLength = 16;
		msgField.placeholder = "Message...";
		msgField.maxLength = Friends.MAX_LEN;
		popField.maxLength = 40;
		Friends f = Friends.INSTANCE;
		if (f != null) { // open the chat with unread messages, or the last one used
			for (Chat c : chats(f)) {
				if (c.unread > 0) {
					selected = c.id;
					break;
				}
			}
			if (selected == null && !f.requests.isEmpty()) homeTab = 2; // otherwise the Friends home
		}
		select(selected);
	}

	private static List<Chat> chats(Friends f) {
		List<Chat> all = new ArrayList<Chat>(f.groups.values());
		all.addAll(f.friends.values());
		return all;
	}

	/** Opens the panel straight on a chat. */
	public GuiFriends open(String chatId) {
		select(chatId);
		return this;
	}

	private static String lastSelected;

	private void openNotes() {
		Friends f = Friends.INSTANCE;
		showNotes = true;
		msgField.focused = false;
		if (f != null) {
			f.viewing = null;
			newAtOpen = f.unreadNotes();
			f.readAllNotes();
		}
	}

	private void select(String id) {
		if (id == null || !id.equals(selected)) msgField.text = ""; // a half-written message stays with its chat only
		showNotes = false;
		selected = id;
		lastSelected = id;
		chatScroll = 0;
		confirmRemove = false;
		reactFor = null;
		emojiOpen = false;
		Friends f = Friends.INSTANCE;
		if (f == null) return;
		f.viewing = id;
		Chat c = f.chat(id);
		if (c != null) f.markRead(c);
		msgField.focused = c != null;
		addField.focused = false;
		searchField.focused = false;
		removeArm = null;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void onGuiClosed() {
		if (Friends.INSTANCE != null) Friends.INSTANCE.viewing = null;
	}

	private void say(String s) {
		status = s == null ? "" : s;
		statusAt = System.currentTimeMillis();
	}

	private Chat current() {
		Friends f = Friends.INSTANCE;
		return f == null ? null : f.chat(selected);
	}

	// ---- drawing ---------------------------------------------------------------------------

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hits.clear();
		Friends f = Friends.INSTANCE;
		float t = Anim.easeOut(slide.update(1));
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, Render2D.alpha(0xFF000000, 0.3F * t));
		pw = Math.min(620, width - 16);
		ph = height - 16;
		float tx = (width - pw) / 2;
		px = tx - (tx + pw + 16) * (1 - t); // slides in from the left
		py = 8;
		lw = Math.min(150, pw * 0.32F);
		cx = px + lw + 16;
		cw = px + pw - 10 - cx;

		Render2D.shadow(px, py, pw, ph, 8, 90);
		Render2D.roundedRect(px, py, pw, ph, 8, Theme.PANEL);
		Render2D.roundedRect(px, py, lw + 8, ph, 8, Theme.SIDEBAR);
		Render2D.rect(px + lw + 4, py, 4, ph, Theme.SIDEBAR);

		if (f == null || !f.isToggled()) {
			Render2D.textScaled("Friends is turned off (Misc > Friends).", px + 10, py + 12, S, Theme.TEXT_DIM);
			return;
		}

		drawSidebar(f, mx, my);
		if (showNotes) drawNotes(f, mx, my);
		else if (current() == null) drawHome(f, mx, my);
		else drawChat(f, mx, my);

		// close button
		boolean hx = in(mx, my, px + pw - 18, py + 5, 13, 13);
		Render2D.roundedRect(px + pw - 18, py + 5, 13, 13, 4, hx ? Theme.CARD_HOVER : 0);
		Render2D.line(px + pw - 14.5F, py + 8.5F, px + pw - 8.5F, py + 14.5F, 1.2F, Theme.TEXT_DIM);
		Render2D.line(px + pw - 8.5F, py + 8.5F, px + pw - 14.5F, py + 14.5F, 1.2F, Theme.TEXT_DIM);
		hit("close", px + pw - 18, py + 5, 13, 13, null);

		if (popup != null) drawPopup(f, mx, my);
		if (!status.isEmpty() && System.currentTimeMillis() - statusAt < 3500) {
			float sw = Render2D.widthF(status) * S + 12;
			Render2D.roundedRect(px + pw / 2 - sw / 2, py + ph - 40, sw, 13, 5, 0xE0202430);
			Render2D.textScaled(status, px + pw / 2 - sw / 2 + 6, py + ph - 36.5F, S, Theme.TEXT);
		}
		if (zoom != null) drawZoom();
	}

	// ---- sidebar ---------------------------------------------------------------------------

	private static final int ON = 0xFF23A55A, AWAY = 0xFFF0B232, OFF = 0xFF80848E, RED = 0xFFED4245, GREEN = 0xFF248046;

	private static int dotOf(Friend fr) {
		if (!fr.isOnline()) return OFF;
		return fr.status.isEmpty() ? ON : AWAY;
	}

	private void drawSidebar(Friends f, int mx, int my) {
		float x = px + 5, w = lw - 2;
		float top = py + 6, bottom = py + ph - 36;
		float y = top - listScroll;
		boolean homeSel = selected == null && !showNotes;
		// Friends home and the feed
		if (y >= top - 1 && y + 17 <= bottom) {
			boolean hov = in(mx, my, x, y, w, 17);
			Render2D.roundedRect(x, y, w, 17, 4, homeSel ? Theme.CARD_ON : hov ? Theme.CARD_HOVER : 0);
			people(x + 9, y + 8.5F, homeSel || hov ? Theme.TEXT : Theme.TEXT_DIM);
			Render2D.textScaled("Friends", x + 19, y + 5.2F, 0.85F, homeSel || hov ? Theme.TEXT : Theme.TEXT_DIM);
			pill(f.requests.size(), x + w - 4, y + 4.5F, RED);
			hit("home", x, y, w, 17, null);
		}
		y += 19;
		if (y >= top - 1 && y + 17 <= bottom) {
			boolean sel = f.feed.id.equals(selected) && !showNotes, hov = in(mx, my, x, y, w, 17);
			Render2D.roundedRect(x, y, w, 17, 4, sel ? Theme.CARD_ON : hov ? Theme.CARD_HOVER : 0);
			feedIcon(x + 9, y + 8.5F, Theme.accent());
			Render2D.textScaled("Feed", x + 19, y + 5.2F, 0.85F, sel || hov ? Theme.TEXT : Theme.TEXT_DIM);
			pill(f.feed.unread, x + w - 4, y + 4.5F, Theme.accent());
			hit("chat", x, y, w, 17, f.feed.id);
		}
		y += 23;
		// groups
		if (y >= top - 1 && y + 10 <= bottom) {
			Render2D.textScaled("GROUPS", x + 3, y + 1.5F, 0.62F, Theme.TEXT_FAINT);
			if (!f.friends.isEmpty()) {
				boolean hn = in(mx, my, x + w - 12, y - 1, 11, 10);
				Render2D.textScaled("+", x + w - 9, y, 0.9F, hn ? Theme.TEXT : Theme.TEXT_DIM);
				hit("newgroup", x + w - 12, y - 1, 11, 10, null);
			}
		}
		y += 11;
		if (f.groups.isEmpty() && y >= top && y + 9 <= bottom) {
			Render2D.textScaled(f.friends.isEmpty() ? "Add friends to make a group" : "Chat with several friends", x + 3, y, 0.6F, Theme.TEXT_FAINT);
			y += 11;
		}
		for (Group g : f.groups.values()) {
			if (y >= top - 1 && y + 20 <= bottom) {
				boolean sel = g.id.equals(selected) && !showNotes, hov = in(mx, my, x, y, w, 20);
				Render2D.roundedRect(x, y, w, 20, 4, sel ? Theme.CARD_ON : hov ? Theme.CARD_HOVER : 0);
				Render2D.roundedRect(x + 3, y + 3.5F, 13, 13, 4, Render2D.lerpColor(Theme.accent(), 0xFF000000, 0.35F));
				Render2D.circle(x + 7.5F, y + 8.5F, 2.1F, 0xFFFFFFFF);
				Render2D.circle(x + 11.5F, y + 11.5F, 2.1F, Render2D.alpha(0xFFFFFFFF, 0.65F));
				Emoji.draw(Render2D.trim(g.name, w - 36, 0.8F), x + 20, y + 3.5F, 0.8F, g.unread > 0 || sel ? Theme.TEXT : Theme.TEXT_DIM);
				String sub = g.typing() ? g.typingName + " is typing..." : g.members.size() + " members";
				Render2D.textScaled(Render2D.trim(sub, w - 26, 0.6F), x + 20, y + 12, 0.6F, g.typing() ? Theme.accent() : Theme.TEXT_FAINT);
				pill(g.unread, x + w - 4, y + 5.5F, RED);
				hit("chat", x, y, w, 20, g.id);
			}
			y += 21;
		}
		y += 5;
		// direct messages: friends (online first), then chats with people who aren't friends
		if (y >= top - 1 && y + 10 <= bottom) Render2D.textScaled("DIRECT MESSAGES", x + 3, y + 1.5F, 0.62F, Theme.TEXT_FAINT);
		y += 11;
		List<Friend> dms = sortedFriends(f);
		dms.addAll(f.people.values());
		if (dms.isEmpty() && y >= top && y + 9 <= bottom) {
			Render2D.textScaled("No friends yet", x + 3, y, 0.6F, Theme.TEXT_FAINT);
			y += 11;
		}
		for (Friend fr : dms) {
			if (y >= top - 1 && y + 20 <= bottom) {
				boolean friend = f.friends.containsKey(fr.id);
				boolean on = friend ? fr.isOnline() : f.isOnlineNow(fr.id);
				boolean sel = fr.id.equals(selected) && !showNotes, hov = in(mx, my, x, y, w, 20);
				int bg = sel ? Theme.CARD_ON : hov ? Theme.CARD_HOVER : 0;
				Render2D.roundedRect(x, y, w, 20, 4, bg);
				Avatar.draw(fr.name, fr.skin, x + 3, y + 3.5F, 13, friend ? dotOf(fr) : on ? ON : OFF, bg == 0 ? Theme.SIDEBAR : bg);
				Render2D.textScaled(Render2D.trim(fr.name, w - 36, 0.8F), x + 20, y + 3.5F, 0.8F,
						fr.unread > 0 || sel ? Theme.TEXT : on ? Theme.TEXT_DIM : Theme.TEXT_FAINT);
				String sub = fr.typing() ? "typing..." : friend ? shortStatus(fr) : on ? "Online - not a friend" : "Not a friend";
				Emoji.draw(Render2D.trim(sub, w - 26, 0.6F), x + 20, y + 12, 0.6F, fr.typing() ? Theme.accent() : Theme.TEXT_FAINT);
				pill(fr.unread, x + w - 4, y + 5.5F, RED);
				hit("chat", x, y, w, 20, fr.id);
			}
			y += 21;
		}
		listHeight = y + listScroll - top;

		// your profile card
		float cy = py + ph - 32, cwid = lw;
		Render2D.rect(px + 2, cy - 4, lw + 4, 1, Theme.BORDER);
		String me = f.myName();
		Avatar.draw(me, Friends.mySkin(), px + 8, cy + 4, 18, f.myStatus.isEmpty() ? ON : AWAY, Theme.SIDEBAR);
		float bellX = px + 4 + cwid - 15, outX = bellX - 15;
		Render2D.textScaled(Render2D.trim(me, outX - px - 32, 0.8F), px + 31, cy + 5, 0.8F, Theme.TEXT);
		boolean hs = in(mx, my, px + 29, cy + 2, outX - px - 31, 22);
		String st = hs ? "Set a status" : f.myStatus.isEmpty() ? "Online" : f.myStatus;
		Emoji.draw(Render2D.trim(st, outX - px - 33, 0.62F), px + 31, cy + 14.5F, 0.62F, hs ? Theme.TEXT : Theme.TEXT_FAINT);
		hit("status", px + 29, cy + 2, outX - px - 31, 22, null);
		boolean ho = in(mx, my, outX, cy + 6, 14, 14);
		Render2D.roundedRect(outX, cy + 6, 14, 14, 4, ho ? Theme.CARD_HOVER : 0);
		exitIcon(outX + 7, cy + 13, ho ? RED : Theme.TEXT_DIM);
		hit("signout", outX, cy + 6, 14, 14, null);
		boolean hb = in(mx, my, bellX, cy + 6, 14, 14);
		Render2D.roundedRect(bellX, cy + 6, 14, 14, 4, showNotes ? Theme.CARD_ON : hb ? Theme.CARD_HOVER : 0);
		bell(bellX + 7, cy + 12.4F, showNotes || hb ? Theme.TEXT : Theme.TEXT_DIM);
		hit("bell", bellX, cy + 6, 14, 14, null);
		int unread = f.unreadNotes();
		if (unread > 0) pill(unread, bellX + 17, cy + 3, RED);
		if (ho) tip("Sign out", outX + 7, cy - 2);
		else if (hb) tip("Notifications", bellX + 7, cy - 2);
	}

	private static List<Friend> sortedFriends(Friends f) {
		List<Friend> sorted = new ArrayList<Friend>(f.friends.values());
		java.util.Collections.sort(sorted, new java.util.Comparator<Friend>() {
			public int compare(Friend a, Friend b) {
				if (a.isOnline() != b.isOnline()) return a.isOnline() ? -1 : 1;
				return a.name.compareToIgnoreCase(b.name);
			}
		});
		return sorted;
	}

	/** A small count bubble whose right edge is at x. */
	private static void pill(int n, float right, float y, int color) {
		if (n <= 0) return;
		String s = n > 99 ? "99+" : Integer.toString(n);
		float w = Math.max(10, Render2D.widthF(s) * 0.62F + 6);
		Render2D.roundedRect(right - w, y, w, 9, 4.5F, color);
		Render2D.textScaled(s, right - w / 2 - Render2D.widthF(s) * 0.31F, y + 1.7F, 0.62F, 0xFFFFFFFF);
	}

	private static void tip(String s, float cx, float bottom) {
		float w = Render2D.widthF(s) * 0.65F + 8;
		Render2D.roundedRect(cx - w / 2, bottom - 11, w, 11, 3, 0xF0050608);
		Render2D.textScaled(s, cx - w / 2 + 4, bottom - 8.6F, 0.65F, Theme.TEXT);
	}

	private static void people(float cx, float cy, int c) {
		Render2D.circle(cx - 1.4F, cy - 2.3F, 2.3F, c);
		Render2D.roundedRect(cx - 5, cy + 0.8F, 7.2F, 3.8F, 1.7F, c);
		int c2 = Render2D.alpha(c, 0.65F);
		Render2D.circle(cx + 3.3F, cy - 1.7F, 1.8F, c2);
		Render2D.roundedRect(cx + 2.6F, cy + 1.2F, 3.4F, 3.4F, 1.4F, c2);
	}

	private static void exitIcon(float cx, float cy, int c) {
		Render2D.line(cx - 4, cy - 4, cx + 0.5F, cy - 4, 1.1F, c);
		Render2D.line(cx - 4, cy - 4, cx - 4, cy + 4, 1.1F, c);
		Render2D.line(cx - 4, cy + 4, cx + 0.5F, cy + 4, 1.1F, c);
		Render2D.line(cx - 1.5F, cy, cx + 3, cy, 1.1F, c);
		Render2D.triangle(cx + 5, cy, cx + 2.6F, cy - 2.4F, cx + 2.6F, cy + 2.4F, c);
	}

	/** "In the menus", "Playing on x", "Last seen 2h ago"... */
	private static String statusLine(Friend fr) {
		if (!fr.isOnline()) return fr.seen <= 0 ? "Offline" : "Offline - last seen " + agoLong(fr.seen);
		String where = fr.srv.isEmpty() ? "In the menus" : "Playing on " + fr.srv;
		return fr.status.isEmpty() ? where : fr.status + " - " + where;
	}

	private static String shortStatus(Friend fr) {
		if (!fr.isOnline()) return "Offline";
		if (!fr.status.isEmpty()) return fr.status;
		return fr.srv.isEmpty() ? "Online" : "On " + fr.srv;
	}

	private static String agoLong(long t) {
		String a = ago(t);
		return a.equals("now") ? "just now" : a + " ago";
	}

	private static int skinOf(Friends f, String id) {
		Friend fr = f.friends.get(id);
		if (fr == null) fr = f.people.get(id);
		if (fr != null && fr.skin != -2) return fr.skin;
		Friends.Presence pr = f.online.get(id);
		return pr != null ? pr.skin : -2;
	}

	// ---- friends home: Online / All / Pending / Add Friend --------------------------------

	private static final String[] TABS = { "Online", "All", "Pending", "Add Friend" };

	private void drawHome(Friends f, int mx, int my) {
		f.viewing = null;
		float top = py + 30, bottom = py + ph - 6;
		people(cx + 5, py + 15, Theme.TEXT_DIM);
		Render2D.textBig("Friends", cx + 13, py + 10, 0.95F, Theme.TEXT);
		float tx = cx + 13 + Render2D.widthF("Friends") * 0.95F + 8;
		Render2D.rect(tx, py + 9, 1, 12, Theme.BORDER);
		tx += 7;
		for (int i = 0; i < TABS.length; i++) {
			String label = TABS[i];
			int count = i == 2 ? f.requests.size() : 0;
			float w = Render2D.widthF(label) * 0.78F + 10 + (count > 0 ? 12 : 0);
			if (tx + w > cx + cw - 20) break;
			boolean sel = homeTab == i, hov = in(mx, my, tx, py + 8, w, 14);
			if (i == 3) {
				Render2D.roundedRect(tx, py + 8, w, 14, 4, sel ? 0 : hov ? Render2D.lerpColor(GREEN, 0xFFFFFFFF, 0.12F) : GREEN);
				Render2D.textScaled(label, tx + 5, py + 11.3F, 0.78F, sel ? 0xFF3BD16F : 0xFFFFFFFF);
			} else {
				Render2D.roundedRect(tx, py + 8, w, 14, 4, sel ? Theme.CARD_ON : hov ? Theme.CARD_HOVER : 0);
				Render2D.textScaled(label, tx + 5, py + 11.3F, 0.78F, sel || hov ? Theme.TEXT : Theme.TEXT_DIM);
				pill(count, tx + w - 3, py + 10.5F, RED);
			}
			hit("tab", tx, py + 8, w, 14, Integer.valueOf(i));
			tx += w + 4;
		}
		Render2D.rect(cx - 4, top - 1, cw + 6, 1, Theme.BORDER);

		float y;
		if (homeTab == 0 || homeTab == 1) {
			searchField.setBounds(cx, top + 6, cw);
			searchField.h = 15;
			searchField.draw(mx, my);
			String q = searchField.text.trim().toLowerCase();
			List<Friend> list = new ArrayList<Friend>();
			for (Friend fr : sortedFriends(f)) {
				if (homeTab == 0 && !fr.isOnline()) continue;
				if (!q.isEmpty() && fr.name.toLowerCase().indexOf(q) < 0) continue;
				list.add(fr);
			}
			float lt = top + 26;
			Render2D.textScaled((homeTab == 0 ? "ONLINE - " : "ALL FRIENDS - ") + list.size(), cx + 2, lt, 0.62F, Theme.TEXT_FAINT);
			lt += 11;
			y = lt - chatScroll;
			for (Friend fr : list) {
				if (y >= lt - 1 && y + 26 <= bottom) friendRow(f, fr, y, mx, my);
				y += 27;
			}
			chatHeight = y + chatScroll - lt + 10;
			if (list.isEmpty()) {
				float ey = lt + 30;
				if (!q.isEmpty()) centered("Nobody called \"" + searchField.text.trim() + "\" in your friends", ey, Theme.TEXT_DIM, 0.8F);
				else if (homeTab == 0 && !f.friends.isEmpty()) centered("None of your friends are online right now", ey, Theme.TEXT_DIM, 0.8F);
				else emptyAdd(ey, mx, my);
			}
		} else if (homeTab == 2) {
			float lt = top + 6;
			y = lt - chatScroll;
			int total = f.requests.size() + f.outgoing.size() + f.outgoingNames.size();
			if (total == 0) {
				centered("No pending friend requests", lt + 34, Theme.TEXT_DIM, 0.85F);
				centered("Requests you send and get show up here.", lt + 47, Theme.TEXT_FAINT, 0.7F);
			}
			if (!f.requests.isEmpty()) {
				if (y >= lt - 1 && y + 10 <= bottom) Render2D.textScaled("INCOMING - " + f.requests.size(), cx + 2, y, 0.62F, Theme.TEXT_FAINT);
				y += 12;
				for (Map.Entry<String, String> e : f.requests.entrySet()) {
					if (y >= lt - 1 && y + 26 <= bottom) {
						personRow(e.getValue(), skinOf(f, e.getKey()), "Incoming friend request", y, mx, my);
						float bx = cx + cw - 4;
						bx = rowButton("declr", "Ignore", bx, y, mx, my, 0, e.getKey());
						rowButton("acceptr", "Accept", bx, y, mx, my, GREEN, e.getKey());
					}
					y += 27;
				}
				y += 6;
			}
			if (!f.outgoing.isEmpty() || !f.outgoingNames.isEmpty()) {
				if (y >= lt - 1 && y + 10 <= bottom)
					Render2D.textScaled("SENT - " + (f.outgoing.size() + f.outgoingNames.size()), cx + 2, y, 0.62F, Theme.TEXT_FAINT);
				y += 12;
				for (String id : f.outgoing) {
					if (y >= lt - 1 && y + 26 <= bottom) {
						String n = f.sentNames.get(id);
						Friends.Presence pr = f.online.get(id);
						if (n == null && pr != null) n = pr.name;
						personRow(n == null ? "Friend request" : n, skinOf(f, id), "Outgoing friend request", y, mx, my);
						rowButton("cancel", "Cancel", cx + cw - 4, y, mx, my, 0, id);
					}
					y += 27;
				}
				for (Map.Entry<String, Long> e : f.outgoingNames.entrySet()) {
					if (y >= lt - 1 && y + 26 <= bottom) {
						personRow(e.getKey(), -2, "Waiting for " + e.getKey() + " to come on Borealis - sent " + agoLong(e.getValue()), y, mx, my);
						rowButton("cancelname", "Cancel", cx + cw - 4, y, mx, my, 0, e.getKey());
					}
					y += 27;
				}
			}
			chatHeight = y + chatScroll - lt + 10;
		} else {
			float ay = top + 8;
			Render2D.textBig("ADD FRIEND", cx, ay, 0.85F, Theme.TEXT);
			Render2D.textScaled("Type their Borealis name and send a request. No code needed.", cx, ay + 12, 0.7F, Theme.TEXT_DIM);
			float fy = ay + 25;
			String bl = "Send Friend Request";
			float bw = Render2D.widthF(bl) * 0.75F + 14;
			Render2D.roundedRect(cx - 1, fy - 1, cw + 2, 21, 6, addField.focused ? Theme.accent() : Theme.BORDER);
			Render2D.roundedRect(cx, fy, cw, 19, 5.5F, Theme.FIELD);
			addField.setBounds(cx + 3, fy + 2, cw - bw - 10);
			addField.h = 15;
			addField.draw(mx, my);
			boolean can = !addField.text.trim().isEmpty(), hb = can && in(mx, my, cx + cw - bw - 3, fy + 2.5F, bw, 14);
			Render2D.roundedRect(cx + cw - bw - 3, fy + 2.5F, bw, 14, 4,
					can ? hb ? Render2D.lerpColor(Theme.accent(), 0xFFFFFFFF, 0.15F) : Theme.accent() : Render2D.alpha(Theme.accent(), 0.4F));
			Render2D.textScaled(bl, cx + cw - bw - 3 + 7, fy + 6, 0.75F, can ? 0xFFFFFFFF : Render2D.alpha(0xFFFFFFFF, 0.55F));
			hit("add", cx + cw - bw - 3, fy + 2.5F, bw, 14, null);
			float ry = fy + 24;
			if (!addResult.isEmpty()) {
				Emoji.draw(Render2D.trim(addResult, cw, 0.72F), cx + 1, ry, 0.72F, addOk ? 0xFF3BD16F : RED);
				ry += 10;
			}
			Render2D.textScaled("Names aren't unique: everyone with that name gets the request, and the first to accept is added.", cx + 1, ry,
					0.6F, Theme.TEXT_FAINT);
			ry += 16;
			Render2D.rect(cx - 4, ry - 5, cw + 6, 1, Theme.BORDER);
			List<Friends.Presence> others = f.onlineOthers();
			Render2D.textScaled("ONLINE NOW ON BOREALIS - " + others.size(), cx + 2, ry, 0.62F, Theme.TEXT_FAINT);
			float lt = ry + 11;
			y = lt - chatScroll;
			if (others.isEmpty()) centered("Nobody else is signed in right now", lt + 20, Theme.TEXT_FAINT, 0.75F);
			for (int i = 0; i < Math.min(60, others.size()); i++) {
				Friends.Presence pr = others.get(i);
				if (y >= lt - 1 && y + 26 <= bottom) {
					boolean friend = f.friends.containsKey(pr.id), sent = f.outgoing.contains(pr.id), asked = f.requests.containsKey(pr.id);
					personRow(pr.name, pr.skin, friend ? "Your friend" : sent ? "Request sent" : asked ? "Wants to be your friend" : "Online", y, mx, my);
					float bx = cx + cw - 4;
					bx = rowButton(friend ? "msgf" : "person", "Message", bx, y, mx, my, 0, friend ? (Object) pr.id : new String[] { pr.id, pr.name });
					if (asked) rowButton("acceptr", "Accept", bx, y, mx, my, GREEN, pr.id);
					else if (!friend && !sent) rowButton("addp", "+ Add", bx, y, mx, my, GREEN, new String[] { pr.id, pr.name });
				}
				y += 27;
			}
			chatHeight = y + chatScroll - lt + 10;
		}
	}

	/** "No friends yet" with a button to the Add Friend tab. */
	private void emptyAdd(float y, int mx, int my) {
		centered("No friends yet", y, Theme.TEXT_DIM, 0.9F);
		centered("Add someone by typing their name. No code needed.", y + 13, Theme.TEXT_FAINT, 0.72F);
		String l = "Add Friend";
		float w = Render2D.widthF(l) * 0.8F + 16;
		float bx = cx + cw / 2 - w / 2;
		boolean h = in(mx, my, bx, y + 26, w, 15);
		Render2D.roundedRect(bx, y + 26, w, 15, 4, h ? Render2D.lerpColor(GREEN, 0xFFFFFFFF, 0.12F) : GREEN);
		Render2D.textScaled(l, bx + 8, y + 29.8F, 0.8F, 0xFFFFFFFF);
		hit("gotoadd", bx, y + 26, w, 15, null);
	}

	private void friendRow(Friends f, Friend fr, float y, int mx, int my) {
		boolean hov = in(mx, my, cx - 2, y, cw + 4, 26);
		int bg = hov ? Theme.CARD_HOVER : 0;
		if (hov) Render2D.roundedRect(cx - 2, y, cw + 4, 26, 5, bg);
		else Render2D.rect(cx + 2, y - 0.5F, cw - 4, 0.5F, Theme.BORDER);
		hit("chat", cx - 2, y, cw + 4, 26, fr.id);
		Avatar.draw(fr.name, fr.skin, cx + 3, y + 4.5F, 17, dotOf(fr), hov ? bg : Theme.PANEL);
		float bx = cx + cw - 4;
		bx = rowButton("rmf", fr.id.equals(removeArm) ? "Sure? Remove" : "Remove", bx, y, mx, my, fr.id.equals(removeArm) ? RED : 0, fr.id);
		if (fr.isOnline() && !fr.srv.isEmpty() && !fr.srv.equals(f.mySrv())) bx = rowButton("joinf", "Join", bx, y, mx, my, GREEN, fr);
		bx = rowButton("msgf", "Message", bx, y, mx, my, 0, fr.id);
		Render2D.textScaled(Render2D.trim(fr.name, bx - cx - 32, 0.85F), cx + 26, y + 5, 0.85F, Theme.TEXT);
		Emoji.draw(Render2D.trim(fr.typing() ? "typing..." : statusLine(fr), bx - cx - 32, 0.65F), cx + 26, y + 15, 0.65F,
				fr.typing() ? Theme.accent() : Theme.TEXT_FAINT);
	}

	private void personRow(String name, int skin, String sub, float y, int mx, int my) {
		boolean hov = in(mx, my, cx - 2, y, cw + 4, 26);
		if (hov) Render2D.roundedRect(cx - 2, y, cw + 4, 26, 5, Theme.CARD_HOVER);
		else Render2D.rect(cx + 2, y - 0.5F, cw - 4, 0.5F, Theme.BORDER);
		Avatar.draw(name, skin, cx + 3, y + 4.5F, 17);
		Render2D.textScaled(Render2D.trim(name, cw * 0.5F, 0.85F), cx + 26, y + 5, 0.85F, Theme.TEXT);
		Render2D.textScaled(Render2D.trim(sub, cw - 150, 0.65F), cx + 26, y + 15, 0.65F, Theme.TEXT_FAINT);
	}

	/** A button at the right of a row; its right edge is at right. Returns where the next one ends. */
	private float rowButton(String id, String label, float right, float y, int mx, int my, int color, Object data) {
		float w = Render2D.widthF(label) * 0.72F + 12, x = right - w;
		boolean h = in(mx, my, x, y + 6, w, 14);
		int bg = color == 0 ? (h ? 0xFF2E3240 : 0xFF23262F) : h ? Render2D.lerpColor(color, 0xFFFFFFFF, 0.15F) : color;
		Render2D.roundedRect(x, y + 6, w, 14, 7, bg);
		Render2D.textScaled(label, x + 6, y + 9.6F, 0.72F, color == 0 ? (h ? Theme.TEXT : Theme.TEXT_DIM) : 0xFFFFFFFF);
		hit(id, x, y + 6, w, 14, data);
		return x - 4;
	}

	private float listHeight;


	private static void badge(int n, float x, float y) {
		if (n <= 0) return;
		String s = n > 9 ? "9+" : Integer.toString(n);
		Render2D.roundedRect(x, y, 12, 10, 5, Theme.accent());
		Render2D.textScaled(s, x + 6 - Render2D.widthF(s) * 0.35F, y + 2, 0.7F, 0xFFFFFFFF);
	}

	private float header(String s, float x, float y, float top, float bottom) {
		if (y > top - 2 && y < bottom) Render2D.textScaled(s, x + 2, y + 2, 0.65F, Theme.TEXT_FAINT);
		return y + 12;
	}


	private void button(float x, float y, float w, float h, String label, int mx, int my, int color) {
		boolean hov = in(mx, my, x, y, w, h);
		Render2D.roundedRect(x, y, w, h, 4, hov ? Render2D.lerpColor(color, 0xFFFFFFFF, 0.18F) : color);
		Render2D.textScaled(label, x + w / 2 - Render2D.widthF(label) * S / 2, y + h / 2 - 3.3F, S, 0xFFFFFFFF);
	}

	/** Small pill button with 0.7 text; also registers the click area. */
	private void smallButton(String id, float x, float y, float w, float h, String label, int mx, int my, boolean danger) {
		boolean hov = in(mx, my, x, y, w, h);
		Render2D.roundedRect(x, y, w, h, 3.5F, danger ? 0xFF8A2C2C : hov ? Theme.accent() : Theme.CARD);
		Render2D.textScaled(label, x + w / 2 - Render2D.widthF(label) * 0.35F, y + h / 2 - 3.1F, 0.7F, Theme.TEXT);
		hit(id, x, y, w, h, null);
	}

	private static float pillW(String label) {
		return Render2D.widthF(label) * 0.7F + 8;
	}

	private static void bell(float cx, float cy, int c) {
		Render2D.circle(cx, cy - 0.8F, 3.1F, c);
		Render2D.rect(cx - 3.1F, cy - 0.8F, 6.2F, 3.2F, c);
		Render2D.roundedRect(cx - 4.6F, cy + 2.2F, 9.2F, 1.4F, 0.7F, c);
		Render2D.circle(cx, cy + 4.6F, 1.1F, c);
		Render2D.rect(cx - 0.5F, cy - 4.9F, 1, 1.2F, c);
	}

	private static int noteColor(String type) {
		if (type.equals("msg")) return Theme.accent();
		if (type.equals("post")) return 0xFF8B6CF0;
		if (type.equals("like")) return 0xFFE5484D;
		if (type.equals("req") || type.equals("acc") || type.equals("group")) return 0xFFF5B942;
		if (type.equals("join") || type.equals("here")) return 0xFF3BD16F;
		if (type.equals("on")) return 0xFF2FB8A0;
		return 0xFF5A5E6E;
	}

	private static String ago(long t) {
		long s = (System.currentTimeMillis() - t) / 1000;
		if (s < 60) return "now";
		if (s < 3600) return (s / 60) + "m";
		if (s < 86400) return (s / 3600) + "h";
		return (s / 86400) + "d";
	}

	private String desktopLabel() {
		String st = Friends.desktopState();
		if (st.equals("granted")) return "Desktop alerts: on";
		if (st.equals("default")) return "Turn on desktop alerts";
		if (st.equals("denied")) return "Desktop alerts blocked";
		return "No desktop alerts here";
	}

	private void drawNotes(Friends f, int mx, int my) {
		float top = py + 30;
		Render2D.textBig("Notifications", cx, py + 9, 0.95F, Theme.TEXT);
		String dl = desktopLabel();
		float dw = Render2D.widthF(dl) * 0.65F + 8;
		boolean hd = in(mx, my, cx, py + 19, dw, 9);
		Render2D.roundedRect(cx, py + 19, dw, 9, 3, hd ? Theme.CARD_HOVER : Theme.CARD);
		Render2D.textScaled(dl, cx + 4, py + 21, 0.65F, Friends.desktopState().equals("granted") ? 0xFF3BD16F : Theme.TEXT_DIM);
		hit("desktop", cx, py + 19, dw, 9, null);
		if (!f.notes.isEmpty()) smallButton("clearnotes", cx + cw - 46, py + 8, 28, 11, "Clear", mx, my, false);
		Render2D.rect(cx - 4, top - 1, cw + 6, 1, Theme.BORDER);
		if (f.notes.isEmpty()) {
			centered("Nothing yet", py + ph / 2 - 10, Theme.TEXT_DIM, 0.9F);
			centered("Messages, friend requests and friends joining", py + ph / 2 + 4, Theme.TEXT_FAINT, 0.7F);
			centered("your server will show up here.", py + ph / 2 + 12, Theme.TEXT_FAINT, 0.7F);
			return;
		}
		float y = top + 4 - chatScroll, bottom = py + ph - 6;
		float total = 0;
		for (int i = f.notes.size() - 1, k = 0; i >= 0; i--, k++) {
			Friends.Note n = f.notes.get(i);
			if (y >= top - 1 && y + 19 < bottom) {
				boolean fresh = k < newAtOpen;
				boolean req = n.type.equals("req") && n.friend != null && f.requests.containsKey(n.friend);
				boolean link = req || n.friend != null && f.chat(n.friend) != null;
				boolean hov = in(mx, my, cx, y, cw, 19) && link;
				Render2D.roundedRect(cx, y, cw, 19, 5, hov ? Theme.CARD_HOVER : fresh ? Theme.CARD_ON : Theme.CARD);
				Render2D.circle(cx + 7, y + 9.5F, 2.6F, noteColor(n.type));
				Emoji.draw(Render2D.trim(n.text, cw - 34, 0.72F), cx + 14, y + 6.5F, 0.72F, fresh ? Theme.TEXT : Theme.TEXT_DIM);
				String a = ago(n.time);
				Render2D.textScaled(a, cx + cw - 5 - Render2D.widthF(a) * 0.62F, y + 7, 0.62F, Theme.TEXT_FAINT);
				if (req) hit("gopending", cx, y, cw, 19, null);
				else if (link) hit("chat", cx, y, cw, 19, n.friend);
			}
			y += 21;
			total += 21;
		}
		chatHeight = total + 40;
	}

	private void drawChat(Friends f, int mx, int my) {
		Chat c = current();
		if (c == null) {
			drawHome(f, mx, my);
			return;
		}
		if (c == f.feed) {
			drawFeed(f, c, mx, my);
			return;
		}
		f.viewing = c.id;
		f.markRead(c);
		float top = py + 30, bottom = py + ph - 26;
		float maxW = cw * 0.74F;
		float y = bottom - 4 + chatScroll - (c.typing() ? 9 : 0);
		float total = 0;
		for (int i = c.msgs.size() - 1; i >= 0; i--) {
			Msg m = c.msgs.get(i);
			float used = drawMessage(f, c, i, m, y, top, bottom, maxW, mx, my);
			y -= used + 3;
			total += used + 3;
		}
		chatHeight = total + (c.typing() ? 9 : 0);
		if (c.msgs.isEmpty()) centered(c.isGroup() ? "Say hi to the group!" : "Say hi to " + c.name + "!", py + ph / 2, Theme.TEXT_FAINT, S);

		// header on top of anything scrolled under it
		Render2D.rect(cx - 4, py + 2, cw + 6, top - py - 2, Theme.PANEL);
		float bx = cx + cw - 18; // buttons, right to left
		if (c.isGroup()) {
			Group g = (Group) c;
			bx = headerButton("leave", confirmRemove ? "Click again to leave" : "Leave", bx, mx, my, confirmRemove);
			if (!confirmRemove) {
				bx = headerButton("rename", "Rename", bx, mx, my, false);
				bx = headerButton("addmember", "Add", bx, mx, my, false);
				bx = headerButton("invite", "Invite", bx, mx, my, false);
				bx = configButton(bx, mx, my);
			}
			Render2D.circle(cx + 3, py + 13, 2.2F, Theme.accent());
			Render2D.circle(cx + 6, py + 16, 2.2F, Render2D.lerpColor(Theme.accent(), 0xFFFFFFFF, 0.4F));
			Emoji.draw(Render2D.trim(g.name, bx - cx - 14, 0.95F), cx + 12, py + 9, 0.95F, Theme.TEXT);
			StringBuilder names = new StringBuilder();
			for (String n : g.members.values()) names.append(names.length() > 0 ? ", " : "").append(n);
			Render2D.textScaled(Render2D.trim(names.toString(), cw - 14, 0.62F), cx + 12, py + 20, 0.62F, Theme.TEXT_FAINT);
		} else if (f.people.containsKey(c.id)) {
			Friend fr = (Friend) c;
			bx = headerButton("closeperson", "Close", bx, mx, my, false);
			bx = headerButton("befriend", f.outgoing.contains(fr.id) ? "Request sent" : "Add friend", bx, mx, my, false);
			bx = configButton(bx, mx, my);
			boolean on = f.isOnlineNow(fr.id);
			Avatar.draw(fr.name, fr.skin, cx, py + 7, 17, on ? ON : OFF, Theme.PANEL);
			Render2D.textBig(Render2D.trim(fr.name, bx - cx - 26, 0.95F), cx + 22, py + 8, 0.95F, Theme.TEXT);
			Render2D.textScaled((on ? "Online" : "Offline") + " - not your friend yet", cx + 22, py + 19, 0.62F, Theme.TEXT_FAINT);
		} else {
			Friend fr = (Friend) c;
			bx = headerButton("remove", confirmRemove ? "Click again to remove" : "Remove", bx, mx, my, confirmRemove);
			if (!confirmRemove) {
				bx = headerButton("invite", "Invite", bx, mx, my, false);
				bx = configButton(bx, mx, my);
				if (fr.isOnline() && !fr.srv.isEmpty() && !fr.srv.equals(f.mySrv())) bx = headerButton("joinfriend", "Join", bx, mx, my, false);
			}
			Avatar.draw(fr.name, fr.skin, cx, py + 7, 17, dotOf(fr), Theme.PANEL);
			Render2D.textBig(Render2D.trim(fr.name, bx - cx - 26, 0.95F), cx + 22, py + 8, 0.95F, Theme.TEXT);
			Emoji.draw(Render2D.trim(statusLine(fr), cw - 26, 0.62F), cx + 22, py + 19, 0.62F, Theme.TEXT_FAINT);
		}
		Render2D.rect(cx - 4, top - 1, cw + 6, 1, Theme.BORDER);

		// input row
		Render2D.rect(cx - 4, bottom, cw + 6, py + ph - bottom - 2, Theme.PANEL);
		if (c.typing()) {
			String who = c.isGroup() ? c.typingName + " is typing" : c.name + " is typing";
			int dots = (int) (System.currentTimeMillis() / 400 % 4);
			Render2D.textScaled(who + "....".substring(0, dots), cx + 2, bottom - 9, 0.62F, Theme.TEXT_DIM);
		}
		msgField.placeholder = "Message...";
		drawInput(mx, my, bottom, "Send");

		if (emojiOpen) drawEmojiPicker(mx, my, bottom);
		if (cfgPicker) drawConfigPicker(mx, my);
		if (clipPicker) drawClipPicker(mx, my, bottom);
		if (reactFor != null) drawReactionBar(mx, my);
	}

	/** The message box and its buttons: emoji, Pic, Clip and Send / Post. */
	private void drawInput(int mx, int my, float bottom, String sendLabel) {
		msgField.setBounds(cx, bottom + 5, cw - 98);
		msgField.h = 15;
		msgField.draw(mx, my);
		boolean he = in(mx, my, cx + cw - 95, bottom + 5, 16, 15);
		Render2D.roundedRect(cx + cw - 95, bottom + 5, 16, 15, 4, emojiOpen ? Theme.CARD_ON : he ? Theme.CARD_HOVER : Theme.CARD);
		Emoji.icon(2, cx + cw - 92, bottom + 7.5F, 10);
		hit("emoji", cx + cw - 95, bottom + 5, 16, 15, null);
		button(cx + cw - 77, bottom + 5, 20, 15, "Pic", mx, my, Theme.CARD);
		hit("pic", cx + cw - 77, bottom + 5, 20, 15, null);
		button(cx + cw - 55, bottom + 5, 27, 15, "Clip", mx, my, clipPicker ? Theme.CARD_ON : Theme.CARD);
		hit("clippick", cx + cw - 55, bottom + 5, 27, 15, null);
		button(cx + cw - 26, bottom + 5, 26, 15, sendLabel, mx, my, Theme.accent());
		hit("send", cx + cw - 26, bottom + 5, 26, 15, null);
	}

	// ---- feed -----------------------------------------------------------------------------------

	private byte[] pendingPic; // picture to post
	private double[] pendingClip; // clip to post: id, length, size
	private Msg confirmPost; // own post clicked Delete once
	private boolean clipPicker;
	private List<double[]> clipList; // your clips: id, length, size (null while loading)
	private int clipVer = -1;

	private void loadClipList() {
		String json = PlatformRuntime.bcClipList();
		if (json == null) return; // still loading
		clipVer = PlatformRuntime.bcClipVersion();
		List<double[]> out = new ArrayList<double[]>();
		org.json.JSONArray a = new org.json.JSONArray(json);
		for (int i = 0; i < a.length(); i++) {
			org.json.JSONObject o = a.getJSONObject(i);
			out.add(new double[] { o.getDouble("id"), o.optDouble("dur", 0), o.optDouble("size", 0) });
		}
		clipList = out;
	}

	private void playClip(Msg m, String title) {
		if (m.vid != null) PlatformRuntime.bcVideoPlay(m.vid, title, 0);
		else if (m.clipId != 0) PlatformRuntime.bcVideoPlay("", title, m.clipId); // still uploading: play our copy
	}

	/** Play button and length over a clip's picture. */
	static void playBadge(float x, float y, float w, float h, double dur, boolean hov) {
		float r = Math.min(10, Math.min(w, h) / 4);
		float cxx = x + w / 2, cyy = y + h / 2;
		Render2D.circle(cxx, cyy, r, hov ? 0xE0000000 : 0xA0000000);
		Render2D.triangle(cxx - r * 0.35F, cyy - r * 0.5F, cxx - r * 0.35F, cyy + r * 0.5F, cxx + r * 0.55F, cyy, 0xFFFFFFFF);
		if (dur > 0) {
			String t = borealis.client.module.misc.Clips.time(dur);
			float tw = Render2D.widthF(t) * 0.6F + 6;
			Render2D.roundedRect(x + w - tw - 3, y + h - 11, tw, 9, 3, 0xB0000000);
			Render2D.textScaled(t, x + w - tw, y + h - 9.4F, 0.6F, 0xFFFFFFFF);
		}
	}

	/** A little "posts" icon: a card with lines. */
	private static void feedIcon(float cx, float cy, int c) {
		Render2D.roundedRect(cx - 4.5F, cy - 4.5F, 9, 9, 2, c);
		Render2D.rect(cx - 2.5F, cy - 2.4F, 5, 1.1F, 0xFFFFFFFF);
		Render2D.rect(cx - 2.5F, cy - 0.4F, 5, 1.1F, 0xCCFFFFFF);
		Render2D.rect(cx - 2.5F, cy + 1.6F, 3.2F, 1.1F, 0xCCFFFFFF);
	}

	private void drawFeed(Friends f, Chat feed, int mx, int my) {
		f.viewing = feed.id;
		f.markRead(feed);
		boolean attached = pendingPic != null || pendingClip != null;
		float top = py + 30, bottom = py + ph - 26;
		float listBottom = bottom - (attached ? 15 : 0);
		float y = top + 5 - chatScroll, total = 0;
		for (int i = feed.msgs.size() - 1; i >= 0; i--) {
			float h = drawPost(f, feed.msgs.get(i), y, top, listBottom, mx, my);
			y += h + 5;
			total += h + 5;
		}
		chatHeight = total + 10;
		if (feed.msgs.isEmpty()) {
			float cy = py + ph / 2 - 24;
			centered("Nothing posted yet", cy, Theme.TEXT_DIM, 0.9F);
			centered("Write a post below, add a picture (Pic) or a clip (Clip).", cy + 14, Theme.TEXT_FAINT, 0.68F);
			String k = borealis.client.module.misc.Clips.INSTANCE != null
					? borealis.client.module.misc.Clips.INSTANCE.keyName() : "F8";
			centered("Press " + k + " in game to record a clip.", cy + 22, Theme.TEXT_FAINT, 0.68F);
			centered("Your friends see your posts; you see theirs.", cy + 30, Theme.TEXT_FAINT, 0.68F);
		}

		// header over anything scrolled under it
		Render2D.rect(cx - 4, py + 2, cw + 6, top - py - 2, Theme.PANEL);
		feedIcon(cx + 4, py + 14.5F, Theme.accent());
		Render2D.textBig("Feed", cx + 12, py + 9, 0.95F, Theme.TEXT);
		Render2D.textScaled("Posts from you and your friends", cx + 12, py + 20, 0.62F, Theme.TEXT_FAINT);
		headerButton("clipopen", "My clips", cx + cw - 18, mx, my, false);
		Render2D.rect(cx - 4, top - 1, cw + 6, 1, Theme.BORDER);

		// what you're about to post with it
		Render2D.rect(cx - 4, listBottom, cw + 6, py + ph - listBottom - 2, Theme.PANEL);
		if (attached) {
			String a = pendingClip != null ? "Clip " + borealis.client.module.misc.Clips.time(pendingClip[1]) + " attached"
					: "Picture attached";
			float aw = Render2D.widthF(a) * 0.68F + 22;
			Render2D.roundedRect(cx, listBottom + 2, aw, 11, 4, Render2D.alpha(Theme.accent(), 0.35F));
			Render2D.textScaled(a, cx + 5, listBottom + 4.3F, 0.68F, Theme.TEXT);
			boolean hx = in(mx, my, cx + aw - 12, listBottom + 2, 12, 11);
			Render2D.textScaled("x", cx + aw - 9, listBottom + 4, 0.75F, hx ? 0xFFFFFFFF : Theme.TEXT_DIM);
			hit("unattach", cx + aw - 12, listBottom + 2, 12, 11, null);
		}
		msgField.placeholder = attached ? "Say something about it..." : "Write a post...";
		drawInput(mx, my, bottom, "Post");
		if (emojiOpen) drawEmojiPicker(mx, my, bottom);
		if (clipPicker) drawClipPicker(mx, my, bottom);
	}

	/** Draws one post starting at {@code y}; returns its height. */
	private float drawPost(Friends f, Msg m, float y, float top, float bottom, int mx, int my) {
		float x = cx, w = cw - 2, pad = 6;
		List<String> lines = m.text.isEmpty() ? new ArrayList<String>() : wrap(m.text, w - pad * 2);
		boolean clip = m.vid != null || m.clipId != 0;
		boolean media = m.img != null || clip || (m.tag != null && !clip);
		float mw = w - pad * 2, mh = 0;
		if (media) {
			if (m.imgState == 2 && m.w > 0) {
				float sc = Math.min(mw / m.w, 130F / m.h);
				mw = m.w * sc;
				mh = m.h * sc;
			} else {
				mh = Math.min(110, mw * 9 / 16);
			}
		}
		float h = pad + 13 + lines.size() * LINE + (media ? mh + 4 : 0) + 16;
		if (y + h < top || y > bottom) return h;
		boolean whole = y >= top - 1 && y + h <= bottom + 1;

		Render2D.roundedRect(x, y, w, h, 6, Theme.CARD);
		// who and when
		String who = m.me ? "You" : m.from == null ? "Friend" : m.from;
		int col = m.me ? Theme.accent() : 0xFF000000 | (who.hashCode() * 0x9E3779B1 & 0x7F7F7F) + 0x404040;
		Render2D.circle(x + pad + 4.5F, y + pad + 4.5F, 5, col);
		String ini = who.substring(0, 1).toUpperCase();
		Render2D.textScaled(ini, x + pad + 4.5F - Render2D.widthF(ini) * 0.35F, y + pad + 1.8F, 0.7F, 0xFFFFFFFF);
		Render2D.textScaled(Render2D.trim(who, w - 80, S), x + pad + 13, y + pad + 1, S, Theme.TEXT);
		String when = m.tag != null ? "posting..." : ago(m.time);
		Render2D.textScaled(when, x + pad + 15 + Render2D.widthF(Render2D.trim(who, w - 80, S)) * S, y + pad + 1.8F, 0.62F, Theme.TEXT_FAINT);
		if (m.me && m.tag == null) {
			String dl = confirmPost == m ? "Click again" : "Delete";
			float dw = pillW(dl);
			float dx = x + w - pad - dw;
			boolean hd = in(mx, my, dx, y + pad - 1, dw, 10);
			Render2D.roundedRect(dx, y + pad - 1, dw, 10, 3.5F, confirmPost == m ? 0xFF8A2C2C : hd ? Theme.CARD_HOVER : 0);
			Render2D.textScaled(dl, dx + 4, y + pad + 1, 0.7F, confirmPost == m ? 0xFFFFFFFF : Theme.TEXT_FAINT);
			if (whole) hit("postdel", dx, y + pad - 1, dw, 10, m);
		}
		float ty = y + pad + 13;
		for (String l : lines) {
			Emoji.draw(l, x + pad, ty, S, Theme.TEXT);
			ty += LINE;
		}
		if (media) {
			float my0 = ty + 1;
			Render2D.roundedRect(x + pad, my0, mw, mh, 4, 0xFF0E1016);
			if (m.imgState == 2 && m.tex != null) {
				picture(m.tex, x + pad, my0, mw, mh);
			} else {
				if (m.img != null && m.imgState < 2) m.wanted = true;
				String l = m.tag != null ? (clip ? "Uploading clip..." : "Uploading picture...")
						: clip ? "" : m.imgState == 3 ? (m.me ? "Picture expired" : "Expired: asked them to send it again") : "Loading...";
				Render2D.textScaled(l, x + pad + mw / 2 - Render2D.widthF(l) * 0.35F, my0 + mh / 2 - 3 + (clip ? 15 : 0), 0.7F, Theme.TEXT_DIM);
			}
			boolean hm = in(mx, my, x + pad, my0, mw, mh);
			if (clip) {
				playBadge(x + pad, my0, mw, mh, m.dur, hm);
				if (whole) hit("play", x + pad, my0, mw, mh, m);
			} else if (m.tex != null && whole) {
				hit("postzoom", x + pad, my0, mw, mh, m);
			}
			ty = my0 + mh + 3;
		}
		// likes
		int likes = m.reacts.size();
		boolean liked = m.reacts.containsKey(myIdOr(f));
		String lc = likes > 0 ? Integer.toString(likes) : "Like";
		float lw2 = 14 + Render2D.widthF(lc) * 0.68F + 4;
		boolean hl = in(mx, my, x + pad, ty + 1, lw2, 11);
		if (m.tag == null) {
			Render2D.roundedRect(x + pad, ty + 1, lw2, 11, 5, liked ? Render2D.alpha(0xFFE5484D, 0.55F) : hl ? Theme.CARD_HOVER : Theme.PANEL);
			Emoji.icon(Emoji.index(0x2764), x + pad + 3, ty + 2.5F, 8);
			Render2D.textScaled(lc, x + pad + 13, ty + 3.3F, 0.68F, liked ? 0xFFFFFFFF : Theme.TEXT_DIM);
			if (whole) hit("like", x + pad, ty + 1, lw2, 11, m);
			if (likes > 0) {
				StringBuilder sb = new StringBuilder("Liked by ");
				int n = 0;
				for (Map.Entry<String, String> e : m.reacts.entrySet()) {
					if (n++ > 0) sb.append(", ");
					sb.append(e.getKey().equals(myIdOr(f)) ? "you" : e.getValue());
				}
				Render2D.textScaled(Render2D.trim(sb.toString(), w - lw2 - pad * 2 - 6, 0.62F), x + pad + lw2 + 5, ty + 3.6F, 0.62F, Theme.TEXT_FAINT);
			}
		}
		return h;
	}

	/** Your clips over the Clip button: click one to send (chats) or attach it (feed). */
	private void drawClipPicker(int mx, int my, float bottom) {
		float w = 150, x = cx + cw - w;
		int rows = clipList == null ? 1 : Math.max(1, Math.min(8, clipList.size()));
		float h = rows * 13 + 28, y = bottom - h - 1;
		Render2D.shadow(x, y, w, h, 5, 50);
		Render2D.roundedRect(x, y, w, h, 5, Theme.BORDER);
		Render2D.roundedRect(x + 1, y + 1, w - 2, h - 2, 4, Theme.SIDEBAR);
		Render2D.textScaled(current() != null && Friends.INSTANCE != null && current() == Friends.INSTANCE.feed ? "ADD A CLIP" : "SEND A CLIP",
				x + 6, y + 4, 0.55F, Theme.TEXT_FAINT);
		hit("clipbg", x, y, w, h, null);
		float ry = y + 12;
		if (clipList == null || clipList.isEmpty()) {
			String k = borealis.client.module.misc.Clips.INSTANCE != null
					? borealis.client.module.misc.Clips.INSTANCE.keyName() : "F8";
			Render2D.textScaled(clipList == null ? "Loading..." : "No clips yet: press " + k + " in game", x + 6, ry + 2.5F, 0.62F, Theme.TEXT_DIM);
		} else {
			java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("d MMM HH:mm");
			for (int i = 0; i < rows; i++) {
				double[] c = clipList.get(i);
				boolean hv = in(mx, my, x + 2, ry, w - 4, 13);
				if (hv) Render2D.roundedRect(x + 2, ry, w - 4, 13, 3, Theme.CARD_HOVER);
				boolean big = c[2] > Friends.CLIP_MAX;
				String l = borealis.client.module.misc.Clips.time(c[1]) + "  " + df.format(new java.util.Date((long) c[0]));
				Render2D.textScaled(l, x + 6, ry + 3, 0.7F, hv ? Theme.TEXT : Theme.TEXT_DIM);
				String sz = Friends.mb(c[2]);
				Render2D.textScaled(sz, x + w - 6 - Render2D.widthF(sz) * 0.6F, ry + 3.6F, 0.6F, big ? 0xFFEF6B6B : Theme.TEXT_FAINT);
				hit("clipsend", x + 2, ry, w - 4, 13, c);
				ry += 13;
			}
		}
		float oy = y + h - 13;
		boolean ho = in(mx, my, x + 2, oy, w - 4, 11);
		Render2D.textScaled("Open my clips", x + 6, oy + 2, 0.65F, ho ? Theme.accent() : Theme.TEXT_FAINT);
		hit("clipopen", x + 2, oy, w - 4, 11, null);
	}

	/** Opens the panel on the feed with a picture or clip ready to post. */
	public GuiFriends postWith(byte[] picture, double[] clip) {
		Friends f = Friends.INSTANCE;
		if (f != null) select(f.feed.id);
		pendingPic = picture;
		pendingClip = clip;
		return this;
	}

	// ---- sending configs ------------------------------------------------------------------------

	private boolean cfgPicker;
	private float cfgPickerX;
	private List<String> cfgList = new ArrayList<String>();

	private float configButton(float right, int mx, int my) {
		cfgPickerX = right;
		return headerButton("cfgpick", "Config", right, mx, my, false);
	}

	/** Your saved configs under the Config button; click one to send it. */
	private void drawConfigPicker(int mx, int my) {
		float w = 110, x = Math.min(cfgPickerX - w + 2, cx + cw - w), y = py + 22;
		int rows = Math.max(1, cfgList.size());
		float h = rows * 12 + 16;
		Render2D.roundedRect(x, y, w, h, 5, Theme.BORDER);
		Render2D.roundedRect(x + 1, y + 1, w - 2, h - 2, 4, Theme.SIDEBAR);
		Render2D.textScaled("SEND A CONFIG", x + 6, y + 4, 0.55F, Theme.TEXT_FAINT);
		float ry = y + 12;
		if (cfgList.isEmpty()) {
			Render2D.textScaled("No configs yet (menu > Configs)", x + 6, ry + 2.5F, 0.6F, Theme.TEXT_DIM);
			hit("cfgnone", x, y, w, h, null);
			return;
		}
		for (String n : cfgList) {
			boolean hv = in(mx, my, x + 2, ry, w - 4, 12);
			if (hv) Render2D.roundedRect(x + 2, ry, w - 4, 12, 3, Theme.CARD_HOVER);
			Render2D.textScaled(Render2D.trim(n, w - 14, 0.7F), x + 6, ry + 2.5F, 0.7F, hv ? Theme.TEXT : Theme.TEXT_DIM);
			hit("cfgsend", x + 2, ry, w - 4, 12, n);
			ry += 12;
		}
	}

	private float headerButton(String id, String label, float right, int mx, int my, boolean danger) {
		float w = pillW(label);
		smallButton(id, right - w, py + 8, w, 11, label, mx, my, danger);
		return right - w - 3;
	}

	/** Draws one message ending at {@code y} (bottom edge); returns the height used. */
	private float drawMessage(Friends f, Chat c, int i, Msg m, float y, float top, float bottom, float maxW, int mx, int my) {
		if (m.sys) {
			String s = Render2D.trim(m.text, cw - 10, 0.62F);
			if (y - 9 > top && y < bottom) centered(s, y - 8, Theme.TEXT_FAINT, 0.62F);
			return 9;
		}
		boolean showName = c.isGroup() && !m.me && m.from != null
				&& (i == 0 || c.msgs.get(i - 1).sys || c.msgs.get(i - 1).me || !m.from.equals(c.msgs.get(i - 1).from));
		float reactH = m.reacts.isEmpty() ? 0 : 12;
		float bw, bh;
		List<String> lines = null;
		boolean picture = m.cfgName == null && (m.img != null || m.vid != null || m.tag != null || m.imgState == 3);
		if (m.invite != null || m.cfgName != null) {
			bw = Math.min(maxW, 130);
			bh = 36;
		} else if (picture) {
			float tw = 110, th = 70;
			if (m.imgState == 2 && m.w > 0) {
				float sc = Math.min(130F / m.w, 90F / m.h);
				tw = m.w * sc;
				th = m.h * sc;
			}
			bw = tw + 4;
			bh = th + 4;
		} else {
			lines = wrap(m.text, maxW - 10);
			bw = 0;
			for (String l : lines) bw = Math.max(bw, Emoji.width(l, S));
			bw += 10;
			bh = lines.size() * LINE + 5;
		}
		float h = bh + reactH + (showName ? 8 : 0);
		float bx = m.me ? cx + cw - bw - 4 : cx + 2, by = y - reactH - bh;
		if (y - h > top - 40 && y - h < bottom) {
			if (showName && by - 8 > top) Render2D.textScaled(m.from, bx + 2, by - 7.5F, 0.6F, Theme.TEXT_DIM);
			if (by + bh > top && by < bottom) {
				hit("bubble", bx, by, bw, bh, m); // first, so the buttons on the card sit on top of it
				int bg = m.me ? Theme.accent() : Theme.CARD;
				if (m.cfgName != null) {
					Render2D.roundedRect(bx, by, bw, bh, 6, bg);
					Render2D.textScaled("CONFIG", bx + 6, by + 4, 0.55F, m.me ? 0xCCFFFFFF : Theme.TEXT_FAINT);
					Render2D.textScaled(Render2D.trim(m.cfgName, bw - 12, S), bx + 6, by + 11, S, m.me ? 0xFFFFFFFF : Theme.TEXT);
					String sub = m.me ? (m.tag != null ? "Sending..." : m.cfgState == 3 ? "Couldn't send" : "Sent")
							: m.cfgState == 1 ? "Adding..." : m.cfgState == 2 ? "Saved as " + m.cfgSaved
							: m.cfgState == 3 ? "Expired: ask for it again" : "Settings for every module";
					Render2D.textScaled(Render2D.trim(sub, bw - 46, 0.6F), bx + 6, by + 22, 0.6F, m.me ? 0xCCFFFFFF : Theme.TEXT_DIM);
					if (!m.me && (m.cfgState == 0 || m.cfgState == 2)) {
						String lb = m.cfgState == 2 ? "Load" : "Add";
						float jx = bx + bw - 34, jy = by + bh - 15;
						boolean hj = in(mx, my, jx, jy, 30, 11);
						Render2D.roundedRect(jx, jy, 30, 11, 4, hj ? Render2D.lerpColor(Theme.accent(), 0xFFFFFFFF, 0.2F) : Theme.accent());
						Render2D.textScaled(lb, jx + 15 - Render2D.widthF(lb) * 0.35F, jy + 2.6F, 0.7F, 0xFFFFFFFF);
						hit("cfgadd", jx, jy, 30, 11, m);
					}
				} else if (m.invite != null) {
					Render2D.roundedRect(bx, by, bw, bh, 6, bg);
					Render2D.textScaled("SERVER INVITE", bx + 6, by + 4, 0.55F, m.me ? 0xCCFFFFFF : Theme.TEXT_FAINT);
					String nm = m.inviteName == null || m.inviteName.isEmpty() ? Friends.niceServer(m.invite) : m.inviteName;
					Render2D.textScaled(Render2D.trim(nm, bw - 12, S), bx + 6, by + 11, S, m.me ? 0xFFFFFFFF : Theme.TEXT);
					Render2D.textScaled(Render2D.trim(Friends.niceServer(m.invite), bw - 46, 0.6F), bx + 6, by + 22, 0.6F,
							m.me ? 0xCCFFFFFF : Theme.TEXT_DIM);
					if (!m.me || mc.getCurrentServerData() == null) {
						float jx = bx + bw - 34, jy = by + bh - 15;
						boolean hj = in(mx, my, jx, jy, 30, 11);
						Render2D.roundedRect(jx, jy, 30, 11, 4, hj ? 0xFF2CC26A : 0xFF22A05A);
						Render2D.textScaled("Join", jx + 15 - Render2D.widthF("Join") * 0.35F, jy + 2.6F, 0.7F, 0xFFFFFFFF);
						hit("joininv", jx, jy, 30, 11, m);
					}
				} else if (picture) {
					Render2D.roundedRect(bx, by, bw, bh, 5, bg);
					boolean clip = m.vid != null || m.clipId != 0;
					if (m.imgState == 2 && m.tex != null) {
						picture(m.tex, bx + 2, by + 2, bw - 4, bh - 4);
						if (!clip) hit("zoom", bx, by, bw, bh, m);
					} else {
						if (m.img != null && m.imgState < 2) m.wanted = true;
						String label = m.tag != null ? (clip ? "Sending clip..." : "Sending picture...")
								: clip ? "" : m.imgState == 3 ? (m.me ? "Picture expired" : "Expired: asked them to send it again") : "Loading picture...";
						Render2D.textScaled(label, bx + bw / 2 - Render2D.widthF(label) * 0.35F, by + bh / 2 - 3 + (clip ? 14 : 0), 0.7F, 0xDDFFFFFF);
					}
					if (clip) {
						playBadge(bx + 2, by + 2, bw - 4, bh - 4, m.dur, in(mx, my, bx, by, bw, bh));
						hit("play", bx, by, bw, bh, m);
					}
				} else {
					Render2D.roundedRect(bx, by, bw, bh, 6, bg);
					for (int l = 0; l < lines.size(); l++) {
						Emoji.draw(lines.get(l), bx + 5, by + 3 + l * LINE, S, m.me ? 0xFFFFFFFF : Theme.TEXT);
					}
				}
			}
			if (reactH > 0 && y - reactH > top && y < bottom) {
				Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
				for (String e : m.reacts.values()) counts.put(e, counts.containsKey(e) ? counts.get(e) + 1 : 1);
				String mine = m.reacts.get(myIdOr(f));
				float rx = m.me ? bx + bw : bx;
				List<float[]> chips = new ArrayList<float[]>();
				float total = 0;
				for (Map.Entry<String, Integer> e : counts.entrySet()) {
					float w = 13 + (e.getValue() > 1 ? Render2D.widthF(String.valueOf(e.getValue())) * 0.6F + 2 : 0);
					chips.add(new float[] { w });
					total += w + 2;
				}
				float cxp = m.me ? rx - total : rx;
				int k = 0;
				for (Map.Entry<String, Integer> e : counts.entrySet()) {
					float w = chips.get(k++)[0];
					boolean minePick = e.getKey().equals(mine);
					Render2D.roundedRect(cxp, y - reactH + 1, w, 10, 5, minePick ? Render2D.alpha(Theme.accent(), 0.55F) : Theme.CARD);
					int idx = Emoji.index(e.getKey().codePointAt(0));
					if (idx >= 0) Emoji.icon(idx, cxp + 2, y - reactH + 2, 8);
					if (e.getValue() > 1) Render2D.textScaled(String.valueOf(e.getValue()), cxp + 11.5F, y - reactH + 3.2F, 0.6F, Theme.TEXT);
					hit("reactchip", cxp, y - reactH + 1, w, 10, new Object[] { m, e.getKey() });
					cxp += w + 2;
				}
			}
		}
		return h;
	}

	private static String myIdOr(Friends f) {
		String c = f.myCode();
		return c.substring(c.lastIndexOf('#') + 1).toLowerCase();
	}

	private void drawEmojiPicker(int mx, int my, float bottom) {
		int cols = 8, rows = (Emoji.CODES.length + cols - 1) / cols;
		float cell = 13, w = cols * cell + 6, h = rows * cell + 6;
		float x = cx + cw - w, y = bottom - h - 2;
		Render2D.shadow(x, y, w, h, 5, 50);
		Render2D.roundedRect(x, y, w, h, 5, Theme.SIDEBAR);
		hit("pickerbg", x, y, w, h, null);
		for (int i = 0; i < Emoji.CODES.length; i++) {
			float ex = x + 3 + (i % cols) * cell, ey = y + 3 + (i / cols) * cell;
			if (in(mx, my, ex, ey, cell, cell)) Render2D.roundedRect(ex, ey, cell, cell, 3, Theme.CARD_HOVER);
			Emoji.icon(i, ex + 1.5F, ey + 1.5F, 10);
			hit("pickemoji", ex, ey, cell, cell, Integer.valueOf(Emoji.CODES[i]));
		}
	}

	private void drawReactionBar(int mx, int my) {
		float cell = 14, w = Emoji.REACTIONS.length * cell + 6, h = cell + 4;
		float x = Math.max(cx, Math.min(cx + cw - w, reactX - w / 2)), y = Math.max(py + 32, reactY - h - 2);
		Render2D.shadow(x, y, w, h, 7, 50);
		Render2D.roundedRect(x, y, w, h, 7, Theme.SIDEBAR);
		hit("reactbg", x, y, w, h, null);
		for (int i = 0; i < Emoji.REACTIONS.length; i++) {
			float ex = x + 3 + i * cell;
			boolean hov = in(mx, my, ex, y + 2, cell, cell);
			if (hov) Render2D.roundedRect(ex, y + 2, cell, cell, 4, Theme.CARD_HOVER);
			int idx = Emoji.index(Emoji.REACTIONS[i]);
			float sz = hov ? 12 : 10;
			Emoji.icon(idx, ex + cell / 2 - sz / 2, y + 2 + cell / 2 - sz / 2, sz);
			hit("react", ex, y + 2, cell, cell, Integer.valueOf(Emoji.REACTIONS[i]));
		}
	}

	// ---- popups (new group, add member, rename, status) ------------------------------------

	private void openPopup(String kind) {
		Friends f = Friends.INSTANCE;
		popup = kind;
		picks.clear();
		popField.text = "";
		popField.focused = true;
		msgField.focused = addField.focused = false;
		emojiOpen = false;
		reactFor = null;
		if (kind.equals("newgroup")) popField.placeholder = "Group name";
		else if (kind.equals("rename")) {
			popField.placeholder = "Group name";
			Chat c = current();
			if (c != null) popField.text = c.name;
		} else if (kind.equals("status")) {
			popField.placeholder = "What are you up to?";
			if (f != null) popField.text = f.myStatus;
		} else {
			popField.focused = false;
		}
	}

	private void drawPopup(Friends f, int mx, int my) {
		Render2D.rect(px, py, pw, ph, 0x88000000);
		hit("popupbg", px, py, pw, ph, null);
		float w = Math.min(220, pw - 30), x = px + pw / 2 - w / 2;
		boolean listFriends = popup.equals("newgroup") || popup.equals("addgroup");
		boolean field = !popup.equals("addgroup");
		int rows = listFriends ? Math.min(f.friends.size(), 8) : 0;
		float h = 30 + (field ? 24 : 0) + rows * 14 + (popup.equals("status") ? 32 : 0) + 22;
		float y = py + ph / 2 - h / 2;
		Render2D.shadow(x, y, w, h, 7, 80);
		Render2D.roundedRect(x, y, w, h, 7, Theme.PANEL);
		hit("popupbox", x, y, w, h, null);
		String title = popup.equals("newgroup") ? "New group" : popup.equals("addgroup") ? "Add to group" : popup.equals("rename") ? "Rename group"
				: "Your status";
		Render2D.textBig(title, x + 9, y + 8, 0.95F, Theme.TEXT);
		float yy = y + 24;
		if (field) {
			popField.setBounds(x + 9, yy, w - 18);
			popField.h = 15;
			popField.draw(mx, my);
			yy += 22;
		}
		if (popup.equals("status")) {
			float sx = x + 9;
			float sy = yy;
			for (String p : STATUS_PRESETS) {
				float bw = pillW(p);
				if (sx + bw > x + w - 9) {
					sx = x + 9;
					sy += 13;
				}
				smallButton("preset", sx, sy, bw, 11, p, mx, my, false);
				hits.set(hits.size() - 1, new Hit("preset", sx, sy, bw, 11, p));
				sx += bw + 3;
			}
			yy = sy + 18;
		}
		if (listFriends) {
			Render2D.textScaled(popup.equals("newgroup") ? "Pick friends (up to " + (Friends.GROUP_MAX - 1) + ")" : "Click a friend to add them", x + 9, yy - 1,
					0.62F, Theme.TEXT_FAINT);
			yy += 8;
			Group g = current() instanceof Group ? (Group) current() : null;
			int n = 0;
			for (Friend fr : f.friends.values()) {
				if (n++ >= 8) break;
				boolean in = popup.equals("addgroup") && g != null && g.members.containsKey(fr.id);
				boolean on = picks.contains(fr.id) || in;
				boolean hov = in(mx, my, x + 9, yy, w - 18, 13);
				Render2D.roundedRect(x + 9, yy, w - 18, 13, 4, hov ? Theme.CARD_HOVER : Theme.CARD);
				Render2D.roundedRect(x + 12, yy + 3, 7, 7, 2, on ? Theme.accent() : Theme.FIELD);
				Render2D.textScaled(fr.name + (in ? "  (in group)" : ""), x + 23, yy + 3, 0.72F, in ? Theme.TEXT_FAINT : Theme.TEXT);
				if (!in) hit("pickfriend", x + 9, yy, w - 18, 13, fr.id);
				yy += 14;
			}
		}
		String ok = popup.equals("newgroup") ? "Create" : popup.equals("addgroup") ? "Done" : popup.equals("status") ? "Save" : "Rename";
		float by = y + h - 19;
		smallButton("popupok", x + w - 9 - pillW(ok) - 6, by, pillW(ok) + 6, 13, ok, mx, my, false);
		smallButton("popupcancel", x + 9, by, pillW("Cancel") + 6, 13, "Cancel", mx, my, false);
		if (popup.equals("status") && !f.myStatus.isEmpty()) smallButton("statusclear", x + 9 + pillW("Cancel") + 10, by, pillW("Clear") + 6, 13, "Clear", mx, my, false);
	}

	private void popupOk() {
		Friends f = Friends.INSTANCE;
		if (f == null) return;
		Chat c = current();
		if (popup.equals("newgroup")) {
			if (picks.isEmpty()) {
				say("Pick at least one friend");
				return;
			}
			Group g = f.createGroup(popField.text.trim().isEmpty() ? defaultGroupName(f) : popField.text, picks);
			popup = null;
			select(g.id);
			say("Group made");
			return;
		}
		if (popup.equals("addgroup") && c instanceof Group) {
			String last = null;
			for (String id : picks) last = f.addToGroup((Group) c, id);
			if (last != null) say(last);
		} else if (popup.equals("rename") && c instanceof Group) {
			f.renameGroup((Group) c, popField.text);
		} else if (popup.equals("status")) {
			f.setStatus(popField.text);
			say(f.myStatus.isEmpty() ? "Status cleared" : "Status set");
		}
		popup = null;
	}

	private String defaultGroupName(Friends f) {
		StringBuilder sb = new StringBuilder(f.myName());
		for (String id : picks) {
			Friend fr = f.friends.get(id);
			if (fr != null && sb.length() < 18) sb.append(", ").append(fr.name);
		}
		return sb.toString();
	}

	// ---- shared drawing bits ------------------------------------------------------------------

	private float chatHeight;

	private void centered(String s, float y, int color, float scale) {
		float x = cx + cw / 2 - Emoji.width(s, scale) / 2;
		Emoji.draw(s, x, y, scale, color);
	}

	/** Word wrap at {@code max} pixels (at the text scale), emoji aware. */
	private static List<String> wrap(String text, float max) {
		List<String> out = new ArrayList<String>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			while (Emoji.width(word, S) > max && word.length() > 1) { // very long word: break it
				int n = word.length() - 1;
				while (n > 1 && Emoji.width(word.substring(0, n), S) > max) n--;
				if (n < word.length() && Character.isLowSurrogate(word.charAt(n)) && n > 1) n--;
				if (line.length() > 0) {
					out.add(line.toString());
					line.setLength(0);
				}
				out.add(word.substring(0, n));
				word = word.substring(n);
			}
			String test = line.length() == 0 ? word : line + " " + word;
			if (Emoji.width(test, S) > max && line.length() > 0) {
				out.add(line.toString());
				line.setLength(0);
				line.append(word);
			} else {
				line.setLength(0);
				line.append(test);
			}
		}
		if (line.length() > 0 || out.isEmpty()) out.add(line.toString());
		return out;
	}

	private void drawZoom() {
		Render2D.rect(0, 0, width, height, 0xCC000000);
		float sc = Math.min((width - 40F) / zoom.w, (height - 40F) / zoom.h);
		float w = zoom.w * sc, h = zoom.h * sc;
		picture(zoom.tex, width / 2F - w / 2, height / 2F - h / 2, w, h);
		Render2D.textScaled("Click anywhere to close", width / 2F - Render2D.widthF("Click anywhere to close") * 0.35F, height - 14, 0.7F, Theme.TEXT_DIM);
	}

	private static void picture(ResourceLocation tex, float x, float y, float w, float h) {
		net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.color(1, 1, 1, 1);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		b.pos(x, y + h, 0).tex(0, 1).endVertex();
		b.pos(x + w, y + h, 0).tex(1, 1).endVertex();
		b.pos(x + w, y, 0).tex(1, 0).endVertex();
		b.pos(x, y, 0).tex(0, 0).endVertex();
		tess.draw();
	}

	private static boolean in(float mx, float my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	// ---- input ------------------------------------------------------------------------------

	@Override
	public void updateScreen() {
		if (clipPicker && clipList == null || PlatformRuntime.bcClipVersion() != clipVer) loadClipList();
		if (pickingPicture && EagRuntime.fileChooserHasResult()) {
			pickingPicture = false;
			FileChooserResult r = EagRuntime.getFileChooserResult();
			EagRuntime.clearFileChooserResult();
			Chat c = current();
			if (r != null && c != null && Friends.INSTANCE != null && c == Friends.INSTANCE.feed) {
				pendingPic = r.fileData;
				pendingClip = null;
				msgField.focused = true;
			} else if (r != null && c != null && Friends.INSTANCE != null) {
				String err = Friends.INSTANCE.sendPicture(c, r.fileData);
				say(err == null ? "Sending picture..." : err);
				chatScroll = 0;
			}
		}
	}

	private Hit hitAt(int mx, int my) {
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (in(mx, my, h.x, h.y, h.w, h.h)) return h;
		}
		return null;
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		Friends f = Friends.INSTANCE;
		if (zoom != null) {
			zoom = null;
			return;
		}
		if (!in(mx, my, px, py, pw, ph)) { // clicked the game beside the panel: close
			if (popup != null) popup = null;
			else mc.displayGuiScreen(parent);
			return;
		}
		if (f == null || !f.isToggled()) return;
		Hit h = hitAt(mx, my);
		String id = h == null ? "" : h.id;
		Chat c = current();

		if (popup != null) {
			popField.focused = popField.inside(mx, my);
			if (id.equals("popupbg")) popup = null;
			else if (id.equals("popupok")) popupOk();
			else if (id.equals("popupcancel")) popup = null;
			else if (id.equals("statusclear")) {
				f.setStatus("");
				popup = null;
				say("Status cleared");
			} else if (id.equals("preset")) {
				popField.text = (String) h.data;
			} else if (id.equals("pickfriend")) {
				String fid = (String) h.data;
				if (!picks.remove(fid)) {
					if (popup.equals("newgroup") && picks.size() >= Friends.GROUP_MAX - 1) say("Groups can have " + Friends.GROUP_MAX + " people");
					else picks.add(fid);
				}
			}
			return;
		}

		// reaction bar and emoji picker close on any click elsewhere
		if (reactFor != null) {
			Msg target = reactFor;
			reactFor = null;
			if (id.equals("react") && c != null) {
				f.react(c, target, (Integer) h.data);
				return;
			}
			if (id.equals("reactbg")) return;
		}
		if (emojiOpen) {
			if (id.equals("pickemoji")) {
				msgField.insert(Emoji.str((Integer) h.data));
				msgField.focused = true;
				if (c != null) f.typing(c);
				return;
			}
			if (id.equals("pickerbg")) return;
			emojiOpen = false;
			if (id.equals("emoji")) return;
		}

		boolean home = c == null && !showNotes;
		addField.focused = home && homeTab == 3 && addField.inside(mx, my);
		searchField.focused = home && homeTab < 2 && searchField.inside(mx, my);
		msgField.focused = msgField.inside(mx, my) && c != null;
		if (!id.equals("remove") && !id.equals("leave")) confirmRemove = false;
		if (!id.equals("rmf")) removeArm = null;

		if (id.equals("close")) mc.displayGuiScreen(parent);
		else if (id.equals("home")) select(null);
		else if (id.equals("tab")) {
			homeTab = (Integer) h.data;
			chatScroll = 0;
			addField.focused = homeTab == 3;
		} else if (id.equals("gopending")) {
			select(null);
			homeTab = 2;
			chatScroll = 0;
		} else if (id.equals("gotoadd")) {
			homeTab = 3;
			chatScroll = 0;
			addField.focused = true;
		} else if (id.equals("msgf")) select((String) h.data);
		else if (id.equals("joinf")) Friends.join(((Friend) h.data).srv, ((Friend) h.data).name + "'s server");
		else if (id.equals("rmf")) {
			String rid = (String) h.data;
			if (rid.equals(removeArm)) {
				Friend rf = f.friends.get(rid);
				f.remove(rid);
				removeArm = null;
				if (rf != null) say("Removed " + rf.name);
			} else {
				removeArm = rid;
			}
		} else if (id.equals("acceptr")) {
			String rid = (String) h.data;
			String n = f.requests.get(rid);
			f.accept(rid);
			say(n == null ? "You're now friends" : "You're now friends with " + n);
		} else if (id.equals("declr")) f.decline((String) h.data);
		else if (id.equals("cancelname")) f.cancelNameRequest((String) h.data);
		else if (id.equals("addp")) {
			String[] pr = (String[]) h.data;
			say(f.add(pr[1] + "#" + pr[0]));
		} else if (id.equals("bell")) {
			if (showNotes) select(selected);
			else openNotes();
			chatScroll = 0;
		} else if (id.equals("status")) openPopup("status");
		else if (id.equals("newgroup")) openPopup("newgroup");
		else if (id.equals("accept")) {
			f.accept((String) h.data);
			say("You're now friends");
			select((String) h.data);
		} else if (id.equals("decline")) f.decline((String) h.data);
		else if (id.equals("cancel")) f.cancelRequest((String) h.data);
		else if (id.equals("chat")) select((String) h.data);
		else if (id.equals("add")) submitAdd();
		else if (id.equals("signout")) signOut();
		else if (id.equals("person")) {
			String[] pr = (String[]) h.data;
			f.person(pr[0], pr[1]);
			select(pr[0]);
		} else if (id.equals("closeperson") && c != null) {
			f.closePerson(c.id);
			select(null);
		} else if (id.equals("befriend") && c != null) {
			if (!f.outgoing.contains(c.id)) say(f.add(c.name + "#" + c.id));
		}
		else if (id.equals("desktop")) desktopClick();
		else if (id.equals("clearnotes")) f.clearNotes();
		else if (c != null && !showNotes) chatClick(f, c, h, id, mx, my, button);
	}

	private void chatClick(Friends f, Chat c, Hit h, String id, int mx, int my, int button) {
		if (cfgPicker && !id.startsWith("cfg")) cfgPicker = false; // a click anywhere else closes the config list
		if (clipPicker && !id.startsWith("clip")) clipPicker = false;
		if (id.equals("clippick")) {
			clipPicker = !clipPicker;
			if (clipPicker) loadClipList();
			return;
		} else if (id.equals("clipsend")) {
			clipPicker = false;
			double[] cl = (double[]) h.data;
			if (c == f.feed) {
				pendingClip = cl;
				pendingPic = null;
				msgField.focused = true;
			} else {
				String err = f.sendClip(c, cl[0], cl[1], cl[2]);
				say(err == null ? "Sending clip..." : err);
				chatScroll = 0;
			}
			return;
		} else if (id.equals("clipnone") || id.equals("clipopen")) {
			clipPicker = false;
			if (id.equals("clipopen")) mc.displayGuiScreen(new GuiScreenshots(this).clips());
			return;
		} else if (id.equals("play")) {
			Msg m = (Msg) h.data;
			if (button == 1) { // right-click: reactions, like other messages
				if (m.id != null && c != f.feed) {
					reactFor = m;
					reactX = mx;
					reactY = h.y;
				}
				return;
			}
			playClip(m, c == f.feed ? (m.me ? "Your clip" : m.from + "'s clip") : (m.me ? "Your clip" : c.name + "'s clip"));
			return;
		} else if (id.equals("like")) {
			f.like((Msg) h.data);
			return;
		} else if (id.equals("postdel")) {
			Msg m = (Msg) h.data;
			if (confirmPost != m) {
				confirmPost = m;
				return;
			}
			f.deletePost(m);
			confirmPost = null;
			say("Post deleted");
			return;
		} else if (id.equals("unattach")) {
			pendingPic = null;
			pendingClip = null;
			return;
		} else if (id.equals("postzoom")) {
			Msg m = (Msg) h.data;
			if (m.tex != null) zoom = m;
			return;
		}
		if (!id.equals("postdel")) confirmPost = null;
		if (id.equals("remove") || id.equals("leave")) {
			if (!confirmRemove) {
				confirmRemove = true;
				return;
			}
			confirmRemove = false;
			if (c instanceof Group) {
				f.leaveGroup((Group) c);
				say("You left " + c.name);
			} else {
				f.remove(c.id);
				say("Removed " + c.name);
			}
			select(null);
		} else if (id.equals("copycode") && c instanceof Friend) copy(((Friend) c).code());
		else if (id.equals("invite")) say(f.invite(c));
		else if (id.equals("cfgpick")) {
			cfgPicker = !cfgPicker;
			if (cfgPicker) {
				cfgList = borealis.client.Borealis.instance.config.profiles();
				java.util.Collections.sort(cfgList);
			}
		} else if (id.equals("cfgsend")) {
			cfgPicker = false;
			say(f.sendConfig(c, (String) h.data));
		} else if (id.equals("cfgadd")) {
			Msg m = (Msg) h.data;
			if (m.cfgState == 2) {
				boolean ok = borealis.client.Borealis.instance.config.loadProfile(m.cfgSaved);
				say(ok ? "Loaded " + m.cfgSaved : "Couldn't find " + m.cfgSaved + " any more");
			} else f.addConfig(m);
		}
		else if (id.equals("joinfriend") && c instanceof Friend) Friends.join(((Friend) c).srv, ((Friend) c).name + "'s server");
		else if (id.equals("joininv")) {
			Msg m = (Msg) h.data;
			Friends.join(m.invite, m.inviteName);
		} else if (id.equals("rename")) openPopup("rename");
		else if (id.equals("addmember")) openPopup("addgroup");
		else if (id.equals("emoji")) emojiOpen = !emojiOpen;
		else if (id.equals("pic")) {
			pickingPicture = true;
			EagRuntime.displayFileChooser("image/*", null);
		} else if (id.equals("send")) submitMessage();
		else if (id.equals("reactchip")) {
			Object[] d = (Object[]) h.data;
			f.react(c, (Msg) d[0], ((String) d[1]).codePointAt(0));
		} else if (id.equals("zoom") && button == 0) zoom = (Msg) h.data;
		else if ((id.equals("bubble") || id.equals("zoom")) && button == 1) {
			Msg m = (Msg) h.data;
			if (m.id == null) {
				say("Older messages can't get reactions");
				return;
			}
			reactFor = m;
			reactX = mx;
			reactY = h.y;
		}
	}

	private void desktopClick() {
		String st = Friends.desktopState();
		if (st.equals("default")) {
			Friends.askDesktopPermission();
			say("Click Allow in the browser popup");
		} else if (st.equals("denied")) {
			say("Blocked by the browser. The tab title still shows (1) when something happens");
		} else if (st.equals("granted")) {
			say("Desktop alerts are on (they show while you're in another tab)");
		} else {
			say("This browser can't show desktop alerts. The tab title shows (1) instead");
		}
	}

	/** Copies to the clipboard (falls back to a box showing the text if the browser refuses). */
	private void copy(String text) {
		boolean ok = false;
		try {
			ok = net.lax1dude.eaglercraft.internal.PlatformRuntime.bcCopy(text);
		} catch (Throwable t) {
			ok = false;
		}
		if (!ok) EagRuntime.setClipboard(text);
		say("Copied " + text);
	}

	public static boolean signOutPublic() {
		return signOut();
	}

	/** Back to the sign-in screen (only from the menus, not while playing). */
	static boolean signOut() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		if (mc.world != null) {
			Notifications.push("Accounts", "Leave the world first, then sign out", false);
			return false;
		}
		String was = borealis.client.util.Accounts.name();
		borealis.client.util.Accounts.signOut();
		mc.displayGuiScreen(new net.minecraft.client.gui.GuiMainMenu()); // becomes the sign-in screen
		if (was != null) Notifications.push("Accounts", "Signed out of " + was, true);
		return true;
	}

	private void submitAdd() {
		Friends f = Friends.INSTANCE;
		if (f == null || addField.text.trim().isEmpty()) return;
		String r = f.add(addField.text);
		addResult = r;
		addOk = r.startsWith("Request sent") || r.startsWith("Friend request sent") || r.startsWith("Accepted") || r.startsWith("Already asked");
		if (addOk) addField.text = "";
	}

	private void submitMessage() {
		Friends f = Friends.INSTANCE;
		Chat c = current();
		if (f != null && c != null && c == f.feed) {
			String err = f.post(msgField.text, pendingPic, pendingClip == null ? 0 : pendingClip[0],
					pendingClip == null ? 0 : pendingClip[1], pendingClip == null ? 0 : pendingClip[2]);
			if (err != null) {
				say(err);
				return;
			}
			say(pendingClip != null ? "Posting clip..." : pendingPic != null ? "Posting picture..." : "Posted");
			msgField.text = "";
			pendingPic = null;
			pendingClip = null;
			chatScroll = 0;
			emojiOpen = false;
			return;
		}
		if (f == null || c == null || msgField.text.trim().isEmpty()) return;
		String err = f.send(c, msgField.text);
		if (err != null) {
			say(err);
			return;
		}
		msgField.text = "";
		chatScroll = 0;
		emojiOpen = false;
	}

	@Override
	protected void keyTyped(char ch, int key) {
		if (key == 1) { // escape
			if (zoom != null) zoom = null;
			else if (popup != null) popup = null;
			else if (reactFor != null) reactFor = null;
			else if (emojiOpen) emojiOpen = false;
			else if (clipPicker) clipPicker = false;
			else mc.displayGuiScreen(parent);
			return;
		}
		TextField field = popup != null ? (popField.focused ? popField : null)
				: addField.focused ? addField : searchField.focused ? searchField : msgField.focused ? msgField : null;
		if (field != null && GuiScreen.isKeyComboCtrlV(key)) {
			String clip = EagRuntime.getClipboard();
			if (clip != null) {
				field.text = (field.text + clip.replace('\n', ' ')).trim();
				if (field.text.length() > field.maxLength) field.text = field.text.substring(0, field.maxLength);
			}
			return;
		}
		if (key == 28 || key == 156) { // enter
			if (popup != null) popupOk();
			else if (addField.focused) submitAdd();
			else if (msgField.focused) submitMessage();
			return;
		}
		if (field != null && field.keyTyped(ch, key)) {
			Friends f = Friends.INSTANCE;
			if (field == msgField && f != null && current() != null && !msgField.text.isEmpty()) f.typing(current());
			if (field == searchField) chatScroll = 0;
			if (field == addField) addResult = "";
			return;
		}
		Friends f = Friends.INSTANCE;
		if (field == null && popup == null && f != null && key == f.panelKey()) mc.displayGuiScreen(parent);
	}

	@Override
	public void handleMouseInput() throws java.io.IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0 || popup != null) return;
		int mx = Mouse.getEventX() * width / mc.displayWidth;
		float step = wheel > 0 ? 20 : -20;
		reactFor = null;
		if (mx < px + lw + 4) {
			listScroll = Math.max(0, Math.min(Math.max(0, listHeight - (ph - 46)), listScroll - step));
		} else {
			boolean downward = showNotes || current() == null || (Friends.INSTANCE != null && current() == Friends.INSTANCE.feed);
			chatScroll = Math.max(0, Math.min(Math.max(0, chatHeight - (ph - 60)), chatScroll + (downward ? -step : step)));
		}
	}
}
