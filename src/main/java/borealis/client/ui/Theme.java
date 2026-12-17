package borealis.client.ui;

import borealis.client.util.RenderUtil;

/** Colour palette for the whole client UI. The accent is chosen in ClickGUI settings. */
public final class Theme {

	public static int BACKDROP = 0x99000000;
	public static int PANEL = 0xF20E0F14;
	public static int SIDEBAR = 0xFF0A0B0F;
	public static int CARD = 0xFF16181F;
	public static int CARD_HOVER = 0xFF1D2029;
	public static int CARD_ON = 0xFF1B1D27;
	public static int FIELD = 0xFF101218;
	public static int BORDER = 0xFF252833;
	public static final int TEXT = 0xFFECEDF2;
	public static final int TEXT_DIM = 0xFF8C90A0;
	public static final int TEXT_FAINT = 0xFF5A5E6E;
	public static int SWITCH_OFF = 0xFF2B2E3A;

	public static final String[] ACCENT_NAMES = { "Purple", "Blue", "Cyan", "Green", "Pink", "Red", "Orange", "Rainbow", "Custom" };
	private static final int[] ACCENTS = { 0xFF8B5CF6, 0xFF3B82F6, 0xFF06B6D4, 0xFF22C55E, 0xFFEC4899, 0xFFEF4444,
			0xFFF97316, 0xFF8B5CF6, 0xFF3B82F6 };

	private Theme() {
	}

	// ---- menu themes (Client settings > Menu theme) --------------------------------------
	public static final String[] THEME_NAMES = { "Midnight", "Ocean", "Sakura", "Forest", "Ember", "Amethyst", "Black" };
	/** PANEL, SIDEBAR, CARD, CARD_HOVER, CARD_ON, FIELD, BORDER, SWITCH_OFF for each theme. */
	private static final int[][] THEMES = {
			{ 0xF20E0F14, 0xFF0A0B0F, 0xFF16181F, 0xFF1D2029, 0xFF1B1D27, 0xFF101218, 0xFF252833, 0xFF2B2E3A },
			{ 0xF20A1220, 0xFF07101B, 0xFF0F1B2B, 0xFF152437, 0xFF132234, 0xFF0B1522, 0xFF1D2D42, 0xFF22344A },
			{ 0xF21A1016, 0xFF140B10, 0xFF241620, 0xFF2E1C29, 0xFF2A1A25, 0xFF1C1119, 0xFF3A2532, 0xFF3B2734 },
			{ 0xF20C140F, 0xFF08100B, 0xFF132018, 0xFF1A2A20, 0xFF18261D, 0xFF0E1812, 0xFF22362A, 0xFF253A2D },
			{ 0xF2160F0B, 0xFF100A07, 0xFF221711, 0xFF2C1E16, 0xFF281B14, 0xFF1A120D, 0xFF3A281D, 0xFF3A2A20 },
			{ 0xF2120E1C, 0xFF0C0914, 0xFF1B1529, 0xFF231C35, 0xFF201931, 0xFF140F1F, 0xFF2E2545, 0xFF2F2747 },
			{ 0xF5000000, 0xFF000000, 0xFF0D0D0D, 0xFF161616, 0xFF121212, 0xFF080808, 0xFF1F1F1F, 0xFF262626 } };
	private static String applied = "Midnight";

	/** Use the theme picked in Client settings (cheap: only works when it changed). */
	public static void sync() {
		borealis.client.module.render.ClickGUI g = gui();
		if (g == null) return;
		String want = g.menuTheme.getValString();
		if (want.equals(applied)) return;
		applied = want;
		int i = 0;
		for (int k = 0; k < THEME_NAMES.length; k++) if (THEME_NAMES[k].equals(want)) i = k;
		int[] t = THEMES[i];
		PANEL = t[0]; SIDEBAR = t[1]; CARD = t[2]; CARD_HOVER = t[3]; CARD_ON = t[4]; FIELD = t[5]; BORDER = t[6]; SWITCH_OFF = t[7];
	}

