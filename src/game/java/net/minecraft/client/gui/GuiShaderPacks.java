package net.minecraft.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.opengl.ext.optifine.OFPack;
import net.lax1dude.eaglercraft.opengl.ext.optifine.OFRenderer;

/**
 * Borealis: Options > Shaders > Shader Packs. Players add their own OptiFine shader packs
 * (the .zip files made for OptiFine on 1.8), pick one, or turn them off.
 */
public class GuiShaderPacks extends GuiScreen {

	private static final int ROWS = 8;
	private final GuiScreen parent;
	private List<String> packs = new ArrayList<String>();
	private String selected;
	private int scroll;
	private String message;

	public GuiShaderPacks(GuiScreen parent) {
		this.parent = parent;
	}

	public void initGui() {
		if (this.selected == null) this.selected = this.mc.gameSettings.ofShaderPack;
		this.packs = OFPack.list();
		this.scroll = Math.max(0, Math.min(this.scroll, this.packs.size() + 1 - ROWS));
		this.buttonList.clear();
		int x = this.width / 2 - 130;
		for (int i = 0; i < ROWS; i++) {
			int idx = this.scroll + i;
			if (idx > this.packs.size()) break;
			String name = idx == 0 ? "(none) - shader packs off" : this.packs.get(idx - 1);
			String key = idx == 0 ? "" : name;
			boolean sel = key.equals(this.selected);
			GuiButton b = new GuiButton(100 + idx, x, 36 + i * 22, 260, 20, (sel ? "§a> " : "") + name + (sel ? " <" : ""));
			this.buttonList.add(b);
		}
		if (this.packs.size() + 1 > ROWS) {
			this.buttonList.add(new GuiButton(3, x + 264, 36, 20, 20, "^"));
			this.buttonList.add(new GuiButton(4, x + 264, 36 + (ROWS - 1) * 22, 20, 20, "v"));
		}
		int y = this.height - 28;
		this.buttonList.add(new GuiButton(1, this.width / 2 - 154, y - 24, 150, 20, "Add Shader Pack (.zip)..."));
		GuiButton del = new GuiButton(2, this.width / 2 + 4, y - 24, 150, 20, "Delete Selected Pack");
		del.enabled = this.selected != null && !this.selected.isEmpty();
		this.buttonList.add(del);
		this.buttonList.add(new GuiButton(0, this.width / 2 - 100, y, 200, 20, "Done"));
	}

	protected void actionPerformed(GuiButton b) throws IOException {
		if (b.id == 0) {
			this.mc.gameSettings.ofShaderPack = this.selected == null ? "" : this.selected;
			if (!this.mc.gameSettings.ofShaderPack.isEmpty()) this.mc.gameSettings.shaders = false; // one or the other
			this.mc.gameSettings.saveOptions();
			if (this.mc.renderGlobal != null) this.mc.renderGlobal.loadRenderers();
			this.mc.displayGuiScreen(this.parent);
		} else if (b.id == 1) {
			EagRuntime.displayFileChooser("application/zip", "zip");
		} else if (b.id == 2) {
			if (this.selected != null && !this.selected.isEmpty()) {
				if (OFRenderer.active() && OFRenderer.instance.packName().equals(this.selected)) OFRenderer.select(null);
				OFPack.delete(this.selected);
				this.message = "Deleted \"" + this.selected + "\"";
				this.selected = "";
				this.initGui();
			}
		} else if (b.id == 3) {
			this.scroll = Math.max(0, this.scroll - 1);
			this.initGui();
		} else if (b.id == 4) {
			this.scroll++;
			this.initGui();
		} else if (b.id >= 100) {
			int idx = b.id - 100;
			this.selected = idx == 0 ? "" : this.packs.get(idx - 1);
			this.message = null;
			load();
			this.initGui();
		}
	}

	/** Loads the selected pack now, so its problems show here. */
	private void load() {
		if (this.selected == null || this.selected.isEmpty()) {
			OFRenderer.select(null);
			return;
		}
		if (OFRenderer.active() && OFRenderer.instance.packName().equals(this.selected)) return;
		this.mc.loadingScreen.eaglerShow("Loading shader pack...", this.selected);
		OFRenderer.select(this.selected);
	}

	public void updateScreen() {
		if (EagRuntime.fileChooserHasResult()) {
			FileChooserResult r = EagRuntime.getFileChooserResult();
			if (r != null) {
				try {
					String name = OFPack.importPack(r.fileName, r.fileData);
					this.selected = name;
					this.message = "Added \"" + name + "\"";
					load();
				} catch (Throwable t) {
					this.message = "§c" + (t.getMessage() != null ? t.getMessage() : t.toString());
				}
				this.initGui();
			}
		}
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.drawCenteredString(this.fontRendererObj, "Shader Packs", this.width / 2, 8, 0xFFFFFF);
		this.drawCenteredString(this.fontRendererObj, "§7Add your own OptiFine shader packs (.zip, made for OptiFine 1.8)", this.width / 2, 20, 0xFFFFFF);
		super.drawScreen(mouseX, mouseY, partialTicks);
		List<String> lines = new ArrayList<String>();
		if (this.message != null) lines.add(this.message);
		if (this.selected != null && !this.selected.isEmpty()) {
			if (OFRenderer.active() && OFRenderer.instance.packName().equals(this.selected)) {
				if (OFRenderer.problems.isEmpty()) lines.add("§a\"" + this.selected + "\" loaded. Press Done to use it.");
				else {
					lines.add("§e\"" + this.selected + "\" loaded, but these parts couldn't be translated for the browser (skipped):");
					for (String p : OFRenderer.problems) lines.add("§7- " + p);
				}
			} else if (OFRenderer.loadError != null) {
				lines.add("§c\"" + this.selected + "\" couldn't load: " + OFRenderer.loadError);
			}
		}
		int y = 36 + ROWS * 22 + 4;
		int maxY = this.height - 56;
		for (String l : lines) {
			for (String w : this.fontRendererObj.listFormattedStringToWidth(l, this.width - 40)) {
				if (y > maxY - 9) return;
				this.drawCenteredString(this.fontRendererObj, w, this.width / 2, y, 0xFFFFFF);
				y += 10;
			}
		}
	}
}
