package net.minecraft.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;

/**
 * Borealis: the 1.21.11 options 1.12 doesn't have (sound, controls, chat and
 * accessibility screens), saved to borealis-options.txt, and the buttons and
 * sliders that show them.
 */
public final class BPOptions {

	private BPOptions() {
	}

	public interface Format {
		String text(double v);
	}

	/** One setting: a toggle, a list to cycle through, or a slider. */
	public static final class Setting {
		final String key, label;
		final String[] names; // toggle/cycle value names
		final double min, max, step, def;
		final Format fmt;
		double value;

		Setting(String key, String label, String[] names, double min, double max, double step, double def, Format fmt) {
			this.key = key;
			this.label = label;
			this.names = names;
			this.min = min;
			this.max = max;
			this.step = step;
			this.def = def;
			this.fmt = fmt;
			this.value = def;
			ALL.add(this);
		}

		public boolean on() {
			return this.value >= 0.5D;
		}

		public double get() {
			return this.value;
		}

		public int index() {
			return (int) Math.round(this.value);
		}

		public boolean slider() {
			return this.names == null;
		}

		void set(double v) {
			if (this.step > 0) v = Math.round((v - this.min) / this.step) * this.step + this.min;
			this.value = MathHelper.clamp(v, this.min, this.max);
			save();
		}

		void cycle() {
			this.value = (index() + 1) % this.names.length;
			save();
		}

		public String text() {
			String v = this.names != null ? this.names[index()] : this.fmt != null ? this.fmt.text(this.value) : percent(this.value);
			return this.label + ": " + v;
		}
	}

	static final List<Setting> ALL = new ArrayList<Setting>();
	static final String[] OFF_ON = { "OFF", "ON" }, HOLD_TOGGLE = { "Hold", "Toggle" };

	static Setting toggle(String key, String label, boolean def) {
		return new Setting(key, label, OFF_ON, 0, 1, 1, def ? 1 : 0, null);
	}

	static Setting cycle(String key, String label, String[] names, int def) {
		return new Setting(key, label, names, 0, names.length - 1, 1, def, null);
	}

	static Setting slider(String key, String label, double min, double max, double step, double def, Format f) {
		return new Setting(key, label, null, min, max, step, def, f);
	}

	static String percent(double v) {
		return v <= 0.0D ? "OFF" : Math.round(v * 100.0D) + "%";
	}

	static String percentZero(double v) {
		return Math.round(v * 100.0D) + "%";
	}

