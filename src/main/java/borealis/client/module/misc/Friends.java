package borealis.client.module.misc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import borealis.client.util.PlayerUtil;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;

/**
 * Friends: add other Borealis players with their friend code (Name#CODE),
 * see who is online and on which server, get "Friend: Name joined the server"
 * when they join yours, and message them (text and pictures) from the side
 * panel (Y, or .friends).
 *
 * There is no Borealis server: everything goes through ntfy (ntfy.sh by
 * default), a free relay for small messages. Each player has
 *  - an inbox topic (bcf-i-CODE): friend requests and messages for them,
 *  - a status topic (bcf-s-CODE): online / offline and the server they're on,
 *    which their friends listen to.
 *  - a name inbox (bcf-n-NAME): friend requests sent by name, so you add people by
 *    just typing their name (no code to share). Requests to someone offline are sent
 *    again every few hours (the relay keeps them about 12 hours) for up to a week.
 * Codes are random and stay in the background (old Name#CODE adds still work).
 * Pictures are shrunk to 800px and uploaded as ntfy attachments, which the
 * relay keeps for a few hours.
 */
public class Friends extends Module {

	public static Friends INSTANCE;

	private final Setting joinAlerts = addCheck("Friend joined alerts", true);
	private final Setting shareServer = addCheck("Share my server with friends", true);
	private final Setting popups = addCheck("Message popups", true);
	private final Setting chatLines = addCheck("Show messages in chat", true);
	private final Setting requestAlerts = addCheck("Friend request alerts", true);
	private final Setting onlineAlerts = addCheck("Online / offline alerts", true);
	private final Setting desktop = addCheck("Desktop notifications (other tab)", true);
	private final Setting sound = addCheck("Notification sound", true);
	private final Setting badge = addCheck("Unread badge on screen", true);
	private final Setting highlight = addCheck("Highlight friends in game", true);
	private final Setting noAttack = addCheck("Combat mods skip friends", true);
	private final Setting typingSignal = addCheck("Show when I'm typing", true);
	private final Setting listed = addCheck("Show me in Online now", true);
	private final Setting anyone = addCheck("Messages from anyone", true);

	/** One entry in the panel's notification list. */
	public static class Note {
		public String type; // msg, req, acc, join, here, on, off
		public String friend; // friend code, if any
		public String text;
		public long time;
		public boolean read;
	}

	public final List<Note> notes = new ArrayList<Note>();

	public static final String DEFAULT_SERVER = "https://ntfy.sh";
	public static final int MAX_LEN = 240;
	private static final String CODE_CHARS = "abcdefghjkmnpqrstuvwxyz23456789";
	private static final long HEARTBEAT = 8 * 60 * 1000L, STALE = 20 * 60 * 1000L;

	public static class Msg {
		public String id; // message id, for reactions
		public String from; // sender's name (group chats)
		public boolean sys; // "X joined the group" style line
		public String invite, inviteName; // server invite card
		public String cfgName, cfgUrl, cfgSaved; // a shared config: its name, the file, what you saved it as
		public int cfgState; // 0 not added, 1 downloading, 2 added, 3 gone / failed
		public final Map<String, String> reacts = new LinkedHashMap<String, String>(); // who -> emoji
		public boolean me;
		public String text = "";
		public String img; // picture URL once known (for a clip: its picture)
		public String vid; // a clip's video URL once known
		public double dur; // a clip's length in seconds
		public double clipId; // our own clip (in the clip library) while it uploads / to play it here
		public int upStage; // our clip upload: 1 picture, 2 video
		public String author; // feed posts: who posted it (friend code)
		public long time;
		public String tag; // our upload still in flight
		public int imgState; // 0 not loaded, 1 downloading, 2 ready, 3 gone
		public boolean wanted; // drawn on screen: load the picture
		public ResourceLocation tex;
		public int w, h;
	}

	/** A conversation: one friend, or a group. */
	public static class Chat {
		public final String id;
		public String name;
		public int unread;
		public final List<Msg> msgs = new ArrayList<Msg>();
		public long typingUntil;
		public String typingName = "";

		Chat(String id, String name) {
			this.id = id;
			this.name = name;
		}

		public boolean isGroup() {
			return false;
		}

		public boolean typing() {
			return System.currentTimeMillis() < typingUntil;
		}
	}

	/** A group chat. Every member sends each message to every other member's inbox. */
	public static class Group extends Chat {
		public final Map<String, String> members = new LinkedHashMap<String, String>(); // code -> name, you included

		Group(String id, String name) {
			super(id, name);
		}

		@Override
		public boolean isGroup() {
			return true;
		}
	}

	public static final int GROUP_MAX = 10;

	public static class Friend extends Chat {
		public boolean online;
		public String srv = "";
		public String status = ""; // their own status text ("AFK", "Grinding"...)
		public long seen;
		/** Their preset skin (for the face), -1 for a custom skin, -2 unknown. */
		public int skin = -2;

		Friend(String id, String name) {
			super(id, name);
		}

		/** Their friend code, Name#CODE, for sharing. */
		public String code() {
			return name + "#" + id.toUpperCase();
		}

		public boolean isOnline() {
			return online && System.currentTimeMillis() - seen < STALE;
		}
	}

	public String server = DEFAULT_SERVER;
	private final Setting panelBind = addBind("Panel key", net.lax1dude.eaglercraft.KeyboardConstants.KEY_Y);
	private boolean panelBindWasDown;

	/** The key (or mouse button, below 0) that opens the Friends panel. */
	public int panelKey() {
		return panelBind.getKey();
	}
	private String myId;
	public final Map<String, Friend> friends = new LinkedHashMap<String, Friend>();
	/** Chats with signed-in players who aren't your friends. */
	public final Map<String, Friend> people = new LinkedHashMap<String, Friend>();

	/** Someone signed in to Borealis right now. */
	public static class Presence {
		public String id, name;
		public long seen;
		public int skin = -2;
	}

	/** Everyone signed in on this relay (from the shared Online topic), by code. */
	public final Map<String, Presence> online = new LinkedHashMap<String, Presence>();
	private static final long HERE_EVERY = 4 * 60 * 1000L, HERE_STALE = 10 * 60 * 1000L;
	private long lastHere;
	public final Map<String, Group> groups = new LinkedHashMap<String, Group>();
	/** Your status text, shown to friends under your name. */
	public String myStatus = "";
	public final Map<String, String> requests = new LinkedHashMap<String, String>(); // id -> name
	public final Set<String> outgoing = new LinkedHashSet<String>();
	/** Requests sent by name to someone who wasn't online: name as typed -> when first sent. */
	public final Map<String, Long> outgoingNames = new LinkedHashMap<String, Long>();
	/** Names for the ids in {@link #outgoing}, when known. */
	public final Map<String, String> sentNames = new HashMap<String, String>();
	/** People whose request you ignored (id -> when), so it doesn't keep coming back. */
	private final Map<String, Long> declined = new LinkedHashMap<String, Long>();
	private long lastRepost;
	private static final long REPOST_EVERY = 6 * 60 * 60 * 1000L, NAME_REQ_DAYS = 7L * 24 * 60 * 60 * 1000L;
	/** Friend whose chat is open in the panel (no popups for them). */
	public String viewing;

	private final Set<String> seen = new LinkedHashSet<String>();
	private long lastInbox, lastBeat, connectAt;
	private String lastSrv = "";
	private boolean loaded, started, dirty;
	private int inState = -1;
	private final Set<String> loading = new HashSet<String>();

	public Friends() {
		super("Friends", "Friends list, server join alerts and messages (Y opens the panel)", Category.MISC);
		INSTANCE = this;
		setToggled(true);
	}

	@Override
	public String getInfo() {
		int on = 0;
		for (Friend f : friends.values()) if (f.isOnline()) on++;
		return on + " online";
	}

	// ---- identity ------------------------------------------------------------------------

	public String myName() {
		String acct = borealis.client.util.Accounts.name();
		if (acct != null) return acct;
		return mc.getSession() != null ? mc.getSession().getUsername() : "Player";
	}

	public String myCode() {
		return myName() + "#" + myId.toUpperCase();
	}

