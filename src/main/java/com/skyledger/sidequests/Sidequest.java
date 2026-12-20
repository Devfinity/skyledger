package com.skyledger.sidequests;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A sidequest: a smaller goal made of items. It ends in one of two ways: the player completes it, or promotes it
 * into a priority list (new or existing), in which case it is removed and its items live on in that list. Dates are
 * ISO calendar dates, like on a list.
 */
public final class Sidequest {

	private String id;
	private String name;
	private String createdOn;
	private long createdAtEpochMillis;
	private SidequestStatus status = SidequestStatus.ACTIVE;
	private String completedOn;
	private List<SidequestEntry> entries = new ArrayList<>();

	/** For Gson. */
	private Sidequest() {
	}

	Sidequest(String name, LocalDate createdOn, long createdAtEpochMillis) {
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

	public SidequestStatus getStatus() {
		return status;
	}

	public boolean isActive() {
		return status == SidequestStatus.ACTIVE;
	}

	public boolean isCompleted() {
		return status == SidequestStatus.COMPLETED;
	}

	public LocalDate getCreatedOn() {
		try {
			return LocalDate.parse(createdOn);
		} catch (DateTimeParseException | NullPointerException e) {
			return Instant.ofEpochMilli(createdAtEpochMillis).atZone(ZoneId.systemDefault()).toLocalDate();
		}
	}

	/** The completion date, or null if the sidequest is not completed. */
	public LocalDate getCompletedOn() {
		return parse(completedOn);
	}

	public List<SidequestEntry> getEntries() {
		return Collections.unmodifiableList(entries);
	}

	List<SidequestEntry> mutableEntries() {
		return entries;
	}

	void setName(String name) {
		this.name = name;
	}

	void markCompleted(LocalDate date) {
		this.status = SidequestStatus.COMPLETED;
		this.completedOn = date.toString();
	}

	void repair() {
		if (id == null || id.isBlank()) {
			id = UUID.randomUUID().toString();
		}
		if (name == null) {
			name = "";
		}
		if (status == null) {
			status = SidequestStatus.ACTIVE;
		}
		if (entries == null) {
			entries = new ArrayList<>();
		}
		entries.removeIf(entry -> entry == null);
		for (SidequestEntry entry : entries) {
			entry.repair();
		}
	}

	private static LocalDate parse(String text) {
		if (text == null) {
			return null;
		}
		try {
			return LocalDate.parse(text);
		} catch (DateTimeParseException e) {
			return null;
		}
	}
}
