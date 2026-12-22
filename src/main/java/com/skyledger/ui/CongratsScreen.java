package com.skyledger.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A short announcement shown after a list or sidequest is completed. Any way of closing it goes to the parent. */
public final class CongratsScreen extends ThemedScreen {

	private final Screen parent;

	public CongratsScreen(Screen parent) {
		super(Component.translatable("skyledger.congrats.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		beginLayout(com.skyledger.common.LayoutMath.dialogWidth(this.width));
		int top = Math.max(8, this.height / 2 - 40);
		panel(panelX, top, panelWidth, 80, Theme.ELEVATED, Theme.ACCENT);
		textCentered(this.width / 2, top + 16, this.title.getString(), Theme.ACCENT, panelWidth - 20);
		textCentered(this.width / 2, top + 32, Component.translatable("skyledger.congrats.line").getString(), Theme.MUTED, panelWidth - 20);
		addButton(Component.translatable("skyledger.congrats.continue"), this.width / 2 - 50, top + 52, 100, 18, Style.PRIMARY, this::onClose);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}
}
