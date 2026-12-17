package com.skyledger.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Function;

/**
 * One button of the main menu. An entry is either available (it opens a screen) or planned
 * (shown disabled until its feature phase is delivered).
 *
 * @param title         button label
 * @param screenFactory creates the screen to open, given the menu as its parent; {@code null}
 *                      for a planned entry
 */
public record MenuEntry(Component title, Function<Screen, Screen> screenFactory) {

	public static MenuEntry available(Component title, Function<Screen, Screen> screenFactory) {
		return new MenuEntry(title, screenFactory);
	}

	/** A disabled entry for a feature that has not been delivered yet. */
	public static MenuEntry planned(Component featureName) {
		return new MenuEntry(Component.translatable("skyledger.menu.planned", featureName), null);
	}

	public boolean isAvailable() {
		return screenFactory != null;
	}
}
