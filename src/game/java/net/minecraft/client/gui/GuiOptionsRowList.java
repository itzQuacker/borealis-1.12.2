package net.minecraft.client.gui;

import com.google.common.collect.Lists;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;

public class GuiOptionsRowList extends GuiListExtended {
	private final List<GuiOptionsRowList.Row> options = Lists.<GuiOptionsRowList.Row>newArrayList();

	public GuiOptionsRowList(Minecraft mcIn, int p_i45015_2_, int p_i45015_3_, int p_i45015_4_, int p_i45015_5_,
			int p_i45015_6_, GameSettings.Options... p_i45015_7_) {
		super(mcIn, p_i45015_2_, p_i45015_3_, p_i45015_4_, p_i45015_5_, p_i45015_6_);
		this.centerListVertically = false;

		for (int i = 0; i < p_i45015_7_.length; i += 2) {
			GameSettings.Options gamesettings$options = p_i45015_7_[i];
			GameSettings.Options gamesettings$options1 = i < p_i45015_7_.length - 1 ? p_i45015_7_[i + 1] : null;
			GuiButton guibutton = this.createButton(mcIn, p_i45015_2_ / 2 - 155, 0, gamesettings$options);
			GuiButton guibutton1 = this.createButton(mcIn, p_i45015_2_ / 2 - 155 + 160, 0, gamesettings$options1);
			this.options.add(new GuiOptionsRowList.Row(guibutton, guibutton1));
		}
	}

	/**
	 * Borealis: a list with section headings. layout holds Strings (a heading) and
	 * Options; an option with no partner before the next heading gets a full-width button.
	 */
	public GuiOptionsRowList(Minecraft mcIn, int w, int h, int top, int bottom, int slot, Object[] layout) {
		super(mcIn, w, h, top, bottom, slot);
		this.centerListVertically = false;
		boolean full = false, half = false;
		for (int i = 0; i < layout.length; i++) {
			Object o = layout[i];
			if (o instanceof String) {
				this.options.add(new GuiOptionsRowList.Row((String) o));
				continue;
			}
			if (o == FULL) {
				full = true;
				continue;
			}
			if (o == HALF) {
				half = true;
				continue;
			}
			Object next = i + 1 < layout.length ? layout[i + 1] : null;
			boolean pair = !full && !half && (next instanceof GameSettings.Options || next instanceof GuiButton);
			GuiButton a = this.item(mcIn, w / 2 - 155, o, pair || half ? 150 : 310);
			if (!pair) {
				this.options.add(new GuiOptionsRowList.Row(a, null));
			} else {
				this.options.add(new GuiOptionsRowList.Row(a, this.item(mcIn, w / 2 + 5, next, 150)));
				i++;
			}
			full = false;
			half = false;
		}
	}

	/** Borealis: in a layout, makes the next item a full-width row. */
	public static final Object FULL = new Object();
	/** Borealis: in a layout, makes the next item a half-width row on its own. */
	public static final Object HALF = new Object();

	private GuiButton item(Minecraft mc, int x, Object o, int width) {
		GuiButton b = o instanceof GuiButton ? (GuiButton) o : this.createButton(mc, x, 0, (GameSettings.Options) o);
		b.xPosition = x;
		b.width = width;
		return b;
	}

	private GuiButton createButton(Minecraft mcIn, int p_148182_2_, int p_148182_3_, GameSettings.Options options) {
		if (options == null) {
			return null;
		} else {
			int i = options.returnEnumOrdinal();
			return (GuiButton) (options.getEnumFloat() ? new GuiOptionSlider(i, p_148182_2_, p_148182_3_, options)
					: new GuiOptionButton(i, p_148182_2_, p_148182_3_, options,
							mcIn.gameSettings.getKeyBinding(options)));
		}
	}

	/**
	 * Gets the IGuiListEntry object for the given index
	 */
	public GuiOptionsRowList.Row getListEntry(int index) {
		return this.options.get(index);
	}

	protected int getSize() {
		return this.options.size();
	}

