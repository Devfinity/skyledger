package com.skyledger.api;

import java.io.IOException;

/** The three public Hypixel SkyBlock endpoints SkyLedger uses. None needs an API key. */
public final class HypixelApi {

	private static final String BASE = "https://api.hypixel.net/v2";

	private final HttpSource http;

	public HypixelApi(HttpSource http) {
		this.http = http;
	}

	public String bazaarJson() throws IOException {
		return http.get(BASE + "/skyblock/bazaar");
	}

	public String auctionsPageJson(int page) throws IOException {
		return http.get(BASE + "/skyblock/auctions?page=" + page);
	}

	public String itemsJson() throws IOException {
		return http.get(BASE + "/resources/skyblock/items");
	}
}
