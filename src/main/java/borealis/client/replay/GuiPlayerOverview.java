package borealis.client.replay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import borealis.client.module.misc.Replays;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Player Overview (B): everyone in the replay with their head. Click a name to watch through
 * their eyes; the switch hides a player (also in renders). "Remember hidden players" keeps the
 * list with the replay.
 */
public class GuiPlayerOverview extends ReplayScreen {

	private final GuiScreen parent;
	private int scroll;

	public GuiPlayerOverview(GuiScreen parent) {
		this.parent = parent;
	}

	private List<EntityPlayer> players() {
		List<EntityPlayer> out = new ArrayList<EntityPlayer>();
		if (mc.world == null) return out;
		for (EntityPlayer p : mc.world.playerEntities) if (p != mc.player) out.add(p);
		Collections.sort(out, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
		return out;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		if (!ReplayController.active()) {
			mc.displayGuiScreen(null);
			return;
		}
		Render2D.rect(0, 0, width, height, 0x88000000);
		final List<EntityPlayer> ps = players();
		float pw = Math.min(300, width - 20), ph = Math.min(260, height - 20), px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		Render2D.text("Player Overview", px + 12, py + 10, Theme.TEXT);
		String cnt = ps.size() + (ps.size() == 1 ? " player" : " players");
		Render2D.textScaled(cnt, px + pw - 12 - Render2D.widthF(cnt) * 0.7F, py + 12, 0.7F, Theme.TEXT_DIM);
		float ly = py + 28, lh = ph - 28 - 56;
		Render2D.roundedRect(px + 12, ly, pw - 24, lh, 6, Theme.CARD);
		int rows = (int) ((lh - 4) / 20);
		scroll = Math.max(0, Math.min(Math.max(0, ps.size() - rows), scroll));
		if (ps.isEmpty()) {
			String s = "Nobody is loaded at this moment of the replay.";
			Render2D.textScaled(s, px + pw / 2 - Render2D.widthF(s) * 0.35F, ly + lh / 2 - 3, 0.7F, Theme.TEXT_DIM);
		}
		for (int i = 0; i < rows && i + scroll < ps.size(); i++) {
			final EntityPlayer p = ps.get(i + scroll);
			final String id = p.getUniqueID().toString();
			float ry = ly + 2 + i * 20;
			boolean hid = ReplayController.hidden.contains(id);
			boolean hov = inside(mx, my, px + 14, ry, pw - 70, 19);
			if (hov) Render2D.roundedRect(px + 14, ry, pw - 28, 19, 4, Theme.CARD_HOVER);
			if (p instanceof AbstractClientPlayer) {
				mc.getTextureManager().bindTexture(((AbstractClientPlayer) p).getLocationSkin());
				GlStateManager.enableBlend();
				GlStateManager.color(1F, 1F, 1F, hid ? 0.4F : 1F);
				Gui.drawScaledCustomSizeModalRect((int) px + 18, (int) ry + 2, 8.0F, 8.0F, 8, 8, 15, 15, 64.0F, 64.0F);
				Gui.drawScaledCustomSizeModalRect((int) px + 18, (int) ry + 2, 40.0F, 8.0F, 8, 8, 15, 15, 64.0F, 64.0F);
				GlStateManager.color(1F, 1F, 1F, 1F);
			}
			boolean watching = mc.getRenderViewEntity() == p;
			Render2D.textScaled(p.getName(), px + 40, ry + 6, 0.85F, hid ? Theme.TEXT_FAINT : watching ? Theme.accent() : Theme.TEXT);
			hots.add(new Hot(px + 14, ry, pw - 70, 19, () -> {
				ReplayController.spectate(p);
				mc.displayGuiScreen(null);
			}));
			toggleSwitch(!hid, px + pw - 50, ry + 2.5F, mx, my, () -> {
				if (!ReplayController.hidden.remove(id)) ReplayController.hidden.add(id);
				ReplayController.markDirty();
			});
		}
		float by = py + ph - 50;
		button("Hide all", px + 12, by, 70, 18, false, !ps.isEmpty(), mx, my, () -> {
			for (EntityPlayer p : ps) ReplayController.hidden.add(p.getUniqueID().toString());
			ReplayController.markDirty();
		});
		button("Show all", px + 86, by, 70, 18, false, !ReplayController.hidden.isEmpty(), mx, my, () -> {
			ReplayController.hidden.clear();
			ReplayController.markDirty();
		});
		Render2D.textScaled("Remember", px + pw - 98, by + 6, 0.7F, Theme.TEXT_DIM);
		final Replays r = Replays.INSTANCE;
		toggleSwitch(Replays.rememberHidden(), px + pw - 42, by + 2, mx, my, () -> {
			if (r != null) r.rememberHidden.setValBoolean(!r.rememberHidden.getValBoolean());
			ReplayController.markDirty();
		});
		button("Done", px + pw / 2 - 40, py + ph - 26, 80, 18, false, true, mx, my, () -> mc.displayGuiScreen(parent));
		if (!ps.isEmpty()) {
			String h = "Click a name to watch them";
			Render2D.textScaled(h, px + 12, py + ph - 20, 0.6F, Theme.TEXT_FAINT);
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int w = Mouse.getEventDWheel();
		if (w != 0) scroll += w > 0 ? -1 : 1;
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE || key == KeyboardConstants.KEY_B) mc.displayGuiScreen(parent);
	}
}
