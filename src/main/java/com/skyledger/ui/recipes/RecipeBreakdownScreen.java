package com.skyledger.ui.recipes;

import com.skyledger.common.CoinFormat;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.recipes.RecipeService;
import com.skyledger.recipes.RecipeType;
import com.skyledger.ui.ItemIcons;
import com.skyledger.ui.UiText;
import com.skyledger.ui.lists.PriceText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What one item costs to craft: the raw materials, or the crafting steps, with the cheapest recipe chosen by price. */
public final class RecipeBreakdownScreen extends Screen {

	private static final int ROW_HEIGHT = 18;
	private static final int FIRST_ROW_Y = 112;
	private static final int FOOTER_HEIGHT = 54;

	private final Screen parent;
	private final RecipeService recipes;
	private final String itemId;
	private final int quantity;
	private boolean showSteps;
	private int page;
	private String refreshMessage = "";

	public RecipeBreakdownScreen(Screen parent, RecipeService recipes, String itemId, int quantity) {
		super(Component.translatable("skyledger.recipes.breakdown.title"));
		this.parent = parent;
		this.recipes = recipes;
		this.itemId = itemId;
		this.quantity = quantity;
	}

	/** One drawn line: icon material, text and colour. */
	private record Row(String material, String text, int color, int indent) {
	}

	private RecipeService.Breakdown breakdown() {
		return recipes.breakdown(itemId, quantity);
	}

	private List<Row> rows(RecipeService.Breakdown result) {
		List<Row> rows = new ArrayList<>();
		if (showSteps) {
			for (RecipeService.Step step : result.steps()) {
				StringBuilder text = new StringBuilder();
				text.append(amount(step.amount())).append("x ").append(step.name());
				if (step.type() != null) {
					text.append(" - ").append(Component.translatable(step.type() == RecipeType.FORGE
							? "skyledger.recipes.type.forge" : "skyledger.recipes.type.crafting").getString())
							.append(" x").append(step.crafts());
				}
				if (step.craftCoins() != null) {
					text.append(" = ").append(CoinFormat.format(step.craftCoins())).append(step.craftIncomplete() ? "+" : "");
				} else if (step.buyCoins() != null) {
					text.append(" = ").append(CoinFormat.format(step.buyCoins()));
				} else {
					text.append(" = ").append(Component.translatable("skyledger.recipes.noprice").getString());
				}
				rows.add(new Row(recipes.materialOf(step.id()), text.toString(), step.type() == null ? UiText.WHITE : UiText.YELLOW,
						Math.min(step.depth(), 6) * 8));
			}
		} else {
			for (RecipeService.Leaf leaf : result.leaves()) {
				String cost = leaf.coins() == null
						? Component.translatable("skyledger.recipes.noprice").getString()
						: CoinFormat.format(leaf.coins());
				// The unit price is shown so a wrong material price is easy to spot.
				String unit = leaf.coins() == null || leaf.amount() <= 0 ? ""
						: " @ " + CoinFormat.format(leaf.coins() / leaf.amount());
				rows.add(new Row(recipes.materialOf(leaf.id()), amount(leaf.amount()) + "x " + leaf.name() + unit + " = " + cost,
						leaf.coins() == null ? UiText.RED : UiText.WHITE, 0));
			}
		}
		return rows;
	}

