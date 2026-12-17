package borealis.client.Clickgui.marlow;

import java.util.ArrayList;
import java.util.List;

import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;

/** A section title inside a panel (Combat: Fighting, Defense...). Click it to fold its modules away. */
public class SectionLabel extends Item {

	private final String icon;
	final List<Item> members = new ArrayList<Item>();
	private boolean folded;

	public SectionLabel(String name, String icon) {
		super(name);
		this.icon = icon;
		this.height = 12;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		boolean hover = isHovering(mouseX, mouseY);
		fill(this.x, this.y, this.x + this.width, this.y + this.height, 0x40000000);
		int accent = Theme.accent();
		if (!borealis.client.ui.ImageIcons.drawIfExists(icon, this.x + 7, this.y + 6, 10, accent)) {
			Render2D.circle(this.x + 7, this.y + 6, 2, accent);
		}
		Render2D.textScaled(getName().toUpperCase(), this.x + 14, this.y + 3, 0.7F, hover ? 0xFFFFFFFF : 0xFFAAAAAA);
		Render2D.textScaled(folded ? "+" : "-", this.x + this.width - 8, this.y + 2.5F, 0.8F, 0xFFAAAAAA);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		if (mouseButton != 0 || !isHovering(mouseX, mouseY)) return;
		folded = !folded;
		for (Item i : members) i.setHidden(folded);
		MarlowClickGui.playSound();
	}
}
