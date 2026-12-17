package net.minecraft.client.gui;

import com.google.common.collect.Lists;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerList;

public class ServerSelectionList extends GuiListExtended {
	private final GuiMultiplayer owner;
	private final List<ServerListEntryNormal> serverListInternet = Lists.<ServerListEntryNormal>newArrayList();
	private int selectedSlotIndex = -1;

	public ServerSelectionList(GuiMultiplayer ownerIn, Minecraft mcIn, int widthIn, int heightIn, int topIn,
			int bottomIn, int slotHeightIn) {
		super(mcIn, widthIn, heightIn, topIn, bottomIn, slotHeightIn);
		this.owner = ownerIn;
	}

	/**
	 * Gets the IGuiListEntry object for the given index
	 */
	public GuiListExtended.IGuiListEntry getListEntry(int index) {
		return (GuiListExtended.IGuiListEntry) this.serverListInternet.get(index);
	}

	protected int getSize() {
		return this.serverListInternet.size();
	}

	public void setSelectedSlotIndex(int selectedSlotIndexIn) {
		this.selectedSlotIndex = selectedSlotIndexIn;
	}

	/**
	 * Returns true if the element passed in is currently selected
	 */
	protected boolean isSelected(int slotIndex) {
		return slotIndex == this.selectedSlotIndex;
	}

	public int getSelected() {
		return this.selectedSlotIndex;
	}

	public void updateOnlineServers(ServerList p_148195_1_) {
		this.serverListInternet.clear();

		for (int i = 0; i < p_148195_1_.countServers(); ++i) {
			this.serverListInternet.add(new ServerListEntryNormal(this.owner, p_148195_1_.getServerData(i)));
		}
	}

	// ---- Borealis: helpers for the custom multiplayer screen --------------

	/** Does what drawScreen normally does for input: remember the mouse and clamp scrolling. */
	public void bcUpdate(int mouseXIn, int mouseYIn) {
		this.mouseX = mouseXIn;
		this.mouseY = mouseYIn;
		this.bindAmountScrolled();
	}

	/** Left edge of rows, matching where clicks are mapped. */
	public int bcRowX() {
		return this.left + this.width / 2 - this.getListWidth() / 2 + 2;
	}

	/** Top edge of row {@code index}, matching where clicks are mapped. */
	public int bcRowY(int index) {
		return this.top + 4 - this.getAmountScrolled() + index * this.slotHeight + this.headerPadding;
	}

	public int bcTop() {
		return this.top;
	}

	public int bcBottom() {
		return this.bottom;
	}

	public int bcSize() {
		return this.getSize();
	}

	public int bcSlotHeight() {
		return this.slotHeight;
	}

	public ServerListEntryNormal bcEntry(int index) {
		return this.serverListInternet.get(index);
	}

	protected int getScrollBarX() {
		return super.getScrollBarX() + 30;
	}

	/**
	 * Gets the width of the list
	 */
	public int getListWidth() {
		return super.getListWidth() + 85;
	}
}