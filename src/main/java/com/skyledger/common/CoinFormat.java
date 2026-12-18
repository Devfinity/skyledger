package com.skyledger.common;

import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Formats coin amounts the same way everywhere, for example {@code 1,234,567}. */
public final class CoinFormat {

	private CoinFormat() {
	}

	public static String format(double coins) {
		NumberFormat format = NumberFormat.getIntegerInstance(Locale.US);
		format.setRoundingMode(RoundingMode.HALF_UP);
		return format.format(coins);
	}
}