	// ------------------------------------------------------------------ the settings
	public static final Setting UI_VOLUME = slider("uiVolume", "UI", 0, 1, 0.01, 1, null);
	public static final Setting MUSIC_FREQUENCY = cycle("musicFrequency", "Music Frequency", new String[] { "Infrequent", "Default", "Frequent", "Constant" }, 1);
	public static final Setting MUSIC_TOAST = cycle("musicToast", "Music Toast", new String[] { "Never", "Pause Menu Only", "Pause Menu and Toast" }, 0);
	public static final Setting TOGGLE_SNEAK = cycle("toggleSneak", "Sneak", HOLD_TOGGLE, 0);
	public static final Setting TOGGLE_SPRINT = cycle("toggleSprint", "Sprint", HOLD_TOGGLE, 0);
	public static final Setting TOGGLE_ATTACK = cycle("toggleAttack", "Attack/Destroy", HOLD_TOGGLE, 0);
	public static final Setting TOGGLE_USE = cycle("toggleUse", "Use Item/Place Block", HOLD_TOGGLE, 0);
	public static final Setting SPRINT_WINDOW = slider("sprintWindow", "Sprint Window", 0, 10, 1, 7, v -> v <= 0 ? "OFF" : String.valueOf((int) v));
	public static final Setting OPERATOR_TAB = toggle("operatorTab", "Operator Items Tab", false);
	public static final Setting TEXT_BG_OPACITY = slider("textBgOpacity", "Text Background Opacity", 0, 1, 0.01, 0.5, BPOptions::percentZero);
	public static final Setting LINE_SPACING = slider("lineSpacing", "Line Spacing", 0, 1, 0.01, 0, BPOptions::percentZero);
	public static final Setting CHAT_DELAY = slider("chatDelay", "Chat Delay", 0, 6, 0.1, 0,
			v -> v <= 0.0D ? "None" : (Math.round(v * 10.0D) / 10.0D) + " Seconds");
	public static final Setting COMMAND_SUGGESTIONS = toggle("commandSuggestions", "Command Suggestions", true);
	public static final Setting SAVE_UNSENT = toggle("saveUnsent", "Save Unsent Chats", false);
	public static final Setting TEXT_BACKGROUND = cycle("textBackground", "Text Background", new String[] { "Chat", "Everywhere" }, 0);
	public static final Setting NOTIFICATION_TIME = slider("notificationTime", "Notification Time", 0.5, 10, 0.5, 1, v -> (Math.round(v * 10.0D) / 10.0D) + "x");
	public static final Setting DISTORTION = slider("distortion", "Distortion Effects", 0, 1, 0.01, 1, BPOptions::percentZero);
	public static final Setting FOV_EFFECTS = slider("fovEffects", "FOV Effects", 0, 1, 0.01, 1, BPOptions::percentZero);
	public static final Setting DARKNESS_PULSING = slider("darknessPulsing", "Darkness Pulsing", 0, 1, 0.01, 1, BPOptions::percentZero);
	public static final Setting DAMAGE_TILT = slider("damageTilt", "Damage Tilt", 0, 1, 0.01, 1, BPOptions::percentZero);
	public static final Setting GLINT_SPEED = slider("glintSpeed", "Glint Speed", 0, 1, 0.01, 0.5, BPOptions::percentZero);
	public static final Setting GLINT_STRENGTH = slider("glintStrength", "Glint Strength", 0, 1, 0.01, 0.75, BPOptions::percentZero);
	public static final Setting HIDE_SKY_FLASHES = toggle("hideSkyFlashes", "Hide Sky Flashes", false);
	public static final Setting PANORAMA_SPEED = slider("panoramaSpeed", "Panorama Scroll Speed", 0, 1, 0.01, 1, BPOptions::percentZero);
	public static final Setting HIDE_SPLASH = toggle("hideSplash", "Hide Splash Texts", false);
	public static final Setting HIGH_CONTRAST_OUTLINES = toggle("highContrastOutlines", "High Contrast Block Outlines", false);
	public static final Setting SHOW_VIGNETTE = toggle("showVignette", "Show Vignette", true);
	public static final Setting SHADER_PRESET = cycle("shaderPreset", "Shader", net.lax1dude.eaglercraft.opengl.PostShaders.NAMES, 0);
	public static final Setting SHADER_STRENGTH = slider("shaderStrength", "Strength", 0, 1, 0.01, 1, BPOptions::percentZero);
	public static final Setting SHADER_BLOOM = slider("shaderBloom", "Bloom", 0, 1, 0.01, 0.5, BPOptions::percentZero);
	public static final Setting SHADER_VIGNETTE = slider("shaderVignette", "Vignette", 0, 1, 0.01, 0.5, BPOptions::percentZero);
	// EaglercraftX PBR shaders: performance
	public static final Setting PBR_SCALE = slider("pbrScale", "PBR Render Scale", 0.5, 1, 0.05, 1, BPOptions::percentZero);
	public static final Setting PBR_AUTO_SCALE = toggle("pbrAutoScale", "Auto Scale (keeps 40+ FPS)", true);
	public static final Setting PBR_REFLECTIONS = cycle("pbrReflections", "Reflection Updates", new String[] { "Every Frame", "Every 2nd Frame", "Every 3rd Frame" }, 1);
	public static final Setting SHADER_SHARPEN = slider("shaderSharpen", "Extra Sharpen", 0, 1, 0.01, 0, BPOptions::percentZero);

	// ------------------------------------------------------------------ saving
	static boolean loaded;

	static VFile2 file() {
		return new VFile2(Minecraft.mcDataDir, "borealis-options.txt");
	}

	public static void load() {
		if (loaded) return;
		loaded = true;
		try {
			VFile2 f = file();
			if (!f.exists()) return;
			for (String line : f.getAllChars().split("\n")) {
				int i = line.indexOf(':');
				if (i < 0) continue;
				String k = line.substring(0, i);
				for (Setting s : ALL) {
					if (s.key.equals(k)) {
						try {
							s.value = MathHelper.clamp(Double.parseDouble(line.substring(i + 1).trim()), s.min, s.max);
						} catch (NumberFormatException e) {
						}
					}
				}
			}
		} catch (Throwable t) {
		}
		applyOperatorTab();
		hideFlashes = HIDE_SKY_FLASHES.on();
	}

	/** Hide Sky Flashes, readable without loading (the world reads it). */
	public static boolean hideFlashes;

	static void save() {
		StringBuilder b = new StringBuilder();
		for (Setting s : ALL) b.append(s.key).append(':').append(s.value).append('\n');
		try {
			file().setAllChars(b.toString());
		} catch (Throwable t) {
		}
		applyOperatorTab();
		hideFlashes = HIDE_SKY_FLASHES.on();
	}

