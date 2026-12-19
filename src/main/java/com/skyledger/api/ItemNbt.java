package com.skyledger.api;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.HashMap;
import java.util.zip.GZIPInputStream;

/**
 * Reads the {@code item_bytes} field of an auction: base64 of a gzip-compressed NBT document.
 * A minimal NBT reader (no Minecraft classes), enough to find the SkyBlock item id and stack size.
 *
 * <p>Expected layout (as I understand the format; verify in game): the root compound has a list
 * {@code i} whose first compound holds {@code Count} and {@code tag.ExtraAttributes.id}.
 */
public final class ItemNbt {

	/**
	 * The SkyBlock id and stack size of the auctioned item, plus its {@code ExtraAttributes} compound
	 * (nested maps, lists and values as read), which holds pet info, enchantments, runes and so on.
	 */
	public record Stack(String id, int count, Map<String, Object> extra) {
	}

	private static final int MAX_DEPTH = 32;
	private static final int MAX_INFLATED_BYTES = 1 << 20;

	private ItemNbt() {
	}

	/** Returns empty if the data cannot be read or has no SkyBlock id. Never throws for bad data. */
	public static Optional<Stack> read(String itemBytesBase64) {
		try {
			byte[] compressed = Base64.getDecoder().decode(itemBytesBase64);
			try (DataInputStream in = new DataInputStream(new LimitedGzip(compressed).stream())) {
				int type = in.readUnsignedByte();
				if (type != 10) {
					return Optional.empty();
				}
				in.readUTF();
				Object root = readPayload(in, 10, 0);
				return find(root);
			}
		} catch (IOException | RuntimeException e) {
			return Optional.empty();
		}
	}

	@SuppressWarnings("unchecked")
	private static Optional<Stack> find(Object root) {
		if (!(root instanceof Map<?, ?> rootMap) || !(rootMap.get("i") instanceof List<?> list) || list.isEmpty()
				|| !(list.get(0) instanceof Map<?, ?> item)) {
			return Optional.empty();
		}
		Object tag = item.get("tag");
		if (!(tag instanceof Map<?, ?> tagMap) || !(tagMap.get("ExtraAttributes") instanceof Map<?, ?> extra)
				|| !(extra.get("id") instanceof String id) || id.isBlank()) {
			return Optional.empty();
		}
		int count = item.get("Count") instanceof Number n ? Math.max(1, n.intValue()) : 1;
		Map<String, Object> attributes = new HashMap<>();
		for (Map.Entry<?, ?> e : extra.entrySet()) {
			if (e.getKey() instanceof String key) {
				attributes.put(key, e.getValue());
			}
		}
		return Optional.of(new Stack(id, count, attributes));
	}

	private static Object readPayload(DataInputStream in, int type, int depth) throws IOException {
		if (depth > MAX_DEPTH) {
			throw new IOException("NBT nested too deeply");
		}
		switch (type) {
			case 1:
				return in.readByte();
			case 2:
				return in.readShort();
			case 3:
				return in.readInt();
			case 4:
				return in.readLong();
			case 5:
				return in.readFloat();
			case 6:
				return in.readDouble();
			case 7:
				skip(in, checkLength(in.readInt(), 1));
				return null;
			case 8:
				return in.readUTF();
			case 9: {
				int elementType = in.readUnsignedByte();
				int length = in.readInt();
				if (length < 0 || length > 100_000) {
					throw new IOException("Bad NBT list length");
				}
				List<Object> list = new ArrayList<>();
				for (int i = 0; i < length; i++) {
					list.add(readPayload(in, elementType, depth + 1));
				}
				return list;
			}
			case 10: {
				Map<String, Object> map = new HashMap<>();
				while (true) {
					int childType = in.readUnsignedByte();
					if (childType == 0) {
						return map;
					}
					String name = in.readUTF();
					map.put(name, readPayload(in, childType, depth + 1));
				}
			}
			case 11:
				skip(in, checkLength(in.readInt(), 4));
				return null;
			case 12:
				skip(in, checkLength(in.readInt(), 8));
				return null;
			default:
				throw new IOException("Unknown NBT tag type " + type);
		}
	}

	private static long checkLength(int length, int elementSize) throws IOException {
		if (length < 0 || (long) length * elementSize > MAX_INFLATED_BYTES) {
			throw new IOException("Bad NBT array length");
		}
		return (long) length * elementSize;
	}

	private static void skip(DataInputStream in, long bytes) throws IOException {
		in.readNBytes((int) bytes);
	}

	/** Gzip input that refuses to inflate more than {@link #MAX_INFLATED_BYTES}. */
	private record LimitedGzip(byte[] data) {
		java.io.InputStream stream() throws IOException {
			GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(data));
			return new java.io.FilterInputStream(gzip) {
				private int total;

				@Override
				public int read() throws IOException {
					int b = super.read();
					if (b != -1 && ++total > MAX_INFLATED_BYTES) {
						throw new IOException("NBT too large");
					}
					return b;
				}

				@Override
				public int read(byte[] buffer, int off, int len) throws IOException {
					int n = super.read(buffer, off, len);
					if (n > 0) {
						total += n;
						if (total > MAX_INFLATED_BYTES) {
							throw new IOException("NBT too large");
						}
					}
					return n;
				}
			};
		}
	}
}
