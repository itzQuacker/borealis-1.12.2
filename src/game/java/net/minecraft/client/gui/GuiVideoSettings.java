package net.minecraft.client.gui;

import java.io.IOException;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;

public class GuiVideoSettings extends GuiScreen {
	private final GuiScreen parentGuiScreen;
	protected String screenTitle = "Video Settings";
	private final GameSettings guiGameSettings;
	private GuiListExtended optionsRowList;

	/** An array of all of GameSettings.Options's video options. */
	private static final GameSettings.Options[] VIDEO_OPTIONS = new GameSettings.Options[] {
			GameSettings.Options.GRAPHICS, GameSettings.Options.RENDER_DISTANCE, GameSettings.Options.AMBIENT_OCCLUSION,
			GameSettings.Options.FRAMERATE_LIMIT, GameSettings.Options.ANAGLYPH, GameSettings.Options.VIEW_BOBBING,
			GameSettings.Options.GUI_SCALE, GameSettings.Options.ATTACK_INDICATOR, GameSettings.Options.GAMMA,
			GameSettings.Options.RENDER_CLOUDS, GameSettings.Options.PARTICLES, GameSettings.Options.USE_FULLSCREEN,
			GameSettings.Options.ENABLE_VSYNC, GameSettings.Options.MIPMAP_LEVELS,
			GameSettings.Options.ENTITY_SHADOWS, GameSettings.Options.FOG, GameSettings.Options.FNAW_SKINS,
			GameSettings.Options.HUD_FPS, GameSettings.Options.HUD_COORDS, GameSettings.Options.CHUNK_UPDATES, GameSettings.Options.CHUNK_FIX,
			GameSettings.Options.OF_CUSTOM_ITEMS };

	/** Borealis: the 1.21.11 layout, in sections (built fresh each time: it holds buttons). */
	private Object[] modernLayout() {
		final net.minecraft.client.Minecraft m = this.mc;
		final BPOptions.ActionButton[] preset = new BPOptions.ActionButton[1];
		final boolean shaders = !borealis.client.Variant.vanilla(); // Borealis: Shaders lives here, next to the preset
		preset[0] = new BPOptions.ActionButton(presetText(), 0, 0, shaders ? 150 : 310, () -> {
			m.gameSettings.setOptionValue(GameSettings.Options.GRAPHICS, 1);
			preset[0].displayString = presetText();
		});
		final GuiScreen self = this;
		Object shaderBtn = shaders ? new BPOptions.ActionButton("Shaders...", 0, 0, 150, () -> {
			m.gameSettings.saveOptions();
			m.displayGuiScreen(GuiBPOptionsScreen.shaders(self));
		}) : null;
		return new Object[] { "Display",
			GameSettings.Options.FRAMERATE_LIMIT, GameSettings.Options.ENABLE_VSYNC,
			GameSettings.Options.REDUCE_FPS_AFK, GameSettings.Options.GUI_SCALE,
			GameSettings.Options.USE_FULLSCREEN, GameSettings.Options.GAMMA,
			"Quality & Performance", shaders ? preset[0] : GuiOptionsRowList.FULL, shaders ? shaderBtn : preset[0],
			GameSettings.Options.BIOME_BLEND, GameSettings.Options.RENDER_DISTANCE,
			GameSettings.Options.CHUNK_UPDATES, BPOptions.disabled("Simulation Distance: " + m.gameSettings.renderDistanceChunks + " Chunks", 0, 0, 150),
			GameSettings.Options.AMBIENT_OCCLUSION, GameSettings.Options.RENDER_CLOUDS,
			GameSettings.Options.PARTICLES, GameSettings.Options.CHUNK_FIX,
			GameSettings.Options.MIPMAP_LEVELS, GameSettings.Options.ENTITY_SHADOWS,
			GameSettings.Options.ENTITY_DISTANCE, BPOptions.disabled("Menu Background Blur: OFF", 0, 0, 150),
			GameSettings.Options.FOG, GameSettings.Options.SEE_THROUGH_LEAVES,
			BPOptions.disabled("Improved Transparency: OFF", 0, 0, 150), BPOptions.disabled("Texture Filtering: None", 0, 0, 150),
			BPOptions.disabled("Anisotropic Filtering: OFF", 0, 0, 150), GameSettings.Options.WEATHER_RADIUS,
			"Preferences", new BPOptions.SettingButton(BPOptions.SHOW_VIGNETTE, 0, 0, 150), GameSettings.Options.VIEW_BOBBING,
			GameSettings.Options.ATTACK_INDICATOR, GameSettings.Options.OF_CUSTOM_ITEMS,
			GameSettings.Options.HUD_FPS, GameSettings.Options.HUD_COORDS,
			GameSettings.Options.FNAW_SKINS, GameSettings.Options.ANAGLYPH };
	}

