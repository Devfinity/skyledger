package com.skyledger.history;

import com.skyledger.common.GoalSnapshot;
import com.skyledger.common.GoalType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * One completed goal as it was when it was completed. Records are append-only: nothing in the mod changes a record
 * after it is written, and prices are never recalculated. Dates are stored as ISO text so a later change of the
 * computer's time zone cannot alter history.
 */
public final class GoalRecord {

	/** One line of the goal with the price it had at completion. */
	public static final class Line {
		private String name;
		private String itemKey;
		private int quantity;
		/** Price of one unit, or null if there was no price (never 0 for "unknown"). */
		private Double unitCoins;
		private String priceMethod;
		private String priceState;
		private Long priceFetchedAtMillis;

		private Line() {
		}

		Line(GoalSnapshot.Item item) {
			this.name = item.name();
			this.itemKey = item.itemKey();
			this.quantity = item.quantity();
			this.unitCoins = item.unitCoins();
			this.priceMethod = item.priceMethod();
			this.priceState = item.priceState();
			this.priceFetchedAtMillis = item.priceFetchedAt() == null ? null : item.priceFetchedAt().toEpochMilli();
		}

		public String getName() {
			return name == null ? "" : name;
		}

		public String getItemKey() {
			return itemKey;
		}

		public int getQuantity() {
			return quantity;
		}

		public Double getUnitCoins() {
			return unitCoins;
		}

		/** Name of the price method used (for example BAZAAR_INSTANT_BUY), or null if there was no price. */
		public String getPriceMethod() {
			return priceMethod;
		}

		/** FRESH, STALE or UNAVAILABLE at the moment of completion. */
		public String getPriceState() {
			return priceState;
		}

		public Instant getPriceFetchedAt() {
			return priceFetchedAtMillis == null ? null : Instant.ofEpochMilli(priceFetchedAtMillis);
		}

		/** Line total, or null if the line had no price. */
		public Double getLineCoins() {
			return unitCoins == null ? null : unitCoins * quantity;
		}
	}

	private String goalId;
	private String type;
	private String name;
	private String createdOn;
	private String completedOn;
	private long daysTaken;
	private List<Line> items = new ArrayList<>();
	private double totalCoins;
	private int unpricedItems;
	private long recordedAtMillis;

	private GoalRecord() {
	}

	static GoalRecord of(GoalSnapshot snapshot, long recordedAtMillis) {
		GoalRecord record = new GoalRecord();
		record.goalId = snapshot.goalId();
		record.type = snapshot.type().name();
		record.name = snapshot.name();
		record.createdOn = snapshot.createdOn().toString();
		record.completedOn = snapshot.completedOn().toString();
		record.daysTaken = snapshot.daysTaken();
		for (GoalSnapshot.Item item : snapshot.items()) {
			record.items.add(new Line(item));
		}
		record.totalCoins = snapshot.totalCoins();
		record.unpricedItems = snapshot.unpricedItems();
		record.recordedAtMillis = recordedAtMillis;
		return record;
	}

	public String getGoalId() {
		return goalId;
	}

	public GoalType getType() {
		try {
			return GoalType.valueOf(type);
		} catch (RuntimeException e) {
			return GoalType.PRIORITY_LIST;
		}
	}

	public String getName() {
		return name == null ? "" : name;
	}

	public LocalDate getCreatedOn() {
		return parse(createdOn);
	}

	public LocalDate getCompletedOn() {
		return parse(completedOn);
	}

	public long getDaysTaken() {
		return Math.max(0, daysTaken);
	}

	public List<Line> getItems() {
		return items == null ? List.of() : List.copyOf(items);
	}

	/** Sum of the lines that had a price; too low if {@link #getUnpricedItems()} is above 0. */
	public double getTotalCoins() {
		return totalCoins;
	}

	public int getUnpricedItems() {
		return unpricedItems;
	}

	public Instant getRecordedAt() {
		return Instant.ofEpochMilli(recordedAtMillis);
	}

	long recordedAtMillis() {
		return recordedAtMillis;
	}

	private static LocalDate parse(String text) {
		try {
			return text == null ? LocalDate.EPOCH : LocalDate.parse(text);
		} catch (RuntimeException e) {
			return LocalDate.EPOCH;
		}
	}

	/** True if the stored record has what the screens need (a hand-edited or damaged record is skipped). */
	boolean isUsable() {
		return goalId != null && !goalId.isBlank() && completedOn != null && createdOn != null;
	}
}
