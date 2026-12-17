package borealis.client.settings;

import java.util.ArrayList;

import borealis.client.module.Module;

public class Setting {

	private String name;
	private Module parent;
	private String mode;

	private String sval;
	private ArrayList<String> options;

	private boolean bval;

	private double dval;
	private double min;
	private double max;
	private boolean onlyint = false;
	private boolean money = false;

	/** Marks a slider as an amount of money: shown as 50k / 2m, typed like that, log-scale slider. */
	public Setting money() {
		this.money = true;
		return this;
	}

	public boolean isMoney() {
		return money;
	}


	public Setting(String name, Module parent, String sval, ArrayList<String> options){
		this.name = name;
		this.parent = parent;
		this.sval = sval;
		this.options = options;
		this.mode = "Combo";
	}

	public Setting(String name, Module parent, boolean bval){
		this.name = name;
		this.parent = parent;
		this.bval = bval;
		this.mode = "Check";
	}

	public Setting(String name, Module parent, double dval, double min, double max, boolean onlyint){
		this.name = name;
		this.parent = parent;
		this.dval = dval;
		this.min = min;
		this.max = max;
		this.onlyint = onlyint;
		this.mode = "Slider";
	}

	/**
	 * A hotkey: click it in the menu, then press a key or a mouse button. Stored as a
	 * key code (above 0), a mouse button as -(button + 1) (middle click -3, mouse 4 -4,
	 * mouse 5 -5), or 0 for none.
	 */
	public Setting(String name, Module parent, int key){
		this.name = name;
		this.parent = parent;
		this.dval = key;
		this.mode = "Bind";
	}

	// ---- colours -----------------------------------------------------------

	/** Animations a colour setting can have. */
	public static final String[] ANIMS = { "Static", "Gradient", "Pulse", "Rainbow" };

	private int color1, color2;
	private String anim = "Static";
	private double animSpeed = 5;

	/** A colour (picked on a colour wheel), optionally animated: a gradient between two colours, a pulse or a rainbow. */
	public static Setting color(String name, Module parent, int rgb) {
		Setting s = new Setting(name, parent, false);
		s.mode = "Color";
		s.color1 = rgb & 0xFFFFFF;
		float hue = toHsv(s.color1)[0];
		s.color2 = hue > 0.42F && hue < 0.58F ? 0x8B5CF6 : 0x22D3EE; // gradient partner: cyan (purple if it's already cyan)
		return s;
	}

	public boolean isColor(){
		return this.mode.equals("Color");
	}

	public int getColor1() { return color1; }
	public int getColor2() { return color2; }
	public String getAnim() { return anim; }
	public double getAnimSpeed() { return animSpeed; }
	public void setColor1(int c) { color1 = c & 0xFFFFFF; }
	public void setColor2(int c) { color2 = c & 0xFFFFFF; }
	public void setAnim(String a) { for (String x : ANIMS) if (x.equalsIgnoreCase(a)) anim = x; }
	public void setAnimSpeed(double v) { animSpeed = Math.max(1, Math.min(10, v)); }

	/** The colour now (0xFFRRGGBB). {@code offsetMs} shifts the animation, so a row of things can ripple. */
	public int color(long offsetMs) {
		long t = System.currentTimeMillis() + offsetMs;
		double period = 6000.0 / animSpeed; // speed 1: 6 s per cycle, 10: 0.6 s
		double phase = (t / period) % 1.0; // 0..1 through the cycle
		if (anim.equals("Gradient")) {
			float f = (float) (0.5 - 0.5 * Math.cos(phase * Math.PI * 2));
			return 0xFF000000 | mix(color1, color2, f);
		}
		if (anim.equals("Pulse")) {
			float f = (float) (0.675 + 0.325 * Math.cos(phase * Math.PI * 2)); // 35%..100% bright
			return 0xFF000000 | mix(0, color1, f);
		}
		if (anim.equals("Rainbow")) {
			float[] hsv = toHsv(color1);
			float hue = (float) ((hsv[0] + phase) % 1.0);
			return 0xFF000000 | borealis.client.util.RenderUtil.hsb(hue, Math.max(0.35F, hsv[1]), Math.max(0.5F, hsv[2]));
		}
		return 0xFF000000 | color1;
	}

	/** The colour now, with no offset. */
	public int color() {
		return color(0L);
	}

	public static int mix(int a, int b, float f) {
		int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
		int g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
		int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
		return (r << 16) | (g << 8) | bl;
	}

