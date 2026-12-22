package com.skyledger.common;

/** Plain-Java layout rules shared by the screens, kept free of Minecraft classes so they can be tested. */
public final class LayoutMath {

	/** Share of the window width a wide screen (dashboard, lists) uses. */
	public static final float WIDE_SHARE = 0.86f;
	public static final int WIDE_MIN = 360;
	public static final int WIDE_MAX = 1000;
	private static final int MARGIN = 16;

	private LayoutMath() {
	}

	/**
	 * Width of the content column of a wide screen: about 86% of the window, at least 360 (less only when the window
	 * itself is narrower than that plus margins) and at most 1000.
	 */
	public static int wideWidth(int windowWidth) {
		int target = Math.round(windowWidth * WIDE_SHARE);
		int lower = Math.min(WIDE_MIN, windowWidth - MARGIN);
		return Math.max(lower, Math.min(WIDE_MAX, target));
	}

	/**
	 * Width of a dialog card (confirmations, congratulations): about 60% of the window, between 300 and 560, and always
	 * inside the window.
	 */
	public static int dialogWidth(int windowWidth) {
		int target = Math.round(windowWidth * 0.6f);
		int lower = Math.min(300, windowWidth - MARGIN);
		return Math.max(lower, Math.min(560, target));
	}

	/** Top of a block of the given height centred in the window, but never above {@code minTop}. */
	public static int centredTop(int windowHeight, int blockHeight, int minTop) {
		return Math.max(minTop, (windowHeight - blockHeight) / 2);
	}
}
