package com.skyledger.sidequests;

/** A sidequest operation was refused. The message is written for the player and can be shown as it is. */
public final class SidequestException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SidequestException(String message) {
		super(message);
	}
}
