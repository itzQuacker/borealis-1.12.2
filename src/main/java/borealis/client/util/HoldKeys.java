package borealis.client.util;

/** Key choices for "hold" features (zoom, free look), as LWJGL key codes. */
public final class HoldKeys {

	public static final String[] NAMES = { "C", "V", "Z", "X", "R", "G", "F", "Left Alt", "Caps Lock", "Tab" };
	private static final int[] CODES = { 46, 47, 44, 45, 19, 34, 33, 56, 58, 15 };

	private HoldKeys() {
	}

	public static int code(String name) {
		for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return CODES[i];
		return 46;
	}
}