	private String presetText() {
		return "Preset: " + (this.mc.gameSettings.fancyGraphics ? "Fancy" : "Fast");
	}

	public GuiVideoSettings(GuiScreen parentScreenIn, GameSettings gameSettingsIn) {
		this.parentGuiScreen = parentScreenIn;
		this.guiGameSettings = gameSettingsIn;
	}

	/**
	 * Adds the buttons (and other controls) to the screen in question. Called when
	 * the GUI is displayed and when the window resizes, the buttonList is cleared
	 * beforehand.
	 */
	public void initGui() {
		this.screenTitle = I18n.format("options.videoTitle");
		this.buttonList.clear();
		this.buttonList.add(new GuiButton(200, this.width / 2 - 100, this.height - 27, I18n.format("gui.done")));

		this.optionsRowList = borealis.client.ui.ModernUI.on()
				? new GuiOptionsRowList(this.mc, this.width, this.height, 32, this.height - 32, 25, this.modernLayout())
				: new GuiOptionsRowList(this.mc, this.width, this.height, 32, this.height - 32, 25, VIDEO_OPTIONS);
	}

	/**
	 * Handles mouse input.
	 */
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.optionsRowList.handleMouseInput();
	}

	/**
	 * Fired when a key is typed (except F11 which toggles full screen). This is the
	 * equivalent of KeyListener.keyTyped(KeyEvent e). Args : character (character
	 * on the key), keyCode (lwjgl Keyboard key code)
	 */
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.gameSettings.saveOptions();
		}

		super.keyTyped(typedChar, keyCode);
	}

	/**
	 * Called by the controls from the buttonList when activated. (Mouse pressed for
	 * buttons)
	 */
	protected void actionPerformed(GuiButton button) throws IOException {
		if (button.enabled) {
			if (button.id == 200) {
				this.mc.gameSettings.saveOptions();
				this.mc.displayGuiScreen(this.parentGuiScreen);
			}
		}
	}

	/**
	 * Called when the mouse is clicked. Args: mouseX, mouseY, clickedButton
	 */
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		int i = this.guiGameSettings.guiScale;
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.optionsRowList.mouseClicked(mouseX, mouseY, mouseButton);

		if (this.guiGameSettings.guiScale != i) {
			ScaledResolution scaledresolution = mc.scaledResolution = new ScaledResolution(mc);
			int j = scaledresolution.getScaledWidth();
			int k = scaledresolution.getScaledHeight();
			this.setWorldAndResolution(this.mc, j, k);
			this.mc.notifRenderer.setResolution(this.mc, j, k, scaledresolution.getScaleFactor());
		}
	}

	/**
	 * Called when a mouse button is released.
	 */
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		int i = this.guiGameSettings.guiScale;
		super.mouseReleased(mouseX, mouseY, state);
		this.optionsRowList.mouseReleased(mouseX, mouseY, state);

		if (this.guiGameSettings.guiScale != i) {
			ScaledResolution scaledresolution = mc.scaledResolution = new ScaledResolution(mc);
			int j = scaledresolution.getScaledWidth();
			int k = scaledresolution.getScaledHeight();
			this.setWorldAndResolution(this.mc, j, k);
		}
	}

	/**
	 * Draws the screen and all the components in it.
	 */
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.optionsRowList.drawScreen(mouseX, mouseY, partialTicks);
		this.drawCenteredString(this.fontRendererObj, this.screenTitle, this.width / 2, 5, 16777215);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
