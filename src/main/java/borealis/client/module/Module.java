package borealis.client.module;

import java.util.ArrayList;
import java.util.Arrays;

import borealis.client.Borealis;
import borealis.client.settings.Setting;
import net.minecraft.client.Minecraft;

public class Module {

	protected static Minecraft mc = Minecraft.getMinecraft();

	private String name, description;
	private int key;
	private Category category;
	private boolean toggled;
	public boolean visible = true;
	/** Part of the client itself: always on and not listed in any menu, search or key list. */
	public boolean builtIn;

	public Module(String name, String description, Category category) {
		super();
		this.name = name;
		this.description = description;
		this.key = 0;
		this.category = category;
		this.toggled = false;
	}

	// ---- settings helpers -------------------------------------------------

	protected Setting addCheck(String name, boolean value) {
		Setting s = new Setting(name, this, value);
		Borealis.instance.settingsManager.rSetting(s);
		return s;
	}

	protected Setting addSlider(String name, double value, double min, double max, boolean onlyInt) {
		Setting s = new Setting(name, this, value, min, max, onlyInt);
		Borealis.instance.settingsManager.rSetting(s);
		return s;
	}

	/** A hotkey setting: click it in the menu, then press any key or mouse button. */
	protected Setting addBind(String name, int key) {
		Setting s = new Setting(name, this, key);
		Borealis.instance.settingsManager.rSetting(s);
		return s;
	}

	/** A colour picked on a colour wheel (with optional gradient / pulse / rainbow animation). */
	protected Setting addColor(String name, int rgb) {
		Setting s = Setting.color(name, this, rgb);
		Borealis.instance.settingsManager.rSetting(s);
		return s;
	}

	protected Setting addMode(String name, String value, String... options) {
		Setting s = new Setting(name, this, value, new ArrayList<String>(Arrays.asList(options)));
		Borealis.instance.settingsManager.rSetting(s);
		return s;
	}

	/** Extra text shown next to the module name in the HUD list, or null. */
	public String getInfo() {
		return null;
	}

	// ---- state ------------------------------------------------------------

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public int getKey() {
		return key;
	}

	public void setKey(int key) {
		this.key = key;
	}

	public boolean isToggled() {
		return toggled;
	}

	public void setToggled(boolean toggled) {
		if (this.toggled == toggled) return;
		if (toggled && !borealis.client.util.ServerRules.mayEnable(this)) return; // Tierfall: looks-only mods
		this.toggled = toggled;

		try { // e.g. switched on from the home screen, where there is no player yet
			if (this.toggled) {
				this.onEnable();
			} else {
				this.onDisable();
			}
		} catch (RuntimeException e) {
			System.err.println("[Borealis] " + name + (toggled ? " onEnable" : " onDisable") + " failed: " + e);
		}
		notifyToggle();
	}

	/** Clears the toggled flag without calling onDisable (for button-like modules). */
	protected void resetToggleSilently() {
		this.toggled = false;
	}

	private void notifyToggle() {
		if (mc.player == null || name.equals("ClickGUI") || Borealis.instance == null
				|| Borealis.instance.moduleManager == null) {
			return; // startup / config load / menu button
		}
		Module gui = Borealis.instance.moduleManager.getModule("ClickGUI");
		if (gui instanceof borealis.client.module.render.ClickGUI
				&& !((borealis.client.module.render.ClickGUI) gui).notifications.getValBoolean()) {
			return;
		}
		borealis.client.ui.Notifications.push(name, toggled ? "Enabled" : "Disabled", toggled);
	}

	public void toggle() {
		if (builtIn) return;
		boolean was = this.toggled;
		setToggled(!this.toggled);
		if (this.toggled != was) borealis.client.ui.UiSound.toggled(this.toggled);
	}

	// ---- events (override what you need) -----------------------------------

	public void onEnable() {
	}

	public void onDisable() {
	}

	/** Called every client tick (20/s) while toggled on. */
	public void onUpdate() {
	}

	public void onRender2D() {
	}

	/** Called during the world render pass; use RenderUtil for drawing. */
	public void onRender3D(float partialTicks) {
	}

	public boolean onVelocity(int entityId) {
		return false;
	}

	/** Called for every chat message the server sends (colour codes included). */
	public void onChatReceived(String text) {
	}

	/** Called just before you hit an entity (the held item can still be changed). */
	public void onAttack(net.minecraft.entity.Entity target) {
	}

	/**
	 * Called right after the attack packet went out, in the same moment (before your
	 * movement for this tick is sent), so a follow-up hit is judged with the same fall.
	 */
	public void onAttackSent(net.minecraft.entity.Entity target) {
	}

	/**
	 * Called after knockback is applied to you. For hits the values are your new
	 * motion; for explosions they are the motion that was just added.
	 */
	public void onKnockback(double mx, double my, double mz, boolean explosion) {
	}

	/** Called once after the saved config (including Borealis.extra) is loaded. */
	public void onConfigLoaded() {
	}

	/** Called when the world changes (join, leave, dimension switch). */
	/** Called every tick even while the module is off (e.g. to pick up a chosen file). */
	public void onTickAlways() {
	}

	public void onWorldChange() {
	}

	/** Called for every packet the client is about to send. @return true to hold it back. */
	public boolean onSendPacket(net.minecraft.network.Packet<?> packet) {
		return false;
	}

	public String getName() {
		return this.name;
	}

	public Category getCategory() {
		return this.category;
	}
}