	/** Lazy load for the getters used every frame. */
	public static Setting get(Setting s) {
		if (!loaded) load();
		return s;
	}

	/** Operator Items Tab: command blocks, structure blocks, barriers and the like in the creative menu. */
	static void applyOperatorTab() {
		try {
			net.minecraft.creativetab.CreativeTabs t = OPERATOR_TAB.on() ? net.minecraft.creativetab.CreativeTabs.REDSTONE : null;
			for (net.minecraft.block.Block b : new net.minecraft.block.Block[] { net.minecraft.init.Blocks.COMMAND_BLOCK, net.minecraft.init.Blocks.CHAIN_COMMAND_BLOCK,
					net.minecraft.init.Blocks.REPEATING_COMMAND_BLOCK, net.minecraft.init.Blocks.STRUCTURE_BLOCK, net.minecraft.init.Blocks.STRUCTURE_VOID,
					net.minecraft.init.Blocks.BARRIER, net.minecraft.init.Blocks.MOB_SPAWNER })
				b.setCreativeTab(t);
		} catch (Throwable e) {
		}
	}

	// ------------------------------------------------------------------ widgets
	/** A button the options list presses itself. */
	public interface Pressable {
		void press();
	}

	/** Toggle or cycle button. */
	public static class SettingButton extends GuiButton implements Pressable {
		final Setting s;
		final Runnable after;

		public SettingButton(Setting s, int x, int y, int w) {
			this(s, x, y, w, null);
		}

		public SettingButton(Setting s, int x, int y, int w, Runnable after) {
			super(0, x, y, w, 20, get(s).text());
			this.s = s;
			this.after = after;
		}

		public void press() {
			s.cycle();
			this.displayString = s.text();
			if (after != null) after.run();
		}
	}

	/** A button that runs something (opens a screen...). */
	public static class ActionButton extends GuiButton implements Pressable {
		final Runnable r;

		public ActionButton(String text, int x, int y, int w, Runnable r) {
			super(0, x, y, w, 20, text);
			this.r = r;
		}

		public void press() {
			r.run();
		}
	}

	/** Greyed out: something a browser can't do (like vanilla's "Narrator: Not Available"). */
	public static GuiButton disabled(String text, int x, int y, int w) {
		GuiButton b = new GuiButton(0, x, y, w, 20, text);
		b.enabled = false;
		return b;
	}

	/** Base slider: draws like the vanilla ones. */
	public abstract static class Slider extends GuiButton implements Pressable {
		float pos;
		boolean dragging;

		Slider(int x, int y, int w) {
			super(0, x, y, w, 20, "");
		}

		abstract float read();

		abstract void write(float v);

		abstract String label();

		void refresh() {
			this.pos = read();
			this.displayString = label();
		}

		protected int getHoverState(boolean mouseOver) {
			return 0;
		}

		protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
			if (!this.visible) return;
			if (this.dragging) {
				write(MathHelper.clamp((float) (mouseX - (this.xPosition + 4)) / (float) (this.width - 8), 0.0F, 1.0F));
				refresh();
			}
			mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			if (!borealis.client.ui.ModernUI.sliderHandle(this, this.pos)) {
				this.drawTexturedModalRect(this.xPosition + (int) (this.pos * (float) (this.width - 8)), this.yPosition, 0, 66, 4, 20);
				this.drawTexturedModalRect(this.xPosition + (int) (this.pos * (float) (this.width - 8)) + 4, this.yPosition, 196, 66, 4, 20);
			}
		}

