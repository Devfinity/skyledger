package com.skyledger.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoinFormatTest {

	@Test
	void compactKeepsSmallNumbersAndShortensBigOnes() {
		assertEquals("950", CoinFormat.compact(950));
		assertEquals("1K", CoinFormat.compact(1000));
		assertEquals("12.5K", CoinFormat.compact(12_500));
		assertEquals("3.2M", CoinFormat.compact(3_200_000));
		assertEquals("16.2M", CoinFormat.compact(16_164_008));
		assertEquals("1.5B", CoinFormat.compact(1_500_000_000d));
	}

	@Test
	void compactMovesUpWhenRoundingReachesTheNextUnit() {
		assertEquals("1M", CoinFormat.compact(999_960));
		assertEquals("1B", CoinFormat.compact(999_960_000d));
	}

	@Test
	void compactHandlesZeroAndNegative() {
		assertEquals(CoinFormat.format(0), CoinFormat.compact(0));
		assertEquals(CoinFormat.format(-5), CoinFormat.compact(-5));
	}
}
