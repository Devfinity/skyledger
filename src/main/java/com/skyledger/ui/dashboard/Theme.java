package com.skyledger.ui.dashboard;

/**
 * Colours of the dashboard (ARGB). A warm dark theme with no blue, violet or indigo. Meanings are fixed:
 * the forest-green accent is for progress and completion, terracotta is for warnings (missing or stale prices,
 * errors), teal is for market numbers, olive for sidequests, sage for history, muted stone for secondary text.
 */
final class Theme {

	static final int BACKGROUND = 0xFF171816;
	static final int SECONDARY = 0xFF20211E;
	static final int CARD = 0xFF282923;
	static final int ELEVATED = 0xFF30312A;
	static final int BORDER = 0xFF3A3B33;

	static final int TEXT = 0xFFF0EEE6;
	static final int MUTED = 0xFFA6A497;

	static final int OLIVE = 0xFF92966B;
	static final int SAGE = 0xFF849782;
	static final int TERRACOTTA = 0xFFC17C62;
	static final int ROSE = 0xFFAD8580;
	static final int TEAL = 0xFF6F9990;
	static final int ACCENT = 0xFF829B72;

	private Theme() {
	}
}
