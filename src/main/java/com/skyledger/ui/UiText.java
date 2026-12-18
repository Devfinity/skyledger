package com.skyledger.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small text helpers shared by SkyLedger screens. Only uses calls already verified in Phase 1. */
public final class UiText {

	public static final int WHITE = 0xFFFFFFFF;
	public static final int GREY = 0xFFAAAAAA;
	public static final int RED = 0xFFFF5555;
	public static final int GREEN = 0xFF55FF55;
	public static final int YELLOW = 0xFFFFFF55;

	private UiText() {
	}

	/** Shortens {@code text} with "..." until it fits in {@code maxWidth} pixels. */
	public static String truncate(Font font, String text, int maxWidth) {
		if (maxWidth <= 0) {
			return "";
		}
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		int end = text.length();
		while (end > 0 && font.width(text.substring(0, end) + ellipsis) > maxWidth) {
			end--;
		}
		return text.substring(0, end) + ellipsis;
	}

	public static void centered(GuiGraphicsExtractor graphics, Font font, String text, int centerX, int y, int color) {
		graphics.text(font, text, centerX - font.width(text) / 2, y, color, true);
	}

	public static void left(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, true);
	}
}
