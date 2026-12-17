package borealis.client;

/**
 * Which build this is, from the page's launch options (eaglercraftXOpts.borealisVariant):
 *  modern  - Borealis with the 1.21-style menus (default)
 *  classic - "OG" Borealis: the original aurora title screen and classic menus
 *  vanilla - no Borealis client at all: plain Eaglercraft with the backported game content
 */
public final class Variant {

	private Variant() {
	}

	public static String id = "modern";

	public static boolean vanilla() {
		return "vanilla".equals(id);
	}

	public static boolean classic() {
		return "classic".equals(id);
	}
}
