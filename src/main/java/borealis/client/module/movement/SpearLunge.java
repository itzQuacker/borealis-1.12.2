package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;

/**
 * Lunge for spears on servers, the same as Java Edition 1.21.11's lunge.json.
 *
 * Client push: this client does the push itself; a server with an anticheat may pull you back.
 * Server modes: a jab at nothing also sends an attack on a stand-in target, the same as a jab at
 * someone, so the server does the lunge. Whether a server takes that depends on the server.
 * In singleplayer the game's own Lunge is used either way.
 */
public class SpearLunge extends Module {

	public static SpearLunge INSTANCE;

	private final Setting by = addMode("Lunge by", "Client push", "Client push", "Server: made-up target", "Server: far target");

	public SpearLunge() {
		// named "Lunge" so a setting saved as off by v1.27.1 (where it was off by default) doesn't carry over
		super("Lunge", "Spear Lunge on servers, exactly like Java Edition (your client does the push: anticheats may pull you back)", Category.MOVEMENT);
		INSTANCE = this;
		setToggled(true);
	}

	public static boolean on() {
		return INSTANCE == null || INSTANCE.isToggled();
	}

	/** 0: the client pushes. 1: made-up stand-in target. 2: a real one out of reach. */
	public static int mode() {
		if (INSTANCE == null) return 0;
		String m = INSTANCE.by.getValString();
		return m.endsWith("made-up target") ? 1 : m.endsWith("far target") ? 2 : 0;
	}

	@Override
	public String getInfo() {
		int m = mode();
		return m == 1 ? "Made-up" : m == 2 ? "Far" : null;
	}
}
