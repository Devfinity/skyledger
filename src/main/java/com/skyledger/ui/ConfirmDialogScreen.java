package com.skyledger.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * A yes/no question on a themed card. Confirming runs the action, which returns the screen to show next.
 * Cancelling returns to {@code cancelTarget}. The confirm button is red for destructive questions (delete, clear)
 * and green otherwise.
 */
public final class ConfirmDialogScreen extends ThemedScreen {

	private final Screen cancelTarget;
	private final List<String> lines;
	private final Component confirmLabel;
	private final Style confirmStyle;
	private final Supplier<Screen> onConfirm;

	public ConfirmDialogScreen(Component title, List<String> lines, Component confirmLabel,
			Screen cancelTarget, Supplier<Screen> onConfirm) {
		this(title, lines, confirmLabel, Style.PRIMARY, cancelTarget, onConfirm);
	}

	public ConfirmDialogScreen(Component title, List<String> lines, Component confirmLabel, Style confirmStyle,
			Screen cancelTarget, Supplier<Screen> onConfirm) {
		super(title);
		this.lines = List.copyOf(lines);
		this.confirmLabel = confirmLabel;
		this.confirmStyle = confirmStyle;
		this.cancelTarget = cancelTarget;
		this.onConfirm = onConfirm;
	}

	@Override
	protected void init() {
		beginLayout(com.skyledger.common.LayoutMath.dialogWidth(this.width));
		int cardHeight = 48 + lines.size() * 12 + 28;
		int top = Math.max(8, (this.height - cardHeight) / 2);
		panel(panelX, top, panelWidth, cardHeight, Theme.CARD, confirmStyle == Style.DANGER ? Theme.DANGER_BORDER : Theme.BORDER);
		textCentered(this.width / 2, top + 12, this.title.getString(), confirmStyle == Style.DANGER ? Theme.ERROR : Theme.ACCENT_HOVER, panelWidth - 20);
		int y = top + 30;
		for (String line : lines) {
			textCentered(this.width / 2, y, line, Theme.TEXT, panelWidth - 20);
			y += 12;
		}
		int buttonY = top + cardHeight - 26;
		int half = (panelWidth - 24 - 6) / 2;
		addButton(confirmLabel, panelX + 12, buttonY, half, 18, confirmStyle, () -> this.minecraft.gui.setScreen(onConfirm.get()));
		addButton(Component.translatable("gui.cancel"), panelX + 12 + half + 6, buttonY, panelWidth - 24 - half - 6, 18, Style.NORMAL, this::onClose);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(cancelTarget);
	}

	@Override
	protected boolean showColumn() {
		return false;
	}
}