		public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
			if (super.mousePressed(mc, mouseX, mouseY)) {
				write(MathHelper.clamp((float) (mouseX - (this.xPosition + 4)) / (float) (this.width - 8), 0.0F, 1.0F));
				refresh();
				this.dragging = true;
				return true;
			}
			return false;
		}

		public void press() {
		}

		public void mouseReleased(int mouseX, int mouseY) {
			this.dragging = false;
		}
	}

	public static class SettingSlider extends Slider {
		final Setting s;

		public SettingSlider(Setting s, int x, int y, int w) {
			super(x, y, w);
			this.s = get(s);
			refresh();
		}

		float read() {
			return (float) ((s.value - s.min) / (s.max - s.min));
		}

		void write(float v) {
			s.set(s.min + v * (s.max - s.min));
		}

		String label() {
			return s.text();
		}
	}

	/** A sound category volume ("Music: OFF", "Blocks: 100%"). */
	public static class SoundSlider extends Slider {
		final SoundCategory cat;
		final String name;

		public SoundSlider(SoundCategory cat, String name, int x, int y, int w) {
			super(x, y, w);
			this.cat = cat;
			this.name = name;
			refresh();
		}

		float read() {
			return Minecraft.getMinecraft().gameSettings.getSoundLevel(cat);
		}

		void write(float v) {
			Minecraft mc = Minecraft.getMinecraft();
			mc.gameSettings.setSoundLevel(cat, v);
			mc.gameSettings.saveOptions();
		}

		String label() {
			return name + ": " + percent(read());
		}
	}

	// ------------------------------------------------------------------ helpers for the game
	/** Glint speed scale (1 = vanilla speed at the default 50%). */
	public static float glintSpeed() {
		return (float) get(GLINT_SPEED).value * 2.0F;
	}

	/** Glint strength (1 = vanilla at the default 75%). */
	public static float glintStrength() {
		return (float) get(GLINT_STRENGTH).value / 0.75F;
	}

	public static float textBgOpacity() {
		return (float) get(TEXT_BG_OPACITY).value;
	}

	// ------------------------------------------------------------------ music
	/** The track playing now ("C418 - Sweden"), or null. */
	public static String nowPlaying;

	/** Music Frequency: scales the wait between tracks. */
	public static int musicDelay(int ticks) {
		double[] k = { 2.0D, 1.0D, 0.5D, 0.0D };
		return (int) (ticks * k[get(MUSIC_FREQUENCY).index()]);
	}

	static final String[][] TRACKS = { { "calm1", "Minecraft" }, { "calm2", "Clark" }, { "calm3", "Sweden" }, { "hal1", "Subwoofer Lullaby" },
			{ "hal2", "Living Mice" }, { "hal3", "Haggstrom" }, { "hal4", "Danny" }, { "nuance1", "Key" }, { "nuance2", "Oxyg\u00e8ne" },
			{ "piano1", "Dry Hands" }, { "piano2", "Wet Hands" }, { "piano3", "Mice on Venus" }, { "creative1", "Biome Fest" },
			{ "creative2", "Blind Spots" }, { "creative3", "Haunt Muskie" }, { "creative4", "Aria Math" }, { "creative5", "Dreiton" },
			{ "creative6", "Taswell" }, { "menu1", "Mutation" }, { "menu2", "Moog City 2" }, { "menu3", "Beginning 2" }, { "menu4", "Floating Trees" },
			{ "nether1", "Concrete Halls" }, { "nether2", "Dead Voxel" }, { "nether3", "Warmth" }, { "nether4", "Ballad of the Cats" },
			{ "end", "The End" }, { "boss", "Boss" }, { "credits", "Alpha" } };

	/** MusicTicker: a track started. Shows the Music Toast if chosen. */
	public static void musicStarted(Minecraft mc, net.minecraft.client.audio.ISound s) {
		String name = null;
		try {
			String p = s.getSound().getSoundLocation().getResourcePath();
			String f = p.substring(p.lastIndexOf('/') + 1);
			for (String[] t : TRACKS) if (t[0].equals(f)) name = "C418 - " + t[1];
			if (name == null) name = f;
		} catch (Throwable t) {
			name = null;
		}
		nowPlaying = name;
		if (name != null && get(MUSIC_TOAST).index() == 2)
			net.minecraft.client.gui.toasts.SystemToast.func_193657_a(mc.func_193033_an(), net.minecraft.client.gui.toasts.SystemToast.Type.BP_NOW_PLAYING,
					new net.minecraft.util.text.TextComponentString("Now Playing"), new net.minecraft.util.text.TextComponentString(name));
	}

	/** Pause menu: the playing track at the bottom left (Music Toast: Pause Menu...). */
	public static void drawNowPlaying(GuiScreen screen) {
		if (nowPlaying == null || get(MUSIC_TOAST).index() == 0) return;
		screen.drawString(screen.fontRendererObj, "\u266a " + nowPlaying, 4, screen.height - 12, 0xAAAAAA);
	}

	/** Glint Strength applied to an item glint colour (the glint is added on top, so darker is fainter). */
	public static int glintColor(int c) {
		float g = Math.min(1.33F, glintStrength());
		int r = Math.min(255, (int) (((c >> 16) & 255) * g)), gr = Math.min(255, (int) (((c >> 8) & 255) * g)), b = Math.min(255, (int) ((c & 255) * g));
		return (c & 0xFF000000) | r << 16 | gr << 8 | b;
	}
}
