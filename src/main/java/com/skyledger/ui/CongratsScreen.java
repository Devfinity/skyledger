package com.skyledger.ui;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Shown when a list or side quest is completed. The dashboard is drawn behind the card, and Continue (or Esc) opens
 * a fresh dashboard, so the player lands there without pressing Esc again.
 */
public final class CongratsScreen extends ThemedScreen {

	private final Supplier<Screen> home;
	private Screen dashboard;

	public CongratsScreen(Supplier<Screen> home) {
		super(Component.translatable("skyledger.congrats.title"));
		this.home = home;
	}

	@Override
	protected void init() {
		// The same instance is drawn as the background and opened by Continue; it is built again on every resize.
		dashboard = home.get();
		if (dashboard instanceof ThemedScreen themed) {
			themed.prepareAsBackdrop(this.width, this.height);
		}
		beginLayout(com.skyledger.common.LayoutMath.dialogWidth(this.width));
		int top = Math.max(8, this.height / 2 - 40);
		panel(panelX, top, panelWidth, 80, 0xFF302A2B, Theme.ACCENT); // solid, so the dashboard behind it never shows through the text
		textCentered(this.width / 2, top + 16, this.title.getString(), Theme.ACCENT, panelWidth - 20);
		textCentered(this.width / 2, top + 32, Component.translatable("skyledger.congrats.line").getString(), Theme.MUTED, panelWidth - 20);
		addButton(Component.translatable("skyledger.congrats.continue"), this.width / 2 - 50, top + 52, 100, 18, Style.PRIMARY, this::onClose);
	}

	@Override
	protected boolean showColumn() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (dashboard != null) {
			// Mouse far away so nothing on the background dashboard looks hovered.
			dashboard.extractRenderState(graphics, -1000, -1000, delta);
		}
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(dashboard != null ? dashboard : home.get());
	}
}