	public static int accent() {
		return accent(0L);
	}

	private static borealis.client.module.render.ClickGUI gui() {
		return borealis.client.module.render.ClickGUI.INSTANCE;
	}

	/** "Accent gradient" is on in Client settings. */
	public static boolean gradient() {
		return gui() != null && gui().accentGradient.getValBoolean();
	}

	/** The second gradient colour. */
	public static int accent2() {
		if (gui() == null) return ACCENTS[0];
		String n = gui().gradientColour.getValString();
		if (n.equals("Rainbow")) return RenderUtil.rainbow(700L);
		if (n.equals("Custom")) return custom2();
		return colorOf(n);
	}

	/** How far (0..1) between the two gradient colours, flowing over time; 0 when the gradient is off or still. */
	private static float flow(long offsetMs) {
		if (!gradient() || !gui().gradientAnimated.getValBoolean()) return 0; // still: start colour on the left, end on the right
		double speed = gui().gradientSpeed.getValDouble();
		if (speed <= 0) return 0;
		double t = System.currentTimeMillis() / 1000.0 * speed * 0.12 + offsetMs / 2400.0;
		return (float) (Math.sin(t * Math.PI * 2) * 0.5 + 0.5);
	}

	/** Left and right ends for something drawn with a horizontal accent gradient. */
	public static int gradientStart() {
		return accent();
	}

	public static int gradientEnd() {
		if (!gradient()) return accent();
		return Render2D.lerpColor(solidAccent(1200L), accent2(), 1 - flow(1200L));
	}

	private static String cachedName;
	private static int cachedColor = ACCENTS[0];

	/** Accent colour; the offset only matters for the Rainbow accent. */
	public static int accent(long offsetMs) {
		int base = solidAccent(offsetMs);
		if (!gradient()) return base;
		return Render2D.lerpColor(base, accent2(), flow(offsetMs));
	}

	private static int solidAccent(long offsetMs) {
		String name = accentName();
		if (name.equals("Rainbow")) return RenderUtil.rainbow(offsetMs);
		if (name.equals("Custom")) return custom();
		if (name != cachedName) { // settings hand back the same String object until changed
			cachedName = name;
			cachedColor = ACCENTS[0];
			for (int i = 0; i < ACCENT_NAMES.length; i++) {
				if (ACCENT_NAMES[i].equals(name)) cachedColor = ACCENTS[i];
			}
		}
		return cachedColor;
	}

	/** The colour mixed from the ClickGUI "Custom red/green/blue" sliders. */
	public static int custom() {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		if (g == null) return ACCENTS[1];
		return 0xFF000000 | ((int) g.customRed.getValDouble() << 16) | ((int) g.customGreen.getValDouble() << 8)
				| (int) g.customBlue.getValDouble();
	}

	/** The second gradient colour picked on the colour wheel. */
	public static int custom2() {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		if (g == null) return ACCENTS[0];
		return 0xFF000000 | ((int) g.gradRed.getValDouble() << 16) | ((int) g.gradGreen.getValDouble() << 8)
				| (int) g.gradBlue.getValDouble();
	}

	/** Preview colour of an accent by name (for swatches). */
	public static int colorOf(String name) {
		if (name.equals("Custom")) return custom();
		for (int i = 0; i < ACCENT_NAMES.length; i++) if (ACCENT_NAMES[i].equals(name)) return ACCENTS[i];
		return ACCENTS[0];
	}

	/** A darker version of the accent for gradients. */
	public static int accentDark() {
		return Render2D.lerpColor(accent(), 0xFF000000, 0.35F);
	}

	private static String accentName() {
		borealis.client.module.render.ClickGUI gui = borealis.client.module.render.ClickGUI.INSTANCE;
		return gui == null ? "Purple" : gui.accent.getValString();
	}
}