	public static float[] toHsv(int c) {
		float r = ((c >> 16) & 255) / 255F, g = ((c >> 8) & 255) / 255F, b = (c & 255) / 255F;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		float h = 0;
		if (d > 0) {
			if (max == r) h = ((g - b) / d) % 6;
			else if (max == g) h = (b - r) / d + 2;
			else h = (r - g) / d + 4;
			h /= 6;
			if (h < 0) h += 1;
		}
		return new float[] { h, max == 0 ? 0 : d / max, max };
	}

	/** Saved as "RRGGBB,RRGGBB,Anim,speed". */
	public String encodeColor() {
		return hex6(color1) + "," + hex6(color2) + "," + anim + "," + animSpeed;
	}

	public void decodeColor(String v) {
		String[] p = v.split(",");
		try {
			if (p.length > 0) color1 = Integer.parseInt(p[0].trim(), 16) & 0xFFFFFF;
			if (p.length > 1) color2 = Integer.parseInt(p[1].trim(), 16) & 0xFFFFFF;
			if (p.length > 2) setAnim(p[2].trim());
			if (p.length > 3) setAnimSpeed(Double.parseDouble(p[3].trim()));
		} catch (RuntimeException ignored) {
		}
	}

	private static String hex6(int c) {
		String h = Integer.toHexString(c & 0xFFFFFF).toUpperCase();
		while (h.length() < 6) h = "0" + h;
		return h;
	}

	public boolean isBind(){
		return this.mode.equals("Bind");
	}

	public int getKey(){
		return (int) this.dval;
	}

	public void setKey(int key){
		this.dval = key;
	}

	/** Code for a mouse button (0 left, 1 right, 2 middle, 3/4 side buttons). */
	public static int mouseCode(int button){
		return -(button + 1);
	}

	public static String keyName(int key){
		if (key == 0) return "None";
		if (key < 0) {
			int b = -key - 1;
			return b == 2 ? "Middle click" : b == 3 ? "Mouse 4" : b == 4 ? "Mouse 5" : "Mouse " + (b + 1);
		}
		String n = net.lax1dude.eaglercraft.Keyboard.getKeyName(key);
		return n == null ? "Key " + key : n;
	}

	/** Is this bind's key or mouse button held right now? */
	public static boolean isDown(int key){
		if (key == 0) return false;
		if (key < 0) return net.lax1dude.eaglercraft.Mouse.isButtonDown(-key - 1);
		return net.lax1dude.eaglercraft.Keyboard.isKeyDown(key);
	}

	/** Reads a saved bind: a number, or a key name from older configs ("R", "Mouse 4"...). */
	public static int parseKey(String v){
		try {
			return Integer.parseInt(v.trim());
		} catch (RuntimeException e) {
			// older configs saved the name
		}
		if (v.equalsIgnoreCase("Middle click")) return -3;
		if (v.equalsIgnoreCase("Mouse 4")) return -4;
		if (v.equalsIgnoreCase("Mouse 5")) return -5;
		if (v.equalsIgnoreCase("Left Alt")) v = "L. Alt";
		for (int i = 1; i < 256; i++) {
			String n = net.lax1dude.eaglercraft.Keyboard.getKeyName(i);
			if (n != null && n.equalsIgnoreCase(v)) return i;
		}
		return Integer.MIN_VALUE;
	}

	public String getName(){
		return name;
	}

	public Module getParentMod(){
		return parent;
	}

	public String getValString(){
		return this.sval;
	}

	public void setValString(String in){
		this.sval = in;
	}

	public ArrayList<String> getOptions(){
		return this.options;
	}

	public boolean getValBoolean(){
		return this.bval;
	}

	public void setValBoolean(boolean in){
		this.bval = in;
	}

	public double getValDouble(){
		if(this.onlyint){
			this.dval = (int)dval;
		}
		return this.dval;
	}

	public void setValDouble(double in){
		this.dval = in;
	}

	public double getMin(){
		return this.min;
	}

	public double getMax(){
		return this.max;
	}

	public boolean isCombo(){
		return this.mode.equalsIgnoreCase("Combo");
	}

	public boolean isCheck(){
		return this.mode.equalsIgnoreCase("Check");
	}

	public boolean isSlider(){
		return this.mode.equalsIgnoreCase("Slider");
	}

	public boolean onlyInt(){
		return this.onlyint;
	}
}
