package com.skyledger.common;

/**
 * A SkyBlock item: its id (as used by the Bazaar and auctions), its display name and, if known, the
 * (old-style) Minecraft material name Hypixel lists for it, which the screens use to pick an icon.
 */
public record ItemInfo(String id, String name, String material) {

	public ItemInfo(String id, String name) {
		this(id, name, null);
	}
}
