package com.skyledger.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * A yes/no question. SkyLedger uses its own small dialog instead of a vanilla one so that it only
 * depends on the widget calls already verified in the Phase 1 build.
 *
 * <p>Confirming runs the action, which returns the screen to show next. Cancelling returns to
 * {@code cancelTarget}.
 */
public final class ConfirmDialogScreen extends Screen {

	private final Screen cancelTarget;
	private final List<String> lines;
	private final Component confirmLabel;
	private final Supplier<Screen> onConfirm;

	public ConfirmDialogScreen(Component title, List<String> lines, Component confirmLabel,
			Screen cancelTarget, Supplier<Screen> onConfirm) {
		super(title);
		this.lines = List.copyOf(lines);
		this.confirmLabel = confirmLabel;
		this.cancelTarget = cancelTarget;
		this.onConfirm = onConfirm;
	}

	@Override
	protected void init() {
		int center = this.width / 2;
		int y = this.height / 2 + 10 + lines.size() * 6;
		this.addRenderableWidget(Button.builder(confirmLabel, clicked -> this.minecraft.gui.setScreen(onConfirm.get()))
				.bounds(center - 104, y, 100, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), clicked -> this.onClose())
				.bounds(center + 4, y, 100, 20)
				.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		int y = this.height / 2 - 30 - lines.size() * 6;
		UiText.centered(graphics, this.font, this.title.getString(), center, y, UiText.YELLOW);
		y += 18;
		for (String line : lines) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, line, this.width - 20), center, y, UiText.WHITE);
			y += 12;
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(cancelTarget);
	}
}