	private static String amount(double value) {
		return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.US, "%.1f", value);
	}

	@Override
	protected void init() {
		recipes.requestRecipeLoad();
		recipes.requestPriceRefresh(itemId, false);
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		RecipeService.Breakdown result = breakdown();
		List<Row> rows = rows(result);
		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (rows.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int row2 = this.height - 26;
		int row1 = row2 - 24;
		Button previous = Button.builder(Component.literal("<"), clicked -> changePage(-1)).bounds(x, row1, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> changePage(1)).bounds(x + panelWidth - 20, row1, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);
		Button toggle = Button.builder(Component.translatable(showSteps ? "skyledger.recipes.show.materials" : "skyledger.recipes.show.steps"),
				clicked -> {
					showSteps = !showSteps;
					page = 0;
					this.minecraft.gui.setScreen(this);
				}).bounds(x + 24, row1, panelWidth - 48, 20).build();
		toggle.active = result.status() == RecipeService.Status.OK;
		this.addRenderableWidget(toggle);

		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.lists.refresh"), clicked -> refresh())
				.bounds(this.width / 2 - 104, row2, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 + 4, row2, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		RecipeService.Breakdown result = breakdown();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, Component.translatable("skyledger.recipes.credit").getString(), this.width - 20), center, 1, UiText.GREY);
		UiText.centered(graphics, this.font, UiText.truncate(this.font, quantity + "x " + result.name(), this.width - 20), center, 12, UiText.WHITE);

		if (result.status() == RecipeService.Status.NOT_LOADED) {
			String key = recipes.isDownloading() ? "skyledger.recipes.status.downloading" : "skyledger.recipes.status.none";
			UiText.centered(graphics, this.font, Component.translatable(key).getString(), center, 40, UiText.YELLOW);
			recipes.lastError().ifPresent(error ->
					UiText.centered(graphics, this.font, UiText.truncate(this.font, error, this.width - 20), center, 52, UiText.RED));
			return;
		}
		if (result.status() == RecipeService.Status.NO_RECIPE) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.recipes.norecipe").getString(), center, 40, UiText.YELLOW);
			if (result.buyCoins() != null) {
				UiText.centered(graphics, this.font, Component.translatable("skyledger.recipes.buy", CoinFormat.format(result.buyCoins())).getString(), center, 52, UiText.WHITE);
			}
			String npcLine = npcLine(result);
			if (npcLine != null) {
				UiText.centered(graphics, this.font, UiText.truncate(this.font, npcLine, this.width - 20), center, 64, UiText.GREEN);
			}
			return;
		}

		String type = result.recipe().type() == RecipeType.FORGE
				? Component.translatable("skyledger.recipes.header.forge", formatDuration(result.recipe().durationSeconds())).getString()
				: Component.translatable("skyledger.recipes.header.crafting", result.recipe().outputCount()).getString();
		if (result.recipeCount() > 1) {
			type += " | " + Component.translatable("skyledger.recipes.cheapest", result.recipeCount()).getString();
		}
		UiText.centered(graphics, this.font, UiText.truncate(this.font, type, this.width - 20), center, 26, UiText.GREY);

		String craft = Component.translatable("skyledger.recipes.craft", CoinFormat.format(result.craftCoins()),
				result.unpricedLeaves() > 0 ? "+" : "").getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, craft, this.width - 20), center, 38, UiText.WHITE);
		String buy = result.buyCoins() == null
				? Component.translatable("skyledger.recipes.buy.none").getString()
				: Component.translatable("skyledger.recipes.buy", CoinFormat.format(result.buyCoins())).getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, buy, this.width - 20), center, 50, UiText.WHITE);

		// Craft or buy?
		String verdict = null;
		int verdictColor = UiText.GREEN;
		if (result.buyCoins() != null) {
			double craftCost = result.craftCoins();
			double buyCost = result.buyCoins();
			if (result.unpricedLeaves() > 0) {
				if (buyCost < craftCost) {
					verdict = Component.translatable("skyledger.recipes.verdict.buy.atleast").getString();
				} else {
					verdict = Component.translatable("skyledger.recipes.verdict.unknown").getString();
					verdictColor = UiText.YELLOW;
				}
			} else if (craftCost < buyCost) {
				verdict = Component.translatable("skyledger.recipes.verdict.craft", CoinFormat.format(buyCost - craftCost)).getString();
			} else if (buyCost < craftCost) {
				verdict = Component.translatable("skyledger.recipes.verdict.buy", CoinFormat.format(craftCost - buyCost)).getString();
			} else {
				verdict = Component.translatable("skyledger.recipes.verdict.same").getString();
			}
		} else {
			verdict = Component.translatable("skyledger.recipes.verdict.nobuy").getString();
			verdictColor = UiText.YELLOW;
		}
		UiText.centered(graphics, this.font, UiText.truncate(this.font, verdict, this.width - 20), center, 62, verdictColor);

		String npcLine = npcLine(result);
		if (npcLine != null) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, npcLine, this.width - 20), center, 73, UiText.GREEN);
		}

		List<String> notes = new ArrayList<>();
		if (result.buyCoins() != null && result.unpricedLeaves() == 0 && result.craftCoins() > 20 * result.buyCoins()) {
			notes.add(Component.translatable("skyledger.recipes.note.suspicious").getString());
		}
		if (result.unpricedLeaves() > 0) {
			notes.add(Component.translatable("skyledger.recipes.note.unpriced", result.unpricedLeaves()).getString());
		}
		if (result.staleLeaves() > 0) {
			notes.add(Component.translatable("skyledger.recipes.note.stale", result.staleLeaves()).getString());
		}
		if (result.truncated()) {
			notes.add(Component.translatable("skyledger.recipes.note.truncated").getString());
		}
		if (!notes.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, String.join(" | ", notes), this.width - 20), center, 84, UiText.YELLOW);
		}
		PriceText.Line status = PriceText.status(recipes.priceStatus(), Instant.now());
		String statusText = refreshMessage.isEmpty() ? status.text() : refreshMessage;
		UiText.centered(graphics, this.font, UiText.truncate(this.font, statusText, this.width - 20), center, 95, refreshMessage.isEmpty() ? status.color() : UiText.WHITE);

		List<Row> rows = rows(result);
		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int from = page * perPage;
		int to = Math.min(rows.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			Row row = rows.get(i);
			ItemIcons.draw(graphics, row.material(), x + row.indent(), y - 3);
			int textX = x + row.indent() + ItemIcons.SIZE + 4;
			UiText.left(graphics, this.font, UiText.truncate(this.font, row.text(), panelWidth - row.indent() - ItemIcons.SIZE - 4), textX, y + 1, row.color());
			y += ROW_HEIGHT;
		}
	}

	/** "Sold by an NPC: Bob, 20 coins each (60 for 3)", with a hint when it beats crafting and market buying. */
	private static String npcLine(RecipeService.Breakdown result) {
		if (result.npc() == null) {
			return null;
		}
		double each = result.npc().coinsPerUnit();
		String who = result.npc().npc().isBlank() ? "NPC" : result.npc().npc();
		String text = Component.translatable("skyledger.recipes.npc", who, CoinFormat.format(each), result.quantity(),
				CoinFormat.format(each * result.quantity())).getString();
		boolean cheaperThanMarket = result.buyCoins() == null || each * result.quantity() < result.buyCoins();
		boolean cheaperThanCraft = result.status() != RecipeService.Status.OK || result.unpricedLeaves() > 0
				|| each * result.quantity() < result.craftCoins();
		if (cheaperThanMarket && cheaperThanCraft) {
			text += " " + Component.translatable("skyledger.recipes.npc.cheapest").getString();
		}
		return text;
	}

	private static String formatDuration(int seconds) {
		long hours = seconds / 3600;
		long minutes = (seconds % 3600) / 60;
		if (hours > 0) {
			return hours + "h" + (minutes > 0 ? " " + minutes + "m" : "");
		}
		return Math.max(1, minutes) + "m";
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void refresh() {
		RefreshResult result = recipes.requestPriceRefresh(itemId, true);
		refreshMessage = Component.translatable("skyledger.refresh." + result.name().toLowerCase(Locale.ROOT)).getString();
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}
}
