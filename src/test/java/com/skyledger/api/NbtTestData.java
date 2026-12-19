package com.skyledger.api;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;

/** Builds item_bytes the way I understand Hypixel's format: gzip NBT, root {i:[{Count, tag:{ExtraAttributes:{id}}}]}. */
public final class NbtTestData {

	private NbtTestData() {
	}

	/** Writes extra tags inside ExtraAttributes. */
	@FunctionalInterface
	interface Extras {
		void write(DataOutputStream out) throws IOException;
	}

	public static String itemBytes(String id, int count) {
		return itemBytes(id, count, out -> {
		});
	}

	/** An item with a pet: petInfo is a JSON string, as I understand the format. */
	public static String pet(String type, String tier, String skin, String heldItem) {
		return pet(type, tier, skin, heldItem, 1.0);
	}

	public static String pet(String type, String tier, String skin, String heldItem, double exp) {
		String json = "{\"type\":\"" + type + "\",\"tier\":\"" + tier + "\",\"exp\":" + exp
				+ (skin == null ? "" : ",\"skin\":\"" + skin + "\"")
				+ (heldItem == null ? "" : ",\"heldItem\":\"" + heldItem + "\"") + "}";
		return itemBytes("PET", 1, out -> string(out, "petInfo", json));
	}

	/** An item whose ExtraAttributes hold one compound of name:level pairs, such as enchantments or runes. */
	public static String withCompound(String id, String compoundName, String... nameLevelPairs) {
		return itemBytes(id, 1, out -> {
			out.writeByte(10);
			out.writeUTF(compoundName);
			for (int i = 0; i + 1 < nameLevelPairs.length; i += 2) {
				out.writeByte(3);
				out.writeUTF(nameLevelPairs[i]);
				out.writeInt(Integer.parseInt(nameLevelPairs[i + 1]));
			}
			out.writeByte(0);
		});
	}

	public static String potion(String name, int level) {
		return itemBytes("POTION", 1, out -> {
			string(out, "potion", name);
			out.writeByte(3);
			out.writeUTF("potion_level");
			out.writeInt(level);
		});
	}

	private static void string(DataOutputStream out, String name, String value) throws IOException {
		out.writeByte(8);
		out.writeUTF(name);
		out.writeUTF(value);
	}

	public static String itemBytes(String id, int count, Extras extras) {
		try {
			ByteArrayOutputStream raw = new ByteArrayOutputStream();
			try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(raw))) {
				out.writeByte(10);
				out.writeUTF("");
				out.writeByte(9);
				out.writeUTF("i");
				out.writeByte(10);
				out.writeInt(1);
				// the item compound
				out.writeByte(2);
				out.writeUTF("id");
				out.writeShort(276);
				out.writeByte(1);
				out.writeUTF("Count");
				out.writeByte(count);
				out.writeByte(10);
				out.writeUTF("tag");
				out.writeByte(10);
				out.writeUTF("ExtraAttributes");
				out.writeByte(8);
				out.writeUTF("id");
				out.writeUTF(id);
				extras.write(out);
				out.writeByte(7);
				out.writeUTF("junk");
				out.writeInt(3);
				out.write(new byte[] {1, 2, 3});
				out.writeByte(0); // end ExtraAttributes
				out.writeByte(0); // end tag
				out.writeByte(0); // end item
				out.writeByte(0); // end root
			}
			return Base64.getEncoder().encodeToString(raw.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** One auction object as JSON text. */
	public static String auction(String itemId, int count, long startingBid, boolean bin) {
		return "{\"uuid\":\"u\",\"item_name\":\"x\",\"bin\":" + bin + ",\"starting_bid\":" + startingBid
				+ ",\"item_bytes\":\"" + itemBytes(itemId, count) + "\"}";
	}

	/** An auction (always Buy-It-Now) whose item_bytes are given. */
	public static String auctionOf(String itemBytes, long startingBid) {
		return "{\"uuid\":\"u\",\"item_name\":\"x\",\"bin\":true,\"starting_bid\":" + startingBid
				+ ",\"item_bytes\":\"" + itemBytes + "\"}";
	}

	public static String page(int page, int totalPages, String... auctions) {
		return "{\"success\":true,\"page\":" + page + ",\"totalPages\":" + totalPages
				+ ",\"totalAuctions\":99,\"lastUpdated\":1,\"auctions\":[" + String.join(",", auctions) + "]}";
	}
}
