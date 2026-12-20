package com.skyledger.sidequests;

/** Where a sidequest stands. A completed sidequest is locked: they can only be deleted. */
public enum SidequestStatus {
	ACTIVE,
	COMPLETED,
	/** Old revision 1 files only: a promoted sidequest is now removed at once, and any left in a file are removed on load. */
	PROMOTED
}
