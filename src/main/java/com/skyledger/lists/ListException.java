package com.skyledger.lists;

/**
 * A list operation was refused (invalid input, a locked list, an unknown id). The message is written
 * for the player and can be shown on screen as it is.
 */
public final class ListException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ListException(String message) {
		super(message);
	}
}