	private static String newId() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 8; i++) sb.append(CODE_CHARS.charAt((int) (Math.random() * CODE_CHARS.length())));
		return sb.toString();
	}

	/** "Name#CODE" or just "CODE" -> code in lower case, or null. */
	public static String parseCode(String s) {
		s = s.trim();
		int h = s.lastIndexOf('#');
		if (h >= 0) s = s.substring(h + 1);
		s = s.toLowerCase();
		if (s.length() < 6 || s.length() > 12) return null;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9')) return null;
		}
		return s;
	}

	/** A name as a relay topic ("Steve_2" -> "steve_2"), or null if nothing is left. */
	public static String nameKey(String name) {
		if (name == null) return null;
		StringBuilder sb = new StringBuilder();
		for (char c : name.trim().toLowerCase().toCharArray()) if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_') sb.append(c);
		return sb.length() == 0 || sb.length() > 32 ? null : sb.toString();
	}

	/** Your preset skin number for friends to draw your face, or -1 for a custom skin. */
	public static int mySkin() {
		return net.lax1dude.eaglercraft.profile.EaglerProfile.customSkinId >= 0 ? -1 : net.lax1dude.eaglercraft.profile.EaglerProfile.presetSkinId;
	}

	private static int readSkin(JSONObject p) {
		return p.has("sk") ? Math.max(-1, Math.min(255, p.optInt("sk", -1))) : -2;
	}

	// ---- saving --------------------------------------------------------------------------

	@Override
	public void onConfigLoaded() {
		if (!borealis.client.util.Accounts.signedIn()) return;
		load();
		if (isToggled()) start();
	}

	/** Saved friends data belongs to the signed-in account ("acct.NAME.friends..."). */
	private static String key(String k) {
		return borealis.client.util.Accounts.prefix() + k;
	}

	/** Signed in to another account (or out): forget this one's friends and start again for the new one. */
	public void accountChanged() {
		if (loaded) save(); // the account we're leaving keeps its chats
		if (started) {
			publishStatus(false);
			publishHere(false);
			PlatformRuntime.bcNetClose("in");
			PlatformRuntime.bcNetClose("st");
			PlatformRuntime.bcNetClose("fd");
			PlatformRuntime.bcNetClose("on");
		}
		started = false;
		loaded = false;
		friends.clear();
		groups.clear();
		requests.clear();
		outgoing.clear();
		outgoingNames.clear();
		sentNames.clear();
		declined.clear();
		notes.clear();
		feed.msgs.clear();
		feed.unread = 0;
		viewing = null;
		lastInbox = 0;
		lastFeed = 0;
		server = DEFAULT_SERVER;
	}

	private void load() {
		Map<String, String> x = Borealis.instance.extra;
		myId = x.get(key("friends.id"));
		if (myId == null || parseCode(myId) == null) {
			myId = newId();
			dirty = true;
		}
		String s = x.get(key("friends.server"));
		if (s != null && !s.isEmpty()) server = s;
		String oldKey = x.remove(key("friends.key")); // older versions kept the key here
		if (oldKey != null) {
			try {
				panelBind.setKey(Integer.parseInt(oldKey));
			} catch (RuntimeException e) {
				// keep the setting
			}
		}
		friends.clear();
		requests.clear();
		outgoing.clear();
		outgoingNames.clear();
		sentNames.clear();
		declined.clear();
		seen.clear();
		try {
			myStatus = orEmpty(x.get(key("friends.status")), "");
			JSONObject o = new JSONObject(orEmpty(x.get(key("friends.list")), "{}"));
			for (String id : o.keySet()) {
				Friend f = new Friend(id, o.getString(id));
				readHistory(f, x.get(key("friends.hist." + id)));
				friends.put(id, f);
			}
			people.clear();
			JSONObject po = new JSONObject(orEmpty(x.get(key("friends.people")), "{}"));
			for (String id : po.keySet()) {
				if (friends.containsKey(id)) continue;
				Friend pf = new Friend(id, po.getString(id));
				readHistory(pf, x.get(key("friends.phist." + id)));
				people.put(id, pf);
			}
			groups.clear();
			JSONObject gs = new JSONObject(orEmpty(x.get(key("friends.groups")), "{}"));
			for (String id : gs.keySet()) {
				JSONObject gj = gs.getJSONObject(id);
				Group g = new Group(id, gj.optString("n", "Group"));
				JSONObject mem = gj.optJSONObject("m");
				if (mem != null) for (String k : mem.keySet()) g.members.put(k, mem.getString(k));
				readHistory(g, x.get(key("friends.ghist." + id)));
				groups.put(id, g);
			}
			JSONObject r = new JSONObject(orEmpty(x.get(key("friends.req")), "{}"));
			for (String id : r.keySet()) requests.put(id, r.getString(id));
			JSONArray out = new JSONArray(orEmpty(x.get(key("friends.out")), "[]"));
			for (int i = 0; i < out.length(); i++) outgoing.add(out.getString(i));
			JSONObject ol = new JSONObject(orEmpty(x.get(key("friends.outl")), "{}"));
			for (String id : ol.keySet()) sentNames.put(id, ol.getString(id));
			JSONObject on = new JSONObject(orEmpty(x.get(key("friends.outn")), "{}"));
			for (String n : on.keySet()) outgoingNames.put(n, on.getLong(n));
			JSONObject dc = new JSONObject(orEmpty(x.get(key("friends.declined")), "{}"));
			for (String id : dc.keySet()) declined.put(id, dc.getLong(id));
			JSONArray sn = new JSONArray(orEmpty(x.get(key("friends.seen")), "[]"));
			for (int i = 0; i < sn.length(); i++) seen.add(sn.getString(i));
			lastInbox = Long.parseLong(orEmpty(x.get(key("friends.last")), "0"));
			feed.msgs.clear();
			readHistory(feed, x.get(key("friends.feed")));
			lastFeed = Long.parseLong(orEmpty(x.get(key("friends.flast")), "0"));
			notes.clear();
			JSONArray nt = new JSONArray(orEmpty(x.get(key("friends.notes")), "[]"));
			for (int i = 0; i < nt.length(); i++) {
				JSONObject j = nt.getJSONObject(i);
				Note n = new Note();
				n.type = j.optString("y", "msg");
				n.friend = j.has("f") ? j.getString("f") : null;
				n.text = j.optString("x", "");
				n.time = j.optLong("t");
				n.read = j.optBoolean("r", true);
				notes.add(n);
			}
		} catch (RuntimeException e) {
			System.err.println("[Friends] could not read saved friends: " + e);
		}
		loaded = true;
		save();
	}

	private static void readHistory(Chat c, String json) {
		JSONArray h = new JSONArray(orEmpty(json, "[]"));
		for (int i = 0; i < h.length(); i++) {
			JSONObject m = h.getJSONObject(i);
			Msg msg = new Msg();
			msg.me = m.optBoolean("me");
			msg.text = m.optString("m", "");
			msg.img = m.has("img") ? m.getString("img") : null;
			msg.time = m.optLong("t");
			msg.id = m.has("id") ? m.getString("id") : null;
			msg.from = m.has("fr") ? m.getString("fr") : null;
			msg.sys = m.optBoolean("sys");
			msg.invite = m.has("inv") ? m.getString("inv") : null;
			msg.inviteName = m.optString("invn", "");
			msg.cfgName = m.has("cfg") ? m.getString("cfg") : null;
			msg.cfgUrl = m.has("cu") ? m.getString("cu") : null;
			msg.cfgSaved = m.has("cfs") ? m.getString("cfs") : null;
			msg.vid = m.has("vid") ? m.getString("vid") : null;
			msg.dur = m.optDouble("dur", 0);
			msg.author = m.has("au") ? m.getString("au") : null;
			if (msg.cfgSaved != null) msg.cfgState = 2;
			JSONObject rx = m.optJSONObject("rx");
			if (rx != null) for (String k : rx.keySet()) msg.reacts.put(k, rx.getString(k));
			c.msgs.add(msg);
		}
	}

	private static String writeHistory(Chat c) {
		JSONArray h = new JSONArray();
		int from = Math.max(0, c.msgs.size() - 60);
		for (int i = from; i < c.msgs.size(); i++) {
			Msg m = c.msgs.get(i);
			if (m.tag != null) continue; // upload not finished
			JSONObject j = new JSONObject();
			j.put("me", m.me);
			j.put("m", m.text);
			if (m.img != null) j.put("img", m.img);
			if (m.vid != null) j.put("vid", m.vid).put("dur", m.dur);
			if (m.author != null) j.put("au", m.author);
			j.put("t", m.time);
			if (m.id != null) j.put("id", m.id);
			if (m.from != null) j.put("fr", m.from);
			if (m.sys) j.put("sys", true);
			if (m.invite != null) j.put("inv", m.invite).put("invn", m.inviteName == null ? "" : m.inviteName);
			if (m.cfgName != null) {
				j.put("cfg", m.cfgName);
				if (m.cfgUrl != null) j.put("cu", m.cfgUrl);
				if (m.cfgSaved != null) j.put("cfs", m.cfgSaved);
			}
			if (!m.reacts.isEmpty()) {
				JSONObject rx = new JSONObject();
				for (Map.Entry<String, String> e : m.reacts.entrySet()) rx.put(e.getKey(), e.getValue());
				j.put("rx", rx);
			}
			h.put(j);
		}
		return h.toString();
	}

	private static String orEmpty(String s, String def) {
		return s == null || s.isEmpty() ? def : s;
	}

	private void save() {
		if (!loaded) return;
		Map<String, String> x = Borealis.instance.extra;
		x.put(key("friends.id"), myId);
		x.put(key("friends.server"), server);
		JSONObject o = new JSONObject();
		for (Friend f : friends.values()) {
			o.put(f.id, f.name);
			x.put(key("friends.hist." + f.id), writeHistory(f));
		}
		x.put(key("friends.list"), o.toString());
		JSONObject po = new JSONObject();
		for (Friend pf : people.values()) {
			po.put(pf.id, pf.name);
			x.put(key("friends.phist." + pf.id), writeHistory(pf));
		}
		x.put(key("friends.people"), po.toString());
		JSONObject gs = new JSONObject();
		for (Group g : groups.values()) {
			gs.put(g.id, new JSONObject().put("n", g.name).put("m", memJson(g)));
			x.put(key("friends.ghist." + g.id), writeHistory(g));
		}
		x.put(key("friends.groups"), gs.toString());
		x.put(key("friends.status"), myStatus);
		JSONObject r = new JSONObject();
		for (Map.Entry<String, String> e : requests.entrySet()) r.put(e.getKey(), e.getValue());
		x.put(key("friends.req"), r.toString());
		JSONArray out = new JSONArray();
		for (String id : outgoing) out.put(id);
		x.put(key("friends.out"), out.toString());
		JSONObject ol = new JSONObject();
		for (String id : outgoing) if (sentNames.containsKey(id)) ol.put(id, sentNames.get(id));
		x.put(key("friends.outl"), ol.toString());
		JSONObject on = new JSONObject();
		for (Map.Entry<String, Long> e : outgoingNames.entrySet()) on.put(e.getKey(), e.getValue());
		x.put(key("friends.outn"), on.toString());
		JSONObject dc = new JSONObject();
		for (Map.Entry<String, Long> e : declined.entrySet()) dc.put(e.getKey(), e.getValue());
		x.put(key("friends.declined"), dc.toString());
		JSONArray sn = new JSONArray();
		for (String id : seen) sn.put(id);
		x.put(key("friends.seen"), sn.toString());
		x.put(key("friends.last"), Long.toString(lastInbox));
		x.put(key("friends.feed"), writeHistory(feed));
		x.put(key("friends.flast"), Long.toString(lastFeed));
		JSONArray nt = new JSONArray();
		for (Note n : notes) {
			JSONObject j = new JSONObject().put("y", n.type).put("x", n.text).put("t", n.time).put("r", n.read);
			if (n.friend != null) j.put("f", n.friend);
			nt.put(j);
		}
		x.put(key("friends.notes"), nt.toString());
		dirty = false;
	}

	// ---- connection ----------------------------------------------------------------------

	@Override
	public void onEnable() {
		if (loaded) start();
	}

	@Override
	public void onDisable() {
		if (started) publishStatus(false);
		PlatformRuntime.bcNetClose("in");
		PlatformRuntime.bcNetClose("st");
		PlatformRuntime.bcNetClose("fd");
		if (started) publishHere(false);
		PlatformRuntime.bcNetClose("on");
		started = false;
	}

	private void start() {
		started = true;
		connectAt = System.currentTimeMillis();
		inState = -1;
		String since = lastInbox > 0 ? Long.toString(lastInbox) : "12h";
		String nk = nameKey(myName());
		PlatformRuntime.bcNetOpen("in", server + "/bcf-i-" + myId + (nk != null ? ",bcf-n-" + nk : "") + "/sse?since=" + since);
		repostNameRequests();
		subscribeStatus();
		publishStatus(true);
		online.clear();
		PlatformRuntime.bcNetOpen("on", server + "/bcf-online/sse?since=10m");
		publishHere(true);
	}

	private void subscribeStatus() {
		subscribeFeed();
		if (friends.isEmpty()) {
			PlatformRuntime.bcNetClose("st");
			return;
		}
		StringBuilder sb = new StringBuilder();
		for (String id : friends.keySet()) sb.append(sb.length() > 0 ? "," : "").append("bcf-s-").append(id);
		PlatformRuntime.bcNetOpen("st", server + "/" + sb + "/sse?since=30m");
	}

	/** Your feed topic (likes on your posts arrive there) and every friend's. */
	private void subscribeFeed() {
		StringBuilder sb = new StringBuilder("bcf-f-" + myId);
		for (String id : friends.keySet()) sb.append(",bcf-f-").append(id);
		String since = lastFeed > 0 ? Long.toString(lastFeed) : "12h";
		PlatformRuntime.bcNetOpen("fd", server + "/" + sb + "/sse?since=" + since);
	}

	/** The server we're playing on, as friends see it ("" in singleplayer / menus). */
	public String mySrv() {
		ServerData sd = mc.getCurrentServerData();
		if (sd == null || mc.world == null || mc.isSingleplayer()) return "";
		return niceServer(sd.serverIP);
	}

	public static String niceServer(String ip) {
		if (ip == null) return "";
		String s = ip.toLowerCase().trim();
		int p = s.indexOf("://");
		if (p >= 0) s = s.substring(p + 3);
		while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
		return s;
	}

	private JSONObject statusJson(boolean on) {
		JSONObject o = new JSONObject();
		o.put("t", "st");
		o.put("n", myName());
		o.put("on", on);
		o.put("srv", on && shareServer.getValBoolean() ? mySrv() : "");
		if (on && !myStatus.isEmpty()) o.put("tx", myStatus);
		if (on) o.put("sk", mySkin());
		return o;
	}

	/** Tells everyone signed in that you are (or aren't any more). */
	private void publishHere(boolean on) {
		lastHere = System.currentTimeMillis();
		if (on && !listed.getValBoolean()) return;
		JSONObject o = new JSONObject().put("t", on ? "here" : "bye").put("from", myId).put("n", myName());
		if (on) o.put("sk", mySkin());
		PlatformRuntime.bcNetPost(server + "/bcf-online", o.toString());
	}

	private void presence(JSONObject p, long time) {
		String id = parseCode(p.optString("from"));
		if (id == null || id.equals(myId)) return;
		String t = p.optString("t");
		Friend pf = people.get(id);
		if (t.equals("bye")) {
			online.remove(id);
			if (pf != null) pf.online = false;
			return;
		}
		if (!t.equals("here") || System.currentTimeMillis() - time > HERE_STALE) return;
		String name = clean(p.optString("n"), 16);
		if (name.isEmpty()) return;
		Presence pr = online.get(id);
		if (pr == null) online.put(id, pr = new Presence());
		pr.id = id;
		pr.name = name;
		pr.seen = Math.max(pr.seen, time);
		pr.skin = readSkin(p);
		Friend fr = friends.get(id);
		if (fr != null && pr.skin != -2) fr.skin = pr.skin;
		if (pf != null) {
			pf.skin = pr.skin;
			pf.online = true;
			pf.seen = pr.seen;
			pf.name = name;
		}
	}

	/** Online players who aren't your friends, by name. */
	public List<Presence> onlineOthers() {
		List<Presence> out = new ArrayList<Presence>();
		long now = System.currentTimeMillis();
		for (Presence pr : online.values()) {
			if (now - pr.seen < HERE_STALE && !friends.containsKey(pr.id)) out.add(pr);
		}
		java.util.Collections.sort(out, new java.util.Comparator<Presence>() {
			public int compare(Presence a, Presence b) {
				return a.name.compareToIgnoreCase(b.name);
			}
		});
		return out;
	}

	public boolean isOnlineNow(String id) {
		Presence pr = online.get(id);
		return pr != null && System.currentTimeMillis() - pr.seen < HERE_STALE;
	}

	/** The chat with someone who isn't your friend (made if needed). */
	public Friend person(String id, String name) {
		Friend pf = people.get(id);
		if (pf == null) {
			people.put(id, pf = new Friend(id, name));
			Presence pr = online.get(id);
			if (pr != null) {
				pf.online = true;
				pf.seen = pr.seen;
			}
			dirty = true;
		}
		return pf;
	}

	public void closePerson(String id) {
		if (people.remove(id) != null) {
			Borealis.instance.extra.remove(key("friends.phist." + id));
			dirty = true;
		}
	}

	private void publishStatus(boolean on) {
		lastBeat = System.currentTimeMillis();
		PlatformRuntime.bcNetPost(server + "/bcf-s-" + myId, statusJson(on).toString());
		// sent by the browser itself when the tab closes
		PlatformRuntime.bcNetGoodbye(server + "/bcf-s-" + myId, statusJson(false).toString());
	}

	private void sendTo(String id, JSONObject o) {
		o.put("from", myId);
		o.put("n", myName());
		PlatformRuntime.bcNetPost(server + "/bcf-i-" + id, o.toString());
	}

	@Override
	public void onUpdate() {
		if (!borealis.client.util.Accounts.signedIn()) return; // Friends belong to an account
		if (!loaded && Borealis.instance != null && Borealis.instance.extra != null) load(); // fresh profile
		if (!loaded) return;
		if (!started) start();
		// a mouse button as the panel key (keyboard keys go through Borealis.onKey)
		int pk = panelKey();
		boolean pd = pk < 0 && Setting.isDown(pk);
		if (pd && !panelBindWasDown && mc.currentScreen == null) {
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiFriends(null);
		}
		panelBindWasDown = pd;
		int st = PlatformRuntime.bcNetState("in");
		if (st != inState) {
			if (st == 2 && System.currentTimeMillis() - connectAt > 4000) Notifications.push("Friends", "Can't reach " + server, false);
			inState = st;
		}
		for (int i = 0; i < 30; i++) {
			String ev = PlatformRuntime.bcNetPoll();
			if (ev == null) break;
			try {
				handle(new JSONObject(ev));
			} catch (RuntimeException e) {
				// ignore anything malformed
			}
		}
		String srv = mySrv();
		if (!srv.equals(lastSrv)) {
			lastSrv = srv;
			publishStatus(true);
			if (!srv.isEmpty() && joinAlerts.getValBoolean()) {
				for (Friend f : friends.values()) {
					if (f.isOnline() && srv.equals(f.srv)) alert(f.id, "§a§lFriend: §f" + f.name + " §ais on this server");
				}
			}
		} else if (System.currentTimeMillis() - lastBeat > HEARTBEAT) {
			publishStatus(true);
		}
		if (System.currentTimeMillis() - lastHere > HERE_EVERY) publishHere(true);
		if (!outgoingNames.isEmpty() && System.currentTimeMillis() - lastRepost > REPOST_EVERY) repostNameRequests();
		loadPictures();
		pollConfigs();
		retryNeeds();
		if (dirty) save();
	}

	// ---- incoming ------------------------------------------------------------------------

	private void handle(JSONObject ev) {
		String k = ev.optString("k");
		if (k.equals("err")) {
			int s = ev.optInt("s");
			Notifications.push("Friends", s == 429 ? "Too many messages, slow down" : "Couldn't send (" + s + ")", false);
			return;
		}
		if (k.equals("up")) {
			String a = ev.has("a") && !ev.isNull("a") ? ev.getString("a") : null;
			if (!reupDone(ev.optString("tag"), a)) finishUpload(ev.optString("tag"), a);
			return;
		}
		if (k.equals("gone")) {
			missing(ev.optString("u"));
			return;
		}
		String id = ev.optString("id");
		if (!id.isEmpty()) {
			if (!seen.add(id)) return;
			while (seen.size() > 300) {
				Iterator<String> it = seen.iterator();
				it.next();
				it.remove();
			}
		}
		long time = ev.optLong("time") * 1000L;
		String topic = ev.optString("topic");
		JSONObject p;
		try {
			p = new JSONObject(ev.optString("m"));
		} catch (RuntimeException e) {
			return;
		}
		String pic = ev.has("a") && !ev.isNull("a") ? ev.getString("a") : null;
		if (topic.equals("bcf-online")) {
			presence(p, time);
		} else if (topic.startsWith("bcf-s-")) {
			status(topic.substring(6), p, time);
		} else if (topic.startsWith("bcf-f-")) {
			if (k.equals("fd")) {
				lastFeed = Math.max(lastFeed, time / 1000L);
				dirty = true;
			}
			feedEvent(topic.substring(6), p, time);
		} else if (topic.startsWith("bcf-n-")) { // a friend request sent by name: nothing else is taken from here
			if (k.equals("in")) {
				lastInbox = Math.max(lastInbox, time / 1000L);
				dirty = true;
			}
			String nk = nameKey(myName());
			if ("req".equals(p.optString("t")) && nk != null && topic.equals("bcf-n-" + nk)) inbox(p, null, time);
		} else if (topic.startsWith("bcf-i-")) {
			if (k.equals("in")) {
				lastInbox = Math.max(lastInbox, time / 1000L);
				dirty = true;
			}
			inbox(p, pic, time);
		} else if (topic.startsWith("bcc1-")) {
			borealis.client.module.render.Cosmetics.onShared(p); // cosmetics of Borealis players on this server
		}
	}

	private void status(String id, JSONObject p, long time) {
		Friend f = friends.get(id);
		if (f == null || time < f.seen) return;
		String name = clean(p.optString("n"), 16);
		if (!name.isEmpty() && !name.equals(f.name)) {
			f.name = name;
			dirty = true;
		}
		boolean wasOnline = f.isOnline();
		String prev = f.srv;
		f.online = p.optBoolean("on");
		f.status = clean(p.optString("tx"), 40);
		f.srv = f.online ? clean(p.optString("srv"), 80) : "";
		f.seen = time;
		if (readSkin(p) != -2) {
			if (f.skin != readSkin(p)) dirty = true;
			f.skin = readSkin(p);
		}
		boolean fresh = time > connectAt - 15000;
		if (!fresh) return;
		String mine = mySrv();
		if (joinAlerts.getValBoolean() && !f.srv.isEmpty() && f.srv.equals(mine) && !f.srv.equals(prev)) {
			alert(f.id, "§a§lFriend: §f" + f.name + " §ajoined the server");
		} else if (f.isOnline() && !wasOnline) {
			notify("on", f.id, "Friends", f.name + (f.srv.isEmpty() ? " is online" : " is online, on " + f.srv), onlineAlerts.getValBoolean());
		} else if (!f.isOnline() && wasOnline) {
			notify("off", f.id, "Friends", f.name + " went offline", onlineAlerts.getValBoolean());
		}
	}

	private void inbox(JSONObject p, String pic, long time) {
		String t = p.optString("t"), from = parseCode(p.optString("from"));
		if (from == null || from.equals(myId)) return;
		String name = clean(p.optString("n"), 16);
		if (name.isEmpty()) name = from.toUpperCase();
		Friend f = friends.get(from);
		if (t.equals("req")) {
			Long dec = declined.get(from);
			if (dec != null && System.currentTimeMillis() - dec < NAME_REQ_DAYS && f == null) return; // you ignored them
			if (f != null || outgoing.contains(from) || removeOutgoingName(name)) { // already friends, or both asked: become friends
				makeFriend(from, name);
				sendTo(from, new JSONObject().put("t", "acc"));
			} else if (!requests.containsKey(from) && requests.size() < 30) {
				requests.put(from, name);
				notify("req", from, "Friend request", name + " wants to be friends", requestAlerts.getValBoolean());
			}
			dirty = true;
		} else if (t.equals("acc")) {
			if (outgoing.remove(from) | removeOutgoingName(name) || f != null) {
				makeFriend(from, name);
				notify("acc", from, "Friends", name + " accepted your friend request", requestAlerts.getValBoolean());
			}
		} else if (t.equals("rm")) {
			if (friends.remove(from) != null) {
				subscribeStatus();
				dirty = true;
			}
		} else if (t.equals("msg") && f == null) { // someone who isn't your friend
			if (!anyone.getValBoolean()) return;
			Msg m = readMsg(p, pic, time);
			if (m != null) receive(person(from, name), m, time);
		} else if (t.equals("msg") && f != null) {
			Msg m = readMsg(p, pic, time);
			if (m != null) receive(f, m, time);
		} else if (t.equals("gmsg") || t.equals("gsys")) {
			Group g = groupFor(p, from, f != null);
			if (g == null) return;
			if (t.equals("gsys")) {
				String tx = clean(p.optString("m"), MAX_LEN);
				if (!tx.isEmpty()) sysLine(g, name + " " + tx, time);
				return;
			}
			Msg m = readMsg(p, pic, time);
			if (m == null) return;
			m.from = name;
			m.author = from;
			receive(g, m, time);
		} else if (t.equals("gleave")) {
			Group g = groups.get(parseCode(p.optString("g")));
			if (g != null && g.members.remove(from) != null) sysLine(g, name + " left the group", time);
		} else if (t.equals("need")) { // their copy expired before they saw it: send ours again
			reupload(from, p.optString("u"));
		} else if (t.equals("reup")) {
			replaced(from, p.optString("o"), p.optString("u"));
		} else if (t.equals("react") || t.equals("typ")) {
			Chat c = f != null ? f : people.get(from);
			if (p.has("g")) {
				Group g = groups.get(parseCode(p.optString("g")));
				c = g != null && g.members.containsKey(from) ? g : null;
			}
			if (c == null) return;
			if (t.equals("typ")) {
				if (time < System.currentTimeMillis() - 12000) return; // old, replayed after reconnecting
				c.typingUntil = System.currentTimeMillis() + 6000;
				c.typingName = name;
				return;
			}
			String to = p.optString("to"), e = p.optString("e");
			if (!e.isEmpty() && borealis.client.ui.Emoji.index(e.codePointAt(0)) < 0) return;
			for (Msg m : c.msgs) {
				if (to.equals(m.id)) {
					if (e.isEmpty()) m.reacts.remove(from);
					else m.reacts.put(from, e);
					dirty = true;
					break;
				}
			}
		}
	}

	private Msg readMsg(JSONObject p, String pic, long time) {
		Msg m = new Msg();
		m.id = parseCode(p.optString("mid"));
		m.text = clean(p.optString("m"), MAX_LEN);
		boolean img = p.optBoolean("img");
		String iu = p.optString("iu");
		if (!iu.isEmpty() && iu.startsWith(server + "/file/")) {
			m.img = iu;
			img = true;
		} else {
			m.img = img ? pic : null;
		}
		String vu = p.optString("vu");
		if (!vu.isEmpty() && vu.startsWith(server + "/file/")) {
			m.vid = vu;
			m.dur = Math.max(0, Math.min(600, p.optDouble("vd", 0)));
		}
		if (img && m.img == null) m.imgState = 3;
		String inv = clean(p.optString("inv"), 120);
		if (!inv.isEmpty()) {
			m.invite = inv;
			m.inviteName = clean(p.optString("invn"), 40);
		}
		String cfg = clean(p.optString("cfg"), 24);
		if (!cfg.isEmpty()) {
			m.cfgName = cfg;
			String cu = p.optString("cu");
			m.cfgUrl = !cu.isEmpty() && cu.startsWith(server + "/file/") ? cu : pic;
			m.img = null;
			if (m.cfgUrl == null) m.cfgState = 3;
			img = false;
		}
		m.time = time;
		if (m.text.isEmpty() && !img && m.vid == null && m.invite == null && m.cfgName == null) return null;
		return m;
	}

	/** The group a group packet belongs to; made when a friend adds you to a new one. */
	private Group groupFor(JSONObject p, String from, boolean fromFriend) {
		String gid = parseCode(p.optString("g"));
		if (gid == null) return null;
		Group g = groups.get(gid);
		JSONObject mem = p.optJSONObject("mem");
		if (g == null) {
			if (!fromFriend || mem == null || !mem.has(myId) || groups.size() >= 30) return null;
			g = new Group(gid, "Group");
			groups.put(gid, g);
			notify("group", gid, "Friends", clean(p.optString("n"), 16) + " added you to a group", requestAlerts.getValBoolean());
		} else if (!g.members.containsKey(from)) {
			return null; // not in this group
		}
		String gn = clean(p.optString("gn"), 24);
		if (!gn.isEmpty()) g.name = gn;
		if (mem != null && mem.has(myId)) {
			g.members.clear();
			for (String k : mem.keySet()) {
				String id = parseCode(k);
				if (id != null && g.members.size() < GROUP_MAX) g.members.put(id, clean(mem.optString(k), 16));
			}
		}
		dirty = true;
		return g;
	}

	private void sysLine(Chat c, String text, long time) {
		Msg m = new Msg();
		m.sys = true;
		m.text = text;
		m.time = time;
		c.msgs.add(m);
		dirty = true;
	}

	private void receive(Chat c, Msg m, long time) {
		keep(m);
		c.msgs.add(m);
		c.typingUntil = 0;
		if (!c.id.equals(viewing)) c.unread++;
		dirty = true;
		if (time > connectAt - 15000 || !c.id.equals(viewing)) notifyMessage(c, m);
	}

	private static String preview(Msg m) {
		if (m.invite != null) return "invited you to " + (m.inviteName == null || m.inviteName.isEmpty() ? m.invite : m.inviteName);
		if (m.cfgName != null) return "sent you a config: " + m.cfgName;
		if (m.vid != null) return m.text.isEmpty() ? "sent a clip" : m.text;
		return m.text.isEmpty() ? "sent a picture" : m.text;
	}

	private void notifyMessage(Chat c, Msg m) {
		if (c.id.equals(viewing)) return;
		String body = preview(m);
		if (c.isGroup()) {
			if (chatLines.getValBoolean()) chatLine("§d[" + c.name + "] §f" + m.from + "§7: §f" + body);
			notify("msg", c.id, c.name, m.from + ": " + body, popups.getValBoolean());
		} else {
			if (chatLines.getValBoolean()) chatLine("§d[Friend] §f" + c.name + "§7: §f" + body);
			notify("msg", c.id, c.name, body, popups.getValBoolean());
		}
	}

	private void ping() {
		if (sound.getValBoolean() && !borealis.client.ui.UiSound.chime() && mc.player != null) mc.player.playSound(SoundEvents.BLOCK_NOTE_PLING, 0.6F, 1.8F);
	}

	/**
	 * Everything friends-related that the player should hear about goes through here:
	 * it's added to the panel's notification list and, if that kind is switched on,
	 * shown as a popup, sent as a desktop notification while the tab is in the
	 * background, and pinged.
	 */
	private void notify(String type, String friend, String title, String body, boolean show) {
		Note n = new Note();
		n.type = type;
		n.friend = friend;
		n.text = type.equals("msg") ? title + ": " + body : body;
		n.time = System.currentTimeMillis();
		n.read = type.equals("msg") && friend != null && friend.equals(viewing);
		notes.add(n);
		while (notes.size() > 60) notes.remove(0);
		dirty = true;
		if (!show) return;
		Notifications.push(title, body, !type.equals("off"));
		if (desktop.getValBoolean()) PlatformRuntime.bcNotify(title, body);
		if (!type.equals("off")) ping();
	}

	public int unreadNotes() {
		int n = 0;
		for (Note x : notes) if (!x.read) n++;
		return n;
	}

	public void readAllNotes() {
		for (Note x : notes) x.read = true;
		dirty = true;
	}

	public void clearNotes() {
		notes.clear();
		dirty = true;
	}

	/** "granted", "denied", "default" or "unsupported". */
	public static String desktopState() {
		return PlatformRuntime.bcNotifyState();
	}

	public static void askDesktopPermission() {
		PlatformRuntime.bcNotifyAsk();
	}

	/** Small "new" badge while the panel is closed. */
	@Override
	public void onRender2D() {
		if (!badge.getValBoolean() || mc.currentScreen != null || mc.gameSettings.showDebugInfo) return;
		int n = unreadNotes();
		if (n == 0) return;
		net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
		String key = Setting.keyName(panelKey());
		String s = n + " new  -  " + key + " to open";
		float w = borealis.client.ui.Render2D.widthF(s) * 0.75F + 20;
		float x = sr.getScaledWidth() - w - 6, y = sr.getScaledHeight() * 0.32F;
		float pulse = 0.75F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 300.0);
		borealis.client.ui.Render2D.roundedRect(x, y, w, 13, 6, 0xD0101218);
		borealis.client.ui.Render2D.circle(x + 8, y + 6.5F, 2.8F,
				borealis.client.ui.Render2D.alpha(borealis.client.ui.Theme.accent(), pulse));
		borealis.client.ui.Render2D.textScaled(s, x + 14, y + 3.5F, 0.75F, 0xFFECEDF2);
	}

	private void alert(String friend, String line) {
		chatLine(line);
		notify("join", friend, "Friends", borealis.client.util.GuiUtil.strip(line), true);
	}

	private void chatLine(String line) {
		if (mc.player != null && mc.ingameGUI != null) mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString(line));
	}

	/** Strips colour codes and control characters so nobody can fake system messages. */
	public static String clean(String s, int max) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length() && sb.length() < max; i++) {
			char c = s.charAt(i);
			if (c == '§') {
				i++;
				continue;
			}
			if (c >= ' ' && c != 127) sb.append(c);
		}
		return sb.toString().trim();
	}

	// ---- actions (from the panel and commands) -------------------------------------------

	private void makeFriend(String id, String name) {
		requests.remove(id);
		outgoing.remove(id);
		Friend f = friends.get(id);
		if (f == null && people.containsKey(id)) { // you were already chatting: keep the chat
			f = people.remove(id);
			f.name = name;
			friends.put(id, f);
			Borealis.instance.extra.remove(key("friends.phist." + id));
			subscribeStatus();
			publishStatus(true);
		}
		if (f == null) {
			friends.put(id, f = new Friend(id, name));
			subscribeStatus();
			publishStatus(true); // so they see us online straight away
		} else {
			f.name = name;
		}
		dirty = true;
	}

	/** Sends a friend request to a name (or an old Name#CODE). Returns a message for the user. */
	public String add(String who) {
		who = who == null ? "" : who.trim();
		if (who.startsWith("@")) who = who.substring(1).trim();
		if (who.isEmpty()) return "Type their name";
		String id = null;
		if (who.indexOf('#') < 0) { // a name
			if (who.equalsIgnoreCase(myName())) return "That's you";
			for (Friend fr : friends.values()) if (fr.name.equalsIgnoreCase(who)) return "You're already friends with " + fr.name;
			for (Map.Entry<String, String> e : requests.entrySet()) {
				if (e.getValue().equalsIgnoreCase(who)) {
					accept(e.getKey());
					return "Accepted " + e.getValue() + "'s request";
				}
			}
			List<Presence> match = new ArrayList<Presence>();
			for (Presence pr : onlineOthers()) if (pr.name.equalsIgnoreCase(who)) match.add(pr);
			if (match.size() == 1) id = match.get(0).id;
			else { // not online (or more than one): ask by name; whoever has that name gets it
				String nk = nameKey(who);
				if (nk == null || nk.length() < 3) return "That doesn't look like a name";
				for (String n : outgoingNames.keySet()) if (n.equalsIgnoreCase(who)) return "Already asked " + n + ". Waiting for them";
				outgoingNames.put(who, System.currentTimeMillis());
				postNameRequest(who);
				dirty = true;
				return match.size() > 1 ? "Request sent to everyone called " + who
						: "Request sent to " + who + ". They'll get it when they're next on Borealis";
			}
		}
		if (id == null) id = parseCode(who);
		if (id == null) return "That doesn't look like a name";
		if (id.equals(myId)) return "That's you";
		if (friends.containsKey(id)) return "Already friends";
		if (requests.containsKey(id)) {
			accept(id);
			return "Accepted their request";
		}
		outgoing.add(id);
		sendTo(id, new JSONObject().put("t", "req"));
		dirty = true;
		Presence pr = online.get(id);
		String label = pr != null ? pr.name : who.indexOf('#') > 0 ? clean(who.substring(0, who.indexOf('#')), 16) : "";
		if (!label.isEmpty()) sentNames.put(id, label);
		return "Friend request sent" + (label.isEmpty() ? "" : " to " + label);
	}

	private void postNameRequest(String name) {
		String nk = nameKey(name);
		if (nk == null) return;
		JSONObject o = new JSONObject().put("t", "req").put("from", myId).put("n", myName()).put("to", name);
		PlatformRuntime.bcNetPost(server + "/bcf-n-" + nk, o.toString());
	}

	/** Sends waiting name requests again (the relay forgets them after about 12 hours); drops week-old ones. */
	private void repostNameRequests() {
		lastRepost = System.currentTimeMillis();
		Iterator<Map.Entry<String, Long>> it = outgoingNames.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<String, Long> e = it.next();
			if (lastRepost - e.getValue() > NAME_REQ_DAYS) {
				it.remove();
				dirty = true;
			} else {
				postNameRequest(e.getKey());
			}
		}
		Iterator<Map.Entry<String, Long>> dt = declined.entrySet().iterator();
		while (dt.hasNext()) if (lastRepost - dt.next().getValue() > NAME_REQ_DAYS) dt.remove();
	}

	/** True if we had asked this name (and forgets it). */
	private boolean removeOutgoingName(String name) {
		for (String n : outgoingNames.keySet()) {
			if (n.equalsIgnoreCase(name)) {
				outgoingNames.remove(n);
				dirty = true;
				return true;
			}
		}
		return false;
	}

	public void cancelNameRequest(String name) {
		if (outgoingNames.remove(name) != null) dirty = true;
	}

	public void accept(String id) {
		String name = requests.get(id);
		if (name == null) return;
		makeFriend(id, name);
		sendTo(id, new JSONObject().put("t", "acc"));
	}

	public void decline(String id) {
		requests.remove(id);
		declined.put(id, System.currentTimeMillis());
		dirty = true;
	}

	public void cancelRequest(String id) {
		outgoing.remove(id);
		dirty = true;
	}

	public void remove(String id) {
		if (friends.remove(id) == null) return;
		Borealis.instance.extra.remove(key("friends.hist." + id));
		sendTo(id, new JSONObject().put("t", "rm"));
		subscribeStatus();
		dirty = true;
	}

	private long lastSend;

	/** Posts from you and your friends (newest last), shown in the Friends panel's Feed. */
	public final Chat feed = new Chat("feed", "Feed");
	public static final int POST_LEN = 280;
	private long lastFeed, lastPost;

	/** The friend or group with this id ("feed" for the feed). */
	public Chat chat(String id) {
		if (id == null) return null;
		if (id.equals(feed.id)) return feed;
		Chat c = friends.get(id);
		if (c == null) c = groups.get(id);
		return c != null ? c : people.get(id);
	}

	private static JSONObject memJson(Group g) {
		JSONObject o = new JSONObject();
		for (Map.Entry<String, String> e : g.members.entrySet()) o.put(e.getKey(), e.getValue());
		return o;
	}

	/** Start of a packet for a chat: group packets say which group (and who's in it). */
	private JSONObject packet(Chat c, String t, boolean full) {
		if (!c.isGroup()) return new JSONObject().put("t", t);
		Group g = (Group) c;
		JSONObject o = new JSONObject().put("t", t.equals("msg") ? "gmsg" : t).put("g", g.id);
		if (full) o.put("gn", g.name).put("mem", memJson(g));
		return o;
	}

	private void deliver(Chat c, JSONObject o) {
		if (c.isGroup()) {
			for (String id : ((Group) c).members.keySet()) if (!id.equals(myId)) sendTo(id, o);
		} else {
			sendTo(c.id, o);
		}
	}

	private Msg mine(Chat c) {
		Msg m = new Msg();
		m.me = true;
		m.id = newId();
		m.time = System.currentTimeMillis();
		c.msgs.add(m);
		c.unread = 0;
		dirty = true;
		return m;
	}

	/** Sends a text message. Returns an error for the user, or null. */
	public String send(Chat c, String text) {
		text = borealis.client.ui.Emoji.shortcodes(clean(text, MAX_LEN));
		if (text.isEmpty()) return null;
		long now = System.currentTimeMillis();
		if (now - lastSend < 700) return "Slow down a little";
		lastSend = now;
		Msg m = mine(c);
		m.text = text;
		deliver(c, packet(c, "msg", true).put("m", text).put("mid", m.id));
		lastTyping = 0;
		return null;
	}

	/** Sends a picture (any image file; it's shrunk before uploading). */
	public String sendPicture(Chat c, byte[] data) {
		if (data == null || data.length == 0) return "Couldn't read that file";
		if (data.length > 12 * 1024 * 1024) return "That picture is too big (12 MB max)";
		Msg m = mine(c);
		m.tag = Long.toString(m.time, 36) + (int) (Math.random() * 1000);
		if (c.isGroup()) { // upload once, then send everyone the link
			JSONObject o = new JSONObject().put("t", "pic").put("from", myId);
			PlatformRuntime.bcNetUpload(server + "/bcf-p-" + myId, o.toString(), m.tag, data);
		} else {
			JSONObject o = new JSONObject().put("t", "msg").put("m", "").put("img", true).put("mid", m.id).put("from", myId).put("n", myName());
			PlatformRuntime.bcNetUpload(server + "/bcf-i-" + c.id, o.toString(), m.tag, data);
		}
		return null;
	}

	/** Every chat: friends, groups, people and the feed. */
	private List<Chat> allChats() {
		List<Chat> all = new ArrayList<Chat>(friends.values());
		all.addAll(groups.values());
		all.addAll(people.values());
		all.add(feed);
		return all;
	}

	private void finishUpload(String tag, String url) {
		List<Chat> all = allChats();
		for (Chat c : all) {
			for (Msg m : c.msgs) {
				if (tag.equals(m.tag) && m.clipId != 0 && m.upStage == 1) { // a clip's picture: now the video
					m.img = url;
					m.upStage = 2;
					PlatformRuntime.bcClipUpload(server + "/bcf-p-" + myId, "{\"t\":\"clip\"}", m.tag, m.clipId, false);
					return;
				}
				if (tag.equals(m.tag) && m.clipId != 0 && m.upStage == 2) { // the clip's video
					m.tag = null;
					m.upStage = 0;
					m.vid = url;
					if (url == null) {
						if (c == feed) {
							feed.msgs.remove(m); // safe: we return straight away
							Notifications.push("Feed", "Couldn't post the clip (too big, or the relay is busy)", false);
						} else {
							m.text = "(clip failed to send)";
						}
						m.img = null;
					} else if (c == feed) {
						publishPost(m);
					} else {
						JSONObject o = packet(c, "msg", true).put("m", m.text).put("vu", url).put("vd", m.dur).put("mid", m.id);
						if (m.img != null) o.put("img", true).put("iu", m.img);
						deliver(c, o);
					}
					dirty = true;
					return;
				}
				if (tag.equals(m.tag) && c == feed) { // a post's picture
					m.tag = null;
					m.img = url;
					if (url == null) {
						feed.msgs.remove(m); // safe: we return straight away
						Notifications.push("Feed", "Couldn't post the picture", false);
					} else {
						publishPost(m);
					}
					dirty = true;
					return;
				}
				if (tag.equals(m.tag) && m.cfgName != null) { // a config we sent
					m.tag = null;
					m.cfgUrl = url;
					if (url == null) m.cfgState = 3;
					else if (c.isGroup()) deliver(c, packet(c, "msg", true).put("m", "").put("cfg", m.cfgName).put("cu", url).put("mid", m.id));
					dirty = true;
					return;
				}
				if (tag.equals(m.tag)) {
					m.tag = null;
					m.img = url;
					if (url == null) {
						m.imgState = 3;
						m.text = "(picture failed to send)";
					} else if (c.isGroup()) {
						deliver(c, packet(c, "msg", true).put("m", "").put("img", true).put("iu", url).put("mid", m.id));
					}
					dirty = true;
					return;
				}
			}
		}
	}

	/** Sends one of your saved configs. Returns a message for the user. */
	public String sendConfig(Chat c, String name) {
		String text = Borealis.instance.config.profileText(name);
		if (text == null) return "Couldn't find the config " + name;
		long now = System.currentTimeMillis();
		if (now - lastSend < 700) return "Slow down a little";
		lastSend = now;
		byte[] data = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		Msg m = mine(c);
		m.cfgName = clean(name, 24);
		m.tag = Long.toString(m.time, 36) + (int) (Math.random() * 1000);
		String file = "borealis-config-" + m.cfgName + ".txt";
		if (c.isGroup()) { // upload once, then send everyone the link
			JSONObject o = new JSONObject().put("t", "pic").put("from", myId);
			PlatformRuntime.bcNetUploadFile(server + "/bcf-p-" + myId, o.toString(), m.tag, data, file);
		} else {
			JSONObject o = new JSONObject().put("t", "msg").put("m", "").put("cfg", m.cfgName).put("mid", m.id).put("from", myId).put("n", myName());
			PlatformRuntime.bcNetUploadFile(server + "/bcf-i-" + c.id, o.toString(), m.tag, data, file);
		}
		return "Sending " + m.cfgName + "...";
	}

	/** Downloads a config a friend sent and adds it to your configs (see {@link #pollConfigs}). */
	public void addConfig(Msg m) {
		if (m.cfgUrl == null || m.cfgState == 1 || m.cfgState == 2) return;
		m.cfgState = 1;
		PlatformRuntime.bcNetFetch(m.cfgUrl);
	}

	private void pollConfigs() {
		List<Chat> all = allChats();
		for (Chat c : all) {
			for (Msg m : c.msgs) {
				if (m.cfgState != 1 || m.cfgUrl == null) continue;
				int st = PlatformRuntime.bcNetFetchState(m.cfgUrl);
				if (st == 0) continue;
				byte[] data = st == 1 ? PlatformRuntime.bcNetTake(m.cfgUrl) : null;
				String saved = data == null ? null
						: Borealis.instance.config.addConfigText(m.cfgName, new String(data, java.nio.charset.StandardCharsets.UTF_8));
				if (saved == null) {
					m.cfgState = 3; // the relay only keeps files a few hours, and we had no copy
					boolean asked = missing(m.cfgUrl);
					Notifications.push("Friends", asked ? "That config expired: asked for it again, try once they're online" : "That config has expired: ask for it again", false);
				} else {
					m.cfgState = 2;
					m.cfgSaved = saved;
					Notifications.push("Configs", "Added " + saved + " to your configs", true);
				}
				dirty = true;
			}
		}
	}

	/** Sends an invite to the server you're on. Returns a message for the user. */
	public String invite(Chat c) {
		ServerData sd = mc.getCurrentServerData();
		if (sd == null || mc.world == null || mc.isSingleplayer()) return "Join a server first, then invite friends to it";
		Msg m = mine(c);
		m.invite = sd.serverIP;
		m.inviteName = clean(sd.serverName == null ? "" : sd.serverName, 40);
		deliver(c, packet(c, "msg", true).put("m", "").put("inv", m.invite).put("invn", m.inviteName).put("mid", m.id));
		return "Invite sent";
	}

	/** Leaves the world you're in (if any) and connects to {@code address}. */
	public static void join(String address, String name) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		String a = address.trim();
		if (!a.contains("://")) a = (a.startsWith("localhost") || a.startsWith("127.") ? "ws://" : "wss://") + a;
		ServerData sd = new ServerData(name == null || name.isEmpty() ? a : name, a, false);
		final net.minecraft.client.gui.GuiScreen back = new net.minecraft.client.gui.GuiMultiplayer(new net.minecraft.client.gui.GuiMainMenu());
		final ServerData target = sd;
		// connects once it's shown, so leaving a singleplayer world can finish first
		net.minecraft.client.gui.GuiScreen next = new net.minecraft.client.gui.GuiScreen() {
			@Override
			public void initGui() {
				this.mc.displayGuiScreen(new net.minecraft.client.multiplayer.GuiConnecting(back, this.mc, target));
			}
		};
		if (mc.world != null) {
			boolean sp = mc.isIntegratedServerRunning();
			mc.world.sendQuittingDisconnectingPacket();
			mc.loadWorld((net.minecraft.client.multiplayer.WorldClient) null);
			if (sp) {
				mc.shutdownIntegratedServer(next);
				return;
			}
		}
		mc.displayGuiScreen(next);
	}

	/** Reacts to a message with an emoji (the same one again takes it back). */
	public void react(Chat c, Msg m, int emoji) {
		if (m.id == null || m.sys) return;
		String e = borealis.client.ui.Emoji.str(emoji);
		if (e.equals(m.reacts.get(myId))) {
			m.reacts.remove(myId);
			e = "";
		} else {
			m.reacts.put(myId, e);
		}
		dirty = true;
		deliver(c, packet(c, "react", false).put("to", m.id).put("e", e));
	}

	private long lastTyping;
	private String lastTypingChat;

	/** Called while you type: tells the chat you're typing (at most every 5 seconds). */
	public void typing(Chat c) {
		if (!typingSignal.getValBoolean() || c == feed) return;
		long now = System.currentTimeMillis();
		if (now - lastTyping < 5000 && c.id.equals(lastTypingChat)) return;
		if (c.isGroup() && ((Group) c).members.size() > 6) return; // too many messages
		lastTyping = now;
		lastTypingChat = c.id;
		deliver(c, packet(c, "typ", false));
	}

	/** Makes a group with these friends (ids). */
	public Group createGroup(String name, java.util.Collection<String> ids) {
		Group g = new Group(newId(), clean(name, 24).isEmpty() ? "Group" : clean(name, 24));
		g.members.put(myId, myName());
		for (String id : ids) {
			Friend f = friends.get(id);
			if (f != null && g.members.size() < GROUP_MAX) g.members.put(id, f.name);
		}
		groups.put(g.id, g);
		sysLine(g, "You made the group", System.currentTimeMillis());
		deliver(g, packet(g, "gsys", true).put("m", "made the group"));
		return g;
	}

	public String addToGroup(Group g, String friendId) {
		Friend f = friends.get(friendId);
		if (f == null) return "Not a friend";
		if (g.members.containsKey(friendId)) return f.name + " is already in it";
		if (g.members.size() >= GROUP_MAX) return "Groups can have " + GROUP_MAX + " people";
		g.members.put(friendId, f.name);
		sysLine(g, "You added " + f.name, System.currentTimeMillis());
		deliver(g, packet(g, "gsys", true).put("m", "added " + f.name));
		return "Added " + f.name;
	}

	public void renameGroup(Group g, String name) {
		name = clean(name, 24);
		if (name.isEmpty() || name.equals(g.name)) return;
		g.name = name;
		sysLine(g, "You renamed the group to " + name, System.currentTimeMillis());
		deliver(g, packet(g, "gsys", true).put("m", "renamed the group to " + name));
	}

	public void leaveGroup(Group g) {
		deliver(g, packet(g, "gleave", false));
		groups.remove(g.id);
		Borealis.instance.extra.remove(key("friends.ghist." + g.id));
		dirty = true;
	}

	public void setStatus(String text) {
		myStatus = clean(text, 40);
		dirty = true;
		publishStatus(true);
	}

	/** Is this player name one of your Borealis friends? */
	public boolean isFriendName(String name) {
		if (name == null) return false;
		for (Friend f : friends.values()) if (f.name.equalsIgnoreCase(name)) return true;
		return false;
	}

	/** Combat modules ask this so they leave your friends alone. */
	public static boolean protects(String name) {
		Friends f = INSTANCE;
		return f != null && f.isToggled() && f.noAttack.getValBoolean() && f.isFriendName(name);
	}

	@Override
	public void onRender3D(float pt) {
		if (!highlight.getValBoolean() || mc.world == null || friends.isEmpty()) return;
		borealis.client.util.RenderUtil.begin3D(2F, pt);
		for (net.minecraft.entity.player.EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || !isFriendName(p.getName())) continue;
			borealis.client.util.RenderUtil.box(borealis.client.util.RenderUtil.interpBox(p, pt).expandXyz(0.05), 0xFF3BD16F, false);
		}
		borealis.client.util.RenderUtil.flushBoxes();
		for (net.minecraft.entity.player.EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || !isFriendName(p.getName()) || p.isInvisible()) continue;
			double[] at = borealis.client.util.RenderUtil.interp(p, pt);
			borealis.client.util.RenderUtil.label("§a★ Friend", at[0], at[1] + p.height + 0.85, at[2]);
		}
		borealis.client.util.RenderUtil.end3D();
	}

	public void markRead(Chat f) {
		if (f.unread != 0) f.unread = 0;
		for (Note n : notes) {
			if (!n.read && (n.type.equals("msg") || f == feed) && f.id.equals(n.friend)) {
				n.read = true;
				dirty = true;
			}
		}
	}

	public int unreadTotal() {
		int n = requests.size();
		for (Friend f : friends.values()) n += f.unread;
		for (Group g : groups.values()) n += g.unread;
		for (Friend p : people.values()) n += p.unread;
		return n + feed.unread;
	}

	// ---- feed: posts to your friends -------------------------------------------------------
	//
	// Each player's posts go on their own feed topic (bcf-f-CODE), which their friends listen
	// to; pictures and clips are uploaded first (bcf-p-CODE) and the post links to them. Likes
	// go on the poster's feed topic, so everyone who sees the post sees the count. The relay
	// keeps things for about 12 hours; posts you've seen stay in your feed after that.

	private Msg findPost(String pid) {
		if (pid == null) return null;
		for (Msg m : feed.msgs) if (pid.equals(m.id)) return m;
		return null;
	}

	private void feedEvent(String owner, JSONObject p, long time) {
		String t = p.optString("t");
		boolean mine = owner.equals(myId);
		Friend fr = friends.get(owner);
		if (!mine && fr == null) return;
		String pid = parseCode(p.optString("pid"));
		if (t.equals("post")) {
			if (mine || pid == null || findPost(pid) != null) return; // ours are added when we post them
			Msg m = new Msg();
			m.id = pid;
			m.author = owner;
			m.from = fr.name;
			m.text = borealis.client.ui.Emoji.shortcodes(clean(p.optString("m"), POST_LEN));
			m.time = time;
			String iu = p.optString("iu"), vu = p.optString("vu");
			if (iu.startsWith(server + "/file/")) m.img = iu;
			if (vu.startsWith(server + "/file/")) {
				m.vid = vu;
				m.dur = Math.max(0, Math.min(600, p.optDouble("vd", 0)));
			}
			if (m.text.isEmpty() && m.img == null && m.vid == null) return;
			keep(m);
			int at = feed.msgs.size(); // keep the feed in time order
			while (at > 0 && feed.msgs.get(at - 1).time > time) at--;
			feed.msgs.add(at, m);
			while (feed.msgs.size() > 100) feed.msgs.remove(0);
			if (!feed.id.equals(viewing)) feed.unread++;
			dirty = true;
			if (time > connectAt - 15000) {
				String what = m.vid != null ? " posted a clip" : m.img != null ? " posted a picture" : " posted";
				String body = m.text.isEmpty() ? fr.name + what : fr.name + what + ": " + m.text;
				notify("post", feed.id, "Feed", body, popups.getValBoolean() && !feed.id.equals(viewing));
			}
		} else if (t.equals("like")) {
			Msg m = findPost(pid);
			String who = parseCode(p.optString("from"));
			if (m == null || who == null) return;
			if (mine ? !m.me : !owner.equals(m.author)) return; // likes only count on the poster's own feed
			String name = clean(p.optString("n"), 16);
			boolean on = p.optBoolean("on", true);
			if (on) {
				boolean fresh = !m.reacts.containsKey(who);
				m.reacts.put(who, name.isEmpty() ? who.toUpperCase() : name);
				if (fresh && m.me && !who.equals(myId) && time > connectAt - 15000) notify("like", feed.id, "Feed", m.reacts.get(who) + " liked your post", false);
			} else {
				m.reacts.remove(who);
			}
			dirty = true;
		} else if (t.equals("del") && !mine) {
			Msg m = findPost(pid);
			if (m != null && owner.equals(m.author)) {
				feed.msgs.remove(m);
				dirty = true;
			}
		}
	}

	private Msg newPost(String text) {
		Msg m = new Msg();
		m.me = true;
		m.id = newId();
		m.author = myId;
		m.from = myName();
		m.text = text;
		m.time = System.currentTimeMillis();
		feed.msgs.add(m);
		dirty = true;
		return m;
	}

	private void publishPost(Msg m) {
		JSONObject o = new JSONObject().put("t", "post").put("pid", m.id).put("n", myName()).put("m", m.text);
		if (m.img != null) o.put("iu", m.img);
		if (m.vid != null) o.put("vu", m.vid).put("vd", m.dur);
		PlatformRuntime.bcNetPost(server + "/bcf-f-" + myId, o.toString());
	}

	/**
	 * Posts to your friends' feed: text, plus a picture (file bytes) or one of your clips
	 * ({@code clipId} from the clip library). Returns a problem for the user, or null.
	 */
	public String post(String text, byte[] picture, double clipId, double clipDur, double clipSize) {
		text = borealis.client.ui.Emoji.shortcodes(clean(text == null ? "" : text, POST_LEN));
		if (text.isEmpty() && picture == null && clipId == 0) return "Write something, or add a picture or clip";
		if (friends.isEmpty()) return "Add a friend first: your posts go to your friends";
		if (clipId != 0 && clipSize > CLIP_MAX) return "That clip is too big to post (" + mb(clipSize) + ", 15 MB max): record a shorter one or use Low quality";
		if (picture != null && picture.length > 12 * 1024 * 1024) return "That picture is too big (12 MB max)";
		long now = System.currentTimeMillis();
		if (now - lastPost < 3000) return "Slow down a little";
		lastPost = now;
		Msg m = newPost(text);
		if (clipId != 0) {
			m.clipId = clipId;
			m.dur = clipDur;
			m.upStage = 1;
			m.tag = "c" + Long.toString(now, 36) + (int) (Math.random() * 1000);
			PlatformRuntime.bcClipUpload(server + "/bcf-p-" + myId, "{\"t\":\"clip\"}", m.tag, clipId, true);
		} else if (picture != null) {
			m.tag = "p" + Long.toString(now, 36) + (int) (Math.random() * 1000);
			PlatformRuntime.bcNetUpload(server + "/bcf-p-" + myId, "{\"t\":\"pic\"}", m.tag, picture);
		} else {
			publishPost(m);
		}
		return null;
	}

	public void deletePost(Msg m) {
		if (!m.me) return;
		feed.msgs.remove(m);
		dirty = true;
		if (m.tag == null) PlatformRuntime.bcNetPost(server + "/bcf-f-" + myId, new JSONObject().put("t", "del").put("pid", m.id).toString());
	}

	/** Likes a post, or takes the like back. */
	public void like(Msg m) {
		if (m.id == null || m.tag != null) return;
		boolean on = !m.reacts.containsKey(myId);
		if (on) m.reacts.put(myId, myName());
		else m.reacts.remove(myId);
		dirty = true;
		String owner = m.me ? myId : m.author;
		if (owner == null) return;
		PlatformRuntime.bcNetPost(server + "/bcf-f-" + owner,
				new JSONObject().put("t", "like").put("pid", m.id).put("on", on).put("from", myId).put("n", myName()).toString());
	}

	public String myId() {
		return myId;
	}

	/** ntfy.sh takes files up to 15 MB. */
	public static final double CLIP_MAX = 15 * 1000 * 1000 - 50000;

	public static String mb(double bytes) {
		return net.lax1dude.eaglercraft.HString.format("%.1f MB", bytes / 1000000.0);
	}

	/** Sends one of your clips in a chat. Returns a problem for the user, or null. */
	public String sendClip(Chat c, double clipId, double dur, double size) {
		if (c == null || c == feed) return null;
		if (size > CLIP_MAX) return "That clip is too big to send (" + mb(size) + ", 15 MB max): record a shorter one or use Low quality";
		long now = System.currentTimeMillis();
		if (now - lastSend < 700) return "Slow down a little";
		lastSend = now;
		Msg m = mine(c);
		m.clipId = clipId;
		m.dur = dur;
		m.upStage = 1;
		m.tag = "c" + Long.toString(now, 36) + (int) (Math.random() * 1000);
		PlatformRuntime.bcClipUpload(server + "/bcf-p-" + myId, "{\"t\":\"clip\"}", m.tag, clipId, true);
		return null;
	}

	// ---- media that never expires ---------------------------------------------------------
	// The relay drops files after a few hours. Everything sent or received is kept in this
	// browser (IndexedDB) as soon as it arrives. If a friend's copy expired before they got one,
	// they ask us ("need") and we upload our copy again ("reup" with the new link).

	/** url -> who sent it, for media we couldn't get. Asked again when they come online. */
	private final Map<String, String> needs = new LinkedHashMap<String, String>();
	private final Map<String, Long> askedAt = new HashMap<String, Long>();
	/** re-upload tag -> old url; old url -> who's waiting for it; old url -> new url. */
	private final Map<String, String> reups = new HashMap<String, String>();
	private final Map<String, Set<String>> waiting = new HashMap<String, Set<String>>();
	private final Map<String, String> reupNew = new HashMap<String, String>();
	private long lastNeedCheck;

	private void keep(Msg m) {
		if (m.img != null) PlatformRuntime.bcMediaKeep(m.img);
		if (m.cfgUrl != null) PlatformRuntime.bcMediaKeep(m.cfgUrl);
		if (m.vid != null) PlatformRuntime.bcMediaKeep(m.vid);
	}

	private boolean isMedia(Msg m, String url) {
		return url.equals(m.img) || url.equals(m.vid) || url.equals(m.cfgUrl);
	}

	/** Who sent us this picture / clip / config, or null. */
	private String senderOf(String url) {
		for (Chat c : allChats()) {
			for (Msg m : c.msgs) {
				if (m.me || !isMedia(m, url)) continue;
				if (m.author != null) return m.author;
				if (c != feed && !c.isGroup()) return c.id;
			}
		}
		return null;
	}

	/** We couldn't get something a friend sent: ask them for it. Returns false if we don't know who. */
	public boolean missing(String url) {
		if (url == null || url.isEmpty()) return false;
		String from = senderOf(url);
		if (from == null || from.equals(myId)) return false;
		needs.put(url, from);
		while (needs.size() > 60) {
			Iterator<String> it = needs.keySet().iterator();
			it.next();
			it.remove();
		}
		askFor(url, from);
		return true;
	}

	private void askFor(String url, String from) {
		Long last = askedAt.get(url);
		if (last != null && System.currentTimeMillis() - last < 90_000) return;
		askedAt.put(url, System.currentTimeMillis());
		sendTo(from, new JSONObject().put("t", "need").put("u", url));
	}

	private boolean reachable(String id) {
		Friend f = friends.get(id);
		return f != null ? f.isOnline() : isOnlineNow(id);
	}

	/** Asks again once the sender is online (they can only send it while their game is open). */
	private void retryNeeds() {
		if (needs.isEmpty() || System.currentTimeMillis() - lastNeedCheck < 15_000) return;
		lastNeedCheck = System.currentTimeMillis();
		for (Map.Entry<String, String> e : needs.entrySet()) if (reachable(e.getValue())) askFor(e.getKey(), e.getValue());
	}

	/** A friend asked for something we sent: upload our copy again. */
	private void reupload(String who, String url) {
		if (url == null || !url.startsWith(server + "/file/")) return;
		String done = reupNew.get(url);
		if (done != null) { // already sent again (someone else in the group asked)
			sendTo(who, new JSONObject().put("t", "reup").put("o", url).put("u", done));
			return;
		}
		boolean ours = false;
		for (Chat c : allChats()) for (Msg m : c.msgs) if (m.me && isMedia(m, url)) ours = true;
		if (!ours) return;
		Set<String> w = waiting.get(url);
		if (w != null) { // on its way
			w.add(who);
			return;
		}
		w = new HashSet<String>();
		w.add(who);
		waiting.put(url, w);
		String tag = "r" + Long.toString(System.currentTimeMillis(), 36) + (int) (Math.random() * 1000);
		reups.put(tag, url);
		PlatformRuntime.bcMediaReupload(url, server + "/bcf-p-" + myId, tag);
	}

	/** The result of {@link #reupload}. Returns false if the tag wasn't a re-upload. */
	private boolean reupDone(String tag, String url) {
		String old = reups.remove(tag);
		if (old == null) return false;
		Set<String> w = waiting.remove(old);
		if (url == null) return true; // we didn't keep a copy either (sent before this version)
		reupNew.put(old, url);
		replaceUrl(old, url);
		if (w != null) for (String who : w) sendTo(who, new JSONObject().put("t", "reup").put("o", old).put("u", url));
		return true;
	}

	/** A friend sent something again under a new link. */
	private void replaced(String from, String oldUrl, String url) {
		if (url == null || !url.startsWith(server + "/file/") || oldUrl.isEmpty()) return;
		if (!from.equals(senderOf(oldUrl))) return;
		needs.remove(oldUrl);
		replaceUrl(oldUrl, url);
	}

	private void replaceUrl(String oldUrl, String url) {
		for (Chat c : allChats()) {
			for (Msg m : c.msgs) {
				if (!isMedia(m, oldUrl)) continue;
				if (oldUrl.equals(m.img)) {
					m.img = url;
					if (m.imgState == 3) m.imgState = 0;
				}
				if (oldUrl.equals(m.vid)) m.vid = url;
				if (oldUrl.equals(m.cfgUrl)) {
					m.cfgUrl = url;
					if (m.cfgState == 3) m.cfgState = 0;
				}
				if (!m.me) keep(m);
				dirty = true;
			}
		}
	}

	// ---- pictures --------------------------------------------------------------------------

	private int textures;

	/** Downloads and decodes pictures the panel is showing, two at a time. */
	private void loadPictures() {
		List<Chat> all = allChats();
		for (Chat f : all) {
			for (Msg m : f.msgs) {
				if (m.img == null || m.imgState >= 2) continue;
				if (m.imgState == 0) {
					if (!m.wanted || loading.size() >= 2) continue;
					PlatformRuntime.bcNetFetch(m.img);
					loading.add(m.img);
					m.imgState = 1;
				} else {
					int st = PlatformRuntime.bcNetFetchState(m.img);
					if (st == 0) continue;
					loading.remove(m.img);
					byte[] b = st == 1 ? PlatformRuntime.bcNetTake(m.img) : null;
					ImageData d = b != null ? ImageData.loadImageFile(b, "image/jpeg") : null;
					if (d == null) {
						m.imgState = 3; // expired (the relay keeps pictures for a few hours) before we kept a copy, or broken
						if (b == null) missing(m.img);
					} else {
						m.w = d.width;
						m.h = d.height;
						m.tex = mc.getTextureManager().getDynamicTextureLocation("bcfpic" + (textures++), new DynamicTexture(d));
						m.imgState = 2;
					}
				}
				m.wanted = false;
			}
		}
	}

	// ---- commands ----------------------------------------------------------------------------

	/** .friends [add <code>|code|key <key>|server <url|default>] */
	public void command(String[] a) {
		String sub = a.length > 1 ? a[1].toLowerCase() : "";
		if (sub.equals("add") && a.length > 2) {
			PlayerUtil.chat(add(a[2]));
		} else if (sub.equals("status")) {
			setStatus(a.length > 2 ? String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)) : "");
			PlayerUtil.chat(myStatus.isEmpty() ? "Status cleared" : "Status: §f" + myStatus);
		} else if (sub.equals("invite") && a.length > 2) {
			Chat c = null;
			for (Chat x : friends.values()) if (x.name.equalsIgnoreCase(a[2])) c = x;
			for (Chat x : groups.values()) if (x.name.equalsIgnoreCase(a[2])) c = x;
			PlayerUtil.chat(c == null ? "§cNo friend or group called " + a[2] : invite(c));
		} else if (sub.equals("code")) {
			PlayerUtil.chat("Your friend code: §f" + myCode() + " §7(give it to friends; they add you with it)");
		} else if (sub.equals("key") && a.length > 2) {
			int k = Setting.parseKey(a[2]);
			if (k == Integer.MIN_VALUE) {
				PlayerUtil.chat("§cUnknown key " + a[2]);
				return;
			}
			panelBind.setKey(k);
			PlayerUtil.chat("Friends panel key: §f" + Setting.keyName(k));
		} else if (sub.equals("server") && a.length > 2) {
			String s = a[2].equals("default") ? DEFAULT_SERVER : a[2].replaceAll("/+$", "");
			if (!s.startsWith("http")) {
				PlayerUtil.chat("§cGive a full address like https://ntfy.sh");
				return;
			}
			server = s;
			dirty = true;
			if (isToggled()) start();
			PlayerUtil.chat("Friends relay: §f" + server + "§7 (friends must use the same one)");
		} else {
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiFriends(null);
		}
	}
}
