package com.skyledger.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutMathTest {

	@Test
	void largeWindowUsesAboutEightySixPercent() {
		assertEquals(826, LayoutMath.wideWidth(960));
		assertEquals(734, LayoutMath.wideWidth(854));
	}

	@Test
	void veryLargeWindowIsCapped() {
		assertEquals(LayoutMath.WIDE_MAX, LayoutMath.wideWidth(1920));
	}

	@Test
	void smallWindowKeepsTheMinimumWhenItFits() {
		assertEquals(360, LayoutMath.wideWidth(400));
	}

	@Test
	void tinyWindowKeepsAMargin() {
		assertTrue(LayoutMath.wideWidth(300) <= 300 - 16 + 0);
		assertEquals(284, LayoutMath.wideWidth(300));
	}

	@Test
	void widthNeverExceedsTheWindow() {
		for (int w = 200; w <= 2500; w += 7) {
			assertTrue(LayoutMath.wideWidth(w) <= w, "window " + w);
		}
	}

	@Test
	void blockIsCentredButNotAboveTheMinimum() {
		assertEquals(100, LayoutMath.centredTop(300, 100, 20));
		assertEquals(20, LayoutMath.centredTop(100, 200, 20));
	}
}
