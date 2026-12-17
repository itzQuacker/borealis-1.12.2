package borealis.client.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import borealis.client.module.combat.AutoPlay;
import borealis.client.module.combat.BotArena;
import borealis.client.settings.Setting;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;

/**
 * The bot menu: sword PvP practice in your own singleplayer world.
 *
 * Left, "Opponents": how many bots, how good, which kit, then Start / Next round / Stop /
 * Remove, and each bot's health. Right, "AutoPlay": the switch that has your player fight
 * them for you, how it fights, and the score.
 */
public class GuiBotMenu extends GuiScreen {

	private final GuiScreen parent;
	private int x, y, w, h, colW;
	private Setting dragging;
	private float dragX, dragW;

	/** A clickable area, laid out while drawing and checked on click. */
	private static final class Hot {
		final float x, y, w, h;
		final Runnable action;

		Hot(float x, float y, float w, float h, Runnable action) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.action = action;
		}
	}

	private final List<Hot> hots = new ArrayList<Hot>();
	private final List<Object[]> sliders = new ArrayList<Object[]>(); // {Setting, x, y, w}

	public GuiBotMenu(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		this.w = Math.min(this.width - 16, 440);
		this.h = Math.min(this.height - 16, 262);
		this.x = (this.width - this.w) / 2;
		this.y = (this.height - this.h) / 2;
		this.colW = (this.w - 30) / 2;
	}

	private boolean usable() {
		return this.mc.player != null && this.mc.isSingleplayer();
	}

	private AutoPlay ap() {
		return AutoPlay.INSTANCE;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		this.hots.clear();
		this.sliders.clear();
		if (this.mc.world == null) {
			Aurora.render(this.width, this.height);
			Render2D.rect(0, 0, this.width, this.height, 0x66000000);
		} else {
			Render2D.rect(0, 0, this.width, this.height, 0x88000000);
		}
		Render2D.shadow(x, y, w, h, 10, 80);
		Render2D.roundedRect(x, y, w, h, 10, 0xF20E0F14);
		Render2D.textShadow("Bots", x + 12, y + 10, 0xFFFFFFFF);
		Render2D.textScaled("Sword PvP practice in singleplayer", x + 12 + Render2D.widthF("Bots") + 8, y + 12, 0.7F, 0xFF6A6F7C);
		button("Done", x + w - 62, y + 7, 52, 15, false, true, mx, my, new Runnable() {
			public void run() {
				close();
			}
		});

		float cy = y + 30;
		float lx = x + 10, rx = x + 20 + colW;
		card(lx, cy, colW, h - 40);
		card(rx, cy, colW, h - 40);
		drawOpponents(lx + 10, cy + 8, colW - 20, mx, my);
		drawAutoPlay(rx + 10, cy + 8, colW - 20, mx, my);

		if (!usable()) {
			Render2D.rect(x, y + 28, w, h - 28, 0xB00E0F14);
			String s = this.mc.world == null ? "Open a singleplayer world to use the bots" : "Bots only work in singleplayer worlds";
			Render2D.text(s, x + w / 2.0F - Render2D.widthF(s) / 2, y + h / 2.0F, 0xFFFFFFFF);
		}
	}

	private void card(float cx, float cy, float cw, float ch) {
		Render2D.roundedRect(cx, cy, cw, ch, 8, 0xFF15171E);
	}

	// ------------------------------------------------------------------ left: opponents

	private void drawOpponents(float lx, float ly, float lw, int mx, int my) {
		Render2D.text("Opponents", lx, ly, 0xFFFFFFFF);
		float y0 = ly + 16;
		label("Bots", lx, y0 + 3);
		button("-", lx + 70, y0, 16, 14, false, BotArena.count > 1, mx, my, new Runnable() {
			public void run() {
				BotArena.count = Math.max(1, BotArena.count - 1);
			}
		});
		String n = String.valueOf(BotArena.count);
		Render2D.text(n, lx + 96 - Render2D.widthF(n) / 2, y0 + 3, 0xFFFFFFFF);
		button("+", lx + 106, y0, 16, 14, false, BotArena.count < 5, mx, my, new Runnable() {
			public void run() {
				BotArena.count = Math.min(5, BotArena.count + 1);
			}
		});
		y0 += 20;
		label("Skill", lx, y0 + 3);
		pills(new String[] { "easy", "normal", "hard" }, new String[] { "Easy", "Normal", "Hard" }, BotArena.level, lx + 70, y0, mx, my, 0);
		y0 += 20;
		label("Kit", lx, y0 + 3);
		pills(new String[] { "pvp", "sword", "axe" }, new String[] { "Full PvP", "Sword", "Axe" }, BotArena.kit, lx + 70, y0, mx, my, 1);
		y0 += 20;
		check("Give me the same kit", BotArena.kitMe, lx, y0, mx, my, new Runnable() {
			public void run() {
				BotArena.kitMe = !BotArena.kitMe;
			}
		});
		y0 += 20;
		float bw = (lw - 6) / 2;
		button(BotArena.started ? "Restart fight" : "Start fight", lx, y0, bw, 18, true, usable(), mx, my, new Runnable() {
			public void run() {
				BotArena.start();
				close();
			}
		});
		button("Next round", lx + bw + 6, y0, bw, 18, false, usable() && BotArena.started, mx, my, new Runnable() {
			public void run() {
				BotArena.nextRound();
				close();
			}
		});
		y0 += 22;
		button("Stop bots", lx, y0, bw, 16, false, usable(), mx, my, new Runnable() {
			public void run() {
				BotArena.command("stop");
			}
		});
		button("Remove bots", lx + bw + 6, y0, bw, 16, false, usable(), mx, my, new Runnable() {
			public void run() {
				BotArena.command("clear");
				BotArena.started = false;
			}
		});
		y0 += 20;
		button("Build arena here", lx, y0, lw, 16, false, usable(), mx, my, new Runnable() {
			public void run() {
				BotArena.command("build");
				close();
			}
		});
		y0 += 22;
		// the bots in this world
		List<EntityPlayer> bots = new ArrayList<EntityPlayer>();
		if (this.mc.world != null) {
			for (EntityPlayer p : this.mc.world.playerEntities) if (p != this.mc.player) bots.add(p);
		}
		if (bots.isEmpty()) {
			Render2D.textScaled("No bots yet: press Start fight", lx, y0, 0.7F, 0xFF6A6F7C);
			return;
		}
		for (int i = 0; i < bots.size() && i < 4; i++) {
			EntityPlayer b = bots.get(i);
			float hp = Math.max(0, b.getHealth()) / Math.max(1, b.getMaxHealth());
			Render2D.textScaled(b.getName(), lx, y0 + 1, 0.7F, 0xFFD7DAE2);
			float barX = lx + 62, barW = lw - 62 - 30;
			Render2D.roundedRect(barX, y0 + 1, barW, 5, 2.5F, 0xFF2A2D3A);
			if (hp > 0) Render2D.roundedRect(barX, y0 + 1, Math.max(5, barW * hp), 5, 2.5F, hp > 0.5F ? 0xFF3FB950 : hp > 0.25F ? 0xFFE3B341 : 0xFFE5484D);
			String d = this.mc.player != null ? (int) this.mc.player.getDistanceToEntity(b) + "m" : "";
			Render2D.textScaled(d, lx + lw - Render2D.widthF(d) * 0.65F, y0 + 1, 0.65F, 0xFF6A6F7C);
			y0 += 11;
		}
	}

	// ------------------------------------------------------------------ right: autoplay

	private void drawAutoPlay(float lx, float ly, float lw, int mx, int my) {
		final AutoPlay a = ap();
		Render2D.text("AutoPlay", lx, ly, 0xFFFFFFFF);
		Render2D.textScaled("plays for you", lx + Render2D.widthF("AutoPlay") + 5, ly + 2, 0.7F, 0xFF6A6F7C);
		// on/off switch
		boolean on = a != null && a.isToggled();
		float sx = lx + lw - 30, sy = ly - 1;
		boolean hov = inside(mx, my, sx, sy, 30, 14);
		if (on) Render2D.accentRect(sx, sy, 30, 14, 7);
		else Render2D.roundedRect(sx, sy, 30, 14, 7, hov ? 0xFF3A3D4A : Theme.SWITCH_OFF);
		Render2D.roundedRect(on ? sx + 17 : sx + 2, sy + 2, 11, 10, 5, 0xFFFFFFFF);
		if (a != null && usable()) {
			hots.add(new Hot(sx, sy, 30, 14, new Runnable() {
				public void run() {
					a.toggle();
				}
			}));
		}
		if (a == null) return;
		float y0 = ly + 18;
		slider(a.reach, "Reach", lx, y0, lw, mx, my, "%.2f");
		y0 += 18;
		slider(a.aimSpeed, "Aim speed", lx, y0, lw, mx, my, "%.0f");
		y0 += 18;
		slider(a.charge, "Hit at charge", lx, y0, lw, mx, my, "%.0f%%");
		y0 += 18;
		slider(a.eatBelow, "Eat gapple below", lx, y0, lw, mx, my, "%.0f HP");
		y0 += 18;
		label("Crits", lx, y0 + 3);
		pills(new String[] { "Off", "Sometimes", "Always" }, new String[] { "Off", "Sometimes", "Always" }, a.crits.getValString(), lx + 50, y0, mx, my, 2);
		y0 += 19;
		float half = lw / 2;
		toggle(a.strafe, "Strafe", lx, y0, mx, my);
		toggle(a.wtap, "W-tap", lx + half, y0, mx, my);
		y0 += 13;
		toggle(a.shield, "Shield block", lx, y0, mx, my);
		toggle(a.respawn, "Auto respawn", lx + half, y0, mx, my);
		y0 += 13;
		toggle(a.nextRound, "Next round by itself", lx, y0, mx, my);
		y0 += 17;
		// score
		Render2D.roundedRect(lx, y0, lw, 30, 6, 0xFF1B1D25);
		stat("Wins", String.valueOf(BotArena.wins), lx + 8, y0 + 5, 0xFF3FB950);
		stat("Losses", String.valueOf(BotArena.losses), lx + 8 + lw * 0.22F, y0 + 5, 0xFFE5484D);
		stat("Streak", String.valueOf(BotArena.streak), lx + 8 + lw * 0.44F, y0 + 5, 0xFFFFFFFF);
		stat("Best", String.valueOf(BotArena.best), lx + 8 + lw * 0.64F, y0 + 5, 0xFFFFFFFF);
		button("Reset", lx + lw - 34, y0 + 8, 28, 13, false, true, mx, my, new Runnable() {
			public void run() {
				BotArena.resetScore();
			}
		});
		int next = BotArena.nextRoundIn();
		if (next > 0) Render2D.textScaled("Next round in " + (next / 20 + 1) + "s", lx, y0 + 33, 0.65F, 0xFF9AA0AE);
	}

	private void stat(String name, String v, float sx, float sy, int col) {
		Render2D.textScaled(name, sx, sy, 0.6F, 0xFF6A6F7C);
		Render2D.text(v, sx, sy + 9, col);
	}

	// ------------------------------------------------------------------ widgets

	private void label(String s, float lx, float ly) {
		Render2D.textScaled(s, lx, ly, 0.75F, 0xFF9AA0AE);
	}

	private void button(String s, float bx, float by, float bw, float bh, boolean accent, boolean enabled, int mx, int my, Runnable r) {
		boolean hov = enabled && inside(mx, my, bx, by, bw, bh);
		if (!enabled) Render2D.roundedRect(bx, by, bw, bh, 5, 0xFF1F2129);
		else if (accent) {
			if (hov) Render2D.accentRect(bx, by, bw, bh, 5);
			else Render2D.roundedRect(bx, by, bw, bh, 5, Render2D.lerpColor(0xFF1B1D25, Theme.accent(), 0.7F));
		} else Render2D.roundedRect(bx, by, bw, bh, 5, hov ? 0xFF2F3240 : 0xFF23252F);
		float tw = Render2D.widthF(s) * 0.8F;
		Render2D.textScaled(s, bx + bw / 2 - tw / 2, by + bh / 2 - 3.2F, 0.8F, enabled ? 0xFFFFFFFF : 0xFF5A5F6C);
		if (enabled) hots.add(new Hot(bx, by, bw, bh, r));
	}

	/** A row of pills; which = 0 skill, 1 kit, 2 crits. */
	private void pills(String[] values, String[] names, String current, float px, float py, int mx, int my, final int which) {
		for (int i = 0; i < values.length; i++) {
			final String v = values[i];
			float pw = Render2D.widthF(names[i]) * 0.7F + 12;
			boolean on = v.equals(current), hov = inside(mx, my, px, py, pw, 14);
			if (on) Render2D.accentRect(px, py, pw, 14, 7);
			else Render2D.roundedRect(px, py, pw, 14, 7, hov ? 0xFF2F3240 : 0xFF23252F);
			Render2D.textScaled(names[i], px + 6, py + 4, 0.7F, 0xFFFFFFFF);
			hots.add(new Hot(px, py, pw, 14, new Runnable() {
				public void run() {
					if (which == 0) BotArena.level = v;
					else if (which == 1) BotArena.kit = v;
					else if (ap() != null) ap().crits.setValString(v);
				}
			}));
			px += pw + 3;
		}
	}

	private void check(String s, boolean on, float cx, float cy, int mx, int my, Runnable r) {
		if (on) Render2D.accentRect(cx, cy + 1, 10, 10, 3);
		else Render2D.roundedRect(cx, cy + 1, 10, 10, 3, 0xFF2A2D3A);
		if (on) Render2D.roundedRect(cx + 3, cy + 4, 4, 4, 2, 0xFFFFFFFF);
		Render2D.textScaled(s, cx + 15, cy + 3, 0.75F, 0xFFD7DAE2);
		hots.add(new Hot(cx, cy, 15 + Render2D.widthF(s) * 0.75F, 12, r));
	}

	private void toggle(final Setting s, String name, float tx, float ty, int mx, int my) {
		check(name, s.getValBoolean(), tx, ty, mx, my, new Runnable() {
			public void run() {
				s.setValBoolean(!s.getValBoolean());
			}
		});
	}

	private void slider(Setting s, String name, float sx, float sy, float sw, int mx, int my, String fmt) {
		Render2D.textScaled(name, sx, sy, 0.75F, 0xFF9AA0AE);
		String v = net.lax1dude.eaglercraft.HString.format(fmt, s.getValDouble());
		Render2D.textScaled(v, sx + sw - Render2D.widthF(v) * 0.75F, sy, 0.75F, 0xFFFFFFFF);
		float ty = sy + 10;
		float f = (float) ((s.getValDouble() - s.getMin()) / (s.getMax() - s.getMin()));
		Render2D.roundedRect(sx, ty, sw, 4, 2, 0xFF2A2D3A);
		Render2D.accentRect(sx, ty, Math.max(4, sw * f), 4, 2);
		Render2D.roundedRect(sx + sw * f - 4, ty - 2, 8, 8, 4, 0xFFFFFFFF);
		sliders.add(new Object[] { s, Float.valueOf(sx), Float.valueOf(ty - 4), Float.valueOf(sw) });
	}

	private void setSlider(Setting s, float sx, float sw, int mx) {
		double f = Math.max(0, Math.min(1, (mx - sx) / sw));
		s.setValDouble(s.getMin() + (s.getMax() - s.getMin()) * f);
	}

	// ------------------------------------------------------------------ input

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (button != 0) return;
		for (Object[] sl : sliders) {
			float sx = (Float) sl[1], sy = (Float) sl[2], sw = (Float) sl[3];
			if (inside(mx, my, sx - 4, sy, sw + 8, 12)) {
				dragging = (Setting) sl[0];
				dragX = sx;
				dragW = sw;
				setSlider(dragging, sx, sw, mx);
				return;
			}
		}
		for (Hot hh : new ArrayList<Hot>(hots)) {
			if (inside(mx, my, hh.x, hh.y, hh.w, hh.h)) {
				UiSound.click();
				hh.action.run();
				return;
			}
		}
	}

	@Override
	protected void mouseClickMove(int mx, int my, int button, long time) {
		if (dragging != null) setSlider(dragging, dragX, dragW, mx);
	}

	@Override
	protected void mouseReleased(int mx, int my, int state) {
		dragging = null;
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) close();
	}

	private void close() {
		this.mc.displayGuiScreen(this.parent);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private static boolean inside(double mx, double my, double bx, double by, double bw, double bh) {
		return mx >= bx && mx < bx + bw && my >= by && my < by + bh;
	}
}
