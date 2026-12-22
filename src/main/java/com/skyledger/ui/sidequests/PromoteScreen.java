package com.skyledger.ui.sidequests;

import com.skyledger.lists.PriorityList;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestException;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Promoting a sidequest: the player chooses between a new priority list (which keeps the sidequest's creation date)
 * and merging the items into one of the open lists (which keeps its own date).
 */
public final class PromoteScreen extends ThemedScreen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 92;
	private static final int FOOTER_HEIGHT = 40;

	private final Screen cancelTarget;
	private final SidequestService sidequests;
	private final String questId;
	private final Supplier<Screen> afterPromotion;
	private int page;
	private String error = "";

	/**
	 * @param cancelTarget   the screen to return to when the player backs out
	 * @param afterPromotion creates the screen to show once the promotion worked
	 */
	public PromoteScreen(Screen cancelTarget, SidequestService sidequests, String questId, Supplier<Screen> afterPromotion) {
		super(Component.translatable("skyledger.sidequests.promote.title"));
		this.cancelTarget = cancelTarget;
		this.sidequests = sidequests;
		this.questId = questId;
		this.afterPromotion = afterPromotion;
	}

	@Override
	protected void init() {
		Optional<Sidequest> found = sidequests.find(questId);
		if (found.isEmpty()) {
			this.minecraft.gui.setScreen(cancelTarget);
			return;
		}
		Sidequest quest = found.get();
		beginWideLayout();
		header(this.title.getString());
		int x = panelX;
		String intro = Component.translatable("skyledger.sidequests.promote.intro", quest.getName(), quest.getEntries().size()).getString();
		text(x, 28, UiText.truncate(this.font, intro, panelWidth), Theme.MUTED, panelWidth);

		Button newList = Button.builder(Component.translatable("skyledger.sidequests.promote.new"), clicked -> openNewListForm(quest))
				.bounds(x, 44, panelWidth, 20).build();
		newList.active = !sidequests.isListsReadOnly();
		addButton(newList, Style.PRIMARY);

		List<PriorityList> targets = sidequests.mergeTargets();
		String mergeLine = targets.isEmpty()
				? Component.translatable("skyledger.sidequests.promote.no_lists").getString()
				: Component.translatable("skyledger.sidequests.promote.merge").getString();
		text(x, 78, UiText.truncate(this.font, mergeLine, panelWidth), Theme.TEXT, panelWidth);

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT - 24) / ROW_HEIGHT);
		int pageCount = Math.max(1, (targets.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));
		int from = page * perPage;
		int to = Math.min(targets.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			PriorityList list = targets.get(i);
			String label = UiText.truncate(this.font, list.getName() + " (" + list.getEntries().size() + ")", panelWidth - 12);
			Button row = Button.builder(Component.literal(label), clicked -> confirmMerge(quest, list))
					.bounds(x, y, panelWidth, 20).build();
			row.active = !sidequests.isListsReadOnly();
			addButton(row, Style.NORMAL);
			y += ROW_HEIGHT;
		}

		int footerY = this.height - 26;
		pager(footerY - 24, page, pageCount, this::changePage);
		addButton(Component.translatable("skyledger.common.back"), this.width / 2 - 50, footerY, 100, 18, Style.NORMAL, this::onClose);
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (!error.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, error, this.width - 20), this.width / 2, 68, Theme.ERROR);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(cancelTarget);
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}

	private void openNewListForm(Sidequest quest) {
		this.minecraft.gui.setScreen(new FormScreen(
				Component.translatable("skyledger.sidequests.promote.form"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.lists.field.name"), quest.getName(), SidequestService.MAX_NAME_LENGTH)),
				this,
				values -> {
					try {
						sidequests.promoteToNewList(questId, values[0]);
						return Optional.empty();
					} catch (SidequestException e) {
						return Optional.of(e.getMessage());
					}
				},
				afterPromotion));
	}

	private void confirmMerge(Sidequest quest, PriorityList list) {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(
				Component.translatable("skyledger.sidequests.confirm.merge.title"),
				List.of(Component.translatable("skyledger.sidequests.confirm.merge.line1", quest.getEntries().size(), list.getName()).getString(),
						Component.translatable("skyledger.sidequests.confirm.merge.line2").getString()),
				Component.translatable("skyledger.sidequests.confirm.merge.button"),
				this,
				() -> {
					try {
						sidequests.promoteIntoList(questId, list.getId());
						return afterPromotion.get();
					} catch (SidequestException e) {
						error = e.getMessage();
						return this;
					}
				}));
	}
}
