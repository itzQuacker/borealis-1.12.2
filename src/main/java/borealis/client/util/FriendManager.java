package borealis.client.util;

import java.util.ArrayList;
import java.util.List;

/** Players that KillAura/TriggerBot ignore and ESP/Tracers colour green. */
public class FriendManager {

	private final List<String> friends = new ArrayList<String>();

	public boolean isFriend(String name) {
		if (name == null) return false;
		if (borealis.client.module.misc.Friends.protects(name)) return true; // Borealis friends
		for (String f : friends) {
			if (f.equalsIgnoreCase(name)) return true;
		}
		return false;
	}

	public boolean add(String name) {
		if (isFriend(name)) return false;
		friends.add(name);
		return true;
	}

	public boolean remove(String name) {
		for (int i = 0; i < friends.size(); i++) {
			if (friends.get(i).equalsIgnoreCase(name)) {
				friends.remove(i);
				return true;
			}
		}
		return false;
	}

	public List<String> all() {
		return friends;
	}
}
