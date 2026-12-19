package com.skyledger.pricing;

import java.util.function.Consumer;

/** The player's chosen {@link BazaarMode}. Changing it calls {@code onChange}, which saves it to the config. */
public final class BazaarModeSetting {

	private final Consumer<BazaarMode> onChange;
	private volatile BazaarMode mode;

	public BazaarModeSetting(BazaarMode initial, Consumer<BazaarMode> onChange) {
		this.mode = initial == null ? BazaarMode.INSTANT_BUY : initial;
		this.onChange = onChange;
	}

	public BazaarMode get() {
		return mode;
	}

	public void set(BazaarMode newMode) {
		if (newMode != null && newMode != mode) {
			mode = newMode;
			onChange.accept(newMode);
		}
	}
}
