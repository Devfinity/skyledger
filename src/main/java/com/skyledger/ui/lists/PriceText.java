package com.skyledger.ui.lists;

import com.skyledger.common.CoinFormat;
import com.skyledger.lists.ListEntry;
import com.skyledger.pricing.BazaarDetails;
import com.skyledger.pricing.BazaarMode;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.PriceStatus;
import com.skyledger.ui.UiText;
import net.minecraft.network.chat.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Turns price data into the short texts the list screens draw. */
final class PriceText {

	/** A line of text and its colour. */
	record Line(String text, int color) {
	}

	private PriceText() {
	}

	/** "12 min ago" style age. */
	static String age(Instant then, Instant now) {
		Duration d = Duration.between(then, now);
		long seconds = Math.max(0, d.getSeconds());
		if (seconds < 60) {
			return Component.translatable("skyledger.price.age.now").getString();
		}
		if (seconds < 3600) {
			return Component.translatable("skyledger.price.age.min", seconds / 60).getString();
		}
		if (seconds < 86_400) {
			return Component.translatable("skyledger.price.age.hour", seconds / 3600).getString();
		}
		return Component.translatable("skyledger.price.age.day", seconds / 86_400).getString();
	}

	/** One line about the refresh machinery: updating, error, or when prices were last updated. */
	static Line status(PriceStatus status, Instant now) {
		if (status.refreshing()) {
			String progress = status.progress() == null ? "" : " (" + status.progress() + ")";
			return new Line(Component.translatable("skyledger.price.status.updating").getString() + progress, UiText.YELLOW);
		}
		if (status.rateLimitedUntil() != null) {
			long minutes = Math.max(1, java.time.Duration.between(now, status.rateLimitedUntil()).toMinutes() + 1);
			return new Line(Component.translatable("skyledger.price.status.rate_limited", minutes).getString(), UiText.RED);
		}
		if (status.warning() != null) {
			return new Line(status.warning(), UiText.RED);
		}
		String error = status.bazaarError() != null ? status.bazaarError() : status.auctionError();
		if (error != null) {
			return new Line(error, UiText.RED);
		}
		if (status.bazaarUpdated() == null && status.auctionsUpdated() == null) {
			return new Line(Component.translatable("skyledger.price.status.none").getString(), UiText.GREY);
		}
		StringBuilder text = new StringBuilder();
		if (status.bazaarUpdated() != null) {
			text.append(Component.translatable("skyledger.price.status.bazaar", age(status.bazaarUpdated(), now)).getString());
		}
		if (status.auctionsUpdated() != null) {
			if (text.length() > 0) {
				text.append(" | ");
			}
			text.append(Component.translatable("skyledger.price.status.auctions", age(status.auctionsUpdated(), now)).getString());
		}
		return new Line(text.toString(), UiText.GREY);
	}

	/** The price line under an entry: unit price, line total, where it came from, and any warning. */
	static Line entry(PriceLookup price, int quantity, Instant now) {
		if (!price.hasPrice()) {
			String key = switch (price.reason()) {
				case NOT_LINKED -> "skyledger.price.unavailable.not_linked";
				case NOT_LOADED -> "skyledger.price.unavailable.not_loaded";
				case NOT_LISTED -> "skyledger.price.unavailable.not_listed";
				case EXPIRED -> "skyledger.price.unavailable.expired";
			};
			int color = price.reason() == com.skyledger.pricing.UnavailableReason.NOT_LOADED ? UiText.GREY : UiText.RED;
			return new Line(Component.translatable(key).getString(), color);
		}
		String method = Component.translatable("skyledger.price.method." + price.method().name().toLowerCase(java.util.Locale.ROOT)).getString();
		String text = CoinFormat.format(price.coins()) + " ea = " + CoinFormat.format(price.coins() * quantity) + " (" + method + ")";
		if (price.state() == PriceState.STALE) {
			text += " " + Component.translatable("skyledger.price.old", age(price.fetchedAt(), now)).getString();
			return new Line(text, UiText.YELLOW);
		}
		return new Line(text, UiText.GREY);
	}

	/** Lines for the details screen of one entry. */
	static List<com.skyledger.ui.InfoScreen.Line> details(ListEntry entry, PriceLookup price, Optional<BazaarDetails> bazaar,
			BazaarMode mode, Instant now) {
		List<com.skyledger.ui.InfoScreen.Line> lines = new ArrayList<>();
		lines.add(new com.skyledger.ui.InfoScreen.Line(entry.getQuantity() + " x " + entry.getName() + "  (" + entry.getItemId() + ")", UiText.WHITE));
		if (bazaar.isPresent()) {
			BazaarDetails d = bazaar.get();
			lines.add(new com.skyledger.ui.InfoScreen.Line(Component.translatable("skyledger.info.bazaar").getString(), UiText.YELLOW));
			lines.add(grey("skyledger.info.instant_buy", CoinFormat.format(d.instantBuy())));
			lines.add(grey("skyledger.info.instant_sell", CoinFormat.format(d.instantSell())));
			lines.add(grey("skyledger.info.lowest_offer", book(d.lowestSellOffer(), d.lowestSellOfferSize())));
			lines.add(grey("skyledger.info.highest_order", book(d.highestBuyOrder(), d.highestBuyOrderSize())));
			lines.add(grey("skyledger.info.orders", String.valueOf(d.activeBuyOrders()) + " / " + d.activeSellOrders()));
			lines.add(grey("skyledger.info.updated", age(d.fetchedAt(), now)));
		} else if (price.hasPrice()) {
			lines.add(new com.skyledger.ui.InfoScreen.Line(Component.translatable("skyledger.info.auction").getString(), UiText.YELLOW));
			lines.add(grey("skyledger.info.lowest_bin", CoinFormat.format(price.coins())));
			lines.add(grey("skyledger.info.updated", age(price.fetchedAt(), now)));
		} else {
			Line line = entry(price, entry.getQuantity(), now);
			lines.add(new com.skyledger.ui.InfoScreen.Line(line.text(), line.color()));
		}
		lines.add(new com.skyledger.ui.InfoScreen.Line("", UiText.GREY));
		lines.add(new com.skyledger.ui.InfoScreen.Line(Component.translatable(mode == BazaarMode.INSTANT_BUY
				? "skyledger.info.counted_instant" : "skyledger.info.counted_order").getString(), UiText.GREY));
		return lines;
	}

	private static com.skyledger.ui.InfoScreen.Line grey(String key, String value) {
		return new com.skyledger.ui.InfoScreen.Line(Component.translatable(key, value).getString(), UiText.GREY);
	}

	private static String book(double price, long size) {
		return price <= 0 ? "-" : CoinFormat.format(price) + " (" + CoinFormat.format(size) + " items)";
	}
}
