package com.skyledger.ui;

/**
 * Colours of every SkyLedger screen (ARGB): the Obsidian and Dusty Rose theme. Surfaces are translucent so the game
 * stays visible behind the screens. Meanings are fixed: dusty rose is the interface identity (progress, selection,
 * primary actions); sage is success and completed goals; antique gold is warnings and outdated or missing prices;
 * muted red is errors and destructive actions. No blue, violet or indigo.
 */
public final class Theme {

	// Surfaces (translucent). Base colours: obsidian 1C191A, dark ash 252122, graphite 302A2B, charcoal 3A3233.
	/** Dim layer over the whole screen. Low alpha so the world shows through. */
	public static final int BACKGROUND = 0x681C191A;
	/** The centre column behind the content. */
	public static final int SECONDARY = 0x8C252122;
	public static final int CARD = 0xB0302A2B;
	public static final int ELEVATED = 0xC03A3233;
	public static final int BORDER = 0x704A3E40;
	public static final int BORDER_HOVER = 0xFF76565A;

	public static final int TEXT = 0xFFECE6E5;
	public static final int MUTED = 0xFFB1A4A3;
	public static final int DISABLED_TEXT = 0xFF8A7E7D;

	// Identity: dusty rose.
	public static final int ACCENT = 0xFFA77D80;
	public static final int ACCENT_HOVER = 0xFFC09698;
	public static final int DEEP = 0xFF76565A;
	public static final int ON_ACCENT = 0xFFECE6E5;

	// Status colours.
	public static final int SUCCESS = 0xFF879B86;
	public static final int SUCCESS_BG = 0xFF29352B;
	public static final int WARNING = 0xFFB69A6A;
	public static final int WARNING_BG = 0xFF393124;
	public static final int ERROR = 0xFFD16B6B;
	public static final int ERROR_BG = 0xFF3B2426;
	public static final int ERROR_BORDER = 0xFF784448;

	// Section marks on the dashboard (rose family, never blue): sidequests, market numbers, history.
	public static final int OLIVE = DEEP;
	public static final int TEAL = ACCENT_HOVER;
	public static final int SAGE = SUCCESS;

	/** Destructive buttons: muted red. */
	public static final int DANGER = 0xFF784448;
	public static final int DANGER_HOVER = 0xFF8F5054;
	public static final int DANGER_BORDER = 0xFFD16B6B;

	private Theme() {
	}
}
