package net.minecraft.client.gui;

import java.io.IOException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.SoundCategory;

/**
 * Borealis: the 1.21.11 settings screens (Music & Sounds, Controls, Mouse Settings,
 * Chat Settings, Accessibility Settings): a title, a scrolling two-column list and
 * a Done button (with an extra button beside it on some screens).
 */
public class GuiBPOptionsScreen extends GuiScreen {

	public interface Layout {
		Object[] build(GuiBPOptionsScreen screen);
	}

	final GuiScreen parent;
	final String title;
	final Layout layout;
	String extraLabel;
	Runnable extra;
	GuiOptionsRowList list;
	/** Labels that change while the screen is open (a recording's time...). */
	final java.util.List<Runnable> live = new java.util.ArrayList<Runnable>();
	/** A key button waiting for a key. */
	BindButton waiting;

	public GuiBPOptionsScreen(GuiScreen parent, String title, Layout layout) {
		this.parent = parent;
		this.title = title;
		this.layout = layout;
	}

	GuiBPOptionsScreen footer(String label, Runnable r) {
		this.extraLabel = label;
		this.extra = r;
		return this;
	}

	public void initGui() {
		BPOptions.load();
		this.buttonList.clear();
		this.live.clear();
		this.waiting = null;
		if (this.extra != null) {
			this.buttonList.add(new GuiButton(201, this.width / 2 - 155, this.height - 27, 150, 20, this.extraLabel));
			this.buttonList.add(new GuiButton(200, this.width / 2 + 5, this.height - 27, 150, 20, I18n.format("gui.done")));
		} else {
			this.buttonList.add(new GuiButton(200, this.width / 2 - 100, this.height - 27, I18n.format("gui.done")));
		}
		this.list = new GuiOptionsRowList(this.mc, this.width, this.height, 32, this.height - 32, 25, this.layout.build(this));
	}

	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.list.handleMouseInput();
	}

	protected void mouseClicked(int x, int y, int b) throws IOException {
		super.mouseClicked(x, y, b);
		this.list.mouseClicked(x, y, b);
	}

	protected void mouseReleased(int x, int y, int state) {
		super.mouseReleased(x, y, state);
		this.list.mouseReleased(x, y, state);
	}

	protected void actionPerformed(GuiButton b) throws IOException {
		if (b.id == 200) {
			this.mc.gameSettings.saveOptions();
			this.mc.displayGuiScreen(this.parent);
		} else if (b.id == 201 && this.extra != null) {
			this.extra.run();
		}
	}

	protected void keyTyped(char c, int key) throws IOException {
		if (this.waiting != null) { // a key button: Esc clears it, any other key sets it
			this.waiting.set(key == 1 ? 0 : key);
			this.waiting = null;
			return;
		}
		if (key == 1) this.mc.gameSettings.saveOptions();
		super.keyTyped(c, key);
	}

	public void updateScreen() {
		super.updateScreen();
		for (Runnable r : this.live) r.run();
	}

	public void drawScreen(int mouseX, int mouseY, float pt) {
		this.drawDefaultBackground();
		this.list.drawScreen(mouseX, mouseY, pt);
		this.drawCenteredString(this.fontRendererObj, this.title, this.width / 2, 12, 0xFFFFFF);
		super.drawScreen(mouseX, mouseY, pt);
	}

	// ------------------------------------------------------------------ helpers
	/** A 1.12 on/off option under a modern name ("Closed Captions: OFF"). */
	static GuiButton vanillaToggle(final String label, final GameSettings.Options o) {
		final Minecraft mc = Minecraft.getMinecraft();
		final BPOptions.ActionButton[] b = new BPOptions.ActionButton[1];
		b[0] = new BPOptions.ActionButton(label + ": " + (mc.gameSettings.getOptionOrdinalValue(o) ? "ON" : "OFF"), 0, 0, 150, () -> {
			mc.gameSettings.setOptionValue(o, 1);
			b[0].displayString = label + ": " + (mc.gameSettings.getOptionOrdinalValue(o) ? "ON" : "OFF");
		});
		return b[0];
	}

	static BPOptions.SettingButton btn(BPOptions.Setting s) {
		return new BPOptions.SettingButton(s, 0, 0, 150);
	}

	static BPOptions.SettingSlider sld(BPOptions.Setting s) {
		return new BPOptions.SettingSlider(s, 0, 0, 150);
	}

	static BPOptions.SoundSlider snd(SoundCategory c, String name) {
		return new BPOptions.SoundSlider(c, name, 0, 0, 150);
	}

	static GuiButton off(String text) {
		return BPOptions.disabled(text, 0, 0, 150);
	}

	static GuiButton link(String text, Runnable r) {
		return new BPOptions.ActionButton(text, 0, 0, 150, r);
	}

	static final Object FULL = GuiOptionsRowList.FULL, HALF = GuiOptionsRowList.HALF;

	// ------------------------------------------------------------------ the screens
	public static GuiScreen sound(GuiScreen parent) {
		return new GuiBPOptionsScreen(parent, I18n.format("options.sounds.title"), s -> new Object[] {
				FULL, snd(SoundCategory.MASTER, "Master Volume"),
				snd(SoundCategory.MUSIC, "Music"), snd(SoundCategory.RECORDS, "Jukebox/Note Blocks"),
				snd(SoundCategory.WEATHER, "Weather"), snd(SoundCategory.BLOCKS, "Blocks"),
				snd(SoundCategory.HOSTILE, "Hostile Mobs"), snd(SoundCategory.NEUTRAL, "Friendly Mobs"),
				snd(SoundCategory.PLAYERS, "Players"), snd(SoundCategory.AMBIENT, "Ambient/Environment"),
				snd(SoundCategory.VOICE, "Narrator/Voice"), sld(BPOptions.UI_VOLUME),
				FULL, link("Device: System Default", () -> {
				}),
				vanillaToggle("Closed Captions", GameSettings.Options.SHOW_SUBTITLES), off("Directional Audio: OFF"),
				btn(BPOptions.MUSIC_FREQUENCY), btn(BPOptions.MUSIC_TOAST) });
	}

	public static GuiScreen controls(GuiScreen parent) {
		final Minecraft mc = Minecraft.getMinecraft();
		return new GuiBPOptionsScreen(parent, I18n.format("controls.title"), s -> new Object[] {
				link("Mouse Settings...", () -> mc.displayGuiScreen(mouse(s))),
				link("Key Binds...", () -> mc.displayGuiScreen(new GuiControls(s, mc.gameSettings))),
				btn(BPOptions.TOGGLE_SNEAK), btn(BPOptions.TOGGLE_SPRINT),
				btn(BPOptions.TOGGLE_ATTACK), btn(BPOptions.TOGGLE_USE),
				vanillaToggle("Auto-Jump", GameSettings.Options.AUTO_JUMP), sld(BPOptions.SPRINT_WINDOW),
				HALF, btn(BPOptions.OPERATOR_TAB) });
	}

	public static GuiScreen mouse(GuiScreen parent) {
		return new GuiBPOptionsScreen(parent, "Mouse Settings", s -> new Object[] {
				GameSettings.Options.SENSITIVITY, GameSettings.Options.INVERT_MOUSE,
				GameSettings.Options.TOUCHSCREEN, off("Raw Input: ON") });
	}

	public static GuiScreen chat(GuiScreen parent) {
		return new GuiBPOptionsScreen(parent, "Chat Settings", s -> new Object[] {
				GameSettings.Options.CHAT_VISIBILITY, GameSettings.Options.CHAT_COLOR,
				GameSettings.Options.CHAT_LINKS, GameSettings.Options.CHAT_LINKS_PROMPT,
				GameSettings.Options.CHAT_OPACITY, sld(BPOptions.TEXT_BG_OPACITY),
				GameSettings.Options.CHAT_SCALE, sld(BPOptions.LINE_SPACING),
				sld(BPOptions.CHAT_DELAY), GameSettings.Options.CHAT_WIDTH,
				GameSettings.Options.CHAT_HEIGHT_FOCUSED, GameSettings.Options.CHAT_HEIGHT_UNFOCUSED,
				off("Narrator: Not Available"), btn(BPOptions.COMMAND_SUGGESTIONS),
				off("Hide Matched Names: ON"), GameSettings.Options.REDUCED_DEBUG_INFO,
				off("Only Show Secure Chat: OFF"), btn(BPOptions.SAVE_UNSENT) });
	}

	public static GuiScreen accessibility(GuiScreen parent) {
		final Minecraft mc = Minecraft.getMinecraft();
		return new GuiBPOptionsScreen(parent, "Accessibility Settings", s -> new Object[] {
				off("Narrator: Not Available"), link("Controls...", () -> mc.displayGuiScreen(controls(s))),
				vanillaToggle("Closed Captions", GameSettings.Options.SHOW_SUBTITLES), off("High Contrast: OFF"),
				off("Menu Background Blur: OFF"), sld(BPOptions.TEXT_BG_OPACITY),
				btn(BPOptions.TEXT_BACKGROUND), GameSettings.Options.CHAT_OPACITY,
				sld(BPOptions.LINE_SPACING), sld(BPOptions.CHAT_DELAY),
				sld(BPOptions.NOTIFICATION_TIME), vanillaToggle("View Bobbing", GameSettings.Options.VIEW_BOBBING),
				sld(BPOptions.DISTORTION), sld(BPOptions.FOV_EFFECTS),
				sld(BPOptions.DARKNESS_PULSING), sld(BPOptions.DAMAGE_TILT),
				sld(BPOptions.GLINT_SPEED), sld(BPOptions.GLINT_STRENGTH),
				btn(BPOptions.HIDE_SKY_FLASHES), off("Monochrome Logo: OFF"),
				sld(BPOptions.PANORAMA_SPEED), btn(BPOptions.HIDE_SPLASH),
				off("Narrator Hotkey: OFF"), off("Rotate with Minecarts: OFF"),
				HALF, btn(BPOptions.HIGH_CONTRAST_OUTLINES) })
				.footer("Accessibility Guide", () -> net.lax1dude.eaglercraft.EagRuntime.openLink("https://www.minecraft.net/en-us/accessibility"));
	}

	// ------------------------------------------------------------------ Borealis module settings
	/** A Borealis module setting as an options button: ON/OFF, a cycling choice, or a slider. */
	static GuiButton mod(final borealis.client.settings.Setting st) {
		if (st.isSlider()) return new ModSlider(st);
		final BPOptions.ActionButton[] b = new BPOptions.ActionButton[1];
		b[0] = new BPOptions.ActionButton(modText(st), 0, 0, 150, () -> {
			if (st.isCheck()) {
				st.setValBoolean(!st.getValBoolean());
			} else if (st.isCombo()) {
				java.util.List<String> o = st.getOptions();
				int i = o.indexOf(st.getValString());
				st.setValString(o.get((i + 1) % o.size()));
			}
			b[0].displayString = modText(st);
		});
		return b[0];
	}

	static String modText(borealis.client.settings.Setting st) {
		if (st.isCheck()) return st.getName() + ": " + (st.getValBoolean() ? "ON" : "OFF");
		return st.getName() + ": " + st.getValString();
	}

	/** A slider for a module setting ("Game volume: 150%", "Max length: 120 s"). */
	static final class ModSlider extends BPOptions.Slider {
		final borealis.client.settings.Setting st;

		ModSlider(borealis.client.settings.Setting st) {
			super(0, 0, 150);
			this.st = st;
			refresh();
		}

		float read() {
			double r = st.getMax() - st.getMin();
			return r <= 0 ? 0 : (float) ((st.getValDouble() - st.getMin()) / r);
		}

		void write(float v) {
			double d = st.getMin() + v * (st.getMax() - st.getMin());
			st.setValDouble(st.onlyInt() ? Math.round(d) : d);
		}

		String label() {
			String n = st.getName(), unit = "";
			int i = n.indexOf(" (");
			if (i > 0 && n.endsWith(")")) {
				String u = n.substring(i + 2, n.length() - 1);
				n = n.substring(0, i);
				unit = u.equals("%") ? "%" : u.equals("sec") ? " s" : " " + u;
			}
			double v = st.getValDouble();
			String num = st.onlyInt() ? String.valueOf((int) Math.round(v)) : net.lax1dude.eaglercraft.HString.format("%.1f", v);
			return n + ": " + num + unit;
		}
	}

	/** A key setting: click it, then press a key (Esc clears it). */
	static final class BindButton extends GuiButton implements BPOptions.Pressable {
		final borealis.client.settings.Setting st;
		final GuiBPOptionsScreen screen;

		BindButton(GuiBPOptionsScreen screen, borealis.client.settings.Setting st) {
			super(0, 0, 0, 150, 20, "");
			this.st = st;
			this.screen = screen;
			text();
		}

		void text() {
			this.displayString = st.getName() + ": " + borealis.client.settings.Setting.keyName(st.getKey());
		}

		public void press() {
			if (screen.waiting != null) screen.waiting.text();
			screen.waiting = this;
			this.displayString = "> " + st.getName() + ": press a key <";
		}

		void set(int key) {
			st.setKey(key);
			text();
		}
	}

	/** A button whose text is worked out again every tick. */
	static GuiButton liveLink(GuiBPOptionsScreen s, final java.util.function.Supplier<String> text, Runnable r) {
		final BPOptions.ActionButton b = new BPOptions.ActionButton(text.get(), 0, 0, 150, r);
		s.live.add(() -> b.displayString = text.get());
		return b;
	}

	/** Turns a whole module on or off ("Record games: ON"). */
	static GuiButton moduleToggle(final String label, final borealis.client.module.Module m) {
		final BPOptions.ActionButton[] b = new BPOptions.ActionButton[1];
		b[0] = new BPOptions.ActionButton(label + ": " + (m.isToggled() ? "ON" : "OFF"), 0, 0, 150, () -> {
			m.toggle();
			b[0].displayString = label + ": " + (m.isToggled() ? "ON" : "OFF");
		});
		return b[0];
	}

	/** Replays: recording settings, watching settings, and the way into the replay list. */
	public static GuiScreen replays(final GuiScreen parent) {
		final Minecraft mc = Minecraft.getMinecraft();
		final borealis.client.module.misc.Replays r = borealis.client.module.misc.Replays.INSTANCE;
		if (r == null) return parent;
		return new GuiBPOptionsScreen(parent, "Replays", s -> new Object[] {
				FULL, link("Open Replays...", () -> mc.displayGuiScreen(new borealis.client.replay.GuiReplays(s))),
				"Recording",
				moduleToggle("Record games", r), mod(r.servers),
				mod(r.single), mod(r.keepN),
				mod(r.dot), mod(r.markerKey),
				mod(r.autoThumb), mod(r.renameDialog),
				FULL, liveLink(s, () -> borealis.client.replay.ReplayRecorder.isRecording()
						? "Stop & Save Recording (" + borealis.client.replay.ReplayController.time(borealis.client.replay.ReplayRecorder.seconds() * 1000.0) + ")"
						: "Not recording right now", () -> {
							if (borealis.client.replay.ReplayRecorder.isRecording()) borealis.client.replay.ReplayRecorder.finish();
						}),
				"Watching",
				mod(r.skipLen), mod(r.startSpeed),
				mod(r.cameraStart), mod(r.atEnd),
				mod(r.camera), mod(r.interp),
				mod(r.pathPreview), mod(r.timelineLen),
				mod(r.rememberHidden), mod(r.showChat),
				mod(r.showTimeline), mod(r.showHints),
				FULL, mod(r.hideModHud),
				"Rendering",
				mod(r.renderPreset), mod(r.renderFps),
				mod(r.renderW), mod(r.renderH),
				mod(r.renderMbps), mod(r.renderNametags),
				mod(r.renderChroma), mod(r.renderDownload),
				FULL, off("Keys: T mouse, P play, I / O keyframes, M marker, N picture, B players"),
				FULL, off("X presets, C clear, V sync, Z light, H path, J / L / K roll, Ctrl+Z undo") });
	}

	/** Recording & Clips: one recorder for F8, this page and .clip, with all its settings. */
	public static GuiScreen recording(final GuiScreen parent) {
		final Minecraft mc = Minecraft.getMinecraft();
		final borealis.client.module.misc.Clips c = borealis.client.module.misc.Clips.INSTANCE;
		if (c == null) return record(parent);
		return new GuiBPOptionsScreen(parent, "Recording & Clips", s -> new Object[] {
				FULL, liveLink(s, c::buttonLabel, () -> {
					boolean starting = !c.busy();
					c.toggleRecording();
					if (starting && c.busy() && mc.world != null) mc.displayGuiScreen(null); // back to the game to record it
				}),
				link("Save Instant Replay", () -> {
					c.saveReplay();
					if (mc.world != null) mc.displayGuiScreen(null);
				}), link("Open Clips...", () -> mc.displayGuiScreen(new borealis.client.ui.GuiScreenshots(s).clips())),
				"Video",
				mod(c.quality), mod(c.bitrate),
				mod(c.fps), mod(c.resolution),
				mod(c.format), mod(c.codec),
				"Audio",
				mod(c.sound), mod(c.gameVol),
				mod(c.mic), mod(c.micVol),
				FULL, mod(c.audioKbps),
				"Controls",
				new BindButton(s, c.key), new BindButton(s, c.pauseKey),
				mod(c.noLimit), mod(c.maxLen),
				mod(c.countdown), mod(c.autoRecord),
				FULL, mod(c.leaveStop),
				"While Recording",
				mod(c.badge), mod(c.sounds),
				mod(c.hideHud), mod(c.hideChat),
				FULL, mod(c.popups),
				"Saving",
				mod(c.download), mod(c.fileName),
				FULL, mod(c.keep),
				"Instant Replay",
				mod(c.replay), new BindButton(s, c.replayKey),
				mod(c.replayLen), mod(c.replayQuality) });
	}

	/** Shaders: a picture pass over the world (colour grading, bloom, vignette...). */
	public static GuiScreen shaders(GuiScreen parent) {
		return new GuiBPOptionsScreen(parent, "Shaders", s -> new Object[] {
				FULL, link("Shader Packs (OptiFine .zip)...", () -> Minecraft.getMinecraft().displayGuiScreen(new GuiShaderPacks(s))),
				FULL, link("PBR Shaders (EaglercraftX): " + (Minecraft.getMinecraft().gameSettings.shaders ? "ON" : "OFF") + "...",
						() -> Minecraft.getMinecraft().displayGuiScreen(new net.lax1dude.eaglercraft.opengl.ext.deferred.gui.GuiShaderConfig(s))),
				pbrPresetButton(), sld(BPOptions.PBR_SCALE),
				btn(BPOptions.PBR_AUTO_SCALE), btn(BPOptions.PBR_REFLECTIONS),
				FULL, btn(BPOptions.SHADER_PRESET),
				sld(BPOptions.SHADER_STRENGTH), sld(BPOptions.SHADER_BLOOM),
				sld(BPOptions.SHADER_VIGNETTE), sld(BPOptions.SHADER_SHARPEN),
				FULL, off(net.lax1dude.eaglercraft.opengl.PostShaders.failed() ? "Shaders aren't supported on this device" : "Presets: Vibrant, Cinematic, Warm Sunset, Cool Night, Dreamy, Retro, Noir") });
	}

	static final String[] PBR_PRESETS = { "Low", "Medium", "High", "Ultra" };

	/** Which preset the current PBR settings match, or -1. */
	static int pbrPreset() {
		net.lax1dude.eaglercraft.opengl.ext.deferred.EaglerDeferredConfig c = Minecraft.getMinecraft().gameSettings.deferredShaderConf;
		for (int i = 0; i < PBR_PRESETS.length; i++) {
			net.lax1dude.eaglercraft.opengl.ext.deferred.EaglerDeferredConfig t = new net.lax1dude.eaglercraft.opengl.ext.deferred.EaglerDeferredConfig();
			applyPbrPreset(t, i);
			if (c.wavingBlocks == t.wavingBlocks && c.ssao == t.ssao && c.shadowsSun == t.shadowsSun && c.shadowsColored == t.shadowsColored
					&& c.shadowsSmoothed == t.shadowsSmoothed && c.useEnvMap == t.useEnvMap && c.realisticWater == t.realisticWater
					&& c.lightShafts == t.lightShafts && c.raytracing == t.raytracing && c.lensFlares == t.lensFlares && c.bloom == t.bloom
					&& c.subsurfaceScattering == t.subsurfaceScattering) return i;
		}
		return -1;
	}

	/** One-click PBR quality: from fast (Low) to everything on (Ultra). */
	static void applyPbrPreset(net.lax1dude.eaglercraft.opengl.ext.deferred.EaglerDeferredConfig c, int p) {
		c.wavingBlocks = p >= 1;
		c.dynamicLights = true;
		c.ssao = p >= 1;
		c.shadowsSun = p == 0 ? 1 : p == 1 ? 2 : p == 2 ? 3 : 4;
		c.shadowsColored = p >= 3;
		c.shadowsSmoothed = p >= 1;
		c.useEnvMap = p >= 2;
		c.realisticWater = p >= 1;
		c.lightShafts = p >= 3;
		c.raytracing = p >= 2;
		c.lensDistortion = false;
		c.lensFlares = p >= 1;
		c.bloom = p >= 3;
		c.fxaa = true;
		c.subsurfaceScattering = p >= 1;
	}

	static GuiButton pbrPresetButton() {
		final Minecraft mc = Minecraft.getMinecraft();
		final BPOptions.ActionButton[] b = new BPOptions.ActionButton[1];
		int cur = pbrPreset();
		b[0] = new BPOptions.ActionButton("PBR Quality: " + (cur < 0 ? "Custom" : PBR_PRESETS[cur]), 0, 0, 150, () -> {
			int next = (pbrPreset() + 1) % PBR_PRESETS.length;
			applyPbrPreset(mc.gameSettings.deferredShaderConf, next);
			mc.gameSettings.saveOptions();
			b[0].displayString = "PBR Quality: " + PBR_PRESETS[next];
			if (mc.gameSettings.shaders && mc.renderGlobal != null) {
				net.lax1dude.eaglercraft.opengl.ext.deferred.program.ShaderSource.clearCache();
				mc.renderGlobal.loadRenderers(); // rebuilds the pipeline with the new effects
			}
		});
		return b[0];
	}

	/** "Record Screen...": starts or stops a recording of the game (saved to the Clips tab and downloaded when stopped). */
	public static GuiScreen record(final GuiScreen parent) {
		final Minecraft mc = Minecraft.getMinecraft();
		return new GuiBPOptionsScreen(parent, "Record Screen", s -> new Object[] {
				FULL, link(net.lax1dude.eaglercraft.EagRuntime.isRecording() ? "Stop Recording (saves the video)" : "Start Recording", () -> {
					if (net.lax1dude.eaglercraft.EagRuntime.isRecording()) net.lax1dude.eaglercraft.EagRuntime.stopRecording();
					else if (!net.lax1dude.eaglercraft.EagRuntime.startRecording()) {
						mc.displayGuiScreen(new GuiYesNo((r, id) -> mc.displayGuiScreen(parent), "Recording isn't supported", "This browser can't record the game screen.", "OK", "Back", 0));
						return;
					}
					mc.displayGuiScreen(parent);
				}) });
	}
}
