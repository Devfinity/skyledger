package com.skyledger.ui;

import com.skyledger.pricing.PriceStatus;
import com.skyledger.ui.lists.PriceText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Base class of every SkyLedger screen: one dark theme, one column layout, one set of drawing helpers.
 *
 * <p>How buttons get their colours: every button is still a normal Minecraft {@link Button}, so clicks, keyboard
 * and narration work exactly as before. After the widgets are drawn, this class paints a themed face (colour by
 * {@link Style}, hover highlight, centred label) over each registered button. Disabled buttons get a dim face.
 *
 * <p>Static drawing (panels, bars, texts) is queued by the screen in {@code init} with the helpers below and drawn
 * every frame before the widgets. Parts that must follow live state are drawn in {@link #extractLive}; parts that
 * must sit on top of the buttons (icons) in {@link #extractOverlay}.
 */
public abstract class ThemedScreen extends Screen {

	/** Colour family of a button. */
	public enum Style {
		/** Normal action. */
		NORMAL,
		/** Main action of the screen (create, confirm, add). Restrained dusty rose. */
		PRIMARY,
		/** Destructive action (delete, clear). Muted red. */
		DANGER,
		/** Small destructive button repeated on every row (the X): dark red, calm until hovered. */
		DANGER_SOFT,
		/** A ticked check box: sage. */
		DONE,
		/** The current tab. Not clickable-looking; marked with the accent colour. */
		SELECTED
	}

	private record Skin(Button button, Style style) {
	}

	private final List<Consumer<GuiGraphicsExtractor>> drawers = new ArrayList<>();
	private final List<Skin> skins = new ArrayList<>();
	protected int panelX;
	protected int panelWidth;

	protected ThemedScreen(Component title) {
		super(title);
	}

	// ---- layout ----

	/** Starts a fresh layout. Call first in {@code init}: clears queued drawing and sets the centred column. */
	protected final void beginLayout(int maxPanelWidth) {
		drawers.clear();
		skins.clear();
		panelWidth = Math.min(maxPanelWidth, this.width - 16);
		panelX = (this.width - panelWidth) / 2;
	}

	/**
	 * Wide layout for overview and list screens: about 86% of the window width, never below 360 (or the window width
	 * minus a margin on a tiny window) and never above 1000, so very large windows do not stretch rows into
	 * unreadable lines.
	 */
	protected final void beginWideLayout() {
		beginLayout(com.skyledger.common.LayoutMath.wideWidth(this.width));
	}

	/** Adds a button and gives it its themed face. */
	protected final <B extends Button> B addButton(B button, Style style) {
		this.addRenderableWidget(button);
		skins.add(new Skin(button, style));
		return button;
	}

	/** A plain themed button: label, position, style, action. */
	protected final Button addButton(Component label, int x, int y, int w, int h, Style style, Runnable action) {
		return addButton(Button.builder(label, clicked -> action.run()).bounds(x, y, w, h).build(), style);
	}

	/** "SkyLedger | section" at the top of the column. */
	/** Maps the old plain colours (still used by PriceText) onto the theme. */
	protected static int themed(int legacy) {
		if (legacy == UiText.GREY) {
			return Theme.MUTED;
		}
		if (legacy == UiText.YELLOW) {
			return Theme.WARNING;
		}
		if (legacy == UiText.RED) {
			return Theme.ERROR;
		}
		if (legacy == UiText.GREEN) {
			return Theme.SUCCESS;
		}
		return Theme.TEXT;
	}

	protected final void header(String section) {
		String brand = "SkyLedger";
		int brandWidth = this.font.width(brand);
		text(panelX, 8, brand, Theme.ACCENT, panelWidth);
		text(panelX + brandWidth + 5, 8, "|", Theme.BORDER_HOVER, 10);
		text(panelX + brandWidth + 13, 8, section, Theme.TEXT, panelWidth - brandWidth - 13 - 150);
	}

	protected static int pageCount(int items, int perPage) {
		return Math.max(1, (items + perPage - 1) / perPage);
	}

	/** Previous/next buttons with a "2 / 5" label between them. Draws nothing when there is only one page. */
	protected final void pager(int y, int page, int pageCount, IntConsumer changePage) {
		if (pageCount <= 1) {
			return;
		}
		Button previous = addButton(Component.literal("<"), panelX, y, 20, 16, Style.NORMAL, () -> changePage.accept(-1));
		previous.active = page > 0;
		Button next = addButton(Component.literal(">"), panelX + panelWidth - 20, y, 20, 16, Style.NORMAL, () -> changePage.accept(1));
		next.active = page < pageCount - 1;
		String label = (page + 1) + " / " + pageCount;
		textRight(panelX + panelWidth / 2 + this.font.width(label) / 2, y + 4, label, Theme.MUTED);
	}

	// ---- queued drawing (built in init) ----

	protected final void fill(int x1, int y1, int x2, int y2, int color) {
		drawers.add(g -> g.fill(x1, y1, x2, y2, color));
	}

	protected final void panel(int x, int y, int w, int h, int fillColor, int borderColor) {
		// Border as four strips so translucent colours are not blended twice.
		fill(x + 1, y + 1, x + w - 1, y + h - 1, fillColor);
		fill(x, y, x + w, y + 1, borderColor);
		fill(x, y + h - 1, x + w, y + h, borderColor);
		fill(x, y + 1, x + 1, y + h - 1, borderColor);
		fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);
	}

	/** A track with a filled part: {@code fraction} from 0.0 to 1.0. */
	protected final void bar(int x, int y, int w, int h, double fraction, int color) {
		fill(x, y, x + w, y + h, Theme.BORDER);
		int filled = (int) Math.round(w * Math.max(0, Math.min(1, fraction)));
		if (filled > 0) {
			fill(x, y, x + filled, y + h, color);
		}
	}

	protected final void text(int x, int y, String text, int color, int maxWidth) {
		String shown = UiText.truncate(this.font, text, maxWidth);
		drawers.add(g -> UiText.left(g, this.font, shown, x, y, color));
	}

	protected final void textRight(int xRight, int y, String text, int color) {
		int x = xRight - this.font.width(text);
		drawers.add(g -> UiText.left(g, this.font, text, x, y, color));
	}

	protected final void textCentered(int centerX, int y, String text, int color, int maxWidth) {
		String shown = UiText.truncate(this.font, text, maxWidth);
		drawers.add(g -> UiText.centered(g, this.font, shown, centerX, y, color));
	}

	/** A card with a short message, for a screen or tab that has nothing to show yet. */
	protected final void emptyState(int top, String message) {
		panel(panelX, top, panelWidth, 44, Theme.CARD, Theme.BORDER);
		text(panelX + 10, top + 10, message, Theme.MUTED, panelWidth - 20);
	}

	// ---- live drawing ----

	/** Drawn every frame before the widgets, after the queued drawing. For text that follows live state. */
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}

	/** Drawn every frame after the buttons and their faces. For icons that sit on a button. */
	protected void extractOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}

	/** The price status at the right of the header: a coloured dot and the status text. Read on every draw. */
	protected final void drawPriceStatus(GuiGraphicsExtractor graphics, PriceStatus status) {
		PriceText.Line line = PriceText.status(status, Instant.now());
		int color = themed(line.color());
		int dot = status.refreshing() ? Theme.ACCENT : color == Theme.MUTED ? Theme.SUCCESS : color;
		String text = UiText.truncate(this.font, line.text(), Math.max(40, panelWidth - 140));
		int x = panelX + panelWidth - this.font.width(text);
		graphics.fill(x - 8, 11, x - 4, 15, dot);
		UiText.left(graphics, this.font, text, x, 8, color);
	}

	/**
	 * Lets another screen build this one and draw it as a backdrop without opening it. The game's own `minecraft`
	 * and `font` fields are already set on every screen, so only the size is passed.
	 */
	public final void prepareAsBackdrop(int w, int h) {
		this.init(w, h);
	}

	/** Whether the darker full-height band behind the content is drawn. Small forms and dialogs turn it off. */
	protected boolean showColumn() {
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(0, 0, this.width, this.height, Theme.BACKGROUND);
		if (showColumn()) {
			graphics.fill(panelX - 4, 0, panelX + panelWidth + 4, this.height, Theme.SECONDARY);
		}
		for (Consumer<GuiGraphicsExtractor> drawer : drawers) {
			drawer.accept(graphics);
		}
		extractLive(graphics, mouseX, mouseY);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		for (Skin skin : skins) {
			drawFace(graphics, skin, mouseX, mouseY);
		}
		extractOverlay(graphics, mouseX, mouseY);
	}

	private void drawFace(GuiGraphicsExtractor graphics, Skin skin, int mouseX, int mouseY) {
		Button b = skin.button();
		if (!b.visible) {
			return;
		}
		int x = b.getX();
		int y = b.getY();
		int w = b.getWidth();
		int h = b.getHeight();
		boolean hover = b.active && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		// Button faces are opaque, so the vanilla button texture underneath never shows through.
		int face;
		int border;
		int label;
		if (skin.style() == Style.SELECTED) {
			face = 0xFF4A3B3E;
			border = Theme.ACCENT;
			label = Theme.TEXT;
		} else if (!b.active) {
			face = 0xFF2A2526;
			border = 0xFF3A3233;
			label = Theme.DISABLED_TEXT;
		} else {
			switch (skin.style()) {
				case PRIMARY -> {
					face = hover ? Theme.ACCENT : Theme.DEEP;
					border = hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
					label = Theme.ON_ACCENT;
				}
				case DANGER -> {
					face = hover ? Theme.DANGER_HOVER : Theme.DANGER;
					border = Theme.ERROR;
					label = Theme.TEXT;
				}
				case DANGER_SOFT -> {
					face = hover ? Theme.DANGER : Theme.ERROR_BG;
					border = Theme.ERROR_BORDER;
					label = Theme.ERROR;
				}
				case DONE -> {
					face = hover ? 0xFF33423A : Theme.SUCCESS_BG;
					border = Theme.SUCCESS;
					label = Theme.SUCCESS;
				}
				default -> {
					face = hover ? 0xFF4A4041 : 0xFF3A3233;
					border = hover ? Theme.ACCENT : 0xFF4A3E40;
					label = Theme.TEXT;
				}
			}
		}
		graphics.fill(x, y, x + w, y + h, border);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
		String shown = UiText.truncate(this.font, b.getMessage().getString(), w - 6);
		if (!shown.isEmpty()) {
			UiText.centered(graphics, this.font, shown, x + w / 2, y + (h - 8) / 2, label);
		}
	}
}
