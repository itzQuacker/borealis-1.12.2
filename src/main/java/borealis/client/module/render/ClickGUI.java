package borealis.client.module.render;

import borealis.client.Clickgui.ClickGui;
import borealis.client.Clickgui.WindowClickGui;
import borealis.client.Clickgui.marlow.MarlowClickGui;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import net.minecraft.client.Minecraft;

/** Not a real toggle: "enabling" it just opens the menu. Holds UI settings. */
public class ClickGUI extends Module {

	/**
	 * Window = desktop-window menu with a dock (default), Modern = single
	 * panel with sidebar, Panels = Marlow Client style port (GPLv3).
	 * Named "Menu layout" so values saved under older setting names are ignored.
	 */
	public final Setting style = addMode("Menu layout", "Modern", "Modern", "Window", "Panels");
	public final Setting menuTheme = addMode("Menu theme", "Midnight", Theme.THEME_NAMES);
	public final Setting accent = addMode("Accent", "Blue", Theme.ACCENT_NAMES);
	public final Setting accentGradient = addCheck("Accent gradient", false);
	public final Setting gradientColour = addMode("Gradient colour", "Purple", Theme.ACCENT_NAMES);
	public final Setting gradientAnimated = addCheck("Animated gradient", true);
	public final Setting gradientSpeed = addSlider("Gradient speed", 3, 0, 10, true);
	public final Setting notifications = addCheck("Notifications", true);
	public final Setting customMenu = addCheck("Custom menus", true); // home + multiplayer screens
	/** 1.21 look for the vanilla screens: modern buttons, sliders, text boxes and lists without dirt. */
	public final Setting modernMenus = addCheck("Modern menus", true);
	/** Minecraft = the 1.21 title screen with the panorama; Borealis = the aurora card menu. */
	public final Setting titleScreen = addMode("Title screen", "Borealis", "Minecraft", "Borealis");
	/** Command suggestion list above the chat box while typing a /command, and a colour code preview. */
	public final Setting chatSuggestions = addCheck("Chat suggestions", true);
	/** Keep chat and sent messages after leaving a server or reloading. */
	public final Setting keepChat = addCheck("Keep chat history", true);
	/** Animated background behind menus outside a world. */
	public final Setting background = addMode("Menu background", "Northern lights", "Northern lights", "Aurora", "Nebula",
			"Ocean", "Sunset", "Neon city", "Lava", "Forest", "Aurora peaks", "Cherry grove", "Galaxy", "Crystal cave");
	/** Picking a picture background also switches the accent colours to the ones made for it. */
	public final Setting matchTheme = addCheck("Theme follows background", true);
	/** Menu sound pack. */
	public final Setting clickSound = addMode("UI sounds", "Borealis", "Borealis", "Default", "Soft", "Pop", "Pling", "Ding", "Bubble", "Off");
	public final Setting clickEverywhere = addCheck("Sound on every click", true);
	public final Setting menuMusic = addMode("Menu music", "Default", "Default", "Calm", "Creative", "Nether", "The End", "Credits", "Off");
	/** Anti-aliased Inter font for all client UI text instead of the blocky vanilla font. */
	public final Setting smoothFont = addCheck("Smooth font", true);
	/** Used when Accent is "Custom". */
	public final Setting customRed = addSlider("Custom red", 59, 0, 255, true);
	public final Setting customGreen = addSlider("Custom green", 130, 0, 255, true);
	public final Setting customBlue = addSlider("Custom blue", 246, 0, 255, true);
	/** Second gradient colour when "Gradient colour" is "Custom" (set with the colour wheel). */
	public final Setting gradRed = addSlider("Gradient red", 139, 0, 255, true);
	public final Setting gradGreen = addSlider("Gradient green", 92, 0, 255, true);
	public final Setting gradBlue = addSlider("Gradient blue", 246, 0, 255, true);
	public final Setting toastPosition = addMode("Toast position", "Bottom right", "Bottom right", "Top right", "Bottom left", "Top left");
	public final Setting toastTime = addSlider("Toast seconds", 2.2, 1, 6, false);
	// buttons (they switch themselves back off)
	public final Setting tooltips = addCheck("Setting tooltips", true);
	/** A line under each setting saying what it does. */
	public final Setting settingDescriptions = addCheck("Setting descriptions", true);
	public final Setting keybinds = addCheck("Keybinds", false);
	public final Setting profilesButton = addCheck("Config profiles", false);
	public final Setting downloadBackup = addCheck("Download config backup", false);
	public final Setting loadBackup = addCheck("Load config backup", false);

	/** The one instance, for fast access from render code (no name lookups per frame). */
	public static ClickGUI INSTANCE;

	public ClickGUI() {
		super("ClickGUI", "Menu settings: style, accent colour, home screen", Category.RENDER);
		this.visible = false;
		INSTANCE = this;
	}

	private String lastBackground;

	/** Applies the matching theme when the menu background is changed. */
	@Override
	public void onTickAlways() {
		checkBackground();
	}

	public void checkBackground() {
		String bg = background.getValString();
		if (lastBackground != null && !bg.equals(lastBackground) && matchTheme.getValBoolean()) {
			borealis.client.ui.ImageBackgrounds.applyTheme(this,
					borealis.client.ui.ImageBackgrounds.indexOf(bg));
		}
		lastBackground = bg;
	}

	@Override
	public void onEnable() {
		// deferred to the next tick, so the key press / closing chat that
		// triggered this cannot immediately close the menu again
		borealis.client.Borealis.instance.requestOpenGui();
		resetToggleSilently();
	}

	/** Opens whichever menu style is selected. */
	/** Opens the menu straight on one module's settings (Modern layout; others just open). */
	public void openSettings(borealis.client.module.Module m) {
		Minecraft mc = Minecraft.getMinecraft();
		if (style.getValString().equals("Modern")) {
			ClickGui g = new ClickGui();
			g.showSettings(m);
			mc.displayGuiScreen(g);
		} else {
			open();
		}
	}

	public void open() {
		Minecraft mc = Minecraft.getMinecraft();
		borealis.client.ui.UiSound.opened();
		String s = style.getValString();
		if (s.equals("Modern")) {
			mc.displayGuiScreen(new ClickGui());
		} else if (s.equals("Panels")) {
			mc.displayGuiScreen(MarlowClickGui.getInstance());
		} else {
			mc.displayGuiScreen(new WindowClickGui());
		}
	}
}
