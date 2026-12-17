package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.ResourceLocation;

/**
 * Modern (1.21) look for the vanilla menus: buttons, sliders and text boxes use the
 * modern widget sprites (white outline on hover instead of a blue fill, white text),
 * and scrolling lists drop the dirt header and footer for thin separator lines over
 * a see-through list. Turned on and off with ClickGUI's "Modern menus".
 */
public final class ModernUI {

	private ModernUI() {
	}

	private static ResourceLocation tex(String n) {
		return new ResourceLocation("textures/gui/modern/" + n + ".png");
	}

	static final ResourceLocation BUTTON = tex("button"), BUTTON_HI = tex("button_highlighted"), BUTTON_OFF = tex("button_disabled");
	static final ResourceLocation SLIDER = tex("slider"), SLIDER_HI = tex("slider_highlighted");
	static final ResourceLocation HANDLE = tex("slider_handle"), HANDLE_HI = tex("slider_handle_highlighted");
	static final ResourceLocation HEADER = tex("header_separator"), FOOTER = tex("footer_separator");
	static final ResourceLocation IW_HEADER = tex("inworld_header_separator"), IW_FOOTER = tex("inworld_footer_separator");

	public static boolean on() {
		if (borealis.client.Variant.vanilla() || borealis.client.Variant.classic()) return false;
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		return g == null || g.modernMenus.getValBoolean();
	}

	/** One stretched piece of a sprite. */
	private static void piece(int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th) {
		if (w <= 0 || h <= 0 || uw <= 0 || vh <= 0) return;
		Gui.drawScaledCustomSizeModalRect(x, y, u, v, uw, vh, w, h, tw, th);
	}

	/** Draws a nine-slice sprite (corners fixed, edges and middle stretched). */
	public static void nineSlice(ResourceLocation t, int x, int y, int w, int h, int tw, int th, int l, int top, int r, int b) {
		Minecraft.getMinecraft().getTextureManager().bindTexture(t);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA, RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ZERO);
		l = Math.min(l, w / 2);
		r = Math.min(r, w - l);
		top = Math.min(top, h / 2);
		b = Math.min(b, h - top);
		int mw = w - l - r, mh = h - top - b, tmw = tw - l - r, tmh = th - top - b;
		piece(x, y, l, top, 0, 0, l, top, tw, th);
		piece(x + l, y, mw, top, l, 0, tmw, top, tw, th);
		piece(x + l + mw, y, r, top, tw - r, 0, r, top, tw, th);
		piece(x, y + top, l, mh, 0, top, l, tmh, tw, th);
		piece(x + l, y + top, mw, mh, l, top, tmw, tmh, tw, th);
		piece(x + l + mw, y + top, r, mh, tw - r, top, r, tmh, tw, th);
		piece(x, y + top + mh, l, b, 0, th - b, l, b, tw, th);
		piece(x + l, y + top + mh, mw, b, l, th - b, tmw, b, tw, th);
		piece(x + l + mw, y + top + mh, r, b, tw - r, th - b, r, b, tw, th);
	}

	/**
	 * GuiButton: draws the modern background. hoverState is vanilla's (0 = disabled
	 * or a slider track, 1 = normal, 2 = hovered). Returns false to draw the old way.
	 */
	public static boolean button(GuiButton b, int hoverState, boolean hovered) {
		if (!on()) return false;
		int w = b.width, h = b.bpHeight();
		if (!b.enabled) nineSlice(BUTTON_OFF, b.xPosition, b.yPosition, w, h, 200, 20, 1, 1, 1, 1);
		else if (hoverState == 0) nineSlice(hovered ? SLIDER_HI : SLIDER, b.xPosition, b.yPosition, w, h, 200, 20, 1, 1, 1, 1); // a slider track
		else nineSlice(hoverState == 2 ? BUTTON_HI : BUTTON, b.xPosition, b.yPosition, w, h, 200, 20, 3, 3, 3, 3);
		return true;
	}

	/** Button text colour: white, grey when disabled (no yellow on hover). */
	public static int textColor(GuiButton b, int vanilla) {
		if (!on()) return vanilla;
		return b.enabled ? 0xFFFFFF : 0xA0A0A0;
	}

	/** Slider handle at value 0..1. Returns false to draw the old one. */
	public static boolean sliderHandle(GuiButton b, float value) {
		if (!on()) return false;
		int x = b.xPosition + (int) (value * (float) (b.width - 8));
		nineSlice(b.isMouseOver() ? HANDLE_HI : HANDLE, x, b.yPosition, 8, b.bpHeight(), 8, 20, 2, 2, 2, 3);
		return true;
	}

	/** Text box border colour: white while typing in it. */
	public static int fieldBorder(boolean focused, int vanilla) {
		return on() && focused ? 0xFFFFFFFF : vanilla;
	}

	// ------------------------------------------------------------------ scrolling lists

	/** Before a list draws its rows: rows outside top..bottom are hidden with a depth mask instead of dirt bands. */
	public static void beginListClip(int screenW, int screenH, int top, int bottom) {
		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.depthFunc(RealOpenGLEnums.GL_LEQUAL);
		GlStateManager.colorMask(false, false, false, false);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, 0.0F, 400.0F);
		Render2D.rect(0, 0, screenW, top, 0xFF000000);
		Render2D.rect(0, bottom, screenW, screenH - bottom, 0xFF000000);
		GlStateManager.popMatrix();
		GlStateManager.colorMask(true, true, true, true);
	}

	/** After the rows: drop the mask and draw the separator lines. */
	public static void endListClip(int left, int right, int top, int bottom) {
		GlStateManager.clear(RealOpenGLEnums.GL_DEPTH_BUFFER_BIT);
		GlStateManager.disableDepth();
		boolean inWorld = Minecraft.getMinecraft().world != null;
		line(inWorld ? IW_HEADER : HEADER, left, right, top - 2);
		line(inWorld ? IW_FOOTER : FOOTER, left, right, bottom);
	}

	private static void line(ResourceLocation t, int left, int right, int y) {
		Minecraft.getMinecraft().getTextureManager().bindTexture(t);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
		for (int x = left; x < right; x += 32) Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, Math.min(32, right - x), 2, 32, 2);
	}
}