	/**
	 * Gets the width of the list
	 */
	public int getListWidth() {
		return 400;
	}

	protected int getScrollBarX() {
		return super.getScrollBarX() + 32;
	}

	public static class Row implements GuiListExtended.IGuiListEntry {
		private final Minecraft client = Minecraft.getMinecraft();
		private final GuiButton buttonA;
		private final GuiButton buttonB;
		private String heading; // Borealis: section heading row

		public Row(String heading) {
			this(null, null);
			this.heading = heading;
		}

		public Row(GuiButton buttonAIn, GuiButton buttonBIn) {
			this.buttonA = buttonAIn;
			this.buttonB = buttonBIn;
		}

		public void func_192634_a(int p_192634_1_, int p_192634_2_, int p_192634_3_, int p_192634_4_, int p_192634_5_,
				int p_192634_6_, int p_192634_7_, boolean p_192634_8_, float p_192634_9_) {
			if (this.heading != null) {
				net.minecraft.client.gui.FontRenderer fr = this.client.fontRendererObj;
				if (borealis.client.ui.ModernUI.on()) { // 1.21: plain heading at the left edge of the list
					fr.drawStringWithShadow(this.heading, (float) (this.client.currentScreen.width / 2 - 155), (float) (p_192634_3_ + 8), 0xFFFFFF);
					return;
				}
				String t = "\u00a7l\u00a7n" + this.heading;
				fr.drawStringWithShadow(t, (float) (this.client.currentScreen.width / 2 - fr.getStringWidth(t) / 2), (float) (p_192634_3_ + 6), 0xFFFFFF);
				return;
			}
			if (this.buttonA != null) {
				this.buttonA.yPosition = p_192634_3_;
				this.buttonA.func_191745_a(this.client, p_192634_6_, p_192634_7_, p_192634_9_);
			}

			if (this.buttonB != null) {
				this.buttonB.yPosition = p_192634_3_;
				this.buttonB.func_191745_a(this.client, p_192634_6_, p_192634_7_, p_192634_9_);
			}
		}

		public boolean mousePressed(int slotIndex, int mouseX, int mouseY, int mouseEvent, int relativeX,
				int relativeY) {
			if (this.buttonA == null) return false;
			if (this.buttonA.mousePressed(this.client, mouseX, mouseY)) {
				this.buttonA.playPressSound(this.client.getSoundHandler());
				if (this.buttonA instanceof BPOptions.Pressable) ((BPOptions.Pressable) this.buttonA).press();
				if (this.buttonA instanceof GuiOptionButton) {
					this.client.gameSettings.setOptionValue(((GuiOptionButton) this.buttonA).returnEnumOptions(), 1);
					this.buttonA.displayString = this.client.gameSettings
							.getKeyBinding(GameSettings.Options.getEnumOptions(this.buttonA.id));
				}

				return true;
			} else if (this.buttonB != null && this.buttonB.mousePressed(this.client, mouseX, mouseY)) {
				this.buttonB.playPressSound(this.client.getSoundHandler());
				if (this.buttonB instanceof BPOptions.Pressable) ((BPOptions.Pressable) this.buttonB).press();
				if (this.buttonB instanceof GuiOptionButton) {
					this.client.gameSettings.setOptionValue(((GuiOptionButton) this.buttonB).returnEnumOptions(), 1);
					this.buttonB.displayString = this.client.gameSettings
							.getKeyBinding(GameSettings.Options.getEnumOptions(this.buttonB.id));
				}

				return true;
			} else {
				return false;
			}
		}

		public void mouseReleased(int slotIndex, int x, int y, int mouseEvent, int relativeX, int relativeY) {
			if (this.buttonA != null) {
				this.buttonA.mouseReleased(x, y);
			}

			if (this.buttonB != null) {
				this.buttonB.mouseReleased(x, y);
			}
		}

		public void func_192633_a(int p_192633_1_, int p_192633_2_, int p_192633_3_, float p_192633_4_) {
		}
	}
}
