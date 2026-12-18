package com.skyledger.lists;

import com.skyledger.common.GoalStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A priority list. A complete priority list is a goal: it has a creation date and, once every entry
 * is done, a completion date.
 *
 * <p>Dates are stored as ISO calendar dates ({@code 2026-12-17}) so that a later time-zone change
 * cannot alter them. Read access is public; changes go through {@link ListService}.
 */
public final class PriorityList {

	private String id;
	private String name;
	private String createdOn;
	private long createdAtEpochMillis;
	private GoalStatus status = GoalStatus.ACTIVE;
	private String completedOn;
	private List<ListEntry> entries = new ArrayList<>();

	/** For Gson. */
	private PriorityList() {
	}

	PriorityList(String name, LocalDate createdOn, long createdAtEpochMillis) {
		this.id = UUID.randomUUID().toString();
		this.name = name;
		this.createdOn = createdOn.toString();
		this.createdAtEpochMillis = createdAtEpochMillis;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public GoalStatus getStatus() {
		return status;
	}

	public boolean isCompleted() {
		return status == GoalStatus.COMPLETED;
	}

	public LocalDate getCreatedOn() {
		try {
			return LocalDate.parse(createdOn);
		} catch (DateTimeParseException | NullPointerException e) {
			// A hand-edited file: fall back to the exact creation time.
			return Instant.ofEpochMilli(createdAtEpochMillis).atZone(ZoneId.systemDefault()).toLocalDate();
		}
	}

	/** The completion date, or null while the list is active. */
	public LocalDate getCompletedOn() {
		if (completedOn == null) {
			return null;
		}
		try {
			return LocalDate.parse(completedOn);
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/** A read-only view of the entries. */
	public List<ListEntry> getEntries() {
		return Collections.unmodifiableList(entries);
	}

	List<ListEntry> mutableEntries() {
		return entries;
	}

	void setName(String name) {
		this.name = name;
	}

	void markCompleted(LocalDate date) {
		this.status = GoalStatus.COMPLETED;
		this.completedOn = date.toString();
	}

	/** Fills in anything a hand-edited or older file left out. */
	void repair() {
		if (id == null || id.isBlank()) {
			id = UUID.randomUUID().toString();
		}
		if (name == null) {
			name = "";
		}
		if (status == null) {
			status = GoalStatus.ACTIVE;
		}
		if (entries == null) {
			entries = new ArrayList<>();
		}
		entries.removeIf(entry -> entry == null);
		for (ListEntry entry : entries) {
			entry.repair();
		}
	}
}
