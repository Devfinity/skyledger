package com.skyledger.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/** Small null-safe readers so a changed or damaged answer becomes an {@link ApiException}, not a crash. */
final class JsonFields {

	private JsonFields() {
	}

	static JsonObject parseObject(String json, String what) throws ApiException {
		try {
			JsonElement root = JsonParser.parseString(json);
			if (!root.isJsonObject()) {
				throw new ApiException(what + ": answer is not a JSON object");
			}
			JsonObject object = root.getAsJsonObject();
			if (!getBoolean(object, "success", false)) {
				throw new ApiException(what + ": the API did not report success");
			}
			return object;
		} catch (JsonParseException | IllegalStateException e) {
			throw new ApiException(what + ": answer could not be read (" + e.getMessage() + ")");
		}
	}

	static boolean getBoolean(JsonObject object, String key, boolean fallback) {
		JsonElement e = object.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : fallback;
	}

	static double getDouble(JsonObject object, String key, double fallback) {
		JsonElement e = object.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : fallback;
	}

	static long getLong(JsonObject object, String key, long fallback) {
		JsonElement e = object.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsLong() : fallback;
	}

	static String getString(JsonObject object, String key) {
		JsonElement e = object.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
	}

	static JsonObject getObject(JsonObject object, String key) {
		JsonElement e = object.get(key);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}
}
