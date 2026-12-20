package com.skyledger.recipes;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.ItemInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** An {@link ItemCatalog} for tests that only knows the items it is given. */
final class FakeCatalog implements ItemCatalog {

	final Map<String, ItemInfo> items = new HashMap<>();

	FakeCatalog add(String id, String name, String material) {
		items.put(id, new ItemInfo(id, name, material));
		return this;
	}

	@Override
	public boolean isLoaded() {
		return true;
	}

	@Override
	public Optional<ItemInfo> find(String itemId) {
		return Optional.ofNullable(items.get(itemId));
	}

	@Override
	public List<ItemInfo> search(String query, int limit) {
		return List.of();
	}

	@Override
	public void addDiscovered(List<ItemInfo> discovered) {
	}

	@Override
	public void requestLoadIfNeeded() {
	}

	@Override
	public Optional<String> lastError() {
		return Optional.empty();
	}
}
