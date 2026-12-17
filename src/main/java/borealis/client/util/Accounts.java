package borealis.client.util;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

import borealis.client.Borealis;
import net.lax1dude.eaglercraft.crypto.SHA256Digest;

/**
 * Borealis accounts, kept in this browser. You sign in every time the game starts; your
 * name, friend code, friends, chats and feed belong to the account you signed in to.
 * Passwords are stored only as a salted hash. Nothing here leaves the browser.
 */
public final class Accounts {

	private Accounts() {
	}

	private static String current; // account key (lower case name)
	private static String display; // the name as typed when it was made

	public static boolean signedIn() {
		return current != null;
	}

	/** The signed-in account's name, or null. */
	public static String name() {
		return display;
	}

	/** Where the signed-in account's own data is saved ("acct.steve."). */
	public static String prefix() {
		return current == null ? "" : "acct." + current + ".";
	}

	private static Map<String, String> extra() {
		return Borealis.instance.extra;
	}

	private static JSONObject list() {
		String s = extra().get("acct.list");
		try {
			return s == null || s.isEmpty() ? new JSONObject() : new JSONObject(s);
		} catch (RuntimeException e) {
			return new JSONObject();
		}
	}

	/** Account names on this browser, most recently used first. */
	public static List<String> names() {
		final JSONObject l = list();
		List<String> out = new ArrayList<String>();
		for (String k : l.keySet()) out.add(k);
		java.util.Collections.sort(out, new java.util.Comparator<String>() {
			public int compare(String a, String b) {
				return Long.compare(l.getJSONObject(b).optLong("u"), l.getJSONObject(a).optLong("u"));
			}
		});
		List<String> shown = new ArrayList<String>();
		for (String k : out) shown.add(l.getJSONObject(k).optString("n", k));
		return shown;
	}

	/** Minecraft name rules: 3 to 16 letters, numbers or _. Returns a problem, or null. */
	public static String checkName(String n) {
		if (n.length() < 3) return "Names need at least 3 letters";
		if (n.length() > 16) return "Names can be at most 16 letters";
		for (int i = 0; i < n.length(); i++) {
			char c = n.charAt(i);
			if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_')) return "Use only letters, numbers and _ in names";
		}
		return null;
	}

	private static String hash(String salt, String password) {
		byte[] data = (salt + ":" + password).getBytes(StandardCharsets.UTF_8);
		byte[] out = new byte[32];
		SHA256Digest d = new SHA256Digest();
		for (int i = 0; i < 4000; i++) { // slow on purpose
			d.reset();
			d.update(out, 0, 32);
			d.update(data, 0, data.length);
			d.doFinal(out, 0);
		}
		StringBuilder sb = new StringBuilder();
		for (byte b : out) sb.append(Integer.toHexString((b & 0xFF) | 0x100).substring(1));
		return sb.toString();
	}

	private static String salt() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 16; i++) sb.append(Integer.toHexString((int) (Math.random() * 16)));
		return sb.toString() + Long.toString(System.currentTimeMillis(), 36);
	}

	/** Makes an account and signs in to it. Returns a problem for the user, or null. */
	public static String create(String name, String password, String again) {
		name = name.trim();
		String bad = checkName(name);
		if (bad != null) return bad;
		if (password.length() < 4) return "Passwords need at least 4 characters";
		if (!password.equals(again)) return "The two passwords don't match";
		JSONObject l = list();
		String k = name.toLowerCase();
		if (l.has(k)) return "There's already an account called " + l.getJSONObject(k).optString("n", name) + " here: sign in instead";
		boolean first = l.length() == 0;
		String salt = salt();
		l.put(k, new JSONObject().put("n", name).put("s", salt).put("h", hash(salt, password)).put("c", System.currentTimeMillis())
				.put("u", System.currentTimeMillis()));
		extra().put("acct.list", l.toString());
		if (first) adoptOldFriends("acct." + k + ".");
		signedInAs(k, name);
		return null;
	}

	/** Signs in. Returns a problem for the user, or null. */
	public static String signIn(String name, String password) {
		JSONObject l = list();
		String k = name.trim().toLowerCase();
		if (!l.has(k)) return "No account called " + name.trim() + " on this browser: create one";
		JSONObject a = l.getJSONObject(k);
		if (!hash(a.getString("s"), password).equals(a.getString("h"))) return "Wrong password";
		a.put("u", System.currentTimeMillis());
		extra().put("acct.list", l.toString());
		signedInAs(k, a.optString("n", name.trim()));
		return null;
	}

	/** Deletes an account and everything saved for it. Returns a problem, or null. */
	public static String delete(String name, String password) {
		JSONObject l = list();
		String k = name.trim().toLowerCase();
		if (!l.has(k)) return "No account called " + name.trim();
		JSONObject a = l.getJSONObject(k);
		if (!hash(a.getString("s"), password).equals(a.getString("h"))) return "Wrong password";
		if (k.equals(current)) signOut();
		l.remove(k);
		extra().put("acct.list", l.toString());
		String p = "acct." + k + ".";
		for (String key : new ArrayList<String>(extra().keySet())) if (key.startsWith(p)) extra().remove(key);
		Borealis.instance.config.saveIfChanged();
		return null;
	}

	/** Friends and chats from before accounts existed go to the first account made here. */
	private static void adoptOldFriends(String to) {
		for (String key : new ArrayList<String>(extra().keySet())) {
			if (key.startsWith("friends.")) extra().put(to + key, extra().remove(key));
		}
	}

	private static void signedInAs(String k, String name) {
		borealis.client.module.misc.Friends f = borealis.client.module.misc.Friends.INSTANCE;
		if (f != null) f.accountChanged();
		current = k;
		display = name;
		// your name in game: the one you picked for this account, or the account name
		String game = extra().get("acct." + k + ".gamename");
		net.lax1dude.eaglercraft.profile.EaglerProfile.setName(game != null && checkName(game) == null ? game : name);
		Borealis.instance.config.saveIfChanged();
	}

	/** Saves the in-game name for the signed-in account. The account name itself never changes. */
	public static void setGameName(String n) {
		if (current == null) return;
		if (n == null || checkName(n) != null || n.equals(display)) extra().remove(prefix() + "gamename");
		else extra().put(prefix() + "gamename", n);
		Borealis.instance.config.saveIfChanged();
	}

	public static void signOut() {
		borealis.client.module.misc.Friends f = borealis.client.module.misc.Friends.INSTANCE;
		if (f != null) f.accountChanged();
		current = null;
		display = null;
		Borealis.instance.config.saveIfChanged();
	}
}
