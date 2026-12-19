package com.skyledger.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.skyledger.common.ItemInfo;

import java.util.ArrayList;
import java.util.List;

/** Reads {@code /resources/skyblock/items}: every entry of {@code items} with a string {@code id} and {@code name}. */
public final class ItemListParser {

	private ItemListParser() {
	}

	public static List<ItemInfo> parse(String json) throws ApiException {
		JsonObject root = JsonFields.parseObject(json, "Item list");
		JsonElement items = root.get("items");
		if (items == null || !items.isJsonArray()) {
			throw new ApiException("Item list: the answer has no 'items' array");
		}
		JsonArray array = items.getAsJsonArray();
		List<ItemInfo> result = new ArrayList<>();
		for (JsonElement element : array) {
			if (!element.isJsonObject()) {
				continue;
			}
			JsonObject item = element.getAsJsonObject();
			String id = JsonFields.getString(item, "id");
			String name = JsonFields.getString(item, "name");
			if (id == null || id.isBlank() || name == null) {
				continue;
			}
			String cleaned = name.replaceAll("§.", "").trim();
			if (!cleaned.isEmpty()) {
				result.add(new ItemInfo(id, cleaned, JsonFields.getString(item, "material")));
			}
		}
		if (result.isEmpty()) {
			throw new ApiException("Item list: the answer contained no usable items");
		}
		return result;
	}
}
