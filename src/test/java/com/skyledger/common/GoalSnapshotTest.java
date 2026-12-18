package com.skyledger.common;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GoalSnapshotTest {

	private static GoalSnapshot snapshot(String created, String completed) {
		return new GoalSnapshot("id", GoalType.PRIORITY_LIST, "n", LocalDate.parse(created), LocalDate.parse(completed),
				List.of(), 0, 0);
	}

	@Test
	void sameDayIsZero() {
		assertEquals(0, snapshot("2026-12-17", "2026-12-17").daysTaken());
	}

	@Test
	void lateDayOneToEarlyDayTwoIsOne() {
		// 23:59 on the 17th to 00:01 on the 18th is one calendar day, because only the dates are stored.
		assertEquals(1, snapshot("2026-12-17", "2026-12-18").daysTaken());
	}

	@Test
	void acrossMonthAndYear() {
		assertEquals(5, snapshot("2026-12-29", "2027-01-03").daysTaken());
	}

	@Test
	void itemKeysNormalize() {
		assertEquals("hello world", ItemKeys.normalize("  Hello   WORLD "));
		assertEquals("", ItemKeys.normalize(null));
	}

	@Test
	void coinFormat() {
		assertEquals("1,234,568", CoinFormat.format(1234567.5));
		assertEquals("0", CoinFormat.format(0));
	}
}
