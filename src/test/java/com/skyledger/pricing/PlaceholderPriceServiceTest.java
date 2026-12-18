package com.skyledger.pricing;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaceholderPriceServiceTest {

	private final PlaceholderPriceService service =
			new PlaceholderPriceService(Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC));

	@Test
	void isDeterministicAndIgnoresCaseAndSpacing() {
		assertEquals(service.lookup("Hyperion").coins(), service.lookup("  hyperion ").coins());
		assertEquals(service.lookup("hyperion").coins(), service.lookup("hyperion").coins());
	}

	@Test
	void isLabelledAsPlaceholderAndInRange() {
		for (String key : new String[] {"a", "hyperion", "enchanted diamond", "zzzzzz"}) {
			PriceLookup p = service.lookup(key);
			assertEquals(PriceState.FRESH, p.state());
			assertEquals(PriceMethod.PLACEHOLDER, p.method());
			assertTrue(p.coins() >= 100 && p.coins() <= 100_000);
		}
	}

	@Test
	void blankKeyIsUnavailable() {
		PriceLookup p = service.lookup("   ");
		assertFalse(p.hasPrice());
		assertEquals(UnavailableReason.NOT_LISTED, p.reason());
	}
}
