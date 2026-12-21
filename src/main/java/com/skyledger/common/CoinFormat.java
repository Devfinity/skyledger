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

	/**
	 * A short form for tight spaces: 950 stays 950, 12,500 becomes 12.5K, 3,200,000 becomes 3.2M, billions use B.
	 * One decimal at most; a trailing ".0" is dropped. Negative or non-finite values are formatted like {@link #format}.
	 */
	public static String compact(double coins) {
		if (!(coins >= 1000) || Double.isInfinite(coins)) {
			return format(coins);
		}
		String suffix;
		double scaled;
		if (coins >= 1_000_000_000d) {
			scaled = coins / 1_000_000_000d;
			suffix = "B";
		} else if (coins >= 1_000_000d) {
			scaled = coins / 1_000_000d;
			suffix = "M";
		} else {
			scaled = coins / 1000d;
			suffix = "K";
		}
		// Rounding can reach the next unit (999,960 -> 1000.0K): move up instead.
		double rounded = Math.round(scaled * 10) / 10.0;
		if (rounded >= 1000 && !suffix.equals("B")) {
			rounded = rounded / 1000;
			suffix = suffix.equals("K") ? "M" : "B";
			rounded = Math.round(rounded * 10) / 10.0;
		}
		String number = rounded == Math.floor(rounded) ? Long.toString((long) rounded) : String.format(Locale.US, "%.1f", rounded);
		return number + suffix;
	}
}
