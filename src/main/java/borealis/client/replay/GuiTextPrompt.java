package borealis.client.replay;

import java.io.IOException;
import java.util.function.Consumer;

import borealis.client.ui.Render2D;
import borealis.client.ui.TextField;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.minecraft.client.gui.GuiScreen;

/** A small "type a name" popup (markers, keyframe presets, replays). */
public class GuiTextPrompt extends ReplayScreen {

	private final GuiScreen parent;
	private final String title;
	private final Consumer<String> done;
	private final TextField field;
	private String okText = "Save";
	private String note;

	public GuiTextPrompt(GuiScreen parent, String title, String text, Consumer<String> done) {
		this.parent = parent;
		this.title = title;
		this.done = done;
		this.field = new TextField(null, text == null ? "" : text, false);
		this.field.maxLength = 64;
		this.field.focused = true;
	}

	public GuiTextPrompt ok(String s) {
		okText = s;
		return this;
	}

	public GuiTextPrompt note(String s) {
		note = s;
		return this;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		Render2D.rect(0, 0, width, height, 0x88000000);
		float pw = Math.min(260, width - 20), ph = note != null ? 92 : 80, px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		Render2D.text(title, px + 12, py + 10, Theme.TEXT);
		field.setBounds(px + 12, py + 26, pw - 24);
		field.draw(mx, my);
		if (note != null) Render2D.textScaled(note, px + 12, py + 47, 0.65F, Theme.TEXT_DIM);
		float by = py + ph - 26;
		button("Cancel", px + pw - 136, by, 60, 18, false, true, mx, my, this::cancel);
		button(okText, px + pw - 72, by, 60, 18, true, true, mx, my, this::accept);
	}

	private void cancel() {
		mc.displayGuiScreen(parent);
	}

	private void accept() {
		mc.displayGuiScreen(parent);
		done.accept(field.text);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE) cancel();
		else if (key == KeyboardConstants.KEY_RETURN || key == KeyboardConstants.KEY_NUMPADENTER) accept();
		else field.keyTyped(c, key);
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		field.focused = true;
		super.mouseClicked(mx, my, button);
	}
}
